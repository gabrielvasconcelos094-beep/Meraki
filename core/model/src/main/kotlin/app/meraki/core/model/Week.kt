package app.meraki.core.model

import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.min

/** Estado de um dia de uma prática na grade da semana. */
enum class DayMark { Locked, Off, Future, Open, Done, Missed }

/** Execução numa semana (ou parte dela): quanto estava previsto e quanto foi feito. */
data class Execution(val expected: Double, val done: Double) {
    val ratio: Double? get() = if (expected <= 0.0) null else min(1.0, done / expected)
    val percent: Int? get() = ratio?.let { (it * 100).toInt() }
    operator fun plus(o: Execution) = Execution(expected + o.expected, done + o.done)

    companion object { val Zero = Execution(0.0, 0.0) }
}

/** Resumo de uma semana, para o topo da aba Semana, o jardim e a revisão semanal. */
data class WeekSummary(
    val weekStart: LocalDate,
    val total: Execution,
    val byArea: Map<String?, Execution>,
    val sessions: Int,
    val tasksDone: Int,
    val misses: Int,
    val focusMinutes: Int,
    val entries: Int,
)

/** Celebrações e provocações do jardim conforme a execução da semana. */
enum class Mood { None, Ghost, Hummingbird, FlowerRain }

object Week {
    fun start(day: LocalDate): LocalDate = Constancy.weekStart(day)

    /** Marca de um dia na grade de uma prática. */
    fun mark(data: MerakiData, practice: Practice, day: LocalDate, today: LocalDate): DayMark {
        val done = data.liveEntries.any { it.practiceId == practice.id && it.countsOn == day }
        val missed = data.misses.any { it.deletedAt == null && it.practiceId == practice.id && it.day == day && !it.dismissed }
        return when {
            day.isBefore(practice.startDate) && !done -> DayMark.Locked
            !practice.rhythm.isScheduledOn(day) && !done -> DayMark.Off
            done -> DayMark.Done
            missed -> DayMark.Missed
            day.isAfter(today) -> DayMark.Future
            else -> DayMark.Open
        }
    }

    /**
     * Execução de uma prática numa semana até [today] (inclusive). O dia de hoje só conta como
     * previsto se já foi feito: ninguém é cobrado pelo que ainda pode fazer hoje.
     */
    fun practice(data: MerakiData, p: Practice, weekStart: LocalDate, today: LocalDate): Execution {
        if (p.paused) return Execution.Zero
        val end = weekStart.plusDays(6)
        val last = minOf(end, today)
        if (last.isBefore(weekStart) || last.isBefore(p.startDate)) return Execution.Zero
        val sessions = data.liveEntries.filter { it.practiceId == p.id && !it.countsOn.isBefore(weekStart) && !it.countsOn.isAfter(last) }
        val doneToday = sessions.any { it.countsOn == today }
        val days = generateSequence(maxOf(weekStart, p.startDate)) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
        val before = days.filter { it.isBefore(today) }
        val n = sessions.map { it.countsOn }.distinct().size
        val expected = when (p.rhythm.kind) {
            RhythmKind.Weekdays, RhythmKind.Daily ->
                before.count { p.rhythm.isScheduledOn(it) } + (if (doneToday && p.rhythm.isScheduledOn(today)) 1 else 0)
            RhythmKind.TimesPerWeek -> {
                val times = p.rhythm.expectedPerWeek
                maxOf(floor(times * before.size / 7.0 + 1e-9).toInt(), min(n, times))
            }
        }
        return Execution(expected.toDouble(), min(n, expected).toDouble())
    }

    /**
     * Execução de uma atividade na semana, até hoje: feita na semana conta 1 de 1; planejada para um
     * dia que já passou, ou marcada como não feita na semana (falta não descartada), conta 0 de 1.
     */
    fun task(data: MerakiData, t: Task, weekStart: LocalDate, today: LocalDate): Execution {
        val end = weekStart.plusDays(6)
        val inWeek = { d: LocalDate? -> d != null && !d.isBefore(weekStart) && !d.isAfter(end) }
        val planned = t.plannedDate
        val doneInWeek = inWeek(t.doneDay) && !t.doneDay!!.isAfter(today)
        val missedInWeek = data.misses.any { it.taskId == t.id && it.deletedAt == null && !it.dismissed && inWeek(it.day) && !it.day.isAfter(today) }
        return when {
            doneInWeek -> Execution(1.0, 1.0)
            missedInWeek -> Execution(1.0, 0.0)
            inWeek(planned) && planned!!.isBefore(today) && !t.isDone -> Execution(1.0, 0.0)
            else -> Execution.Zero
        }
    }

    fun summary(data: MerakiData, anyDay: LocalDate, today: LocalDate): WeekSummary {
        val ws = start(anyDay)
        val we = ws.plusDays(6)
        val cut = minOf(today, we)
        val byArea = mutableMapOf<String?, Execution>()
        data.livePractices.forEach { p ->
            val e = practice(data, p, ws, today)
            if (e.expected > 0) byArea[data.areaIdOf(p)] = (byArea[data.areaIdOf(p)] ?: Execution.Zero) + e
        }
        data.liveTasks.forEach { t ->
            val e = task(data, t, ws, today)
            if (e.expected > 0) byArea[data.areaIdOf(t)] = (byArea[data.areaIdOf(t)] ?: Execution.Zero) + e
        }
        val total = byArea.values.fold(Execution.Zero) { a, b -> a + b }
        val inWeek = { d: LocalDate -> !d.isBefore(ws) && !d.isAfter(cut) }
        val entries = data.liveEntries.filter { inWeek(it.day) }
        return WeekSummary(
            weekStart = ws,
            total = total,
            byArea = byArea,
            sessions = entries.count { it.kind == EntryKind.Practice },
            tasksDone = entries.count { it.kind == EntryKind.Task },
            misses = data.misses.count { it.deletedAt == null && !it.dismissed && inWeek(it.day) },
            focusMinutes = entries.sumOf { it.minutes ?: 0 },
            entries = entries.size,
        )
    }

    /** Beija-flor com 90 %, chuva de flores com 100 %, fantasma com 30 % ou menos (a partir de quarta). */
    fun mood(summary: WeekSummary, today: LocalDate): Mood {
        val r = summary.total.ratio ?: return Mood.None
        if (summary.total.expected < 3) return Mood.None
        val fullWeek = today.isAfter(summary.weekStart.plusDays(6))
        val daysIn = java.time.temporal.ChronoUnit.DAYS.between(summary.weekStart, today)
        return when {
            r >= 0.999 -> Mood.FlowerRain
            r >= 0.9 -> Mood.Hummingbird
            r <= 0.3 && (fullWeek || daysIn >= 2) -> Mood.Ghost
            else -> Mood.None
        }
    }
}

/** Reposição: faltas, dias de repor e quantas reposições já passaram sem a falta ser reposta. */
object MakeUp {
    /** Próximo dia de reposição depois de [day] (ou o próprio dia seguinte, se não houver dias marcados). */
    fun nextDay(day: LocalDate, settings: Settings): LocalDate {
        if (settings.makeUpDays.isEmpty()) return day.plusDays(1)
        var d = day.plusDays(1)
        while (d.dayOfWeek.value !in settings.makeUpDays) d = d.plusDays(1)
        return d
    }

    /** Quando a falta está marcada para ser reposta. */
    fun dueOn(miss: Miss, settings: Settings): LocalDate = miss.makeUpOn ?: nextDay(miss.day, settings)

    /**
     * Reposições perdidas (0 a 3): quantas oportunidades de repor já passaram sem a falta ser
     * reposta. A primeira é o dia escolhido (ou o próximo dia de reposição); depois, cada dia de
     * reposição seguinte (ou cada semana, se não houver dias marcados).
     */
    fun strikes(miss: Miss, settings: Settings, today: LocalDate): Int {
        if (!miss.isOpen) return 0
        val first = dueOn(miss, settings)
        if (!first.isBefore(today)) return 0
        var count = 1
        var d = first
        while (count < 3) {
            d = if (settings.makeUpDays.isEmpty()) d.plusDays(7) else nextDay(d, settings)
            if (d.isBefore(today)) count++ else break
        }
        return count
    }

    /** Faltas que aparecem em Hoje: as marcadas para hoje e as atrasadas. */
    fun dueToday(data: MerakiData, today: LocalDate): List<Miss> =
        data.openMisses.filter { !dueOn(it, data.settings).isAfter(today) }.sortedBy { it.day }
}
