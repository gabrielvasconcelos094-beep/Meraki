package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Percentuais até a data de corte (D-028/D-029). Semana de 2 a 8/11/2026 (segunda a domingo).
 * Percentual = feito ÷ devido até hoje, somando ocorrências; o futuro não entra.
 */
class ProgressTest {
    private val mon = LocalDate.of(2026, 11, 2)
    private fun day(n: Int) = mon.plusDays(n.toLong())
    private fun times(id: String, n: Int, start: LocalDate = mon) = practice(id, Rhythm(RhythmKind.TimesPerWeek, n), start)
    private fun task(id: String, planned: LocalDate?, done: LocalDate? = null, projectId: String? = null) = Task(
        id = id, title = id, projectId = projectId, plannedDate = planned, doneDay = done,
        doneAt = done?.let { T0 }, createdAt = T0, updatedAt = T0,
    )
    private fun skip(practiceId: String, d: LocalDate) = Skip("s-$practiceId-$d", d, practiceId = practiceId, createdAt = T0, updatedAt = T0)
    private fun extra(practiceId: String, d: LocalDate, k: Int) = session(practiceId, d).copy(id = "$practiceId-$d-x$k")

    @Test fun tuesdayExampleFromTheAboutSheet() {
        val reading = practice("leitura", Rhythm(RhythmKind.Daily))
        val piano = practice("piano", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)))
        val run = times("corrida", 3)
        val tasks = listOf(task("seg", day(0), done = day(0)), task("ter", day(1)), task("qui", day(3)))
        val data = MerakiData(
            practices = listOf(reading, piano, run), tasks = tasks,
            entries = listOf(session("leitura", day(0)), session("piano", day(0)), session("corrida", day(0))),
        )
        val w = Progress.week(data, mon, day(1)).plan!!
        assertEquals(4.0, w.done)
        assertEquals(6.0, w.due)
        assertEquals(66, w.percent)
        // à noite, com a leitura e a atividade de terça feitas: nada do que era devido ficou para trás
        val night = data.copy(
            entries = data.entries + session("leitura", day(1)),
            tasks = data.tasks.map { if (it.id == "ter") it.copy(doneDay = day(1), doneAt = T0) else it },
        )
        assertEquals(100, Progress.week(night, mon, day(1)).plan!!.percent)
    }

    @Test fun futureDoesNotLowerThePercent() {
        // dias marcados seg/qua/sex, feita na segunda: na terça, 1 de 1 (qua e sex ainda não chegaram)
        val q = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)))
        val data = MerakiData(practices = listOf(q), entries = listOf(session("q", day(0))))
        assertEquals(Tally(3.0, 1.0, 1.0, 0.0), Progress.practice(data, q, mon, day(1)))
        assertEquals(100, Progress.week(data, mon, day(1)).plan!!.percent)
    }

    @Test fun todayCountsWholeFromTheStart() {
        val reading = practice("leitura", Rhythm(RhythmKind.Daily))
        val data = MerakiData(practices = listOf(reading))
        // segunda cedo: hoje já é devido (0 de 1), mas ainda não está perdido
        assertEquals(Tally(7.0, 0.0, 1.0, 0.0), Progress.practice(data, reading, mon, day(0)))
        // terça: segunda passou sem sessão
        assertEquals(Tally(7.0, 0.0, 2.0, 1.0), Progress.practice(data, reading, mon, day(1)))
    }

    @Test fun doneEarlyCountsOnBothSides() {
        val data = MerakiData(tasks = listOf(task("qui", day(3), done = day(1))))
        val s = Progress.week(data, mon, day(1)).plan!!
        assertEquals(1.0, s.done)
        assertEquals(1.0, s.due)
    }

    @Test fun timesPerWeekIsNeverLostEarly() {
        val p = times("a", 3)
        val empty = MerakiData(practices = listOf(p))
        // sábado sem nenhuma sessão: nada é cobrado ainda (dá para fazer as três no domingo)
        assertEquals(Tally(3.0, 0.0, 0.0, 0.0), Progress.practice(empty, p, mon, day(5)))
        // domingo: a meta inteira passa a ser devida, mas ainda não está perdida
        assertEquals(Tally(3.0, 0.0, 3.0, 0.0), Progress.practice(empty, p, mon, day(6)))
        // semana encerrada: o que faltou se perde
        assertEquals(Tally(3.0, 0.0, 3.0, 3.0), Progress.practice(empty, p, mon, day(7)))
        // três sessões no próprio domingo cumprem a meta
        val sunday = empty.copy(entries = (0 until 3).map { extra("a", day(6), it) })
        assertEquals(Tally(3.0, 3.0, 3.0, 0.0), Progress.practice(sunday, p, mon, day(6)))
        assertEquals(100, Progress.week(sunday, mon, day(6)).plan!!.percent)
    }

    @Test fun timesPerWeekDoneSoFarCountsWithoutPenalty() {
        // quarta, 1 sessão: 1 de 1 até hoje; as outras 2 ficam "por vir"
        val p = times("a", 3)
        val data = MerakiData(practices = listOf(p), entries = listOf(session("a", day(0))))
        val t = Progress.practice(data, p, mon, day(2))!!
        assertEquals(Tally(3.0, 1.0, 1.0, 0.0), t)
        assertEquals(2.0, t.ahead)
        // sessões além da meta não passam de 100 %
        val more = data.copy(entries = (0 until 5).map { extra("a", day(1), it) })
        assertEquals(3.0, Progress.practice(more, p, mon, day(2))!!.done)
    }

    @Test fun severalPracticesOnlyOneKept() {
        val ps = listOf(times("a", 3), times("b", 4), times("c", 2), times("d", 3))
        val data = MerakiData(practices = ps, entries = listOf(session("a", day(0)), session("a", day(1)), session("a", day(2))))
        // quinta: só o feito entra (as outras ainda cabem)
        assertEquals(100, Progress.week(data, mon, day(3)).plan!!.percent)
        // domingo e semana encerrada: 3 de 12
        assertEquals(25, Progress.week(data, mon, day(6)).plan!!.percent)
        val end = Progress.week(data, mon, day(7)).plan!!
        assertEquals(25, end.percent)
        assertEquals(9.0, end.lost)
    }

    @Test fun someActivitiesWithoutRecord() {
        val tasks = listOf(task("t1", day(0), done = day(0)), task("t2", day(1)), task("t3", day(2), done = day(2)), task("t4", day(3)), task("t5", day(5)))
        val s = Progress.week(MerakiData(tasks = tasks), mon, day(4)).tasks!! // sexta
        assertEquals(50, s.percent) // 2 de 4 devidas (a de sábado ainda não)
        assertEquals(2.0, s.lost)
        assertEquals(1.0, s.ahead)
    }

    @Test fun neutralDays() {
        val p = times("a", 3)
        val data = MerakiData(practices = listOf(p), entries = listOf(session("a", day(2)), session("a", day(3))), skips = listOf(skip("a", day(0)), skip("a", day(1))))
        assertEquals(Tally(3.0, 2.0, 2.0, 0.0), Progress.practice(data, p, mon, day(4)))
        // dias marcados (seg, qua, sex): segunda neutra sai do previsto
        val q = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)))
        val d2 = MerakiData(practices = listOf(q), entries = listOf(session("q", day(2))), skips = listOf(skip("q", day(0))))
        assertEquals(Tally(2.0, 1.0, 1.0, 0.0), Progress.practice(d2, q, mon, day(3)))
    }

    @Test fun monthlyGoalAchievedButNotAllActivities() {
        val (start, end) = Goal.range(GoalPeriod.Month, day(0))
        val goal = Goal(id = "g", kind = GoalKind.Quantitative, text = "Ler 2 livros", target = 2, current = 2, achievedOn = day(20), period = GoalPeriod.Month, start = start, end = end)
        assertEquals(GoalStatus.Achieved, goal.status(day(40)))
        val tasks = listOf(task("t1", day(0), done = day(0)), task("t2", day(1)))
        assertEquals(50, Progress.week(MerakiData(tasks = tasks), mon, day(7)).plan!!.percent)
    }

    @Test fun constantButGoalNotReached() {
        val p = times("a", 3)
        val data = MerakiData(practices = listOf(p), entries = listOf(0, 2, 4).map { session("a", day(it)) })
        assertEquals(100, Progress.week(data, mon, day(6)).practices!!.percent)
        val (start, end) = Goal.range(GoalPeriod.Month, day(0))
        val goal = Goal(id = "g", kind = GoalKind.Quantitative, target = 10, current = 3, period = GoalPeriod.Month, start = start, end = end)
        assertEquals(0.3, goal.progress!!, 1e-9)
        assertEquals(GoalStatus.NotAchieved, goal.status(end!!.plusDays(1)))
    }

    @Test fun areasAndProjectsAreSumsNotAverages() {
        val areas = listOf(area("a"), area("b"))
        val projects = listOf(
            Project(id = "pa", name = "pa", areaId = "a", colorKey = "salvia", createdAt = T0, updatedAt = T0),
            Project(id = "pb", name = "pb", areaId = "b", colorKey = "rosa", createdAt = T0, updatedAt = T0),
        )
        val tasks = (0 until 6).map { task("a$it", day(it % 5), done = if (it < 3) day(it % 5) else null, projectId = "pa") } +
            task("b0", day(1), done = day(1), projectId = "pb")
        val w = Progress.week(MerakiData(areas = areas, projects = projects, tasks = tasks), mon, day(7))
        assertEquals(50, w.byArea["a"]!!.percent)
        assertEquals(100, w.byArea["b"]!!.percent)
        assertEquals(50, w.byProject["pa"]!!.percent)
        assertEquals(57, w.plan!!.percent) // 4 de 7: não é a média de 50 e 100
    }

    @Test fun practiceStartsMidWeek() {
        // 4× por semana começando na quinta: 4 dias ativos → meta de 2
        val p = times("a", 4, start = day(3))
        val data = MerakiData(practices = listOf(p), entries = listOf(session("a", day(3)), session("a", day(5))))
        assertEquals(Tally(2.0, 2.0, 2.0, 0.0), Progress.practice(data, p, mon, day(6)))
        assertNull(Progress.practice(MerakiData(practices = listOf(times("b", 4, start = day(6)))), times("b", 4, start = day(6)), mon, day(6)))
        val q = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)), start = day(2))
        assertEquals(Tally(2.0, 0.0, 1.0, 0.0), Progress.practice(MerakiData(practices = listOf(q)), q, mon, day(2)))
    }

    @Test fun weekCanStartOnSunday() {
        val data = MerakiData(settings = Settings(weekStartsOn = 7), practices = listOf(times("a", 3, start = LocalDate.of(2026, 11, 1))))
        val w = Progress.week(data, day(2), day(2))
        assertEquals(LocalDate.of(2026, 11, 1), w.weekStart)
        // com a semana começando no domingo, o último dia é o sábado: lá a meta passa a ser devida
        assertEquals(3.0, Progress.practice(data, data.practices[0], w.weekStart, day(5))!!.due)
        assertEquals(0.0, Progress.practice(data, data.practices[0], w.weekStart, day(4))!!.due)
    }

    @Test fun nothingDueShowsNoNumber() {
        assertNull(Progress.week(MerakiData(), mon, day(2)).plan)
        // só uma prática N× sem sessão, no meio da semana: há plano, mas nada devido ainda
        val w = Progress.week(MerakiData(practices = listOf(times("a", 3))), mon, day(2)).plan!!
        assertNull(w.percent)
        assertEquals(3.0, w.ahead)
    }

    @Test fun undatedTaskDoneIsExtraNotPlan() {
        val w = Progress.week(MerakiData(tasks = listOf(task("t", null, done = day(1)))), mon, day(3))
        assertNull(w.plan)
        assertEquals(1, w.extraTasks)
    }

    @Test fun moodLooksAtTheWholeWeek() {
        val reading = practice("leitura", Rhythm(RhythmKind.Daily))
        val data = MerakiData(practices = listOf(reading, practice("b", Rhythm(RhythmKind.Daily))), entries = listOf(session("leitura", day(0)), session("b", day(0))))
        // segunda, tudo do dia feito: 100 % até hoje, mas a semana não está feita
        val w = Progress.week(data, mon, day(0))
        assertEquals(100, w.plan!!.percent)
        assertEquals(Mood.None, Progress.mood(w, day(0)))
    }
}
