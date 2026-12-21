package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pousio (D-053): repouso não cobra nem adoece; rega mínima conta pouco; limites; o passado não muda. */
class RespiteTest {
    private val mon = LocalDate.of(2026, 11, 2)          // segunda
    private val daily = Rhythm(RhythmKind.Daily)
    private val thrice = Rhythm(RhythmKind.TimesPerWeek, 3)

    private fun inArea(id: String, r: Rhythm = daily) = practice(id, r, start = mon).copy(areaId = "a")
    private fun sessions(id: String, from: LocalDate, to: LocalDate) =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { session(id, it) }.toList()

    /** Liga o pousio com o plano dado (padrão: tudo em repouso). */
    private fun MerakiData.pousio(from: LocalDate, days: Int, plan: RespitePlan = RespitePlan(), id: String = "r") =
        copy(respites = respites + Respites.create(this, plan, id, from, days, T0))

    private fun health(data: MerakiData, day: LocalDate) = GardenBuilder.build(data, day).plants.single().health

    private fun minimum(id: String, times: Int) = RespitePlan(practices = listOf(RespiteItem(id, RespiteMode.Minimum, times)))

    private val base = MerakiData(areas = listOf(area()), practices = listOf(inArea("p")), entries = sessions("p", mon, mon.plusDays(6)))

    @Test fun aFullWeekAtRestNeitherChargesNorSickens() {
        val data = base.pousio(mon.plusWeeks(1), 7)
        assertNull(Progress.practice(data, data.practices[0], mon.plusWeeks(1), mon.plusWeeks(3)))
        assertTrue(DayClose.pending(data, mon.plusWeeks(1), mon.plusWeeks(2).minusDays(1)).isEmpty())
        assertEquals(Health.Healthy, health(data, mon.plusWeeks(2)))
        assertEquals(DayMark.Resting, Week.mark(data, data.practices[0], mon.plusWeeks(1), mon.plusWeeks(1)))
        // sem o pousio, a mesma semana vazia adoeceria
        assertEquals(Health.Sick, health(base, mon.plusWeeks(2)))
    }

    @Test fun whenItEndsTheNormalRulesComeBack() {
        val data = base.pousio(mon.plusWeeks(1), 7)
        val after = mon.plusWeeks(2)
        assertTrue(data.isCharged(data.practices[0], after))
        assertEquals(7, DayClose.pending(data, after, after.plusDays(6)).size)
        assertEquals(Health.Sick, health(data, after.plusWeeks(1)))
    }

    @Test fun partialWeekChargesOnlyTheDaysOutside() {
        val data = base.pousio(mon.plusWeeks(1).plusDays(3), 4)     // quinta a domingo
        val t = Progress.practice(data, data.practices[0], mon.plusWeeks(1), mon.plusWeeks(3))!!
        assertEquals(3.0, t.target)
        val times = MerakiData(areas = listOf(area()), practices = listOf(inArea("p", thrice))).pousio(mon.plusDays(3), 4)
        assertEquals(1, Progress.chargedWeeklyTarget(times, times.practices[0], mon))      // 3×7 → 3 dias fora: 1
        assertEquals(1, DayClose.pending(times, mon, mon.plusDays(6)).size)
    }

    @Test fun restingPracticeWithOneDayOfPousioIsStillCharged() {
        // um dia de pousio não zera a meta "N× por semana"
        val data = MerakiData(areas = listOf(area()), practices = listOf(inArea("p", thrice))).pousio(mon, 1)
        assertEquals(3, Progress.chargedWeeklyTarget(data, data.practices[0], mon))
    }

    @Test fun aLoosePousioDayDoesNotExemptAWeeklyPractice() {
        val once = MerakiData(areas = listOf(area()), practices = listOf(inArea("p", Rhythm(RhythmKind.TimesPerWeek, 1))))
        val data = (0L..3L).fold(once) { d, w -> d.pousio(mon.plusWeeks(w), 1, id = "r$w") }
        (0L..3L).forEach { w ->
            assertEquals(1, Progress.chargedWeeklyTarget(data, data.practices[0], mon.plusWeeks(w)))
            assertEquals(1, DayClose.pending(data, mon.plusWeeks(w), mon.plusWeeks(w).plusDays(6)).size)
        }
    }

    @Test fun atMostTwoPeriodsInFourWeeks() {
        val data = base.pousio(mon, 1).pousio(mon.plusWeeks(1), 1, id = "s")
        assertEquals(0, Respites.availableDays(data, mon.plusWeeks(2)))
        assertEquals(mon.plusWeeks(4), Respites.nextAvailable(data, mon.plusWeeks(2)))
        assertEquals(6, Respites.availableDays(data, mon.plusWeeks(4)))
    }

    @Test fun pousioDoesNotShelterAnAreaAlreadyLeftIdle() {
        val project = Project(id = "j", name = "j", areaId = "a", colorKey = "salvia", state = ProjectState.Paused,
            dormantSpans = listOf(DaySpan(mon)), createdAt = T0, updatedAt = T0)
        val left = MerakiData(areas = listOf(area()), projects = listOf(project))
        val data = (1L..3L).fold(left) { d, w -> d.pousio(mon.plusWeeks(w), 1, id = "r$w") }
        assertEquals(true, GardenBuilder.idleWeek(data, "a", mon.plusWeeks(1)))
        assertEquals(Health.Dead, health(data, mon.plusWeeks(4)))
    }

    @Test fun aWeekWithPousioHasNoCelebration() {
        val two = base.copy(practices = base.practices + inArea("q"), entries = sessions("p", mon, mon.plusDays(6)) + sessions("q", mon, mon.plusDays(6)))
        val week = Progress.week(two, mon.plusDays(6), mon.plusDays(6))
        assertEquals(Mood.FlowerRain, Progress.mood(two, week, mon.plusDays(6)))
        assertEquals(Mood.None, Progress.mood(two.pousio(mon.plusDays(6), 1), week, mon.plusDays(6)))
    }

    @Test fun projectTasksRestAndLooseTasksToo() {
        val project = Project(id = "j", name = "j", areaId = "a", colorKey = "salvia", createdAt = T0, updatedAt = T0)
        val t = Task(id = "t", title = "t", projectId = "j", plannedDate = mon.plusDays(1), createdAt = T0, updatedAt = T0)
        val loose = t.copy(id = "l", projectId = null)
        val data = MerakiData(areas = listOf(area()), projects = listOf(project), tasks = listOf(t, loose))
        assertEquals(2, DayClose.pending(data, mon, mon.plusDays(6)).size)
        assertTrue(DayClose.pending(data.pousio(mon, 7), mon, mon.plusDays(6)).isEmpty())
        val keep = data.pousio(mon, 7, RespitePlan(keepProjects = setOf("j")))
        assertEquals(listOf("t"), DayClose.pending(keep, mon, mon.plusDays(6)).map { it.taskId })
    }

    @Test fun minimumCountsAsCareWhenDone() {
        val w = mon.plusWeeks(1)
        val data = base.copy(entries = base.entries + session("p", w.plusDays(2)) + session("p", w.plusDays(5))).pousio(w, 7, minimum("p", 2))
        val t = Progress.practice(data, data.practices[0], w, w.plusWeeks(2))!!
        assertEquals(Tally(2.0, 2.0, 2.0, 0.0), t)
        assertTrue(DayClose.pending(data, w, w.plusDays(6)).isEmpty())
        assertEquals(Health.Healthy, health(data, w.plusWeeks(1)))
        assertEquals(MinimumStatus(2, 2, w.plusDays(6)), Respites.minimumStatus(data, data.practices[0], w.plusDays(5)))
    }

    @Test fun minimumNotMetIsChargedOnceAtTheEndWithoutMakeUp() {
        val w = mon.plusWeeks(1)
        val data = base.pousio(w, 7, minimum("p", 2))
        assertTrue(DayClose.pending(data, w, w.plusDays(5)).isEmpty())      // nada dia a dia
        val end = DayClose.pending(data, w, w.plusDays(6))
        assertEquals(2, end.size); assertTrue(end.all { it.closed && it.day == w.plusDays(6) })
        assertEquals(Health.Sick, health(data, w.plusWeeks(1)))
        // sem pedir a falta, a reposição não aparece
        val missed = data.copy(misses = listOf(miss("m", w.plusDays(2), "p")))
        assertFalse(MakeUp.applies(missed, missed.misses[0]))
    }

    @Test fun endingEarlyNeverChargesTheMinimum() {
        val w = mon.plusWeeks(1)
        val full = base.copy(entries = base.entries + session("p", w.plusDays(1))).pousio(w, 7, minimum("p", 3))
        val data = full.copy(respites = full.respites.map { it.copy(endedOn = w.plusDays(2)) })
        // o que foi feito no pousio (1) mais os quatro dias depois dele, já sem nada feito
        assertEquals(Tally(5.0, 1.0, 5.0, 4.0), Progress.practice(data, data.practices[0], w, w.plusWeeks(1)))
        assertTrue(DayClose.pending(data, w, w.plusDays(2)).isEmpty())
        // de quinta em diante, volta o ritmo normal
        assertEquals(4, DayClose.pending(data, w.plusDays(3), w.plusDays(6)).size)
    }

    @Test fun minimumIsNeverAboveTheNormalRhythm() {
        val weekly = practice("p", Rhythm(RhythmKind.TimesPerWeek, 1))
        assertEquals(1, Respites.minimumTarget(weekly, 3, 7))
        assertEquals(2, Respites.minimumTarget(practice("q", daily), 2, 7))
        assertEquals(1, Respites.minimumTarget(practice("q", daily), 3, 1))
    }

    @Test fun budgetIsSevenDaysInAnyFourWeeks() {
        val today = mon
        assertEquals(7, Respites.availableDays(base, today))
        val used = base.pousio(today, 3)
        assertEquals(4, Respites.availableDays(used, today.plusDays(3)))
        assertEquals(4, Respites.availableDays(used, today.plusDays(20)))
        assertEquals(7, Respites.availableDays(used, today.plusDays(28 + 3)))
        val full = base.pousio(today, 7)
        assertEquals(0, Respites.availableDays(full, today.plusDays(7)))
        assertEquals(0, Respites.availableDays(full, today.plusDays(21)))
        assertEquals(today.plusDays(28), Respites.nextAvailable(full, today.plusDays(7)))
    }

    @Test fun onlyOneAtATimeAndNeverInThePast() {
        val data = base.pousio(mon, 3)
        assertFalse(Respites.canStart(data, mon.plusDays(1), mon.plusDays(5), 2))       // há um em curso
        assertTrue(Respites.canStart(data, mon.plusDays(3), mon.plusDays(3), 4))
        assertFalse(Respites.canStart(data, mon.plusDays(3), mon.plusDays(3), 5))       // passaria de 7
        assertFalse(Respites.canStart(base, mon, mon.minusDays(1), 2))
        assertFalse(Respites.canStart(base, mon, mon.plusDays(20), 2))
    }

    @Test fun anIdleAreaRestingDoesNotDieAndDoesNotHeal() {
        // nada ativo na área: sem pousio pioraria; a semana de pousio é neutra
        val project = Project(id = "j", name = "j", areaId = "a", colorKey = "salvia", state = ProjectState.Active,
            createdAt = T0, updatedAt = T0)
        val data = MerakiData(areas = listOf(area()), projects = listOf(project), practices = listOf(inArea("p").copy(projectId = "j")),
            entries = sessions("p", mon, mon.plusDays(6))).pousio(mon.plusWeeks(1), 7)
        assertNull(GardenBuilder.idleWeek(data, "a", mon.plusWeeks(1)))
        assertEquals(Health.Healthy, health(data, mon.plusWeeks(2)))
    }

    @Test fun pastDaysStayProtectedForever() {
        val data = base.pousio(mon.plusWeeks(1), 7)
        val muchLater = mon.plusWeeks(30)
        assertNull(Progress.practice(data, data.practices[0], mon.plusWeeks(1), muchLater))
    }
}
