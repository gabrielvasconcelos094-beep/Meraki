package app.meraki.data

import app.meraki.core.model.EntryKind
import app.meraki.ui.editors.fromForm
import app.meraki.ui.SampleData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class RepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun repo(dir: File) = MerakiRepository(MerakiStore(dir), CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)

    @Test fun backupRoundTripKeepsEverything() {
        val text = Backup.export(SampleData.data, "0.1.0", SampleData.now)
        val result = Backup.parse(text) as BackupResult.Ok
        assertEquals(SampleData.data, result.backup.data)
    }

    @Test fun restoreReplacesAllAndSurvivesRestart() {
        val dir = folder.newFolder()
        val r = repo(dir)
        r.saveArea(null, "Antiga", "rosa")
        r.replaceAll(SampleData.data)
        assertEquals(SampleData.data, repo(dir).data.value)
        assertTrue(dir.listFiles()!!.any { it.name.startsWith("antes-da-restauracao") })
    }

    @Test fun garbageIsNotABackup() {
        assertEquals(BackupResult.NotABackup, Backup.parse("{\"hello\": 1}"))
        assertEquals(BackupResult.NotABackup, Backup.parse("não é json"))
    }

    @Test fun completingATaskWritesAnEntryAndUndoingRemovesIt() {
        val r = repo(folder.newFolder())
        r.saveTask(null) { it.copy(title = "Ler artigo") }
        val id = r.data.value.liveTasks.single().id
        r.toggleTask(id)
        assertEquals(SampleData.today, r.data.value.liveTasks.single().doneDay)
        assertEquals(EntryKind.Task, r.data.value.liveEntries.single().kind)
        r.toggleTask(id)
        assertNull(r.data.value.liveTasks.single().doneAt)
        assertTrue(r.data.value.liveEntries.isEmpty())
    }

    @Test fun practiceSessionTogglesPerDay() {
        val r = repo(folder.newFolder())
        r.savePractice(null) { it.copy(title = "Piano") }
        val id = r.data.value.livePractices.single().id
        r.togglePracticeOn(id, SampleData.today)
        r.togglePracticeOn(id, SampleData.today.minusDays(1))
        assertEquals(2, r.data.value.liveEntries.size)
        r.togglePracticeOn(id, SampleData.today)
        assertEquals(listOf(SampleData.today.minusDays(1)), r.data.value.liveEntries.map { it.day })
    }

    @Test fun deletingAnAreaKeepsItsProjects() {
        val r = repo(folder.newFolder())
        r.saveArea(null, "Estudos", "lavanda")
        val areaId = r.data.value.liveAreas.single().id
        r.saveProject(null) { it.copy(name = "TCC", areaId = areaId) }
        r.deleteArea(areaId)
        assertEquals(null, r.data.value.liveProjects.single().areaId)
    }

    @Test fun corruptFileIsKeptAside() {
        val dir = folder.newFolder()
        File(dir, "meraki.json").writeText("{quebrado")
        assertTrue(repo(dir).data.value.areas.isEmpty())
        assertTrue(dir.listFiles()!!.any { it.name.startsWith("meraki-ilegivel") })
    }

    @Test fun editingKeepsTimesAbbreviationsAndSlots() {
        val r = repo(folder.newFolder())
        r.saveTask(null) { it.fromForm(form(title = "Reunião", start = 9 * 60, minutes = 30)) }
        val task = r.data.value.liveTasks.single()
        assertEquals(9 * 60, task.startMinute)
        assertEquals(30, task.durationMinutes)
        r.saveTask(task) { it.fromForm(form(title = "Reunião longa", start = 10 * 60, minutes = 90)) }
        assertEquals(10 * 60, r.data.value.liveTasks.single().startMinute)
        val slots = listOf(app.meraki.core.model.Slot(1, 19 * 60, 60))
        r.savePractice(null) { it.fromForm(it.copy(title = "Inglês", abbr = "ENG", slots = slots, areaId = "a")) }
        val p = r.data.value.livePractices.single()
        assertEquals("ENG", p.abbr); assertEquals(slots, p.slots); assertEquals("a", p.areaId)
    }

    @Test fun undoingAMakeUpReopensTheMiss() {
        val r = repo(folder.newFolder())
        r.savePractice(null) { it.copy(title = "Piano", startDate = SampleData.today.minusWeeks(1)) }
        val pid = r.data.value.livePractices.single().id
        val missed = SampleData.today.minusDays(3)
        r.cyclePracticeDay(pid, missed) // feito
        r.cyclePracticeDay(pid, missed) // não feito
        val missId = r.data.value.openMisses.single().id
        val entryId = r.resolveMiss(missId)!!
        assertTrue(r.data.value.openMisses.isEmpty())
        // Apagar o registro da reposição devolve a falta.
        r.deleteEntry(entryId)
        assertEquals(missId, r.data.value.openMisses.single().id)
        // Na grade, desfazer a reposição também devolve a mesma falta (não cria outra).
        r.resolveMiss(missId)
        r.cyclePracticeDay(pid, missed)
        assertEquals(listOf(missId), r.data.value.openMisses.map { it.id })
    }

    @Test fun noSessionOnAFutureDay() {
        val r = repo(folder.newFolder())
        r.savePractice(null) { it.copy(title = "Piano") }
        val pid = r.data.value.livePractices.single().id
        assertNull(r.togglePracticeOn(pid, SampleData.today.plusDays(1)))
        assertTrue(r.data.value.liveEntries.isEmpty())
    }

    private fun form(title: String, start: Int?, minutes: Int) = app.meraki.core.model.Task(
        id = "", title = title, plannedDate = SampleData.today, startMinute = start, durationMinutes = minutes,
        createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH,
    )
}
