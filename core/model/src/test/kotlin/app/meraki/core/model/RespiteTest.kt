package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pousio (D-055): uma ou duas semanas em que tudo é opcional e nada adoece; limites; os períodos antigos (D-053) não mudam. */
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

    /** Um pousio como os gravados até a 0.9.12: só o que está na foto descansa e a rega mínima é cobrada. */
    private fun MerakiData.oldPousio(from: LocalDate, days: Int, items: List<RespiteItem>) =
        copy(respites = respites + Respite("old", from, from.plusDays(days - 1L), practices = items, createdAt = T0, updatedAt = T0))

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
        val data = base.pousio(mon.plusWeeks(1).plusDays(3), 7)     // quinta a quarta
        val week = mon.plusWeeks(1)
        assertEquals(3.0, Progress.practice(data, data.practices[0], week, mon.plusWeeks(3))!!.target)
        assertEquals(4.0, Progress.practice(data, data.practices[0], week.plusWeeks(1), mon.plusWeeks(4))!!.target)
        val times = MerakiData(areas = listOf(area()), practices = listOf(inArea("p", thrice))).pousio(mon.plusDays(3), 7)
        assertEquals(1, Progress.chargedWeeklyTarget(times, times.practices[0], mon))      // 3×7 → 3 dias fora: 1
        assertEquals(1, DayClose.pending(times, mon, mon.plusDays(6)).size)
    }

    @Test fun aWeekThatEndsInPousioNeverSickensEvenIfItStartedBadly() {
        val start = mon.plusWeeks(1).plusDays(3)
        val data = base.pousio(start, 14)
        // segunda a quarta ficaram sem nada, mas o pousio está ativo quando a semana fecha
        (0L..13L).forEach { assertEquals(Health.Healthy, health(data, start.plusDays(it))) }
        // a semana em que ele acaba na quarta é julgada só pelos quatro dias de fora
        val after = mon.plusWeeks(3)
        assertEquals(Health.Sick, health(data, after.plusWeeks(1)))
    }

    @Test fun whatIsDoneInPousioCountsAndWhatIsNotNeverDoes() {
        val w = mon.plusWeeks(1)
        val one = base.copy(entries = base.entries + session("p", w.plusDays(2))).pousio(w, 7)
        assertEquals(Tally(1.0, 1.0, 1.0, 0.0), Progress.practice(one, one.practices[0], w, w.plusWeeks(1)))
        assertEquals(DayMark.Done, Week.mark(one, one.practices[0], w.plusDays(2), w.plusDays(3)))
        assertTrue(DayClose.pending(one, w, w.plusDays(6)).isEmpty())
        assertEquals(Health.Healthy, health(one, w.plusWeeks(1)))
        // N× por semana: o mesmo, até a meta normal
        val five = MerakiData(areas = listOf(area()), practices = listOf(inArea("p", thrice)), entries = sessions("p", mon, mon.plusDays(4))).pousio(mon, 7)
        assertEquals(Tally(3.0, 3.0, 3.0, 0.0), Progress.practice(five, five.practices[0], mon, mon.plusWeeks(1)))
        // e a taxa do Balanço não conta o que era opcional
        assertTrue(Insights.occurrences(one, w, w.plusDays(6), w.plusWeeks(2)).isEmpty())
    }

    @Test fun aSickPlantStaysAsItIsDuringPousioAndCanRecover() {
        val sick = MerakiData(areas = listOf(area()), practices = listOf(inArea("p")))
        assertEquals(Health.VerySick, health(sick, mon.plusWeeks(2)))
        val resting = sick.pousio(mon.plusWeeks(2), 14)
        assertEquals(Health.VerySick, health(resting, mon.plusWeeks(3)))
        assertEquals(Health.VerySick, health(resting, mon.plusWeeks(4)))
        assertEquals(Health.Sick, health(resting.copy(entries = listOf(session("p", mon.plusWeeks(2)))), mon.plusWeeks(3)))
    }

    @Test fun somethingCreatedDuringPousioIsOptionalToo() {
        val data = base.pousio(mon.plusWeeks(1), 7)
        val more = data.copy(practices = data.practices + practice("new", daily, start = mon.plusWeeks(1).plusDays(1)).copy(areaId = "a"))
        assertTrue(DayClose.pending(more, mon.plusWeeks(1), mon.plusWeeks(1).plusDays(6)).isEmpty())
        assertEquals(RespiteMode.Pause, Respites.modeOf(more, "new", mon.plusWeeks(1).plusDays(2)))
    }

    @Test fun everythingStaysVisibleAsOptional() {
        val slot = inArea("s").copy(slots = listOf(Slot(1, 600, 60)))
        val task = Task(id = "t", title = "t", plannedDate = mon, createdAt = T0, updatedAt = T0)
        val data = MerakiData(areas = listOf(area()), practices = listOf(slot, inArea("free", thrice)), tasks = listOf(task))
        assertTrue(Timetable.day(data, mon).none { it.optional })
        val rest = data.pousio(mon, 7)
        assertEquals(listOf(true), Timetable.day(rest, mon).map { it.optional })
        assertEquals(setOf("t", "free"), Timetable.untimed(rest, mon, flexible = true).filter { it.optional }.map { it.title }.toSet())
    }

    @Test fun anIdleAreaIsSafeOnlyWhilePousioLasts() {
        val project = Project(id = "j", name = "j", areaId = "a", colorKey = "salvia", state = ProjectState.Paused,
            dormantSpans = listOf(DaySpan(mon)), createdAt = T0, updatedAt = T0)
        val left = MerakiData(areas = listOf(area()), projects = listOf(project))
        assertEquals(Health.Dead, health(left, mon.plusWeeks(3)))
        val data = left.pousio(mon.plusWeeks(1), 14)
        assertEquals(true, GardenBuilder.idleWeek(data, "a", mon))
        assertNull(GardenBuilder.idleWeek(data, "a", mon.plusWeeks(1)))
        assertEquals(Health.Sick, health(data, mon.plusWeeks(3)))
        assertEquals(Health.Dead, health(data, mon.plusWeeks(5)))
    }

    @Test fun aWeekWithPousioHasNoCelebration() {
        val two = base.copy(practices = base.practices + inArea("q"), entries = sessions("p", mon, mon.plusDays(6)) + sessions("q", mon, mon.plusDays(6)))
        val week = Progress.week(two, mon.plusDays(6), mon.plusDays(6))
        assertEquals(Mood.FlowerRain, Progress.mood(two, week, mon.plusDays(6)))
        assertEquals(Mood.None, Progress.mood(two.pousio(mon.plusDays(6), 7), week, mon.plusDays(6)))
    }

    @Test fun tasksAreOptionalAndRemainToBeRescheduled() {
        val project = Project(id = "j", name = "j", areaId = "a", colorKey = "salvia", createdAt = T0, updatedAt = T0)
        val t = Task(id = "t", title = "t", projectId = "j", plannedDate = mon.plusDays(1), createdAt = T0, updatedAt = T0)
        val loose = t.copy(id = "l", projectId = null)
        val data = MerakiData(areas = listOf(area()), projects = listOf(project), tasks = listOf(t, loose))
        assertEquals(2, DayClose.pending(data, mon, mon.plusDays(6)).size)
        val rest = data.pousio(mon, 7)
        assertTrue(DayClose.pending(rest, mon, mon.plusDays(6)).isEmpty())
        assertNull(Progress.task(rest, t, mon, mon.plusWeeks(1)))
        // feita, conta
        val done = t.copy(doneAt = T0, doneDay = mon.plusDays(2))
        assertEquals(Tally(1.0, 1.0, 1.0, 0.0), Progress.task(rest.copy(tasks = listOf(done)), done, mon, mon.plusWeeks(1)))
        // remarcada para depois, volta a ser cobrada
        val moved = t.copy(plannedDate = mon.plusWeeks(1))
        assertEquals(listOf("t"), DayClose.pending(rest.copy(tasks = listOf(moved)), mon.plusWeeks(1), mon.plusWeeks(1)).map { it.taskId })
    }

    @Test fun theLightRhythmIsASuggestionAndNeverACharge() {
        val w = mon.plusWeeks(1)
        val data = base.copy(entries = base.entries + session("p", w.plusDays(2))).pousio(w, 14, minimum("p", 3))
        assertEquals(MinimumStatus(1, 6, w.plusDays(13)), Respites.minimumStatus(data, data.practices[0], w.plusDays(5)))
        assertTrue(DayClose.pending(data, w, w.plusDays(13)).isEmpty())
        assertEquals(Tally(1.0, 1.0, 1.0, 0.0), Progress.practice(data, data.practices[0], w, w.plusWeeks(3)))
        assertNull(Progress.practice(data, data.practices[0], w.plusWeeks(1), w.plusWeeks(3)))
        assertEquals(Health.Healthy, health(data, w.plusWeeks(2)))
        val seven = base.pousio(w, 7, minimum("p", 7))
        assertEquals(7, Respites.minimumStatus(seven, seven.practices[0], w)!!.target)
        // uma falta marcada antes de ligar o pousio não pede reposição
        val missed = data.copy(misses = listOf(miss("m", w.plusDays(2), "p")))
        assertFalse(MakeUp.applies(missed, missed.misses[0]))
    }

    @Test fun oldPousiosKeepTheirOwnRules() {
        val w = mon.plusWeeks(1)
        val plan = listOf(RespiteItem("p", RespiteMode.Minimum, 2))
        val met = base.copy(entries = base.entries + session("p", w.plusDays(2)) + session("p", w.plusDays(5))).oldPousio(w, 7, plan)
        assertEquals(Tally(2.0, 2.0, 2.0, 0.0), Progress.practice(met, met.practices[0], w, w.plusWeeks(2)))
        val unmet = base.oldPousio(w, 7, plan)
        assertEquals(2.0, Progress.practice(unmet, unmet.practices[0], w, w.plusWeeks(2))!!.lost)
        // o que ficou "como sempre" continua cobrado naquela semana
        val kept = base.oldPousio(w, 7, emptyList())
        assertEquals(7.0, Progress.practice(kept, kept.practices[0], w, w.plusWeeks(2))!!.lost)
    }

    @Test fun endingEarlyBringsTheRulesBackOnlyForTheRemainingDays() {
        val w = mon.plusWeeks(1)
        val full = base.copy(entries = base.entries + session("p", w.plusDays(1))).pousio(w, 7, minimum("p", 3))
        val data = full.copy(respites = full.respites.map { it.copy(endedOn = w.plusDays(2)) })
        // o que foi feito no pousio (1) mais os quatro dias depois dele, já sem nada feito
        assertEquals(Tally(5.0, 1.0, 5.0, 4.0), Progress.practice(data, data.practices[0], w, w.plusWeeks(1)))
        assertTrue(DayClose.pending(data, w, w.plusDays(2)).isEmpty())
        assertEquals(4, DayClose.pending(data, w.plusDays(3), w.plusDays(6)).size)
        assertEquals(Health.Sick, health(data, w.plusWeeks(1)))
    }

    @Test fun oneWeekOnceAMonth() {
        val used = base.pousio(mon, 7)                                  // 2 a 8 de novembro
        assertEquals(LocalDate.of(2026, 12, 2), Respites.nextStart(used, 7, mon.plusDays(10)))
        assertFalse(Respites.canStart(used, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), 7))
        assertTrue(Respites.canStart(used, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), 7))
        // encerrar antes não devolve a vez do mês
        val early = used.copy(respites = used.respites.map { it.copy(endedOn = mon.plusDays(1)) })
        assertEquals(LocalDate.of(2026, 12, 2), Respites.nextStart(early, 7, mon.plusDays(3)))
    }

    @Test fun twoWeeksOnceAYear() {
        val used = base.pousio(mon, 14)
        assertEquals(LocalDate.of(2027, 11, 2), Respites.nextStart(used, 14, mon.plusWeeks(3)))
        assertEquals(LocalDate.of(2026, 12, 2), Respites.nextStart(used, 7, mon.plusWeeks(3)))
        // o de uma semana no mês não gasta o de duas do ano
        val short = base.pousio(mon, 7)
        assertTrue(Respites.canStart(short, mon.plusDays(10), mon.plusDays(10), 14))
        // só existem essas duas durações
        listOf(1, 3, 8, 13, 15).forEach { assertFalse(Respites.canStart(base, mon, mon, it)) }
    }

    @Test fun onlyOneAtATimeAndNeverInThePast() {
        val data = base.pousio(mon, 7)
        assertFalse(Respites.canStart(data, mon.plusDays(1), mon.plusDays(8), 14))      // há um em curso
        assertTrue(Respites.canStart(base, mon, mon.plusDays(14), 7))
        assertFalse(Respites.canStart(base, mon, mon.minusDays(1), 7))
        assertFalse(Respites.canStart(base, mon, mon.plusDays(20), 7))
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
