package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GardenTest {
    private val monday = LocalDate.of(2026, 11, 2)

    @Test fun constantPracticeBlooms() {
        val entries = (0 until 6).flatMap { w -> (0 until 3).map { d -> session("p", monday.plusWeeks(w.toLong()).plusDays(d.toLong())) } }
        val garden = GardenBuilder.build(MerakiData(practices = listOf(practice()), entries = entries), monday.plusWeeks(6))
        assertEquals(PlantStage.FullBloom, garden.plants.single().stage)
        assertEquals(Care.Flourishing, garden.care)
    }

    @Test fun neglectedPracticeRestsInsteadOfDying() {
        val garden = GardenBuilder.build(MerakiData(practices = listOf(practice())), monday.plusWeeks(6))
        val plant = garden.plants.single()
        assertTrue(plant.resting)
        assertEquals(PlantStage.Sprout, plant.stage)
    }

    @Test fun newPracticeIsASeed() {
        val garden = GardenBuilder.build(MerakiData(practices = listOf(practice(start = monday))), monday.plusDays(1))
        assertEquals(PlantStage.Seed, garden.plants.single().stage)
    }

    @Test fun openPetalsFollowThisWeek() {
        val today = monday.plusWeeks(3).plusDays(2)
        val entries = listOf(session("p", today), session("p", today.minusDays(1)))
        val plant = GardenBuilder.build(MerakiData(practices = listOf(practice()), entries = entries), today).plants.single()
        assertEquals(3, plant.petals)
        assertEquals(2, plant.openPetals)
    }
}
