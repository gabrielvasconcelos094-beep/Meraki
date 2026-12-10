package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Semanas de segunda a domingo: 2–8/11 e 9–15/11/2026; "hoje" é 20/11 (as duas já fecharam). */
class InsightsTest {
    private val mon = LocalDate.of(2026, 11, 2)
    private val today = LocalDate.of(2026, 11, 20)
    private fun day(n: Int) = mon.plusDays(n.toLong())
    private val t1 = Tag("t1", "Cansaço", T0, T0)
    private val t2 = Tag("t2", "Visita", T0, T0)

    private fun history(id: String, vararg rec: Pair<LocalDate, List<Slot>>) =
        rec.mapIndexed { i, (from, slots) -> ScheduleRecord("$id-h$i", id, from, slots, createdAt = T0) }

    @Test fun wilsonIntervalIsWiderForSmallSamples() {
        val small = Stats.wilson(4, 5)!!
        val big = Stats.wilson(80, 100)!!
        assertTrue(small.second - small.first > big.second - big.first)
        assertNull(Stats.wilson(0, 0))
        assertTrue(Rate(3, 5).low)
        assertFalse(Rate(30, 50).low)
    }

    @Test fun smallSamplesNeverCountAsClearlyDifferent() {
        assertFalse(Stats.clearlyDifferent(Rate(5, 5), Rate(0, 5)))
        assertTrue(Stats.clearlyDifferent(Rate(95, 100), Rate(20, 100)))
        assertFalse(Stats.clearlyDifferent(Rate(52, 100), Rate(48, 100)))
    }

    /** O mais importante: o que o Balanço conta tem de fechar com a porcentagem da aba Semana. */
    @Test fun occurrencesReconcileWithWeeklyProgress() {
        val daily = practice("d", Rhythm(RhythmKind.Daily))
        val days = practice("w", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)))
        val entries = listOf(
            session("d", day(0)), session("d", day(1)), session("d", day(3)), session("d", day(4)), session("d", day(6)),
            session("w", day(0)), session("w", day(2)),
        ) + session("d", day(10)).copy(id = "madeup", makeUpFor = day(2))   // reposição conta no dia da falta
        val data = MerakiData(
            practices = listOf(daily, days), entries = entries,
            skips = listOf(Skip("s", day(5), practiceId = "d", createdAt = T0, updatedAt = T0)),   // dia neutro sai do devido
            misses = listOf(miss("m1", day(4 + 7), "d")),
        )
        val occ = Insights.occurrences(data, mon, day(13), today)
        val prog = Progress.week(data, mon, today).practices!!
        val inWeek = occ.filter { it.day in day(0)..day(6) }
        assertEquals(prog.done.toInt(), inWeek.count { it.achieved })
        assertEquals(prog.due.toInt(), inWeek.size)
        val prog2 = Progress.week(data, day(7), today).practices!!
        val inWeek2 = occ.filter { it.day in day(7)..day(13) }
        assertEquals(prog2.done.toInt(), inWeek2.count { it.achieved })
        assertEquals(prog2.due.toInt(), inWeek2.size)
        assertEquals(1, occ.count { it.outcome == Outcome.MadeUp })
        assertTrue(occ.none { it.day == day(5) && it.itemId == "d" })   // neutro
    }

    @Test fun timesPerWeekPracticesAndOpenWeeksStayOut() {
        val times = practice("t", Rhythm(RhythmKind.TimesPerWeek, 3))
        val daily = practice("d", Rhythm(RhythmKind.Daily))
        val data = MerakiData(practices = listOf(times, daily))
        val occ = Insights.occurrences(data, mon, LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 18))
        assertTrue(occ.none { it.itemId == "t" })
        // 18/11 (quarta) é hoje: só até ontem, e a semana em curso (16–22) não fecha como falta sem a falta expirar
        assertTrue(occ.none { it.day >= LocalDate.of(2026, 11, 16) })
        assertTrue(occ.any { it.day == LocalDate.of(2026, 11, 8) && it.outcome == Outcome.Missed })
    }

    @Test fun timeComesFromTheHistoryAndUnknownDaysAreKept() {
        val slot19 = listOf(Slot(1, 19 * 60), Slot(3, 19 * 60))
        val slot07 = listOf(Slot(1, 7 * 60), Slot(3, 7 * 60))
        val p = practice("p", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3)))
        val data = MerakiData(
            practices = listOf(p), entries = listOf(session("p", day(0)), session("p", day(7)), session("p", day(9))),
            scheduleHistory = history("p", day(7) to slot19, day(14) to slot07),
        )
        val occ = Insights.occurrences(data, mon, day(20), LocalDate.of(2026, 11, 30)).filter { it.itemId == "p" }
        val first = occ.first { it.day == day(0) }
        assertFalse(first.timeKnown)                       // antes do histórico: desconhecido
        assertNull(first.start)
        assertEquals(19 * 60, occ.first { it.day == day(7) }.start)
        assertEquals(7 * 60, occ.first { it.day == day(14) }.start)
        val r = Insights.fixedVsFree(occ)
        assertEquals(2, r.unknown)                          // seg e qua da primeira semana
        val periods = Insights.periods(data, "p", occ)
        assertEquals(2, periods.size)
        assertEquals(day(13), periods[0].to)
        assertEquals(Rate(2, 2), periods[0].rate)           // 1ª semana do histórico: seg e qua feitas
        assertEquals(Rate(0, 2), periods[1].rate)           // depois da mudança para as 7h: nada feito
    }

    @Test fun slotHistoryRecordsOnlyRealChangesAndCollapsesSameDay() {
        val p = practice("p", Rhythm(RhythmKind.Daily)).copy(slots = listOf(Slot(1, 600)))
        var n = 0
        val id = { "id${n++}" }
        var h = Schedules.record(emptyList(), p, day(0), id, T0)
        assertEquals(1, h.size)
        h = Schedules.record(h, p.copy(title = "outro nome"), day(1), id, T0)
        assertEquals(1, h.size)                                           // edição sem relação com o horário
        h = Schedules.record(h, p.copy(slots = listOf(Slot(1, 660))), day(2), id, T0)
        assertEquals(2, h.size)
        h = Schedules.record(h, p.copy(slots = listOf(Slot(1, 720))), day(2), id, T0)
        assertEquals(2, h.size)                                           // duas mudanças no mesmo dia: uma só
        assertEquals(720, h.last().slots.single().start)
        assertEquals(600, h.first().slots.single().start)                 // o passado nunca é reescrito
    }

    @Test fun aRhythmChangeAloneCreatesARecord() {
        val p = practice("p", Rhythm(RhythmKind.Daily)).copy(slots = listOf(Slot(1, 600)))
        var n = 0
        val id = { "id${n++}" }
        var h = Schedules.record(emptyList(), p, day(0), id, T0)
        h = Schedules.record(h, p.copy(rhythm = Rhythm.weekdays(java.time.DayOfWeek.MONDAY)), day(3), id, T0)
        assertEquals(2, h.size)
        assertEquals(RhythmKind.Daily, h.first().rhythm?.kind)
        assertEquals(RhythmKind.Weekdays, h.last().rhythm?.kind)
    }

    @Test fun makeUpRateLeavesOutMissesThatCouldNeverBeMadeUp() {
        val weekly = practice("n", Rhythm(RhythmKind.TimesPerWeek, 3))
        val daily = practice("d", Rhythm(RhythmKind.Daily))
        val misses = listOf(
            miss("a", day(0), "d").copy(tagIds = listOf("t1"), resolvedOn = day(2)),
            miss("b", day(1), "n").copy(tagIds = listOf("t1"), expiredOn = day(6)),
        )
        val r = Insights.tagReport(MerakiData(practices = listOf(weekly, daily), tags = listOf(t1), misses = misses), misses)
        assertEquals(2, r.tags.single().count)           // continua na contagem
        assertEquals(Rate(1, 1), r.tags.single().madeUp)  // mas não pesa na taxa de reposição
    }

    /** Semana começando no domingo, com atividades: a reconciliação com a aba Semana vale também aqui. */
    @Test fun reconciliationHoldsForTasksAndASundayWeekStart() {
        val d = practice("d", Rhythm(RhythmKind.Daily), start = LocalDate.of(2026, 11, 1))
        val tasks = listOf(
            Task("t1", "feita", plannedDate = LocalDate.of(2026, 11, 3), doneDay = LocalDate.of(2026, 11, 3), doneAt = T0, createdAt = T0, updatedAt = T0),
            Task("t2", "perdida", plannedDate = LocalDate.of(2026, 11, 5), createdAt = T0, updatedAt = T0),
        )
        val data = MerakiData(
            practices = listOf(d), tasks = tasks, settings = Settings(weekStartsOn = 7),
            entries = listOf(session("d", LocalDate.of(2026, 11, 1)), session("d", LocalDate.of(2026, 11, 3)), session("d", LocalDate.of(2026, 11, 7))),
        )
        val ws = LocalDate.of(2026, 11, 1)   // domingo
        assertEquals(ws, data.weekStart(LocalDate.of(2026, 11, 4)))
        val occ = Insights.occurrences(data, ws, ws.plusDays(6), today)
        val plan = Progress.week(data, ws, today).plan!!
        assertEquals(plan.done.toInt(), occ.count { it.achieved })
        assertEquals(plan.due.toInt(), occ.size)
    }

    @Test fun tagReportCountsFrequencyAndMakeUpRateAndSeparatesUntagged() {
        val misses = listOf(
            miss("a", day(0), "p").copy(tagIds = listOf("t1"), resolvedOn = day(2)),
            miss("b", day(1), "p").copy(tagIds = listOf("t1", "t2"), expiredOn = day(6)),
            miss("c", day(2), "q").copy(tagIds = listOf("t1"), expiredOn = day(6)),
            miss("d", day(3), "q"),
            miss("e", day(4), "q").copy(auto = true),
        )
        val data = MerakiData(tags = listOf(t1, t2), misses = misses)
        val r = Insights.tagReport(data, misses)
        assertEquals(listOf("t1", "t2"), r.tags.map { it.tag.id })
        assertEquals(3, r.tags[0].count)
        assertEquals(2, r.tags[0].items)
        assertEquals(Rate(1, 3), r.tags[0].madeUp)
        assertEquals(1.0, r.tags[0].share)
        assertEquals(1, r.untagged)
        assertEquals(1, r.automatic)
        assertEquals(5, r.misses)
        assertNotNull(r.tags[1].madeUp.value)
    }

    @Test fun seriesMatchTheWeekPercentages() {
        val daily = practice("d", Rhythm(RhythmKind.Daily))
        val data = MerakiData(practices = listOf(daily), entries = (0..4).map { session("d", day(it)) })
        val s = Insights.practiceSeries(data, daily, day(7), 2, today)
        assertEquals(5, s[0].done); assertEquals(7, s[0].due)
        assertEquals(0, s[1].done); assertEquals(7, s[1].due)
    }
}
