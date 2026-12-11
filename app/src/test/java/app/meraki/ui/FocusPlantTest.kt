package app.meraki.ui

import app.meraki.core.model.*
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.ui.focus.focusAreaId
import app.meraki.ui.focus.focusPlant
import org.junit.Test
import org.junit.Assert.*

/** A planta mostrada no foco é a da área da atividade (D-046), a mesma do Jardim, nunca outra. */
class FocusPlantTest {
    private val data = SampleData.data
    private val today = SampleData.today

    @Test fun everyActivePracticeShowsItsAreasPlantExactlyAsTheGardenDoes() {
        val plants = data.areaPlants(today)
        var checked = 0
        data.livePractices.filter { data.isActive(it) }.forEach { p ->
            val expectedArea = data.areaIdOf(p)
            assertEquals(expectedArea, focusAreaId(data, p.id, p.projectId))
            val shown = focusPlant(data, today, p.id, p.projectId)
            if (expectedArea == null) assertNull("${p.title}: sem área não pode ter planta", shown)
            else {
                assertEquals(p.title, plants[expectedArea], shown)
                assertEquals("o desenho é o do Jardim", plants.getValue(expectedArea).look(), shown!!.look())
                checked++
            }
        }
        assertTrue(checked > 0)
    }

    @Test fun projectsShowTheirAreasPlant() {
        data.liveProjects.filter { it.isOpen }.forEach { pr ->
            val shown = focusPlant(data, today, null, pr.id)
            if (pr.areaId == null) assertNull(shown) else assertEquals(data.areaPlants(today)[pr.areaId!!], shown)
        }
    }

    @Test fun activityWithoutAreaGetsNoPlantInsteadOfAnInventedOne() {
        val orphan = data.copy(practices = data.practices + Practice(id = "orfa", title = "Solta", projectId = null, colorKey = "salvia", rhythm = Rhythm(RhythmKind.Daily),
            startDate = today.minusWeeks(2), createdAt = data.practices.first().createdAt, updatedAt = data.practices.first().updatedAt))
        assertNull(focusAreaId(orphan, "orfa", null))
        assertNull(focusPlant(orphan, today, "orfa", null))
        assertNull(focusPlant(orphan, today, null, null))
    }

    @Test fun differentAreasShowDifferentPlants() {
        val shown = data.livePractices.mapNotNull { focusPlant(data, today, it.id, it.projectId) }.map { it.areaId }.toSet()
        assertTrue("as práticas de exemplo estão em áreas diferentes", shown.size >= 2)
    }

    @Test fun careNeverChangesWhatThePlantLooksLike() {
        // as cenas recebem plant.look() e só desenham por cima; os atos dependem só da saúde e do tempo
        val plant = data.areaPlants(today).values.first()
        val before = plant.look()
        for (i in 0..100) Care.step(i / 100f, plant.health)
        assertEquals(before, plant.look())
    }
}
