package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rastreamento de horários exatos (D-049): o histórico guarda o intervalo de cada época e as estatísticas não se misturam. */
class TimeTrackingTest {
    private val start = LocalDate.of(2026, 1, 5)            // segunda
    private val today = LocalDate.of(2026, 9, 1)
    private val end = start.plusWeeks(20).minusDays(1)    // fim da terceira época
    private var n = 0
    private fun id() = "id${n++}"

    private fun p(slots: List<Slot>) = practice("p", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3)), start).copy(slots = slots)
    private fun slots(startMin: Int, minutes: Int = 60) = listOf(Slot(1, startMin, minutes), Slot(3, startMin, minutes))

    /**
     * Três épocas: 15h–16h por 8 semanas (70 %), 10h–11h por 8 semanas (50 %), e de volta a 15h–16h por 4 semanas (100 %).
     * O histórico é construído como o app constrói: a cada mudança, [Schedules.record].
     */
    private fun scenario(): MerakiData {
        var history = emptyList<ScheduleRecord>()
        var prac = p(slots(15 * 60))
        history = Schedules.record(history, prac, start, ::id, T0)
        val entries = mutableListOf<Entry>()
        fun season(from: LocalDate, weeks: Int, doneCount: Int) {
            var k = 0
            for (w in 0 until weeks) for (dow in listOf(0L, 2L)) {
                val day = from.plusWeeks(w.toLong()).plusDays(dow)
                if (k < doneCount) entries += session("p", day)
                k++
            }
        }
        season(start, 8, 11)                                                    // 16 ocorrências, 70 %
        val second = start.plusWeeks(8)
        prac = prac.copy(slots = slots(10 * 60)); history = Schedules.record(history, prac, second, ::id, T0)
        season(second, 8, 8)                                                     // 16 ocorrências, 50 %
        val third = start.plusWeeks(16)
        prac = prac.copy(slots = slots(15 * 60)); history = Schedules.record(history, prac, third, ::id, T0)
        season(third, 4, 8)                                                     // 8 ocorrências, 100 %
        return MerakiData(areas = listOf(area()), practices = listOf(prac), entries = entries, scheduleHistory = history, settings = Settings(), closedThrough = today)
    }

    @Test fun exactIntervalsKeepTheirOwnRatesAndTheReturnMergesWithTheOldOne() {
        val data = scenario()
        val occ = Insights.occurrences(data, start, end, end.plusDays(1))
        val stats = Insights.byInterval(occ)
        assertEquals(listOf(TimeInterval(10 * 60, 60), TimeInterval(15 * 60, 60)), stats.map { it.interval })
        val morning = stats[0]; val afternoon = stats[1]
        assertEquals(Rate(8, 16), morning.rate)                                  // 10h–11h: 50 %
        assertEquals(Rate(11 + 8, 16 + 8), afternoon.rate)                       // 15h–16h: 11/16 + 8/8, mesmo grupo
        assertEquals(start, afternoon.first)
    }

    @Test fun pastOccurrencesDoNotChangeWhenTheScheduleChangesLater() {
        val data = scenario()
        val before = Insights.occurrences(data, start, start.plusWeeks(8).minusDays(1), today)
        // muda o horário de novo, hoje: 18h–19h
        val moved = data.practices[0].copy(slots = slots(18 * 60))
        val later = data.copy(practices = listOf(moved), scheduleHistory = Schedules.record(data.scheduleHistory, moved, today, ::id, T0))
        val after = Insights.occurrences(later, start, start.plusWeeks(8).minusDays(1), today)
        assertEquals(before, after)
        assertTrue(after.all { it.start == 15 * 60 && it.minutes == 60 })
    }

    @Test fun similarIntervalsInTheSameBandAreNeverEquivalent() {
        val iv = { s: Int, m: Int -> TimeInterval(s, m) }
        assertTrue(iv(9 * 60, 60) != iv(10 * 60, 60))
        assertTrue(iv(10 * 60, 60) != iv(10 * 60, 120))
        assertTrue(iv(15 * 60, 60) != iv(15 * 60 + 30, 60))
        assertTrue(iv(10 * 60, 120).overlaps(iv(11 * 60, 60)) && !iv(10 * 60, 60).overlaps(iv(11 * 60, 60)))
    }

    @Test fun differentDurationsAtTheSameStartAreSeparateGroups() {
        var history = Schedules.record(emptyList(), p(slots(10 * 60, 60)), start, ::id, T0)
        history = Schedules.record(history, p(slots(10 * 60, 120)), start.plusWeeks(4), ::id, T0)
        val entries = (0 until 8).flatMap { w -> listOf(0L, 2L).map { session("p", start.plusWeeks(w.toLong()).plusDays(it)) } }
        val data = MerakiData(areas = listOf(area()), practices = listOf(p(slots(10 * 60, 120))), entries = entries, scheduleHistory = history, closedThrough = today)
        val stats = Insights.byInterval(Insights.occurrences(data, start, start.plusWeeks(8).minusDays(1), today))
        assertEquals(listOf(TimeInterval(600, 60), TimeInterval(600, 120)), stats.map { it.interval })
        assertEquals(8, stats[0].rate.n); assertEquals(8, stats[1].rate.n)
    }

    @Test fun periodsCarryTheirIntervalBreakdown() {
        val data = scenario()
        val occ = Insights.occurrences(data, start, end, end.plusDays(1))
        val periods = Insights.periods(data, "p", occ)
        assertEquals(3, periods.size)
        assertEquals(listOf(TimeInterval(900, 60)), periods[0].intervals.map { it.interval })
        assertEquals(Rate(11, 16), periods[0].rate); assertEquals(Rate(8, 16), periods[1].rate); assertEquals(Rate(8, 8), periods[2].rate)
    }

    @Test fun bestIntervalNeedsEnoughDataAndClearDifference() {
        val data = scenario()
        val stats = Insights.byInterval(Insights.occurrences(data, start, end, end.plusDays(1)))
        val best = Insights.bestInterval(stats)
        assertEquals(TimeInterval(900, 60), best.stat?.interval)
        // com poucos registros nenhum horário vence
        val few = Insights.byInterval(Insights.occurrences(data, start, start.plusWeeks(1).plusDays(3), today))
        assertNull(Insights.bestInterval(few).stat)
        assertFalse(Insights.bestInterval(few).clear)
    }

    @Test fun editingTodayAfterItWasDecidedStartsTomorrow() {
        val data = scenario()
        assertEquals(today, Schedules.effectiveFrom(data, "p", today))
        val withToday = data.copy(entries = data.entries + session("p", today))
        assertEquals(today.plusDays(1), Schedules.effectiveFrom(withToday, "p", today))
        val withMiss = data.copy(misses = listOf(miss("m", today, "p")))
        assertEquals(today.plusDays(1), Schedules.effectiveFrom(withMiss, "p", today))
    }

    @Test fun taskKeepsTheTimeItHadWhenItWasDecided() {
        val day = start.plusDays(2)
        val done = Task(id = "t", title = "t", plannedDate = day, startMinute = 15 * 60, durationMinutes = 60, doneDay = day, doneAt = T0, createdAt = T0, updatedAt = T0)
        val frozen = session("p", day).copy(id = "e", kind = EntryKind.Task, practiceId = null, taskId = "t", plannedStart = 15 * 60, plannedMinutes = 60)
        // depois de feita, a atividade é editada para 10h–11h30: o resultado continua em 15h–16h
        val edited = done.copy(startMinute = 10 * 60, durationMinutes = 90)
        val data = MerakiData(areas = listOf(area()), tasks = listOf(edited), entries = listOf(frozen), closedThrough = today)
        val occ = Insights.occurrences(data, start, end, end.plusDays(1)).single { it.itemId == "t" }
        assertEquals(TimeInterval(15 * 60, 60), occ.interval)
        // sem foto (dados antigos), vale o horário atual
        val legacy = Insights.occurrences(data.copy(entries = listOf(frozen.copy(plannedStart = null, plannedMinutes = null))), start, today, today).single { it.itemId == "t" }
        assertEquals(TimeInterval(10 * 60, 90), legacy.interval)
        // feita sem horário e só depois ganhou um: o passado continua sem horário
        val noTime = Insights.occurrences(data.copy(entries = listOf(frozen.copy(plannedStart = null, plannedMinutes = 60))), start, today, today).single { it.itemId == "t" }
        assertEquals(null, noTime.interval)
    }
}
