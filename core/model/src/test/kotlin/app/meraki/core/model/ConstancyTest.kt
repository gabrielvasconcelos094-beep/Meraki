package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConstancyTest {
    private val monday = LocalDate.of(2026, 11, 2)

    private fun weeksOf(n: Int, perWeek: Int, from: LocalDate = monday) =
        (0 until n).flatMap { w -> (0 until perWeek).map { d -> session("p", from.plusWeeks(w.toLong()).plusDays(d.toLong())) } }

    @Test fun fullWeeksGiveFullConstancy() {
        val entries = weeksOf(4, 3)
        assertEquals(1.0, Constancy.of(MerakiData(practices = listOf(practice()), entries = entries), practice(), monday.plusWeeks(4)), 1e-9)
    }

    @Test fun noSessionsGiveZero() {
        assertEquals(0.0, Constancy.of(MerakiData(practices = listOf(practice())), practice(), monday.plusWeeks(4)), 1e-9)
    }

    @Test fun oneBadWeekWeighsLittle() {
        val entries = weeksOf(4, 3) + weeksOf(1, 0, monday.plusWeeks(4))
        val c = Constancy.of(MerakiData(practices = listOf(practice()), entries = entries), practice(), monday.plusWeeks(5))
        assertTrue(c in 0.8..0.9, "uma semana vazia depois de quatro cheias: $c")
    }

    @Test fun currentWeekNeverLowersTheValue() {
        val entries = weeksOf(4, 3)
        val mondayOfWeek5 = monday.plusWeeks(4)
        assertEquals(Constancy.of(MerakiData(practices = listOf(practice()), entries = entries), practice(), mondayOfWeek5), Constancy.of(MerakiData(practices = listOf(practice()), entries = entries), practice(), mondayOfWeek5.plusDays(1)), 1e-9)
    }

    @Test fun extraSessionsAreCapped() {
        val entries = weeksOf(2, 7)
        assertEquals(1.0, Constancy.of(MerakiData(practices = listOf(practice()), entries = entries), practice(), monday.plusWeeks(2)), 1e-9)
    }

    @Test fun fixedWeekdaysCountOnlyScheduledDays() {
        val p = practice(rhythm = Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.THURSDAY))
        val entries = listOf(session("p", monday), session("p", monday.plusDays(3)))
        assertEquals(1.0, Constancy.weekRatio(MerakiData(practices = listOf(p), entries = entries), p, monday)!!, 1e-9)
    }

    @Test fun partialFirstWeekExpectsLess() {
        val p = practice(start = monday.plusDays(3)) // começa na quinta: 4 dias
        val entries = listOf(session("p", monday.plusDays(5)))
        // 3/semana × 4 dias / 7 = 1,7 → meta de 1 sessão; 1 feita
        assertEquals(1.0, Constancy.weekRatio(MerakiData(practices = listOf(p), entries = entries), p, monday)!!, 1e-9)
    }

    @Test fun neutralDaysLeaveTheExpectedInFixedDays() {
        val p = practice(rhythm = Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.THURSDAY))
        val skip = Skip("s", monday.plusDays(3), practiceId = "p", createdAt = T0, updatedAt = T0)
        val data = MerakiData(practices = listOf(p), entries = listOf(session("p", monday)), skips = listOf(skip))
        assertEquals(1.0, Constancy.weekRatio(data, p, monday)!!, 1e-9)
    }
}
