package app.meraki.core.model

import java.time.LocalDate

/** Um bloco do quadro de horários: uma prática num horário fixo ou uma tarefa com hora. */
data class TimeBlock(
    val day: LocalDate,
    val start: Int,
    val minutes: Int,
    val abbr: String,
    val title: String,
    val colorKey: String,
    val areaId: String?,
    val practiceId: String? = null,
    val taskId: String? = null,
    val missId: String? = null,
    val done: Boolean = false,
) {
    val end: Int get() = start + minutes
}

/** Um item do dia sem horário (aparece no widget abaixo dos que têm hora). */
data class DayItem(val abbr: String, val title: String, val colorKey: String, val areaId: String?, val done: Boolean, val makeUp: Boolean = false, val taskId: String? = null)

object Abbr {
    private val small = setOf("de", "da", "do", "das", "dos", "para", "pra", "o", "a", "os", "as", "e", "com", "em", "no", "na", "nos", "nas", "um", "uma")

    /** Sugestão de abreviação: iniciais das palavras importantes, ou o começo de uma palavra só. */
    fun suggest(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val important = words.filter { it.lowercase() !in small }.ifEmpty { words }
        return when {
            important.isEmpty() -> ""
            important.size == 1 -> important[0].take(5).uppercase()
            else -> important.take(4).joinToString("") { w -> if (w.any { it.isDigit() }) w else w.take(1) }.uppercase()
        }
    }

    fun of(data: MerakiData, practice: Practice): String =
        practice.abbr.ifBlank { data.project(practice.projectId)?.abbr.orEmpty() }.ifBlank { suggest(practice.title) }

    fun of(data: MerakiData, task: Task): String =
        data.project(task.projectId)?.abbr?.takeIf { it.isNotBlank() } ?: suggest(task.title)
}

object Timetable {
    /** Os blocos com horário de um dia: práticas com horário fixo nesse dia e tarefas com hora. */
    fun day(data: MerakiData, day: LocalDate): List<TimeBlock> {
        val practices = data.livePractices.filter { p ->
            !p.paused && !day.isBefore(p.startDate) && p.rhythm.isScheduledOn(day)
        }.mapNotNull { p ->
            val slot = p.slots.firstOrNull { it.day == day.dayOfWeek.value } ?: return@mapNotNull null
            TimeBlock(
                day, slot.start, slot.minutes, Abbr.of(data, p), p.title, p.colorKey, data.areaIdOf(p), practiceId = p.id,
                done = data.liveEntries.any { it.practiceId == p.id && it.countsOn == day },
            )
        }
        val tasks = data.liveTasks.filter { t ->
            t.startMinute != null && (t.plannedDate == day || (t.doneDay == day && t.plannedDate == null))
        }.map { t ->
            TimeBlock(
                day, t.startMinute!!, t.durationMinutes, Abbr.of(data, t), t.title,
                data.project(t.projectId)?.colorKey ?: "neutro", data.areaIdOf(t), taskId = t.id, done = t.doneAt != null,
            )
        }
        return (practices + tasks).sortedWith(compareBy({ it.start }, { it.abbr }))
    }

    fun week(data: MerakiData, weekStart: LocalDate): List<TimeBlock> = (0L..6L).flatMap { day(data, weekStart.plusDays(it)) }

    /**
     * O que é do dia mas não tem hora: práticas previstas, tarefas planejadas e reposições. Com
     * [flexible], também as práticas "N vezes por semana" que ainda não fecharam a cota da semana.
     */
    fun untimed(data: MerakiData, day: LocalDate, flexible: Boolean = false): List<DayItem> {
        val practices = data.livePractices.filter { p ->
            !p.paused && !day.isBefore(p.startDate) && p.rhythm.kind != RhythmKind.TimesPerWeek &&
                p.rhythm.isScheduledOn(day) && p.slots.none { it.day == day.dayOfWeek.value }
        }.map { p ->
            DayItem(Abbr.of(data, p), p.title, p.colorKey, data.areaIdOf(p), data.liveEntries.any { it.practiceId == p.id && it.countsOn == day })
        }
        val tasks = data.liveTasks.filter { it.startMinute == null && it.plannedDate == day }.map { t ->
            DayItem(Abbr.of(data, t), t.title, data.project(t.projectId)?.colorKey ?: "neutro", data.areaIdOf(t), t.doneAt != null, taskId = t.id)
        }
        val makeUps = MakeUp.dueToday(data, day).mapNotNull { m ->
            val p = m.practiceId?.let(data::practice); val t = m.taskId?.let(data::task)
            when {
                p != null -> DayItem(Abbr.of(data, p), p.title, p.colorKey, data.areaIdOf(p), false, makeUp = true)
                t != null -> DayItem(Abbr.of(data, t), t.title, data.project(t.projectId)?.colorKey ?: "neutro", data.areaIdOf(t), false, makeUp = true, taskId = t.id)
                else -> null
            }
        }
        val free = if (!flexible) emptyList() else {
            val ws = Week.start(day)
            data.livePractices.filter { p -> !p.paused && !day.isBefore(p.startDate) && p.rhythm.kind == RhythmKind.TimesPerWeek }.mapNotNull { p ->
                val week = data.liveEntries.filter { it.practiceId == p.id && !it.countsOn.isBefore(ws) && !it.countsOn.isAfter(ws.plusDays(6)) }
                val doneToday = week.any { it.countsOn == day }
                if (!doneToday && week.map { it.countsOn }.distinct().size >= p.rhythm.timesPerWeek) null
                else DayItem(Abbr.of(data, p), p.title, p.colorKey, data.areaIdOf(p), doneToday)
            }
        }
        return makeUps + practices + tasks + free
    }
}
