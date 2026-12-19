package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Trocar de projeto dentro da área: pausar "English File" e começar "Reading" mantém a planta viva,
 * mas uma área em que nada está ativo adoece e morre como qualquer outra (D-052).
 */
class AreaSwapTest {
    private val mon = LocalDate.of(2026, 11, 2)
    private val swapDay = mon.plusWeeks(2)                // 16/11: pausa um, começa outro

    private fun project(id: String, paused: Boolean = false, created: LocalDate? = null) = Project(
        id = id, name = id, areaId = "a", colorKey = "salvia",
        state = if (paused) ProjectState.Paused else ProjectState.Active,
        dormantSpans = if (paused) listOf(DaySpan(swapDay)) else emptyList(),
        createdAt = created?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant() ?: T0, updatedAt = T0,
    )

    private fun daily(id: String, projectId: String, start: LocalDate) =
        practice(id, Rhythm(RhythmKind.Daily), start = start).copy(projectId = projectId)

    private fun sessions(pid: String, from: LocalDate, to: LocalDate) =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { session(pid, it) }.toList()

    private fun health(data: MerakiData, day: LocalDate) = GardenBuilder.build(data, day).plants.single().health

    /** English File sem sessões por duas semanas (a planta já está muito doente) antes da troca. */
    private fun english(paused: Boolean) = listOf(project("ef", paused))
    private val englishPractice = daily("pe", "ef", mon)

    @Test fun pausingTheFailingProjectAndStartingAnotherSavesThePlant() {
        val data = MerakiData(
            areas = listOf(area()),
            projects = english(paused = true) + project("rd", created = swapDay),
            practices = listOf(englishPractice, daily("pr", "rd", swapDay)),
            entries = sessions("pr", swapDay, swapDay.plusDays(20)),
        )
        assertEquals(Health.Healthy, health(data, swapDay.plusDays(2)))
        assertEquals(Health.Healthy, health(data, swapDay.plusWeeks(1)))
        assertEquals(Health.Healthy, health(data, swapDay.plusWeeks(3)))
    }

    @Test fun withoutTheSwapTheSamePlantDies() {
        val data = MerakiData(areas = listOf(area()), projects = english(paused = false), practices = listOf(englishPractice))
        assertEquals(Health.Dead, health(data, mon.plusWeeks(3)))
    }

    @Test fun anAreaWithNothingActiveWorsensWeekByWeekAndDies() {
        // English File pausado e nada no lugar: a área fica parada e a planta piora no mesmo ritmo de uma prática abandonada
        val data = MerakiData(
            areas = listOf(area()), projects = english(paused = true), practices = listOf(englishPractice),
            entries = sessions("pe", mon, swapDay.minusDays(1)),   // até a pausa estava tudo em dia
        )
        assertEquals(Health.Healthy, health(data, swapDay.plusDays(3)))      // a primeira semana parada ainda não fechou
        assertEquals(Health.Sick, health(data, swapDay.plusWeeks(1)))
        assertEquals(Health.VerySick, health(data, swapDay.plusWeeks(2)))
        assertEquals(Health.Dead, health(data, swapDay.plusWeeks(3)))
    }

    @Test fun startingSomethingNewInAnIdleAreaHealsItAgain() {
        val data = MerakiData(
            areas = listOf(area()), projects = english(paused = true) + project("rd", created = swapDay.plusWeeks(2)),
            practices = listOf(englishPractice, daily("pr", "rd", swapDay.plusWeeks(2))),
            entries = sessions("pe", mon, swapDay.minusDays(1)) + sessions("pr", swapDay.plusWeeks(2), swapDay.plusWeeks(6)),
        )
        assertEquals(Health.VerySick, health(data, swapDay.plusWeeks(2)))     // duas semanas paradas
        assertEquals(Health.Sick, health(data, swapDay.plusWeeks(3)))         // semana bem cuidada: desce um ponto
        assertEquals(Health.Healthy, health(data, swapDay.plusWeeks(4)))
    }

    @Test fun anAreaThatNeverHadAnythingStaysHealthy() {
        assertEquals(Health.Healthy, health(MerakiData(areas = listOf(area())), mon.plusWeeks(8)))
    }
}
