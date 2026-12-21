package app.meraki.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.min

/**
 * Um compromisso numa semana, contado em ocorrências (sessões de uma prática; a própria
 * atividade, 1) até uma data de corte (D-028):
 * - [target]: o previsto na semana inteira;
 * - [due]: o que já era devido até a data de corte (hoje inteiro entra; o futuro, não);
 * - [done]: o que foi feito até a data de corte (o feito antes da hora conta: entra também no devido);
 * - [lost]: o que já ficou para trás sem volta nesta semana (aviso de sede no jardim).
 */
data class Tally(val target: Double, val done: Double, val due: Double, val lost: Double = 0.0) {
    /** Ainda por vir na semana (não pesa no percentual). */
    val ahead: Double get() = (target - due).coerceAtLeast(0.0)

    /** Devido e ainda não feito. */
    val pending: Double get() = (due - done).coerceAtLeast(0.0)

    /** Feito em relação à semana inteira (histórico, constância e comemorações). */
    val weekShare: Double get() = if (target <= 0) 0.0 else (done / target).coerceIn(0.0, 1.0)
}

enum class ItemKind { Practice, Task }

/** Um item da semana: uma prática com sessões previstas ou uma atividade com data na semana. */
data class WeekItem(val kind: ItemKind, val id: String, val areaId: String?, val projectId: String?, val tally: Tally)

/**
 * Soma das ocorrências de um conjunto de compromissos (semana, área ou projeto). O percentual é
 * feito ÷ devido até a data de corte, somando ocorrências: não é média de percentuais, então a
 * semana é exatamente a combinação das áreas e dos projetos.
 */
data class Share(val done: Double, val due: Double, val target: Double, val lost: Double, val items: Int) {
    /** Feito ÷ devido; nulo quando nada era devido até a data de corte (sem número, sem dado). */
    val ratio: Double? get() = if (due <= 0) null else (done / due).coerceIn(0.0, 1.0)

    /** Percentual, arredondado para baixo: o indicador nunca mostra mais do que houve. */
    val percent: Int? get() = ratio?.let { floor(it * 100 + 1e-9).toInt() }

    /** Ocorrências que ainda vêm na semana. */
    val ahead: Double get() = (target - due).coerceAtLeast(0.0)

    /** Parte da semana inteira já feita (comemorações e histórico). */
    val weekRatio: Double get() = if (target <= 0) 0.0 else (done / target).coerceIn(0.0, 1.0)
    val lostRatio: Double get() = if (target <= 0) 0.0 else (lost / target).coerceIn(0.0, 1.0)

    companion object {
        /** Soma dos compromissos; nulo quando não há nenhum. */
        fun of(items: List<WeekItem>): Share? {
            if (items.isEmpty()) return null
            return Share(
                done = items.sumOf { it.tally.done },
                due = items.sumOf { it.tally.due },
                target = items.sumOf { it.tally.target },
                lost = items.sumOf { it.tally.lost },
                items = items.size,
            )
        }
    }
}

/** O retrato de uma semana: compromissos, indicadores separados e números de apoio. */
data class WeekProgress(
    val weekStart: LocalDate,
    /** Data de corte: hoje, ou o último dia de uma semana já encerrada. */
    val cut: LocalDate,
    val items: List<WeekItem>,
    /** Plano da semana: práticas e atividades com data, somadas em ocorrências. */
    val plan: Share?,
    val practices: Share?,
    val tasks: Share?,
    val byArea: Map<String?, Share>,
    val byProject: Map<String?, Share>,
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
    /** [ratio] chega a [percent] %? Sem que o arredondamento de 0,9 vire 0,8999. */
    fun reaches(ratio: Double, percent: Int): Boolean = ratio * 100 + 1e-6 >= percent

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
     * Uma prática na semana de [weekStart], vista em [today] (a data de corte é hoje, ou o fim da
     * semana se ela já passou). Nulo quando nada é previsto (prática pausada, ainda não começada ou
     * com meta zero numa semana parcial).
     *
     * - Dias marcados e todo dia: cada dia marcado é uma ocorrência. Devido = dias marcados até hoje,
     *   hoje inteiro; dia neutro sai do previsto. Uma reposição conta no dia que ela repõe.
     * - N× por semana (D-029): nenhum dia isolado é devido e várias sessões no mesmo dia valem, então
     *   a meta só pode se perder quando a semana acaba. Até a véspera do último dia, devido = feito
     *   (não há cobrança antecipada; o feito conta); no último dia, a meta inteira é devida.
     */
    fun practice(data: MerakiData, practice: Practice, weekStart: LocalDate, today: LocalDate): Tally? {
        val p = data.asOf(practice, weekStart, today)
        val normal = regular(data, p, weekStart, today)
        val minimum = minimum(data, p, weekStart, today) ?: return normal
        if (normal == null) return minimum
        return Tally(normal.target + minimum.target, normal.done + minimum.done, normal.due + minimum.due, normal.lost + minimum.lost)
    }

    /**
     * Só nos pousios antigos: a rega mínima (D-053) é contada como a meta "N× por semana", mas sobre o período do pousio e na
     * semana do último dia dele. Encerrado antes, só vale o que foi feito: nada é cobrado.
     */
    private fun minimum(data: MerakiData, p: Practice, weekStart: LocalDate, today: LocalDate): Tally? {
        if (p.deletedAt != null || data.respites.isEmpty()) return null
        val end = weekStart.plusDays(6)
        val tallies = data.respites.filter { !it.everything && !it.last.isBefore(weekStart) && !it.last.isAfter(end) }.mapNotNull { r ->
            val item = r.practices.firstOrNull { it.id == p.id && it.mode == RespiteMode.Minimum } ?: return@mapNotNull null
            val from = maxOf(r.from, p.startDate)
            if (from.isAfter(r.last) || generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(r.last) }.any { !data.isRunning(p, it) }) return@mapNotNull null
            val sessions = data.liveEntries.count { it.practiceId == p.id && !it.countsOn.isBefore(r.from) && !it.countsOn.isAfter(minOf(today, r.last)) }
            val target = Respites.lightTarget(r, p, item.times)
            val done = min(target, sessions)
            if (r.endedEarly) {
                if (done == 0) null else Tally(done.toDouble(), done.toDouble(), done.toDouble(), 0.0)
            } else {
                val due = if (today.isBefore(r.last)) done else target
                val lost = if (today.isAfter(r.last)) target - done else 0
                Tally(target.toDouble(), done.toDouble(), due.toDouble(), lost.toDouble())
            }
        }
        return tallies.reduceOrNull { a, b -> Tally(a.target + b.target, a.done + b.done, a.due + b.due, a.lost + b.lost) }
    }

    /** A meta "N× por semana" de fato cobrada: proporcional aos dias fora do pousio. */
    fun chargedWeeklyTarget(data: MerakiData, p: Practice, weekStart: LocalDate): Int {
        val full = weeklyTarget(p, weekStart)
        if (data.respites.isEmpty()) return full
        val resting = (0L..6L).count { d -> val day = weekStart.plusDays(d); !day.isBefore(p.startDate) && Respites.modeOf(data, p.id, day) != null }
        if (resting == 0) return full
        val days = ChronoUnit.DAYS.between(maxOf(weekStart, p.startDate), weekStart.plusDays(6)) + 1
        // arredonda (e não trunca): um dia de pousio não apaga a meta de quem faz 1× por semana
        return min(full, floor(p.rhythm.expectedPerWeek * (days - resting).coerceAtLeast(0) / 7.0 + 0.5).toInt())
    }

    private fun regular(data: MerakiData, p: Practice, weekStart: LocalDate, today: LocalDate): Tally? {
        if (p.deletedAt != null) return null
        val end = weekStart.plusDays(6)
        val from = maxOf(weekStart, p.startDate)
        if (from.isAfter(end)) return null
        val cut = minOf(today, end)
        // D-048: o que vale é o estado do prazo naquele dia, não o de hoje. Pausada ou arquivada depois, a semana de antes continua.
        val probe = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(maxOf(cut, from)) }.toList()
        // o pousio não interrompe a semana (a meta só encolhe); pausa e encerramento do usuário, sim
        val activeDays = probe.count { data.isRunning(p, it) }
        val allActive = activeDays == probe.size
        // sessões feitas na rega mínima antiga contam lá, não aqui
        val entries = data.liveEntries.filter { it.practiceId == p.id && !it.countsOn.isBefore(from) && !it.countsOn.isAfter(cut) && !Respites.oldMinimum(data, p.id, it.countsOn) }
        return when (p.rhythm.kind) {
            RhythmKind.Daily, RhythmKind.Weekdays -> {
                val sessionDays = data.liveEntries.filter { it.practiceId == p.id && !it.countsOn.isBefore(from) && !it.countsOn.isAfter(end) }
                    .map { it.countsOn }.toSet()
                val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
                val counted = days.filter { d ->
                    // feita no pousio: conta como feita; não feita, nem entra na conta (D-055)
                    if (Respites.open(data, d)) d in sessionDays && data.isRunning(p, d)
                    else p.rhythm.isScheduledOn(d) && data.isCharged(p, d) && (d in sessionDays || !(data.skipped(p.id, d) || dismissedMiss(data, p.id, d)))
                }.toList()
                if (counted.isEmpty()) return null
                val target = counted.size
                val done = min(target, entries.map { it.countsOn }.distinct().size)
                val dueDays = counted.count { !it.isAfter(cut) }
                val lostDays = counted.count { d -> d !in sessionDays && (d.isBefore(today) || explicitMiss(data, p.id, d)) }
                Tally(target.toDouble(), done.toDouble(), min(target, maxOf(dueDays, done)).toDouble(), min(lostDays, target - done).toDouble())
            }
            RhythmKind.TimesPerWeek -> {
                if (activeDays == 0) return null
                val charged = chargedWeeklyTarget(data, p, weekStart)
                // no pousio, o que passa da meta encolhida conta como feito, até a meta normal; nunca vira cobrança (D-055)
                val rested = entries.any { Respites.open(data, it.countsOn) }
                val target = if (rested) maxOf(charged, min(weeklyTarget(p, weekStart), entries.size)) else charged
                if (target <= 0) return null
                val done = min(target, entries.size)
                // Pausada ou encerrada no meio da semana: só vale o que foi feito; não se cobra meta que ficou pela metade.
                if (!allActive) return if (done == 0) null else Tally(done.toDouble(), done.toDouble(), done.toDouble(), 0.0)
                val due = if (today.isBefore(end)) done else target
                val lost = if (today.isAfter(end)) target - done else 0
                Tally(target.toDouble(), done.toDouble(), due.toDouble(), lost.toDouble())
            }
        }
    }

    /**
     * Uma atividade na semana. Entra no plano se tem data na semana ou se foi marcada como "não
     * fiz" num dia da semana. É devida quando a data chega (hoje inteiro) ou quando já foi feita
     * (feita antes da hora conta); feita depois do fim da semana não conta como feita nela.
     * Dia neutro tira a atividade do plano.
     */
    fun task(data: MerakiData, t: Task, weekStart: LocalDate, today: LocalDate): Tally? {
        if (t.deletedAt != null) return null
        val end = weekStart.plusDays(6)
        val cut = minOf(today, end)
        val inWeek = { d: LocalDate? -> d != null && !d.isBefore(weekStart) && !d.isAfter(end) }
        val planned = t.plannedDate?.takeIf { inWeek(it) }
        val missDay = data.misses.firstOrNull { it.taskId == t.id && it.deletedAt == null && !it.dismissed && inWeek(it.day) && !it.day.isAfter(today) }?.day
        if (planned == null && missDay == null) return null
        if (planned != null && missDay == null && (data.skippedTask(t.id, planned) ||
                data.misses.any { it.taskId == t.id && it.deletedAt == null && it.dismissed && it.day == planned })) return null
        val dueDay = planned ?: missDay!!
        if (!data.isRunning(t, dueDay)) return null   // D-048: vale o projeto do dia devido, não o de hoje
        val doneInTime = t.doneDay != null && !t.doneDay.isAfter(cut)
        // em pousio a atividade é opcional: feita conta, não feita sai da conta (D-055)
        if (Respites.tasksResting(data, t, dueDay) && !(doneInTime && Respites.open(data, dueDay))) return null
        val done = if (doneInTime) 1.0 else 0.0
        val due = if (doneInTime || !dueDay.isAfter(cut)) 1.0 else 0.0
        val lost = if (!doneInTime && (missDay != null || dueDay.isBefore(today))) 1.0 else 0.0
        return Tally(1.0, done, due, lost)
    }

    fun items(data: MerakiData, weekStart: LocalDate, today: LocalDate): List<WeekItem> =
        data.livePractices.mapNotNull { p -> practice(data, p, weekStart, today)?.let { WeekItem(ItemKind.Practice, p.id, data.areaIdOf(p), p.projectId, it) } } +
            data.liveTasks.mapNotNull { t -> task(data, t, weekStart, today)?.let { WeekItem(ItemKind.Task, t.id, data.areaIdOf(t), t.projectId, it) } }

    fun week(data: MerakiData, anyDay: LocalDate, today: LocalDate): WeekProgress {
        val ws = data.weekStart(anyDay)
        val we = ws.plusDays(6)
        val cut = minOf(today, we)
        val items = items(data, ws, today)
        val inWeek = { d: LocalDate -> !d.isBefore(ws) && !d.isAfter(cut) }
        val entries = data.liveEntries.filter { inWeek(it.day) }
        val taskIds = items.filter { it.kind == ItemKind.Task }.map { it.id }.toSet()
        return WeekProgress(
            weekStart = ws,
            cut = cut,
            items = items,
            plan = Share.of(items),
            practices = Share.of(items.filter { it.kind == ItemKind.Practice }),
            tasks = Share.of(items.filter { it.kind == ItemKind.Task }),
            byArea = items.groupBy { it.areaId }.mapValues { Share.of(it.value)!! },
            byProject = items.groupBy { it.projectId }.mapValues { Share.of(it.value)!! },
            sessions = entries.count { it.kind == EntryKind.Practice },
            tasksDone = entries.count { it.kind == EntryKind.Task },
            extraTasks = data.liveTasks.count { t -> t.doneDay?.let(inWeek) == true && t.id !in taskIds },
            misses = data.misses.count { it.deletedAt == null && !it.dismissed && inWeek(it.day) },
            focusMinutes = entries.sumOf { it.minutes ?: 0 },
            entries = entries.size,
        )
    }

    /** O humor da semana; numa semana com pousio não há festa nem fantasma (o plano encolheu, D-053). */
    fun mood(data: MerakiData, week: WeekProgress, today: LocalDate): Mood {
        val end = week.weekStart.plusDays(6)
        return if (data.respites.any { !it.from.isAfter(end) && !it.last.isBefore(week.weekStart) }) Mood.None else mood(week, today, data.settings.rewards)
    }

    /**
     * Comemorações olham a semana inteira (senão, fazer só o de segunda já daria chuva de flores), conforme os
     * [limits] escolhidos (D-056). O fantasma aparece quando já se perdeu tanto que, mesmo fazendo todo o resto,
     * a semana não chega ao limite dele (a partir do terceiro dia). Precisa de pelo menos dois compromissos.
     */
    fun mood(week: WeekProgress, today: LocalDate, limits: RewardLimits = RewardLimits()): Mood {
        val l = limits.valid()
        val s = week.plan ?: return Mood.None
        if (s.items < 2) return Mood.None
        val daysIn = ChronoUnit.DAYS.between(week.weekStart, today)
        return when {
            reaches(s.weekRatio, l.rain) -> Mood.FlowerRain
            reaches(s.weekRatio, l.bird) -> Mood.Hummingbird
            !reaches(1 - s.lostRatio, l.ghost) && daysIn >= 2 -> Mood.Ghost
            else -> Mood.None
        }
    }
}
