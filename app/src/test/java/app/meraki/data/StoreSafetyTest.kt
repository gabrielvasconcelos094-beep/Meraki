package app.meraki.data

import app.meraki.core.model.MerakiData
import app.meraki.ui.SampleData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Duration
import java.time.Instant

/** O que acontece quando o disco falha ou o arquivo se estraga: nada se perde em silêncio (D-061). */
@RunWith(RobolectricTestRunner::class)
class StoreSafetyTest {
    @get:Rule val folder = TemporaryFolder()
    private var now: Instant = SampleData.now
    private fun store(dir: File) = MerakiStore(dir, now = { now }, zone = { SampleData.zone })
    private fun main(dir: File) = File(dir, "meraki.json")

    @Test fun aTruncatedFileComesBackFromTheNewestCopyAndSaysSo() {
        val dir = folder.newFolder()
        val s = store(dir)
        s.save(SampleData.data)
        now += Duration.ofHours(2)
        val later = SampleData.data.copy(tags = emptyList())
        s.save(later)                                  // guarda antes a versão anterior
        val text = main(dir).readText()
        main(dir).writeText(text.take(text.length / 2))

        val again = store(dir)
        assertEquals(SampleData.data, again.load())
        assertTrue(again.notice() is LoadNotice.Recovered)
        val aside = dir.listFiles()!!.single { it.name.startsWith("meraki-ilegivel-") }
        assertEquals(text.take(text.length / 2), aside.readText())
        // recuperado já está gravado, e o aviso fica até ser lido, mesmo reabrindo o app
        assertEquals(SampleData.data, store(dir).load())
        assertNotNull(store(dir).notice())
        again.dismissNotice()
        assertNull(store(dir).notice())
    }

    /** O Android encerrou o app depois de pôr o arquivo estragado de lado e antes de gravar o recuperado. */
    @Test fun aRecoveryCutShortIsTakenUpAgain() {
        val dir = folder.newFolder()
        val s = store(dir)
        s.save(SampleData.data)
        now += Duration.ofHours(2)
        s.save(SampleData.data.copy(tags = emptyList()))
        assertTrue(main(dir).renameTo(File(dir, "meraki-ilegivel-1.json")))

        val again = store(dir)
        assertEquals(SampleData.data, again.load())
        assertTrue(again.notice() is LoadNotice.Recovered)
        assertTrue(main(dir).exists())
        // a primeira abertura de todas continua vazia e sem aviso
        val fresh = store(folder.newFolder())
        assertEquals(MerakiData(), fresh.load())
        assertNull(fresh.notice())
    }

    @Test fun aValueThisVersionDoesNotKnowIsNotOverwritten() {
        val dir = folder.newFolder()
        store(dir).save(SampleData.data)
        main(dir).writeText(main(dir).readText().replace("\"Illustrated\"", "\"Holografico\"").replace("\"Organic\"", "\"Holografico\"").replace("\"Pixel\"", "\"Holografico\""))
        assertTrue("Holografico" in main(dir).readText())
        val s = store(dir)
        assertEquals(MerakiData(), s.load())
        assertEquals(LoadNotice.Lost, s.notice())
        s.save(MerakiData())
        assertTrue("Holografico" in dir.listFiles()!!.single { it.name.startsWith("meraki-ilegivel-") }.readText())
    }

    @Test fun aBrokenCopyIsSkipped() {
        val dir = folder.newFolder()
        val s = store(dir)
        s.save(SampleData.data); now += Duration.ofDays(1); s.save(SampleData.data)
        now += Duration.ofHours(3); s.save(SampleData.data)
        s.localCopies().first().file.writeText("{")
        main(dir).writeText("")
        assertEquals(SampleData.data, store(dir).load())
    }

    @Test fun keepsSevenDaysAndTheLatest() {
        val dir = folder.newFolder()
        val s = store(dir)
        repeat(12) { s.save(SampleData.data); now += Duration.ofDays(1) }
        assertEquals(MerakiStore.DAILY_COPIES + 1, s.localCopies().size)
        assertEquals(s.localCopies(), s.localCopies().sortedByDescending { it.at })
        repeat(6) { s.snapshot(SampleData.data, "antes-da-restauracao-$it.json") }
        assertEquals(MerakiStore.SNAPSHOTS, dir.listFiles()!!.count { it.name.startsWith("antes-da-restauracao-") })
        assertTrue(dir.walk().none { it.name.endsWith(".parte") })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun aFailedSaveIsRetriedWithTheNewestVersion() = runTest {
        val dir = folder.newFolder()
        // um diretório no lugar do arquivo provisório faz a escrita falhar, como um disco cheio
        val blocker = File(dir, "meraki.json.new").apply { mkdirs(); File(this, "x").writeText("x") }
        val repo = MerakiRepository(store(dir), backgroundScope, clock = { now }, zone = { SampleData.zone }, io = StandardTestDispatcher(testScheduler))
        repo.saveArea(null, "Uma", "rosa")
        advanceTimeBy(10)
        assertTrue(repo.saveFailed.value)
        repo.saveArea(null, "Duas", "rosa")
        blocker.deleteRecursively()
        advanceTimeBy(5_000)
        assertFalse(repo.saveFailed.value)
        assertEquals(listOf("Uma", "Duas"), store(dir).load().liveAreas.map { it.name })
        // e a gravação continua viva
        repo.saveArea(null, "Três", "rosa")
        advanceTimeBy(10)
        assertEquals(3, store(dir).load().liveAreas.size)
    }

    @Test fun aNewerBackupSaysItIsNewerEvenWithUnknownValues() {
        val text = Backup.export(SampleData.data.copy(schemaVersion = MerakiData.SCHEMA_VERSION + 1), "9.0", now).replace(Regex("\"style\": \"\\w+\""), "\"style\": \"Holografico\"")
        assertEquals(BackupResult.NewerVersion, Backup.parse(text))
        assertEquals(BackupResult.NotABackup, Backup.parse("{}"))
    }

    @Test fun everyDeletionCanBeUndoneUntilSomethingElseChanges() {
        val repo = MerakiRepository(store(folder.newFolder()), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined), clock = { now }, zone = { SampleData.zone }, io = kotlinx.coroutines.Dispatchers.Unconfined)
        repo.replaceAll(SampleData.data)
        val d = repo.data.value
        listOf<() -> Unit>(
            { repo.deleteArea(d.liveAreas.first().id) }, { repo.deleteProject(d.liveProjects.first().id) }, { repo.deleteTask(d.liveTasks.first().id) },
            { repo.deletePractice(d.livePractices.first().id) }, { repo.deleteEntry(d.liveEntries.first().id) },
        ).forEach { delete ->
            delete()
            assertNotEquals(d, repo.data.value)
            assertTrue(repo.undoDelete())
            assertEquals(d, repo.data.value)
        }
        repo.deleteTask(d.liveTasks.first().id)
        repo.saveArea(null, "Outra", "rosa")
        assertNull(repo.undo.value)
        assertFalse(repo.undoDelete())
    }
}
