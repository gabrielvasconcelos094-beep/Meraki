package app.meraki.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.min

/**
 * Um compromisso numa semana, em três partes que somam o previsto ([target]):
 * - [done]: o que foi feito;
 * - [lost]: o que já não dá mais para fazer nesta semana (o dia passou, ou não sobram dias para
 *   cumprir a frequência);
 * - [open]: o que ainda pode ser feito. Em aberto nunca é cobrado.
 *
 * Numa prática, a unidade é a sessão; numa atividade, a própria atividade (1).
 */
data class Tally(val target: Double, val done: Double, val lost: Double) {
    val open: Double get() = (target - done - lost).coerceAtLeast(0.0)
    val doneShare: Double get() = if (target <= 0) 0.0 else (done / target).coerceIn(0.0, 1.0)
    val lostShare: Double get() = if (target <= 0) 0.0 else (lost / target).coerceIn(0.0, 1.0)
}

enum class ItemKind { Practice, Task }

/** Um item da semana: uma prática com sessões previstas ou uma atividade com data na semana. */
data class WeekItem(val kind: ItemKind, val id: String, val areaId: String?, val projectId: String?, val tally: Tally)

/**
 * Parte feita, perdida e em aberto de um conjunto de compromissos, com o mesmo peso para cada um
 * (uma prática de 7× e uma atividade valem igual: cada compromisso é um compromisso).
 */
data class Share(val done: Double, val lost: Double, val items: Int, val sessionsDone: Int = 0, val sessionsTarget: Int = 0) {
    val open: Double get() = (1.0 - done - lost).coerceAtLeast(0.0)

    /** Percentual feito, arredondado para baixo: o indicador nunca mostra mais do que houve. */
    val donePercent: Int get() = floor(done * 100 + 1e-9).toInt()
    val lostPercent: Int get() = floor(lost * 100 + 1e-9).toInt()
    val openPercent: Int get() = (100 - donePercent - lostPercent).coerceAtLeast(0)

    companion object {
        /** Média por compromisso; nulo quando não há nada previsto (sem número, sem dado). */
        fun of(items: List<WeekItem>): Share? {
            if (items.isEmpty()) return null
            val n = items.size.toDouble()
            val practices = items.filter { it.kind == ItemKind.Practice }
            return Share(
                done = items.sumOf { it.tally.doneShare } / n,
                lost = items.sumOf { it.tally.lostShare } / n,
                items = items.size,
                sessionsDone = practices.sumOf { it.tally.done.toInt() },
                sessionsTarget = practices.sumOf { it.tally.target.toInt() },
            )
        }
    }
}

/** O retrato de uma semana: compromissos, indicadores separados e números de apoio. */
data class WeekProgress(
    val weekStart: LocalDate,
    val items: List<WeekItem>,
    /** Plano da semana: práticas e atividades com data, cada uma com o mesmo peso. */
    val plan: Share?,
    /** Regularidade das práticas: sessões em relação à frequência de cada uma. */
    val practices: Share?,
    /** Atividades planejadas para a semana. */
    val tasks: Share?,
    val byArea: Map<String?, Share>,
    val sessions: Int,
    val tasksDone: Int,
    /** Atividades sem data concluídas na semana: contam no diário, não no plano. */
    val extraTasks: Int,
    val misses: Int,
    val focusMinutes: Int,
    val entries: Int,
)

/** Celebrações e provocações do jardim conforme o plano da semana. */
enum class Mood { None, Ghost, Hummingbird, FlowerRain }

object Progress {
    /** Quantas sessões uma prática "N× por semana" deve na semana, proporcional aos dias ativos. */
    fun weeklyTarget(p: Practice, weekStart: LocalDate): Int {
        val end = weekStart.plusDays(6)
        val from = maxOf(weekStart, p.startDate)
        if (from.isAfter(end)) return 0
        val days = ChronoUnit.DAYS.between(from, end) + 1
        return floor(p.rhythm.expectedPerWeek * days / 7.0 + 1e-9).toInt()
    }

    private fun explicitMiss(data: MerakiData, practiceId: String, day: LocalDate) =
        data.misses.any { it.deletedAt == null && !it.dismissed && it.practiceId == practiceId && it.day == day }

    private fun dismissedMiss(data: MerakiData, practiceId: String, day: LocalDate) =
        data.misses.any { it.deletedAt == null && it.dismissed && it.practiceId == practiceId && it.day == day }

    /**
     * Uma prática na semana de [weekStart], vista em [today]. Nulo quando nada é previsto (prática
     * pausada, ainda não começada ou com meta zero numa semana parcial).
     *
     * - Dias marcados e todo dia: cada dia marcado é uma sessão prevista. Dia neutro (ou falta
     *   descartada) sai do previsto. Dia que passou sem sessão é perdido; hoje e os próximos, em aberto.
     * - N× por semana: a meta é a da semana (proporcional se a prática começou no meio). Nenhum dia
     *   isolado é perdido: perde-se só o que já não cabe nos dias que restam (dias neutros e dias
     *   marcados como "não fiz" não estão disponíveis).
     */
    fun practice(data: MerakiData, p: Practice, weekStart: LocalDate, today: LocalDate): Tally? {
        if (!data.isActive(p)) return null
        val end = weekStart.plusDays(6)
        val from = maxOf(weekStart, p.startDate)
        if (from.isAfter(end)) return null
        val sessionDays = data.liveEntries.filter { it.practiceId == p.id && !it.countsOn.isBefore(from) && !it.countsOn.isAfter(end) }
            .map { it.countsOn }.toSet()
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
        return when (p.rhythm.kind) {
            RhythmKind.Daily, RhythmKind.Weekdays -> {
                val counted = days.filter { d -> p.rhythm.isScheduledOn(d) && (d in sessionDays || !(data.skipped(p.id, d) || dismissedMiss(data, p.id, d))) }
                if (counted.isEmpty()) return null
                val target = counted.size
                val done = min(target, sessionDays.size)
                val lostDays = counted.count { d -> d !in sessionDays && (d.isBefore(today) || explicitMiss(data, p.id, d)) }
                Tally(target.toDouble(), done.toDouble(), min(lostDays, target - done).toDouble())
            }
            RhythmKind.TimesPerWeek -> {
                val target = weeklyTarget(p, weekStart)
                if (target <= 0) return null
                val done = min(target, sessionDays.size)
                val available = days.count { d ->
                    !d.isBefore(today) && d !in sessionDays && !data.skipped(p.id, d) && !explicitMiss(data, p.id, d)
                }
                Tally(target.toDouble(), done.toDouble(), (target - done - available).coerceAtLeast(0).toDouble())
            }
        }
    }

    /**
     * Uma atividade na semana. Entra no plano se tem data na semana ou se foi marcada como "não
     * fiz" num dia da semana. Feita até o fim da semana conta feita; com o dia passado (ou marcada
     * como não feita), perdida; senão, em aberto. Dia neutro tira a atividade do plano.
     */
    fun task(data: MerakiData, t: Task, weekStart: LocalDate, today: LocalDate): Tally? {
        if (!data.isActive(t)) return null
        val end = weekStart.plusDays(6)
        val inWeek = { d: LocalDate? -> d != null && !d.isBefore(weekStart) && !d.isAfter(end) }
        val planned = t.plannedDate?.takeIf { inWeek(it) }
        val missDay = data.misses.firstOrNull { it.taskId == t.id && it.deletedAt == null && !it.dismissed && inWeek(it.day) && !it.day.isAfter(today) }?.day
        if (planned == null && missDay == null) return null
        if (planned != null && missDay == null && (data.skippedTask(t.id, planned) ||
                data.misses.any { it.taskId == t.id && it.deletedAt == null && it.dismissed && it.day == planned })) return null
        val doneInTime = t.doneDay != null && !t.doneDay.isAfter(end) && !t.doneDay.isAfter(today)
        return when {
            doneInTime -> Tally(1.0, 1.0, 0.0)
            missDay != null || planned!!.isBefore(today) -> Tally(1.0, 0.0, 1.0)
            else -> Tally(1.0, 0.0, 0.0)
        }
    }

    fun items(data: MerakiData, weekStart: LocalDate, today: LocalDate): List<WeekItem> =
        data.livePractices.mapNotNull { p -> practice(data, p, weekStart, today)?.let { WeekItem(ItemKind.Practice, p.id, data.areaIdOf(p), p.projectId, it) } } +
            data.liveTasks.mapNotNull { t -> task(data, t, weekStart, today)?.let { WeekItem(ItemKind.Task, t.id, data.areaIdOf(t), t.projectId, it) } }

    fun week(data: MerakiData, anyDay: LocalDate, today: LocalDate): WeekProgress {
        val ws = Week.start(anyDay)
        val we = ws.plusDays(6)
        val cut = minOf(today, we)
        val items = items(data, ws, today)
        val inWeek = { d: LocalDate -> !d.isBefore(ws) && !d.isAfter(cut) }
        val entries = data.liveEntries.filter { inWeek(it.day) }
        val taskIds = items.filter { it.kind == ItemKind.Task }.map { it.id }.toSet()
        return WeekProgress(
            weekStart = ws,
            items = items,
            plan = Share.of(items),
            practices = Share.of(items.filter { it.kind == ItemKind.Practice }),
            tasks = Share.of(items.filter { it.kind == ItemKind.Task }),
            byArea = items.groupBy { it.areaId }.mapValues { Share.of(it.value)!! },
            sessions = entries.count { it.kind == EntryKind.Practice },
            tasksDone = entries.count { it.kind == EntryKind.Task },
            extraTasks = data.liveTasks.count { t -> t.doneDay?.let(inWeek) == true && t.id !in taskIds },
            misses = data.misses.count { it.deletedAt == null && !it.dismissed && inWeek(it.day) },
            focusMinutes = entries.sumOf { it.minutes ?: 0 },
            entries = entries.size,
        )
    }

    /**
     * Beija-flor com 90 % do plano feito; chuva de flores com tudo feito; fantasma quando metade do
     * plano já se perdeu (a partir de quarta). Precisa de pelo menos dois compromissos.
     */
    fun mood(week: WeekProgress, today: LocalDate): Mood {
        val s = week.plan ?: return Mood.None
        if (s.items < 2) return Mood.None
        val daysIn = ChronoUnit.DAYS.between(week.weekStart, today)
        return when {
            s.done >= 0.999 -> Mood.FlowerRain
            s.done >= 0.9 -> Mood.Hummingbird
            s.lost >= 0.5 && daysIn >= 2 -> Mood.Ghost
            else -> Mood.None
        }
    }
}
