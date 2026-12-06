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
        // Quarta (hoje) ainda não conta: 1 de 1.
        assertEquals(Execution(1.0, 1.0), Week.practice(data, p, monday, monday.plusDays(2)))
    }

    @Test fun makeUpSessionCountsInTheMissedWeek() {
        val p = practice("p", mwf)
        val madeUp = session("p", monday.plusDays(5)).copy(makeUpFor = monday.plusDays(2))
        val data = MerakiData(practices = listOf(p), entries = listOf(session("p", monday), madeUp, session("p", monday.plusDays(4))))
        assertEquals(Execution(3.0, 3.0), Week.practice(data, p, monday, monday.plusDays(6)))
    }

    @Test fun moods() {
        val p = practice("p", Rhythm(RhythmKind.Daily))
        val full = MerakiData(practices = listOf(p), entries = (0..6).map { session("p", monday.plusDays(it.toLong())) })
        val sunday = monday.plusDays(6)
        assertEquals(Mood.FlowerRain, Week.mood(Week.summary(full, sunday, sunday), sunday))
        val poor = MerakiData(practices = listOf(p), entries = listOf(session("p", monday)))
        assertEquals(Mood.Ghost, Week.mood(Week.summary(poor, sunday, sunday), sunday))
    }
}
