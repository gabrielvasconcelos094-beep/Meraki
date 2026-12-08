package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Os oito cenários da auditoria de 0.5 (docs/auditoria-0.5.md). Semana de 2 a 8/11/2026
 * (segunda a domingo). Cada compromisso pesa igual no plano; "em aberto" não é cobrado.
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

    @Test fun scenario1_severalPracticesOnlyOneKept() {
        val ps = listOf(times("a", 3), times("b", 4), times("c", 2), times("d", 3))
        val data = MerakiData(practices = ps, entries = listOf(session("a", day(0)), session("a", day(1)), session("a", day(2))))
        // quinta: a fez 3 de 3; as outras ainda cabem nos dias que restam
        val thu = Progress.week(data, mon, day(3)).plan!!
        assertEquals(25, thu.donePercent)
        assertEquals(0, thu.lostPercent)
        assertEquals(75, thu.openPercent)
        // semana encerrada: 25 % feito, 75 % perdido (antes: o número subia porque o não feito sumia)
        val end = Progress.week(data, mon, day(7)).plan!!
        assertEquals(25, end.donePercent)
        assertEquals(75, end.lostPercent)
    }

    @Test fun scenario2_exactlyTheFrequency() {
        val data = MerakiData(practices = listOf(times("a", 4)), entries = listOf(0, 2, 4, 5).map { session("a", day(it)) })
        val s = Progress.week(data, mon, day(6)).plan!!
        assertEquals(100, s.donePercent)
        assertEquals(Tally(4.0, 4.0, 0.0), Progress.practice(data, data.practices[0], mon, day(6)))
    }

    @Test fun scenario3_someActivitiesWithoutRecord() {
        val tasks = listOf(task("t1", day(0), done = day(0)), task("t2", day(1)), task("t3", day(2), done = day(2)), task("t4", day(3)), task("t5", day(5)))
        val s = Progress.week(MerakiData(tasks = tasks), mon, day(4)).tasks!! // sexta
        assertEquals(40, s.donePercent) // 2 de 5 feitas
        assertEquals(40, s.lostPercent) // terça e quinta passaram
        assertEquals(20, s.openPercent) // a de sábado ainda pode
    }

    @Test fun scenario4_neutralDays() {
        // 3× por semana: dia neutro não muda a meta, mas tira o dia dos disponíveis
        val p = times("a", 3)
        val data = MerakiData(practices = listOf(p), entries = listOf(session("a", day(2)), session("a", day(3))), skips = listOf(skip("a", day(0)), skip("a", day(1))))
        assertEquals(Tally(3.0, 2.0, 0.0), Progress.practice(data, p, mon, day(4)))
        // dias marcados (seg, qua, sex): segunda neutra sai do previsto
        val q = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)))
        val d2 = MerakiData(practices = listOf(q), entries = listOf(session("q", day(2))), skips = listOf(skip("q", day(0))))
        assertEquals(Tally(2.0, 1.0, 0.0), Progress.practice(d2, q, mon, day(3)))
    }

    @Test fun scenario5_monthlyGoalAchievedButNotAllActivities() {
        val (start, end) = Goal.range(GoalPeriod.Month, day(0))
        val goal = Goal(id = "g", kind = GoalKind.Quantitative, text = "Ler 2 livros", target = 2, current = 2, achievedOn = day(20), period = GoalPeriod.Month, start = start, end = end)
        assertEquals(GoalStatus.Achieved, goal.status(day(40)))
        val tasks = listOf(task("t1", day(0), done = day(0)), task("t2", day(1)))
        // a meta foi alcançada; o plano da semana continua contando o que não foi feito
        assertEquals(50, Progress.week(MerakiData(tasks = tasks), mon, day(7)).plan!!.donePercent)
    }

    @Test fun scenario6_constantButGoalNotReached() {
        val p = times("a", 3)
        val data = MerakiData(practices = listOf(p), entries = listOf(0, 2, 4).map { session("a", day(it)) })
        assertEquals(100, Progress.week(data, mon, day(6)).practices!!.donePercent)
        val (start, end) = Goal.range(GoalPeriod.Month, day(0))
        val goal = Goal(id = "g", kind = GoalKind.Quantitative, target = 10, current = 3, period = GoalPeriod.Month, start = start, end = end)
        assertEquals(0.3, goal.progress!!, 1e-9)
        assertEquals(GoalStatus.InProgress, goal.status(day(6)))
        assertEquals(GoalStatus.NotAchieved, goal.status(end!!.plusDays(1))) // o mês acabou
        val custom = goal.copy(period = GoalPeriod.Custom)
        assertEquals(GoalStatus.Late, custom.status(end.plusDays(1))) // datas escolhidas: fica atrasada
    }

    @Test fun scenario7_manyItemsInOneAreaFewInAnother() {
        val areas = listOf(area("a"), area("b"))
        val projects = listOf(
            Project(id = "pa", name = "pa", areaId = "a", colorKey = "salvia", createdAt = T0, updatedAt = T0),
            Project(id = "pb", name = "pb", areaId = "b", colorKey = "rosa", createdAt = T0, updatedAt = T0),
        )
        val tasks = (0 until 6).map { task("a$it", day(it % 5), done = if (it < 3) day(it % 5) else null, projectId = "pa") } +
            task("b0", day(1), done = day(1), projectId = "pb")
        val w = Progress.week(MerakiData(areas = areas, projects = projects, tasks = tasks), mon, day(7))
        assertEquals(50, w.byArea["a"]!!.donePercent)
        assertEquals(100, w.byArea["b"]!!.donePercent)
        assertEquals(57, w.plan!!.donePercent) // 4 de 7 compromissos: cada um pesa igual
    }

    @Test fun scenario8_practiceStartsMidWeek() {
        // 4× por semana começando na quinta: 4 dias ativos → meta de 2 (4 × 4 / 7 = 2,3)
        val p = times("a", 4, start = day(3))
        val data = MerakiData(practices = listOf(p), entries = listOf(session("a", day(3)), session("a", day(5))))
        assertEquals(Tally(2.0, 2.0, 0.0), Progress.practice(data, p, mon, day(6)))
        // começa no domingo: 4 × 1 / 7 < 1 → nada previsto nesta semana (sem número)
        assertNull(Progress.practice(MerakiData(practices = listOf(times("b", 4, start = day(6)))), times("b", 4, start = day(6)), mon, day(6)))
        // dias marcados (seg, qua, sex) começando na quarta: só quarta e sexta contam
        val q = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5)), start = day(2))
        assertEquals(Tally(2.0, 0.0, 0.0), Progress.practice(MerakiData(practices = listOf(q)), q, mon, day(2)))
    }

    @Test fun nothingPlannedShowsNoNumber() {
        assertNull(Progress.week(MerakiData(), mon, day(2)).plan)
    }

    @Test fun weeklyPracticeIsLostOnlyWhenItNoLongerFits() {
        val p = times("a", 3)
        val data = MerakiData(practices = listOf(p))
        assertEquals(0.0, Progress.practice(data, p, mon, day(4))!!.lost) // sexta: sex, sáb, dom
        assertEquals(1.0, Progress.practice(data, p, mon, day(5))!!.lost) // sábado: só 2 dias
        assertEquals(3.0, Progress.practice(data, p, mon, day(7))!!.lost) // semana encerrada
    }

    @Test fun undatedTaskDoneIsExtraNotPlan() {
        val w = Progress.week(MerakiData(tasks = listOf(task("t", null, done = day(1)))), mon, day(3))
        assertNull(w.plan)
        assertEquals(1, w.extraTasks)
    }
}
