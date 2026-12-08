package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class GardenTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val daily = Rhythm(RhythmKind.Daily)

    private fun inArea(id: String) = practice(id, daily).copy(areaId = "a")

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

    @Test fun missNotMadeUpMakesThePlantSickThenDead() {
        // Reposição aos sábados. Falta na terça 3/11; primeira reposição no sábado 7/11.
        val data = MerakiData(areas = listOf(area()), practices = listOf(inArea("p")), misses = listOf(miss("m", monday.plusDays(1), practiceId = "p")))
        fun health(day: LocalDate) = GardenBuilder.build(data, day).plants.single().health
        assertEquals(Health.Thirsty, health(monday.plusDays(5))) // sábado: ainda dá para repor, mas já tem sede
        assertEquals(Health.Dead, health(monday.plusDays(20))) // três sábados perdidos e só uma coisa na área
        assertEquals(1, MakeUp.strikes(data.misses.single(), data.settings, monday.plusDays(6)))
        assertEquals(2, MakeUp.strikes(data.misses.single(), data.settings, monday.plusDays(13)))
        assertEquals(3, MakeUp.strikes(data.misses.single(), data.settings, monday.plusDays(20)))
    }

    @Test fun oneFailingThingAmongThreeOnlyMakesThePlantSick() {
        val data = MerakiData(
            areas = listOf(area()),
            practices = listOf(inArea("p1"), inArea("p2"), inArea("p3")),
            misses = listOf(miss("m", monday.plusDays(1), practiceId = "p1")),
        )
        assertEquals(Health.Sick, GardenBuilder.build(data, monday.plusDays(30)).plants.single().health)
    }

    @Test fun madeUpMissHealsThePlant() {
        val m = miss("m", monday.plusDays(1), practiceId = "p").copy(resolvedOn = monday.plusDays(12))
        val data = MerakiData(areas = listOf(area()), practices = listOf(inArea("p")), misses = listOf(m))
        assertEquals(Health.Healthy, GardenBuilder.build(data, monday.plusDays(28)).plants.single().health) // segunda: nada da semana ficou para trás
    }

    @Test fun replantedPlantIgnoresOldMisses() {
        val data = MerakiData(areas = listOf(area(planted = monday.plusDays(25))), practices = listOf(inArea("p")), misses = listOf(miss("m", monday.plusDays(1), practiceId = "p")))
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

    @Test fun aWeeklyPracticeThatCanStillBeMetIsNotThirsty() {
        val p = practice("p", Rhythm(RhythmKind.TimesPerWeek, 3)).copy(areaId = "a")
        val data = MerakiData(areas = listOf(area()), practices = listOf(p))
        // terça, sem sessão: ainda cabem 3 sessões em 6 dias
        assertEquals(Health.Healthy, GardenBuilder.build(data, monday.plusDays(1)).plants.single().health)
        // sábado, sem sessão: só restam 2 dias para 3 sessões
        assertEquals(Health.Thirsty, GardenBuilder.build(data, monday.plusDays(5)).plants.single().health)
    }
}
