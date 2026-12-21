package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Mínimo da semana para a planta não adoecer (D-057), mudança de frequência sem reescrever o passado e limites das recompensas (D-056). */
class CareLimitTest {
    private val mon = LocalDate.of(2026, 11, 2)
    private fun inArea(id: String, r: Rhythm = Rhythm(RhythmKind.Daily)) = practice(id, r, start = mon).copy(areaId = "a")
    private fun health(data: MerakiData, day: LocalDate) = GardenBuilder.build(data, day).plants.single().health

    /** [per] sessões por semana, em dias seguidos, por [weeks] semanas de uma prática de dez por semana (duas diárias, menos). */
    private fun tenAWeek(per: Int, weeks: Int, limit: Int?): MerakiData {
        val five = Rhythm(RhythmKind.TimesPerWeek, 5)
        val entries = (0 until weeks).flatMap { w -> (0 until per).map { i -> session(if (i < 5) "p" else "q", mon.plusWeeks(w.toLong()).plusDays((i % 5).toLong())).copy(id = "e$w-$i") } }
        return MerakiData(areas = listOf(area()), practices = listOf(inArea("p", five), inArea("q", five)), entries = entries,
            careLimitHistory = limit?.let { listOf(CareLimitChange(mon, it)) } ?: emptyList())
    }

    @Test fun theChosenMinimumDecidesWhenThePlantStartsToSicken() {
        assertEquals(Health.Healthy, health(tenAWeek(8, 1, null), mon.plusWeeks(1)))   // padrão: 80 %
        assertEquals(Health.Sick, health(tenAWeek(7, 1, null), mon.plusWeeks(1)))
        assertEquals(Health.Sick, health(tenAWeek(8, 1, 90), mon.plusWeeks(1)))
        assertEquals(Health.Healthy, health(tenAWeek(7, 1, 70), mon.plusWeeks(1)))
        assertEquals(Health.Healthy, health(tenAWeek(6, 1, 60), mon.plusWeeks(1)))
        assertEquals(Health.Healthy, health(tenAWeek(5, 1, 50), mon.plusWeeks(1)))
    }

    @Test fun belowHalfAlwaysSickensWhateverIsStored() {
        listOf(50, 30, 0, -10).forEach { limit ->
            assertEquals(Health.Sick, health(tenAWeek(4, 1, limit), mon.plusWeeks(1)))
            assertEquals(Health.Healthy, health(tenAWeek(5, 1, limit), mon.plusWeeks(1)))
        }
        assertEquals(50, MerakiData().withCareLimit(10, mon).careLimitHistory.single().percent)
    }

    @Test fun betweenHalfAndTheMinimumItSickensButNeverDies() {
        val mild = tenAWeek(7, 12, 90)
        (1L..12L).forEach { assertEquals(Health.Sick, health(mild, mon.plusWeeks(it))) }
        val severe = tenAWeek(4, 12, 90)
        assertEquals(Health.Dead, health(severe, mon.plusWeeks(3)))
    }

    @Test fun lastWeekIsShownAgainstItsMinimum() {
        val plant = GardenBuilder.build(tenAWeek(7, 1, 90), mon.plusWeeks(1)).plants.single()
        assertEquals(LastWeek(70, 90), plant.lastWeek)
        assertNull(GardenBuilder.build(tenAWeek(7, 1, 90), mon.plusDays(3)).plants.single().lastWeek)
    }

    @Test fun aChangeOnlyCountsFromNextWeek() {
        val data = tenAWeek(7, 2, null).withCareLimit(60, mon.plusDays(2))
        assertEquals(CareLimitChange(mon.plusWeeks(1), 60), data.pendingCareLimit(mon.plusDays(2)))
        assertEquals(Health.Sick, health(data, mon.plusWeeks(1)))       // a semana em que mudou ainda vale 80 %
        assertEquals(Health.Healthy, health(data, mon.plusWeeks(2)))
        assertTrue(data.withCareLimit(80, mon.plusDays(2)).careLimitHistory.isEmpty())
    }

    @Test fun upgradingKeepsEveryPlantAsItWas() {
        // na regra antiga, uma falta na semana já adoecia: 6 de 7 em duas semanas é "muito doente" (dívida 40)
        val entries = (0L..13L).filter { it % 7 != 0L }.map { session("p", mon.plusDays(it)) }
        val old = MerakiData(schemaVersion = 8, areas = listOf(area()), practices = listOf(inArea("p")), entries = entries, closedThrough = mon.plusDays(15))
        val now = Migrations.upgrade(old)
        assertEquals(mon.plusWeeks(2), now.careLimitSince)
        assertEquals(Health.VerySick, health(now, mon.plusDays(16)))
        assertNull(GardenBuilder.build(now, mon.plusDays(16)).plants.single().lastWeek)
        // daí em diante vale o mínimo: 86 % passa de 80 % e a planta melhora
        val later = now.copy(entries = entries + (15L..20L).map { session("p", mon.plusDays(it)) })
        assertEquals(Health.Sick, health(later, mon.plusWeeks(3)))
        assertEquals(now, Migrations.upgrade(now))
        assertNull(Migrations.upgrade(MerakiData(schemaVersion = 8)).careLimitSince)
    }

    @Test fun aRunningOldPousioMovesToTheNewRulesAndAFinishedOneDoesNot() {
        fun r(id: String, from: LocalDate) = Respite(id, from, from.plusDays(3), createdAt = T0, updatedAt = T0)
        val old = MerakiData(schemaVersion = 8, closedThrough = mon.plusDays(9), respites = listOf(r("past", mon), r("now", mon.plusDays(8)), r("next", mon.plusDays(20))))
        assertEquals(listOf(false, true, true), Migrations.upgrade(old).respites.map { it.everything })
    }

    @Test fun changingTheFrequencyDoesNotRewriteClosedWeeks() {
        val three = Rhythm(RhythmKind.TimesPerWeek, 3); val seven = Rhythm(RhythmKind.TimesPerWeek, 7)
        val entries = (0L..3L).flatMap { w -> (0L..2L).map { session("p", mon.plusWeeks(w).plusDays(it)) } }
        val before = MerakiData(areas = listOf(area()), practices = listOf(inArea("p", three)), entries = entries,
            scheduleHistory = listOf(ScheduleRecord("h1", "p", mon, emptyList(), three, T0)))
        val change = mon.plusWeeks(4).plusDays(1)
        val after = before.copy(practices = listOf(inArea("p", seven)),
            scheduleHistory = before.scheduleHistory + ScheduleRecord("h2", "p", change, emptyList(), seven, T0))
        (0L..3L).forEach { w ->
            val ws = mon.plusWeeks(w)
            assertEquals(Tally(3.0, 3.0, 3.0, 0.0), Progress.practice(after, after.practices[0], ws, change))
        }
        assertEquals(health(before, change), health(after, change))
        assertEquals(Health.Healthy, health(after, change))
        assertTrue(DayClose.pending(after, mon.plusWeeks(3), mon.plusWeeks(3).plusDays(6)).isEmpty())
        // a semana corrente já segue a frequência nova
        assertEquals(7.0, Progress.practice(after, after.practices[0], mon.plusWeeks(4), change)!!.target)
        // de dias marcados para todo dia: a grade antiga também fica
        val monOnly = Rhythm(RhythmKind.Weekdays, days = setOf(1))
        val grid = before.copy(practices = listOf(inArea("p")), scheduleHistory = listOf(ScheduleRecord("h1", "p", mon, emptyList(), monOnly, T0), ScheduleRecord("h2", "p", change, emptyList(), Rhythm(RhythmKind.Daily), T0)))
        assertEquals(DayMark.Off, Week.mark(grid, grid.practices[0], mon.plusDays(5), change))
        assertEquals(4, Insights.occurrences(grid, mon, mon.plusWeeks(4).minusDays(1), change).size)
    }

    private fun week(done: Int, lost: Int, target: Int = 20) = WeekProgress(mon, mon.plusDays(4), emptyList(),
        Share(done.toDouble(), target.toDouble(), target.toDouble(), lost.toDouble(), 4), null, null, emptyMap(), emptyMap(), 0, 0, 0, 0, 0, 0)

    @Test fun rewardsFollowTheChosenLimits() {
        val friday = mon.plusDays(4)
        fun mood(done: Int, lost: Int, l: RewardLimits = RewardLimits()) = Progress.mood(week(done, lost), friday, l)
        assertEquals(Mood.FlowerRain, mood(20, 0)); assertEquals(Mood.Hummingbird, mood(18, 0)); assertEquals(Mood.None, mood(17, 0))
        assertEquals(Mood.FlowerRain, mood(17, 0, RewardLimits(rain = 85, bird = 70)))
        assertEquals(Mood.Hummingbird, mood(14, 0, RewardLimits(rain = 85, bird = 70)))
        assertEquals(Mood.None, mood(8, 10)); assertEquals(Mood.Ghost, mood(8, 11))
        assertEquals(Mood.None, mood(5, 11, RewardLimits(ghost = 40)))
    }

    @Test fun rewardLimitsNeverBreakTheOrder() {
        for (rain in -20..140 step 5) for (bird in -20..140 step 5) for (ghost in -20..140 step 5) {
            val v = RewardLimits(rain, bird, ghost).valid()
            assertTrue(v.ghost < v.bird && v.bird < v.rain && v.rain in 85..100 && v.ghost >= 20, "$v")
        }
        assertEquals(RewardLimits(), RewardLimits().valid())
        assertEquals(RewardLimits(85, 80, 50), RewardLimits(85, 90, 50).valid())
    }

    @Test fun onlyWhoStartsNowGetsTheIllustratedGarden() {
        assertEquals(VisualStyle.Illustrated, MerakiData().settings.style)
        assertEquals(VisualStyle.Organic, Migrations.upgrade(MerakiData(schemaVersion = 2)).settings.style)
        assertEquals(VisualStyle.Organic, Migrations.upgrade(MerakiData(schemaVersion = 8, settings = Settings(style = VisualStyle.Organic))).settings.style)
        assertEquals(VisualStyle.Pixel, Migrations.upgrade(MerakiData(schemaVersion = 8, settings = Settings(style = VisualStyle.Pixel))).settings.style)
    }
}
