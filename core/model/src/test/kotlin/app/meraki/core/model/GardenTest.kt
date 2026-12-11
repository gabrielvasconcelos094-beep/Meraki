package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GardenTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val daily = Rhythm(RhythmKind.Daily)

    private fun inArea(id: String) = practice(id, daily).copy(areaId = "a")

    @Test fun newSpeciesDoNotChangeTheDefaultOfUnchosenPlants() {
        // Quem nunca escolheu planta continua com a mesma das 15 originais.
        listOf("a1", "area-trabalho", "xyz", "0f3c-77", "casa").forEach { id ->
            val expected = Species.entries[kotlin.math.abs(id.hashCode()) % 15]
            assertEquals(expected, Species.of("", id))
            assertTrue(Species.entries.indexOf(Species.of("", id)) < 15)
        }
        assertEquals(Species.Salgueiro, Species.of("salgueiro", "qualquer"))
        assertEquals(Species.Orquidea, Species.of("orquidea", "qualquer"))
    }

    @Test fun speciesKeysAreUniqueAndOriginalOnesKeepTheirPlace() {
        assertEquals(Species.entries.size, Species.entries.map { it.key }.toSet().size)
        assertEquals(25, Species.entries.size)
        assertEquals(Species.Laranjeira, Species.entries[14])
        assertTrue(Species.Carvalho.fruits && Species.Coqueiro.fruits)
        assertTrue(Species.Salgueiro.tree && Species.PalmeiraReal.tree && !Species.Tulipa.tree)
    }

    @Test fun constantAreaReachesPeak() {
        val entries = (0 until 42).map { session("p", monday.plusDays(it.toLong())) }
        val garden = GardenBuilder.build(MerakiData(areas = listOf(area()), practices = listOf(inArea("p")), entries = entries), monday.plusWeeks(6))
        assertEquals(PlantStage.Peak, garden.plants.single().stage)
        assertEquals(Health.Healthy, garden.plants.single().health)
    }

    @Test fun areaWithoutActivityIsASeed() {
        val garden = GardenBuilder.build(MerakiData(areas = listOf(area()), practices = listOf(inArea("p"))), monday.plusWeeks(2))
        assertEquals(PlantStage.Seed, garden.plants.single().stage)
    }

    @Test fun newPlantCannotJumpToPeak() {
        val planted = monday
        val entries = (0 until 3).map { session("p", monday.plusDays(it.toLong())) }
        val data = MerakiData(areas = listOf(area(planted = planted)), practices = listOf(inArea("p")), entries = entries)
        assertEquals(PlantStage.Young, GardenBuilder.build(data, monday.plusDays(2)).plants.single().stage)
    }

    @Test fun weeksEndingUndoneMakeThePlantSickThenDead() {
        // prática de todo dia, nenhuma sessão: cada semana encerrada soma um ponto de dívida
        val data = MerakiData(areas = listOf(area()), practices = listOf(inArea("p")))
        fun health(day: LocalDate) = GardenBuilder.build(data, day).plants.single().health
        assertEquals(Health.Thirsty, health(monday.plusDays(5))) // sábado: dias passaram, ainda é esta semana
        assertEquals(Health.Sick, health(monday.plusDays(7)))
        assertEquals(Health.VerySick, health(monday.plusDays(14)))
        assertEquals(Health.Dead, health(monday.plusDays(21)))
    }

    @Test fun wellCaredWeeksHealGradually() {
        // duas semanas ruins, depois semanas cumpridas: a dívida desce um ponto por semana
        val entries = (14 until 35).map { session("p", monday.plusDays(it.toLong())) }
        val data = MerakiData(areas = listOf(area()), practices = listOf(inArea("p")), entries = entries)
        fun health(day: LocalDate) = GardenBuilder.build(data, day).plants.single().health
        assertEquals(Health.VerySick, health(monday.plusDays(14)))
        assertEquals(Health.Sick, health(monday.plusDays(21)))
        assertEquals(Health.Healthy, health(monday.plusDays(28)))
    }

    @Test fun oneFailingThingAmongThreeOnlyMakesThePlantSick() {
        val entries = (0 until 35).flatMap { listOf(session("p2", monday.plusDays(it.toLong())), session("p3", monday.plusDays(it.toLong()))) }
        val data = MerakiData(areas = listOf(area()), practices = listOf(inArea("p1"), inArea("p2"), inArea("p3")), entries = entries)
        assertEquals(Health.Sick, GardenBuilder.build(data, monday.plusDays(28)).plants.single().health)
    }

    @Test fun madeUpMissKeepsTheWeekClean() {
        val p = practice("p", Rhythm(RhythmKind.Weekdays, days = setOf(2))).copy(areaId = "a") // só às terças
        val base = MerakiData(areas = listOf(area()), practices = listOf(p), misses = listOf(miss("m", monday.plusDays(1), practiceId = "p")))
        assertEquals(Health.Sick, GardenBuilder.build(base, monday.plusDays(7)).plants.single().health)
        val madeUp = session("p", monday.plusDays(3)).copy(makeUpFor = monday.plusDays(1))
        val data = base.copy(misses = base.misses.map { it.copy(resolvedOn = monday.plusDays(3)) }, entries = listOf(madeUp))
        assertEquals(Health.Healthy, GardenBuilder.build(data, monday.plusDays(7)).plants.single().health)
    }

    @Test fun replantedPlantIgnoresOldWeeks() {
        val data = MerakiData(areas = listOf(area(planted = monday.plusDays(25))), practices = listOf(inArea("p")))
        assertEquals(Health.Healthy, GardenBuilder.build(data, monday.plusDays(28)).plants.single().health)
    }

    @Test fun aFixedDayThatPassedMakesThePlantThirstyAndMakingItUpHeals() {
        val p = practice("p", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5))).copy(areaId = "a")
        val wednesday = monday.plusDays(2)
        val data = MerakiData(areas = listOf(area()), practices = listOf(p))
        assertEquals(Health.Thirsty, GardenBuilder.build(data, wednesday).plants.single().health)
        val madeUp = session("p", wednesday).copy(makeUpFor = monday)
        assertEquals(Health.Healthy, GardenBuilder.build(data.copy(entries = listOf(madeUp)), wednesday).plants.single().health)
    }

    @Test fun aWeeklyPracticeIsNeverThirstyBeforeTheWeekEnds() {
        val p = practice("p", Rhythm(RhythmKind.TimesPerWeek, 3)).copy(areaId = "a")
        val data = MerakiData(areas = listOf(area()), practices = listOf(p))
        assertEquals(Health.Healthy, GardenBuilder.build(data, monday.plusDays(5)).plants.single().health) // sábado
        assertEquals(Health.Healthy, GardenBuilder.build(data, monday.plusDays(6)).plants.single().health) // domingo: ainda dá
        assertEquals(Health.Sick, GardenBuilder.build(data, monday.plusDays(7)).plants.single().health) // a semana acabou sem nada
    }
}
