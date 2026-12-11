package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Uso de três anos (D-048): projetos que se encerram, pausam, arquivam e voltam. O passado nunca muda
 * de nota por causa do que o item virou depois, e os números a longo prazo continuam disponíveis.
 */
class LongTermTest {
    private val mon = LocalDate.of(2026, 11, 2)           // segunda
    private val today = LocalDate.of(2026, 12, 31)

    private fun project(id: String, state: ProjectState = ProjectState.Active, spans: List<DaySpan> = emptyList()) =
        Project(id = id, name = id, areaId = "a", colorKey = "salvia", state = state, dormantSpans = spans, createdAt = T0, updatedAt = T0)

    private fun daily(id: String, projectId: String?, spans: List<DaySpan> = emptyList()) =
        practice(id, Rhythm(RhythmKind.Daily), start = mon).copy(projectId = projectId, pausedSpans = spans)

    /** Sessões todos os dias de [from] a [to]. */
    private fun sessions(pid: String, from: LocalDate, to: LocalDate) =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { session(pid, it) }.toList()

    @Test fun archivedProjectKeepsItsPastWeeks() {
        val week = mon                                      // 2–8/11, feita por inteiro
        val archivedOn = LocalDate.of(2026, 11, 20)
        val data = MerakiData(
            areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Archived, listOf(DaySpan(archivedOn)))),
            practices = listOf(daily("p", "j")),
            entries = sessions("p", mon, mon.plusDays(6)),
        )
        val t = Progress.practice(data, data.practices[0], week, today)
        assertNotNull(t, "a semana de um projeto arquivado depois continua nas estatísticas")
        assertEquals(7.0, t.done); assertEquals(7.0, t.due)
        // depois de arquivado, nada é cobrado
        assertNull(Progress.practice(data, data.practices[0], LocalDate.of(2026, 11, 23), today))
        // o Balanço por projeto também enxerga
        val s = Insights.projectSeries(data, "j", mon, 1, today)
        assertEquals(7, s[0].due)
    }

    @Test fun archivingMidWeekStopsChargingFromThatDay() {
        val archivedOn = mon.plusDays(3)                    // quinta
        val data = MerakiData(
            areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Archived, listOf(DaySpan(archivedOn)))),
            practices = listOf(daily("p", "j")),
            entries = sessions("p", mon, mon.plusDays(2)),
        )
        val t = Progress.practice(data, data.practices[0], mon, today)!!
        assertEquals(3.0, t.target); assertEquals(3.0, t.done); assertEquals(0.0, t.lost)
    }

    @Test fun pausedPeriodIsNotChargedAfterReactivation() {
        // pausado de 9 a 22/11 e reativado: as duas semanas do meio não contam como perdidas
        val span = DaySpan(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 22))
        val data = MerakiData(
            areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Active, listOf(span))),
            practices = listOf(daily("p", "j")),
            entries = sessions("p", mon, mon.plusDays(6)) + sessions("p", LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 29)),
        )
        val p = data.practices[0]
        assertNull(Progress.practice(data, p, LocalDate.of(2026, 11, 9), today))
        assertNull(Progress.practice(data, p, LocalDate.of(2026, 11, 16), today))
        assertEquals(7.0, Progress.practice(data, p, mon, today)!!.done)
        assertEquals(7.0, Progress.practice(data, p, LocalDate.of(2026, 11, 23), today)!!.due)
        assertEquals(0, DayClose.pending(data, LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 22)).size)
    }

    @Test fun pausedPracticeKeepsItsHistory() {
        val data = MerakiData(
            areas = listOf(area()),
            practices = listOf(daily("p", null, listOf(DaySpan(mon.plusDays(7))))).map { it.copy(paused = true) },
            entries = sessions("p", mon, mon.plusDays(6)),
        )
        assertEquals(7.0, Progress.practice(data, data.practices[0], mon, today)!!.done)
        assertNull(Progress.practice(data, data.practices[0], mon.plusDays(7), today))
    }

    @Test fun doneProjectKeepsOccurrencesForInsights() {
        val data = MerakiData(
            areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Done, listOf(DaySpan(mon.plusDays(14))))),
            practices = listOf(daily("p", "j")),
            entries = sessions("p", mon, mon.plusDays(13)),
        )
        val occ = Insights.occurrences(data, mon, today, today)
        assertEquals(14, occ.size)
        assertTrue(occ.all { it.achieved })
    }

    @Test fun tasksOfArchivedProjectStayInPastWeeks() {
        val due = mon.plusDays(2)
        val task = Task(id = "t", title = "t", projectId = "j", plannedDate = due, doneDay = due, doneAt = T0, createdAt = T0, updatedAt = T0)
        val data = MerakiData(
            areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Archived, listOf(DaySpan(LocalDate.of(2026, 12, 1))))),
            tasks = listOf(task),
        )
        assertEquals(1.0, Progress.task(data, task, mon, today)!!.done)
    }

    @Test fun legacyDormantProjectWithoutSpansStaysHidden() {
        // dados anteriores à migração: sem períodos, continua valendo o estado atual
        val data = MerakiData(
            areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Archived)),
            practices = listOf(daily("p", "j")),
            entries = sessions("p", mon, mon.plusDays(6)),
        )
        assertNull(Progress.practice(data, data.practices[0], mon, today))
    }

    @Test fun migrationDatesLegacyDormantItems() {
        val upd = java.time.Instant.parse("2026-11-20T15:00:00Z")
        val old = MerakiData(
            schemaVersion = 7,
            projects = listOf(project("j", ProjectState.Archived).copy(updatedAt = upd), project("k", ProjectState.Active)),
            practices = listOf(daily("p", null).copy(paused = true, updatedAt = upd)),
        )
        val up = Migrations.upgrade(old)
        assertEquals(MerakiData.SCHEMA_VERSION, up.schemaVersion)
        // sem nenhuma atividade: vale a data de criação do item (nunca inventa faltas)
        assertEquals(LocalDate.of(2026, 1, 1), up.projects.first { it.id == "j" }.dormantSpans.single().from)
        assertTrue(up.projects.first { it.id == "k" }.dormantSpans.isEmpty())
        assertEquals(mon, up.practices[0].pausedSpans.single().from)       // início da prática
        assertEquals(up, Migrations.upgrade(up))            // idempotente
    }

    /** Projeto arquivado em março e renomeado em novembro: o ano parado não vira um ano de faltas. */
    @Test fun migrationAnchorsDormancyOnLastActivityNotOnLastEdit() {
        val edited = java.time.Instant.parse("2026-11-20T15:00:00Z")
        val lastSession = mon.plusDays(10)
        val old = MerakiData(
            schemaVersion = 7, areas = listOf(area()),
            projects = listOf(project("j", ProjectState.Archived).copy(updatedAt = edited)),
            practices = listOf(daily("p", "j")),
            entries = sessions("p", mon, lastSession),
        )
        val up = Migrations.upgrade(old)
        assertEquals(DaySpan(lastSession.plusDays(1)), up.projects.single().dormantSpans.single())
        val t = Progress.practice(up, up.practices[0], LocalDate.of(2026, 11, 16), today)
        assertNull(t, "depois da última atividade não geram faltas")
        assertEquals(0, DayClose.pending(up, lastSession.plusDays(1), LocalDate.of(2026, 11, 19)).size)
    }

    /** A planta não adoece por um projeto arquivado: o que não se pode mais cumprir não gera dívida. */
    @Test fun archivedProjectDoesNotSickenTheGardenButItsHistoryStays() {
        val start = LocalDate.of(2026, 9, 7)               // segunda
        val closedOn = LocalDate.of(2026, 10, 12)
        fun build(withArchived: Boolean) = MerakiData(
            areas = listOf(area(planted = start)),
            projects = listOfNotNull(project("act"), if (withArchived) project("old", ProjectState.Archived, listOf(DaySpan(closedOn))) else null),
            practices = listOfNotNull(
                daily("good", "act").copy(startDate = start),
                if (withArchived) daily("bad", "old").copy(startDate = start) else null,
            ),
            entries = sessions("good", start, today.minusDays(1)),     // a prática viva está em dia; a arquivada nunca foi feita
        )
        val with = build(true); val without = build(false)
        val h1 = GardenBuilder.health(with, "a", today); val h2 = GardenBuilder.health(without, "a", today)
        assertEquals(h2.first, h1.first, "arquivar não deixa a planta doente")
        // mas o histórico da arquivada continua nas semanas em que ela estava ativa (a 1ª semana é anterior a closedOn)
        assertEquals(0.0, Progress.practice(with, with.practices[1], start, today)!!.done)
        assertTrue(Progress.practice(with, with.practices[1], start, today)!!.lost > 0)
    }

    /** Três anos inteiros: seis projetos entram e saem, e o jardim e o balanço continuam inteiros. */
    @Test fun threeYearsOfUseStayConsistent() {
        val start = LocalDate.of(2024, 1, 1)                // segunda
        val end = LocalDate.of(2026, 12, 27)                // domingo
        val projects = mutableListOf<Project>()
        val practices = mutableListOf<Practice>()
        val entries = mutableListOf<Entry>()
        repeat(6) { i ->
            val from = start.plusWeeks(i * 20L)
            val closedOn = from.plusWeeks(26)
            val state = if (i % 2 == 0) ProjectState.Archived else ProjectState.Done
            projects += project("j$i", state, listOf(DaySpan(closedOn)))
            practices += daily("p$i", "j$i").copy(startDate = from)
            entries += sessions("p$i", from, closedOn.minusDays(1)).filterIndexed { n, _ -> n % 4 != 0 }   // ~75% de constância
        }
        val data = MerakiData(areas = listOf(area(planted = start)), projects = projects, practices = practices, entries = entries)
        for (i in 0 until 6) {
            val from = start.plusWeeks(i * 20L)
            val first = Progress.practice(data, practices[i], from, end)!!
            assertTrue(first.due > 0, "j$i: a primeira semana continua nas estatísticas")
            val series = Insights.projectSeries(data, "j$i", from.plusWeeks(25), 26, end)
            assertTrue(series.sumOf { it.due } > 150, "j$i: as 26 semanas de vida aparecem")
            assertNull(Progress.practice(data, practices[i], from.plusWeeks(27), end), "j$i: depois de encerrado, nada é cobrado")
        }
        val occ = Insights.occurrences(data, start, end, end.plusDays(1))
        assertTrue(occ.size > 900, "ocorrências de três anos: ${occ.size}")
        // jardim: o passado distante não derruba a área; só o que está em curso conta
        assertNotNull(GardenBuilder.health(data, "a", end.plusDays(1)))
        // nenhuma conta de semana passada muda se hoje avança um ano (nada é cobrado a mais)
        val a = Progress.practice(data, practices[0], start, end)!!
        val b = Progress.practice(data, practices[0], start, end.plusYears(1))!!
        assertEquals(a.due, b.due); assertEquals(a.done, b.done)
    }

    /** Três anos de uso intenso: 12 práticas diárias, ~13 mil registros e faltas. As telas de análise não podem travar. */
    @Test fun heavyThreeYearDataStaysFast() {
        val start = LocalDate.of(2024, 1, 1)
        val end = LocalDate.of(2026, 12, 27)
        val practices = (0 until 12).map { daily("p$it", if (it < 8) "j${it % 2}" else null).copy(startDate = start) }
        val entries = practices.flatMap { p -> sessions(p.id, start, end).filterIndexed { n, _ -> n % 5 != 0 } }
        val misses = practices.flatMap { p -> generateSequence(start) { it.plusDays(5) }.takeWhile { !it.isAfter(end) }.map { miss("m-${p.id}-$it", it, p.id) }.toList() }
        val data = MerakiData(
            areas = listOf(area(planted = start)), projects = listOf(project("j0"), project("j1")),
            practices = practices, entries = entries, misses = misses,
        )
        val t0 = System.nanoTime()
        fun <T> timed(name: String, f: () -> T): T { val a = System.nanoTime(); val r = f(); println("  $name: ${(System.nanoTime() - a) / 1_000_000} ms"); return r }
        val occ = timed("occurrences") { Insights.occurrences(data, start, end, end.plusDays(1)) }
        val series = timed("projectSeries") { Insights.projectSeries(data, "j0", end.minusDays(6), 156, end.plusDays(1)) }
        val health = timed("health") { GardenBuilder.health(data, "a", end.plusDays(1)) }
        val pending = timed("dayClose") { DayClose.pending(data, start, end) }
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("três anos intensos: ${entries.size} registros, ${occ.size} ocorrências, ${series.size} semanas, ${pending.size} faltas a criar, $ms ms")
        assertTrue(occ.size > 12_000)
        assertNotNull(health)
        assertTrue(ms < 20_000, "análises de três anos levaram $ms ms")
    }
}
