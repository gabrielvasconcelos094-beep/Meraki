package app.meraki.data

import app.meraki.core.model.EntryKind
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
}
