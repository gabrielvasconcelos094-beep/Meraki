package app.meraki.core.model

import java.time.LocalDate
import kotlin.math.sqrt

/**
 * Análise dos registros (D-037 a D-040): marcadores, histórico por item e horários. Tudo é lido do
 * que já foi registrado, sem inventar nada: o que falta (um horário que ninguém anotou, uma
 * semana ainda aberta) fica de fora e é contado à parte. Os números descrevem associações; não
 * dizem que um horário ou um marcador *causa* o resultado.
 */

/** Resultado de uma ocorrência já decidida. Ocorrências neutras ou ainda em aberto não entram. */
enum class Outcome { OnTime, MadeUp, Missed }

/** Uma ocorrência prevista (uma prática num dia marcado, ou uma atividade com data) e o que aconteceu. */
data class Occurrence(
    val day: LocalDate,
    val kind: ItemKind,
    val itemId: String,
    val projectId: String?,
    val areaId: String?,
    val outcome: Outcome,
    /** Início planejado (minutos desde a meia-noite); nulo = sem horário fixo, se [timeKnown]. */
    val start: Int?,
    /** Duração planejada em minutos, quando há horário fixo: junto com [start] forma o intervalo exato (15h–16h, 15h30–16h30…). */
    val minutes: Int? = null,
    /** Falso quando ninguém registrou o horário vigente naquele dia (antes do histórico). */
    val timeKnown: Boolean,
    val tagIds: List<String>,
    val auto: Boolean,
) {
    val achieved: Boolean get() = outcome != Outcome.Missed
    val fixed: Boolean get() = timeKnown && start != null

    /** Intervalo planejado exato, se houver horário fixo. */
    val interval: TimeInterval? get() = if (fixed) TimeInterval(start!!, minutes ?: DEFAULT_MINUTES) else null

    companion object { const val DEFAULT_MINUTES = 60 }
}

/** Um intervalo do dia, do início ao fim em minutos desde a meia-noite. Intervalos diferentes nunca se confundem, mesmo na mesma faixa. */
data class TimeInterval(val start: Int, val minutes: Int) : Comparable<TimeInterval> {
    val end: Int get() = start + minutes
    fun overlaps(o: TimeInterval) = start < o.end && o.start < end
    override fun compareTo(other: TimeInterval) = compareValuesBy(this, other, { it.start }, { it.minutes })
}

/** Proporção k de n com o intervalo de Wilson (95 %); [low] avisa que a amostra é pequena demais. */
data class Rate(val k: Int, val n: Int) {
    val value: Double? get() = if (n == 0) null else k.toDouble() / n
    val percent: Int? get() = value?.let { Math.round(it * 100).toInt() }
    val low: Boolean get() = n < Stats.MIN_N
    val interval: Pair<Double, Double>? get() = Stats.wilson(k, n)
}

object Stats {
    /** Abaixo disto a linha é mostrada, mas sem ranking nem conclusão ("poucos dados"). */
    const val MIN_N = 8

    fun wilson(k: Int, n: Int, z: Double = 1.96): Pair<Double, Double>? {
        if (n <= 0) return null
        val p = k.toDouble() / n
        val d = 1 + z * z / n
        val c = p + z * z / (2 * n)
        val m = z * sqrt(p * (1 - p) / n + z * z / (4.0 * n * n))
        return ((c - m) / d).coerceAtLeast(0.0) to ((c + m) / d).coerceAtMost(1.0)
    }

    /** Dois grupos se distinguem com segurança só se ambos têm amostra mínima e os intervalos não se tocam. */
    fun clearlyDifferent(a: Rate, b: Rate): Boolean {
        if (a.low || b.low) return false
        val x = a.interval ?: return false
        val y = b.interval ?: return false
        return x.second < y.first || y.second < x.first
    }
}

/** Horários vigentes ao longo do tempo (D-038). */
object Schedules {
    fun records(data: MerakiData, practiceId: String): List<ScheduleRecord> =
        data.scheduleHistory.filter { it.practiceId == practiceId }.sortedBy { it.from }

    /**
     * A partir de quando uma mudança de horário vale. Se hoje já tem sessão ou falta da prática, o resultado de hoje
     * pertence ao horário de antes: a mudança só vale a partir de amanhã (nunca reescreve um dia já decidido).
     */
    fun effectiveFrom(data: MerakiData, practiceId: String, today: LocalDate): LocalDate {
        val decided = data.liveEntries.any { it.practiceId == practiceId && it.countsOn == today } ||
            data.misses.any { it.deletedAt == null && it.practiceId == practiceId && it.day == today }
        return if (decided) today.plusDays(1) else today
    }

    /** Horários vigentes em [day]; nulo se o histórico ainda não existia. */
    fun slotsOn(data: MerakiData, practiceId: String, day: LocalDate): List<Slot>? =
        records(data, practiceId).lastOrNull { !it.from.isAfter(day) }?.slots

    /**
     * Histórico depois de salvar a prática: acrescenta um registro só quando os horários mudaram;
     * várias mudanças no mesmo dia viram uma. Nunca apaga o que já foi guardado.
     */
    fun record(history: List<ScheduleRecord>, practice: Practice, day: LocalDate, newId: () -> String, now: java.time.Instant): List<ScheduleRecord> {
        val mine = history.filter { it.practiceId == practice.id }.sortedBy { it.from }
        val last = mine.lastOrNull()
        val norm = { s: List<Slot> -> s.sortedBy { it.day } }
        return when {
            last == null -> history + ScheduleRecord(newId(), practice.id, day, practice.slots, practice.rhythm, now)
            norm(last.slots) == norm(practice.slots) && (last.rhythm == null || last.rhythm == practice.rhythm) -> history
            last.from == day -> history.map { if (it.id == last.id) it.copy(slots = practice.slots, rhythm = practice.rhythm, createdAt = now) else it }
            else -> history + ScheduleRecord(newId(), practice.id, day, practice.slots, practice.rhythm, now)
        }
    }
}

object Insights {
    /**
     * As ocorrências decididas entre [from] e [to] (até ontem). Práticas diárias ou em dias marcados
     * contam dia a dia, com as mesmas regras do `Progress`; práticas "N× por semana" não têm dia
     * devido (D-029) e ficam de fora (use a série semanal). Uma falta de semana ainda aberta, que
     * pode ser reposta, não entra até a semana fechar.
     */
    fun occurrences(data: MerakiData, from: LocalDate, to: LocalDate, today: LocalDate): List<Occurrence> {
        val last = minOf(to, today.minusDays(1))
        if (from.isAfter(last)) return emptyList()
        val out = mutableListOf<Occurrence>()
        val tagsOf = { m: Miss? -> m?.tagIds.orEmpty() }
        for (p in data.livePractices) {
            if (p.deletedAt != null || p.rhythm.kind == RhythmKind.TimesPerWeek) continue
            val entries = data.liveEntries.filter { it.practiceId == p.id }
            val sessionDays = entries.map { it.countsOn }.toSet()
            val history = Schedules.records(data, p.id)
            var d = maxOf(from, p.startDate)
            while (!d.isAfter(last)) {
                if (p.rhythm.isScheduledOn(d) && data.isActive(p, d)) {
                    val has = d in sessionDays
                    val dismissed = data.misses.any { it.deletedAt == null && it.dismissed && it.practiceId == p.id && it.day == d }
                    if (has || !(data.skipped(p.id, d) || dismissed)) {
                        val miss = data.misses.lastOrNull { it.deletedAt == null && !it.dismissed && it.practiceId == p.id && it.day == d }
                        val weekClosed = data.weekEnd(d).isBefore(today)
                        val outcome = when {
                            has -> if (entries.any { it.makeUpFor == d }) Outcome.MadeUp else Outcome.OnTime
                            weekClosed || miss?.expiredOn != null -> Outcome.Missed
                            else -> null
                        }
                        if (outcome != null) {
                            val rec = history.lastOrNull { !it.from.isAfter(d) }
                            out += Occurrence(
                                d, ItemKind.Practice, p.id, p.projectId, data.areaIdOf(p), outcome,
                                start = rec?.slots?.firstOrNull { it.day == d.dayOfWeek.value }?.start,
                                minutes = rec?.slots?.firstOrNull { it.day == d.dayOfWeek.value }?.minutes,
                                timeKnown = rec != null, tagIds = tagsOf(miss), auto = miss?.auto == true,
                            )
                        }
                    }
                }
                d = d.plusDays(1)
            }
        }
        for (t in data.liveTasks) {
            val planned = t.plannedDate ?: continue
            if (planned.isBefore(from) || planned.isAfter(last)) continue
            val tally = Progress.task(data, t, data.weekStart(planned), today) ?: continue
            val weekClosed = data.weekEnd(planned).isBefore(today)
            val miss = data.misses.lastOrNull { it.deletedAt == null && !it.dismissed && it.taskId == t.id }
            val outcome = when {
                tally.done >= 1.0 -> if (t.doneDay != null && t.doneDay.isAfter(planned)) Outcome.MadeUp else Outcome.OnTime
                weekClosed -> Outcome.Missed
                else -> null
            } ?: continue
            // o horário vale como estava quando a atividade foi feita ou falhou, não como está hoje
            val entry = data.liveEntries.lastOrNull { it.taskId == t.id }
            val frozenStart = if (outcome == Outcome.Missed) miss?.plannedStart else entry?.plannedStart
            val frozenMinutes = if (outcome == Outcome.Missed) miss?.plannedMinutes else entry?.plannedMinutes
            val frozen = (outcome == Outcome.Missed && miss?.plannedMinutes != null) || (outcome != Outcome.Missed && entry?.plannedMinutes != null)
            val start = if (frozen) frozenStart else t.startMinute
            out += Occurrence(planned, ItemKind.Task, t.id, t.projectId, data.areaIdOf(t), outcome, start, if (start != null) (if (frozen) frozenMinutes else t.durationMinutes) else null, true, tagsOf(miss), miss?.auto == true)
        }
        return out.sortedBy { it.day }
    }

    fun rate(occ: Collection<Occurrence>): Rate = Rate(occ.count { it.achieved }, occ.size)
    fun onTimeRate(occ: Collection<Occurrence>): Rate = Rate(occ.count { it.outcome == Outcome.OnTime }, occ.size)

    // ---- marcadores ----

    /** Um marcador nas faltas do período. Os marcadores só existem nas faltas: não há "taxa de realização" por marcador. */
    data class TagStat(
        val tag: Tag,
        val count: Int,
        val items: Int,
        /** Entre as faltas já decididas com este marcador, quantas foram repostas. */
        val madeUp: Rate,
        /** Parte das faltas com algum marcador (uma falta pode ter vários, então a soma passa de 100 %). */
        val share: Double,
    )

    data class TagReport(
        val tags: List<TagStat>,
        val misses: Int,
        val tagged: Int,
        /** Sem marcador, mas com o dia marcado à mão como "não fiz". */
        val untagged: Int,
        /** Criadas pelo encerramento do dia, sem nenhum registro do motivo. */
        val automatic: Int,
    )

    fun missesIn(data: MerakiData, from: LocalDate, to: LocalDate, keep: (Miss) -> Boolean = { true }): List<Miss> =
        data.misses.filter { it.deletedAt == null && !it.dismissed && !it.day.isBefore(from) && !it.day.isAfter(to) && keep(it) }

    /** Falta de prática "N× por semana": nasce encerrada (D-033) e nunca pode ser reposta; fica fora da taxa de reposição. */
    private fun repayable(data: MerakiData, m: Miss): Boolean = data.practice(m.practiceId)?.rhythm?.kind != RhythmKind.TimesPerWeek

    fun tagReport(data: MerakiData, misses: List<Miss>): TagReport {
        val tagged = misses.filter { m -> m.tagIds.any { id -> data.liveTags.any { it.id == id } } }
        val stats = data.liveTags.mapNotNull { tag ->
            val hit = misses.filter { tag.id in it.tagIds }
            if (hit.isEmpty()) null else TagStat(
                tag, hit.size, hit.map { it.practiceId ?: it.taskId }.distinct().size,
                hit.filter { repayable(data, it) }.let { r -> Rate(r.count { it.resolvedOn != null }, r.count { it.resolvedOn != null || it.expiredOn != null }) },
                hit.size.toDouble() / tagged.size,
            )
        }.sortedWith(compareByDescending<TagStat> { it.count }.thenBy { it.tag.name.lowercase() })
        val rest = misses - tagged.toSet()
        return TagReport(stats, misses.size, tagged.size, rest.count { !it.auto }, rest.count { it.auto })
    }

    /** Faltas por semana (as últimas [weeks] terminando em [weekStart]), para a evolução de um marcador ou de um item. */
    fun missesPerWeek(data: MerakiData, misses: List<Miss>, weekStart: LocalDate, weeks: Int): List<Pair<LocalDate, Int>> =
        (weeks - 1 downTo 0).map { k ->
            val ws = weekStart.minusWeeks(k.toLong())
            ws to misses.count { data.weekStart(it.day) == ws }
        }

    // ---- por item ----

    /** Um ponto semanal da história de um item: feito ÷ devido, pelas mesmas contas da aba Semana. */
    data class WeekPoint(val weekStart: LocalDate, val done: Int, val due: Int, val open: Boolean) {
        val rate: Double? get() = if (due <= 0) null else done.toDouble() / due
    }

    fun practiceSeries(data: MerakiData, p: Practice, weekStart: LocalDate, weeks: Int, today: LocalDate): List<WeekPoint> =
        (weeks - 1 downTo 0).map { k ->
            val ws = weekStart.minusWeeks(k.toLong())
            val t = Progress.practice(data, p, ws, today)
            WeekPoint(ws, Math.round(t?.done ?: 0.0).toInt(), Math.round(t?.due ?: 0.0).toInt(), !data.weekEnd(ws).isBefore(today))
        }

    fun projectSeries(data: MerakiData, projectId: String, weekStart: LocalDate, weeks: Int, today: LocalDate): List<WeekPoint> =
        (weeks - 1 downTo 0).map { k ->
            val ws = weekStart.minusWeeks(k.toLong())
            val s = Progress.week(data, ws, today).byProject[projectId]
            WeekPoint(ws, Math.round(s?.done ?: 0.0).toInt(), Math.round(s?.due ?: 0.0).toInt(), !data.weekEnd(ws).isBefore(today))
        }

    // ---- horários ----

    /** Faixas do dia para comparar horários planejados. */
    enum class Band(val from: Int, val to: Int) {
        Dawn(0, 6 * 60), Morning(6 * 60, 9 * 60), LateMorning(9 * 60, 12 * 60), Midday(12 * 60, 15 * 60),
        Afternoon(15 * 60, 18 * 60), Evening(18 * 60, 21 * 60), Night(21 * 60, 24 * 60);

        companion object { fun of(minute: Int): Band = entries.first { minute < it.to } }
    }

    /** Resultado de um intervalo exato (ex.: 15h–16h) ao longo de todo o período analisado. */
    data class IntervalStat(val interval: TimeInterval, val rate: Rate, val first: LocalDate, val last: LocalDate, val items: Int)

    /**
     * Ocorrências com horário fixo agrupadas pelo **intervalo exato** planejado naquele dia (início e término), sem faixas:
     * 9h–10h, 10h–11h e 10h–12h são três grupos. Quem volta a um horário antigo se junta ao grupo dele. Ordenado do mais cedo ao mais tarde.
     */
    fun byInterval(occ: Collection<Occurrence>): List<IntervalStat> =
        occ.filter { it.interval != null }.groupBy { it.interval!! }.map { (iv, l) ->
            IntervalStat(iv, rate(l), l.minOf { it.day }, l.maxOf { it.day }, l.map { it.itemId }.distinct().size)
        }.sortedBy { it.interval }

    /** O melhor intervalo, só entre os de amostra suficiente; [clear] diz se ele se distingue de todos os outros com segurança. */
    data class Best(val stat: IntervalStat?, val clear: Boolean)

    fun bestInterval(stats: List<IntervalStat>): Best {
        val reliable = stats.filter { !it.rate.low }
        val top = reliable.maxWithOrNull(compareBy<IntervalStat>({ it.rate.value ?: 0.0 }, { it.rate.n })) ?: return Best(null, false)
        val others = reliable - top
        return Best(top, others.isNotEmpty() && others.all { Stats.clearlyDifferent(top.rate, it.rate) && (top.rate.value ?: 0.0) > (it.rate.value ?: 0.0) })
    }

    fun byBand(occ: List<Occurrence>): List<Pair<Band, Rate>> =
        occ.filter { it.fixed }.groupBy { Band.of(it.start!!) }.map { (b, l) -> b to rate(l) }.sortedBy { it.first.from }

    /** Um trecho da vida de uma prática com os mesmos horários (entre duas mudanças registradas). */
    data class Period(val from: LocalDate, val to: LocalDate?, val slots: List<Slot>, val rate: Rate, val onTime: Rate, val intervals: List<IntervalStat> = emptyList())

    fun periods(data: MerakiData, practiceId: String, occ: List<Occurrence>): List<Period> {
        val recs = Schedules.records(data, practiceId)
        return recs.mapIndexed { i, r ->
            val end = recs.getOrNull(i + 1)?.from?.minusDays(1)
            val mine = occ.filter { it.itemId == practiceId && !it.day.isBefore(r.from) && (end == null || !it.day.isAfter(end)) }
            Period(r.from, end, r.slots, rate(mine), onTimeRate(mine), byInterval(mine))
        }
    }

    /** Com e sem horário fixo, só onde o horário é conhecido. */
    data class FixedVsFree(val fixed: Rate, val free: Rate, val unknown: Int, val sameItem: List<SameItem>)

    /** O mesmo item nos dois regimes: a comparação menos enviesada, porque o item é o mesmo. */
    data class SameItem(val kind: ItemKind, val id: String, val fixed: Rate, val free: Rate)

    fun fixedVsFree(occ: List<Occurrence>): FixedVsFree {
        val known = occ.filter { it.timeKnown }
        val fx = known.filter { it.fixed }
        val fr = known.filter { !it.fixed }
        val same = known.groupBy { it.kind to it.itemId }.mapNotNull { (key, l) ->
            val a = l.filter { it.fixed }; val b = l.filter { !it.fixed }
            if (a.isEmpty() || b.isEmpty()) null else SameItem(key.first, key.second, rate(a), rate(b))
        }
        return FixedVsFree(rate(fx), rate(fr), occ.size - known.size, same)
    }
}
