package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class WeekTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val mwf = Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5))

    @Test fun offDaysAreLockedAndTodayIsNotCharged() {
        val p = practice("p", mwf)
        val data = MerakiData(practices = listOf(p), entries = listOf(session("p", monday)))
        assertEquals(DayMark.Off, Week.mark(data, p, monday.plusDays(1), monday.plusDays(2)))
        assertEquals(DayMark.Done, Week.mark(data, p, monday, monday.plusDays(2)))
        assertEquals(DayMark.Open, Week.mark(data, p, monday.plusDays(2), monday.plusDays(2)))
        assertEquals(DayMark.Future, Week.mark(data, p, monday.plusDays(4), monday.plusDays(2)))
        // Semana inteira: 3 previstas; segunda feita, quarta (hoje) e sexta em aberto, nada perdido.
        assertEquals(Tally(3.0, 1.0, 0.0), Progress.practice(data, p, monday, monday.plusDays(2)))
    }

    @Test fun makeUpSessionCountsInTheMissedWeek() {
        val p = practice("p", mwf)
        val madeUp = session("p", monday.plusDays(5)).copy(makeUpFor = monday.plusDays(2))
        val data = MerakiData(practices = listOf(p), entries = listOf(session("p", monday), madeUp, session("p", monday.plusDays(4))))
        assertEquals(Tally(3.0, 3.0, 0.0), Progress.practice(data, p, monday, monday.plusDays(6)))
    }

    @Test fun moods() {
        val p = practice("p", Rhythm(RhythmKind.Daily))
        val q = practice("q", Rhythm(RhythmKind.Daily))
        val full = MerakiData(practices = listOf(p, q), entries = (0..6).flatMap { listOf(session("p", monday.plusDays(it.toLong())), session("q", monday.plusDays(it.toLong()))) })
        val sunday = monday.plusDays(6)
        assertEquals(Mood.FlowerRain, Progress.mood(Progress.week(full, sunday, sunday), sunday))
        val poor = MerakiData(practices = listOf(p, q), entries = listOf(session("p", monday)))
        assertEquals(Mood.Ghost, Progress.mood(Progress.week(poor, sunday, sunday), sunday))
    }

    @Test fun aTaskMarkedNotDoneStillCountsAsExpected() {
        val t = Task(id = "t", title = "Ligar", createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH)
        val data = MerakiData(tasks = listOf(t), misses = listOf(miss("m", monday, taskId = "t")))
        // "Não fiz" tira a data planejada, mas a atividade continua devendo na semana.
        assertEquals(Tally(1.0, 0.0, 1.0), Progress.task(data, t, monday, monday.plusDays(2)))
        val dismissed = data.copy(misses = data.misses.map { it.copy(dismissed = true) })
        assertEquals(null, Progress.task(dismissed, t, monday, monday.plusDays(2)))
    }

    @Test fun timetableHasTimedTasksSlotsAndUntimedItems() {
        val p = practice("p", mwf).copy(abbr = "ENG", slots = listOf(Slot(1, 19 * 60, 60)))
        val free = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1))).copy(title = "Leitura")
        val t = Task(id = "t", title = "Reunião", plannedDate = monday, startMinute = 9 * 60, durationMinutes = 30, createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH)
        val data = MerakiData(practices = listOf(p, free), tasks = listOf(t))
        val blocks = Timetable.day(data, monday)
        assertEquals(listOf(9 * 60, 19 * 60), blocks.map { it.start })
        assertEquals("ENG", blocks.last().abbr)
        assertEquals(listOf("Leitura"), Timetable.untimed(data, monday).map { it.title })
    }

    @Test fun scheduleIsTheUsualWeekWithoutTasksOrDates() {
        val p = practice("p", mwf).copy(abbr = "ENG", slots = listOf(Slot(1, 19 * 60, 60), Slot(3, 7 * 60, 30)))
        val flex = practice("q").copy(title = "Leitura")
        val paused = practice("r", mwf).copy(paused = true, slots = listOf(Slot(1, 8 * 60)))
        val t = Task(id = "t", title = "Reunião", plannedDate = monday, startMinute = 9 * 60, durationMinutes = 30, createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH)
        val s = Schedule.of(MerakiData(practices = listOf(p, flex, paused), tasks = listOf(t), entries = listOf(session("p", monday))))
        assertEquals(listOf(1 to 19 * 60, 3 to 7 * 60), s.blocks.map { it.weekday to it.start })
        // Sexta é dia da prática mas não tem hora: fica na faixa "sem hora".
        assertEquals(listOf(5), s.untimed.map { it.weekday })
        assertEquals(listOf("Leitura"), s.flexible.map { it.title })
    }
}
