package app.meraki.core.model

import kotlin.test.*

class CareTest {
    @Test fun healthyPlantGetsAllActsInOrderAndTheyCoverTheSession() {
        val acts = (0 until 100).map { Care.step(it / 100f, Health.Healthy).act }.distinct()
        assertEquals(listOf(CareAct.Light, CareAct.Water, CareAct.Soil, CareAct.Leaves, CareAct.Breeze), acts)
        assertEquals(CareAct.Breeze, Care.step(1f, Health.Healthy).act)
        assertEquals(CareAct.Light, Care.step(0f, Health.Healthy).act)
    }

    @Test fun thirstyStartsWithWaterAndSickWithLeaves() {
        assertEquals(CareAct.Water, Care.step(0f, Health.Thirsty).act)
        assertEquals(CareAct.Leaves, Care.step(0f, Health.Sick).act)
        assertEquals(CareAct.Leaves, Care.step(0f, Health.VerySick).act)
    }

    @Test fun deadPlantIsNeverWateredOrPruned() {
        val acts = (0..100).map { Care.step(it / 100f, Health.Dead).act }.toSet()
        assertEquals(setOf(CareAct.Light, CareAct.Breeze), acts)
    }

    @Test fun noPlantMeansOnlyRest() {
        assertEquals(setOf(CareAct.Rest), (0..10).map { Care.step(it / 10f, null).act }.toSet())
    }

    @Test fun fractionStaysInRangeAndProgressIsClamped() {
        for (h in listOf(null) + Health.entries) for (i in -5..110) {
            val s = Care.step(i / 100f, h)
            assertTrue(s.fraction in 0f..1f); assertTrue(s.index in 0 until s.count)
        }
        assertEquals(Care.step(1f, Health.Healthy), Care.step(7f, Health.Healthy))
    }
}
