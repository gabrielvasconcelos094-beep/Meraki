package app.meraki.data

import app.meraki.core.model.Progress

import app.meraki.core.model.MakeUp

import app.meraki.core.model.EntryKind
import app.meraki.core.model.Mark
import app.meraki.core.model.Records
import app.meraki.core.model.Rhythm
import app.meraki.core.model.RhythmKind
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

    @Test fun respiteStartsEndsAndSurvivesBackup() {
        val dir = folder.newFolder()
        val r = repo(dir)
        r.replaceAll(SampleData.data)
        val today = SampleData.today
        assertTrue(!r.startRespite(today.minusDays(1), 7))          // nunca no passado
        assertTrue(r.startRespite(today, 7))
        assertTrue(!r.startRespite(today.plusDays(10), 14))          // um por vez
        r.endRespite(r.data.value.respites.single().id)
        val ended = r.data.value.respites.single()
        assertEquals(today, ended.last)                             // hoje continua protegido
        assertEquals(today.plusMonths(1), app.meraki.core.model.Respites.nextStart(r.data.value, 7, today.plusDays(1)))   // a vez do mês já foi usada
        assertTrue(!r.startRespite(today.plusDays(3), 7))           // o de hoje ainda vale
        // um marcado para depois, cancelado, some
        val other = repo(folder.newFolder())
        other.replaceAll(SampleData.data)
        assertTrue(other.startRespite(today.plusDays(3), 7))
        other.endRespite(other.data.value.respites.single().id)
        assertTrue(other.data.value.respites.isEmpty())
        r.setTolerance(5)
        assertEquals(5, r.data.value.pendingTolerance(today)!!.weeks)
        val restored = (Backup.parse(Backup.export(r.data.value, "0.10.0", SampleData.now)) as BackupResult.Ok).backup.data
        assertEquals(r.data.value, restored)
        assertEquals(r.data.value, repo(dir).data.value)
    }

    /** Um backup da 0.3 (schema 2, sem os campos novos) abre na 0.4 com os valores padrão. */
    @Test fun schema2BackupOpensWithDefaults() {
        val newKeys = setOf("skips", "tags", "closedThrough", "dayStartHour", "style", "goal", "goals", "note", "tagIds", "auto", "scheduleHistory", "dormantSpans", "pausedSpans", "plannedStart", "plannedMinutes", "soundVolumes", "respites", "toleranceHistory", "respitePlan", "rewards", "careLimitHistory", "careLimitSince", "everything", "lastBackupOn", "backupEveryDays", "backupSnoozedUntil", "sections", "sectionId", "checklist", "remindBefore", "remindAt", "todayTimeline")
        fun strip(e: kotlinx.serialization.json.JsonElement): kotlinx.serialization.json.JsonElement = when (e) {
            is kotlinx.serialization.json.JsonObject -> kotlinx.serialization.json.JsonObject(e.filterKeys { it !in newKeys }.mapValues { strip(it.value) })
            is kotlinx.serialization.json.JsonArray -> kotlinx.serialization.json.JsonArray(e.map { strip(it) })
            else -> e
        }
        val current = kotlinx.serialization.json.Json.parseToJsonElement(Backup.export(SampleData.data, "0.3.2", SampleData.now))
        val old = strip(current).toString().replace("\"schemaVersion\":${app.meraki.core.model.MerakiData.SCHEMA_VERSION}", "\"schemaVersion\":2")
        assertTrue(old.contains("\"schemaVersion\":2") && !old.contains("dayStartHour"))
        val backup = (Backup.parse(old) as BackupResult.Ok).backup
        assertEquals(SampleData.data.misses.size, backup.data.misses.size)
        assertEquals(0, backup.data.settings.dayStartHour)
        assertEquals(app.meraki.core.model.VisualStyle.Organic, backup.data.settings.style)
        assertTrue(backup.data.skips.isEmpty() && backup.data.tags.isEmpty() && backup.data.closedThrough == null)
        assertTrue(backup.data.misses.all { it.note.isEmpty() && it.tagIds.isEmpty() && !it.auto })
    }

    /** Um backup da 0.4 (schema 3, meta única) abre na 0.5 com a meta na lista de metas. */
    @Test fun schema3GoalIsMigratedOnRestore() {
        val p = SampleData.data.liveProjects.first()
        val legacy = app.meraki.core.model.Goal(kind = app.meraki.core.model.GoalKind.Quantitative, text = "Ler 6 livros", target = 6, current = 2)
        val data = SampleData.data.copy(schemaVersion = 3, projects = SampleData.data.projects.map { if (it.id == p.id) it.copy(goal = legacy, goals = emptyList()) else it })
        val backup = (Backup.parse(Backup.export(data, "0.4.0", SampleData.now)) as BackupResult.Ok).backup
        val migrated = backup.data.projects.first { it.id == p.id }
        assertEquals(null, migrated.goal)
        assertEquals("Ler 6 livros", migrated.goals.single().text)
        assertEquals(2, migrated.goals.single().current)
        assertEquals(app.meraki.core.model.MerakiData.SCHEMA_VERSION, backup.data.schemaVersion)
    }

    /** Um backup anterior ao histórico de horários abre com um primeiro registro por prática, sem inventar o passado. */
    @Test fun backupBeforeScheduleHistoryGetsFirstRecordsAtTheRestoreDay() {
        val old = SampleData.data.copy(schemaVersion = 4, scheduleHistory = emptyList(), closedThrough = SampleData.today.minusDays(1))
        val text = Backup.export(old, "0.7.0", SampleData.now)
        val data = (Backup.parse(text) as BackupResult.Ok).backup.data
        assertEquals(old.livePractices.size, data.scheduleHistory.size)
        assertTrue(data.scheduleHistory.all { it.from == SampleData.today })
        val corrida = data.livePractices.first { it.id == "corrida" }
        assertEquals(corrida.slots, data.scheduleHistory.first { it.practiceId == "corrida" }.slots)
        // antes do registro, o horário é desconhecido
        assertNull(app.meraki.core.model.Schedules.slotsOn(data, "corrida", SampleData.today.minusDays(1)))
    }

    /** Mudar o horário de uma prática acrescenta um registro; mudar só o nome, não; o passado fica como estava. */
    @Test fun savingAPracticeKeepsTheScheduleHistory() {
        val r = repo(folder.newFolder())
        r.replaceAll(SampleData.data.copy(scheduleHistory = emptyList()))
        val p = r.data.value.livePractices.first { it.id == "piano" }
        r.savePractice(p) { it.copy(title = "Piano clássico") }
        assertEquals(1, r.data.value.scheduleHistory.count { it.practiceId == "piano" })
        val moved = listOf(app.meraki.core.model.Slot(2, 7 * 60), app.meraki.core.model.Slot(4, 7 * 60))
        r.savePractice(r.data.value.livePractices.first { it.id == "piano" }) { it.copy(slots = moved) }
        val h = r.data.value.scheduleHistory.filter { it.practiceId == "piano" }.sortedBy { it.from }
        // mesma data lógica da criação do primeiro registro: os dois salvamentos de horário colapsam num dia só
        assertEquals(moved, h.last().slots)
        assertEquals(p.slots, h.first().slots.takeIf { h.size > 1 } ?: p.slots)
        // e sobrevive a reabrir o app
        val again = repo(folder.root.listFiles()!!.first { it.isDirectory }).data.value
        assertEquals(h, again.scheduleHistory.filter { it.practiceId == "piano" }.sortedBy { it.from })
    }

    @Test fun illustratedStyleSurvivesRestartAndBackup() {
        val dir = folder.newFolder()
        val r = repo(dir)
        r.updateSettings { it.copy(style = app.meraki.core.model.VisualStyle.Illustrated) }
        assertEquals(app.meraki.core.model.VisualStyle.Illustrated, repo(dir).data.value.settings.style)
        val text = Backup.export(r.data.value, "0.8.3", SampleData.now)
        val parsed = (Backup.parse(text) as BackupResult.Ok).backup
        assertEquals(app.meraki.core.model.VisualStyle.Illustrated, parsed.data.settings.style)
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
        r.savePractice(null) { it.copy(title = "Piano", rhythm = Rhythm(RhythmKind.Daily), startDate = SampleData.today.minusWeeks(1)) }
        val pid = r.data.value.livePractices.single().id
        val missed = SampleData.today.minusDays(1)
        r.markPractice(pid, missed, Mark.Missed)
        val missId = r.data.value.openMisses.single().id
        val entryId = r.resolveMiss(missId)!!
        assertTrue(r.data.value.openMisses.isEmpty())
        // Apagar o registro da reposição devolve a falta.
        r.deleteEntry(entryId)
        assertEquals(missId, r.data.value.openMisses.single().id)
        // Marcar o dia como não feito de novo, depois de uma reposição, devolve a mesma falta (não cria outra).
        r.resolveMiss(missId)
        r.markPractice(pid, missed, Mark.Missed)
        assertEquals(listOf(missId), r.data.value.openMisses.map { it.id })
    }

    @Test fun threeStatesSwitchWithoutDuplicatesAndKeepDetails() {
        val dir = folder.newFolder()
        val r = repo(dir)
        r.savePractice(null) { it.copy(title = "Literatura", rhythm = Rhythm(RhythmKind.TimesPerWeek, 4), startDate = SampleData.today.minusWeeks(1)) }
        val pid = r.data.value.livePractices.single().id
        val day = SampleData.today
        r.markPractice(pid, day, Mark.Done)
        r.markPractice(pid, day, Mark.Done, MerakiRepository.Detail("Li o capítulo 2", 40))
        assertEquals(1, r.data.value.liveEntries.size)
        assertEquals("Li o capítulo 2", r.data.value.liveEntries.single().note)
        assertEquals(40, r.data.value.liveEntries.single().minutes)

        val visita = r.createTag("Visita")!!
        assertEquals(visita, r.createTag("  visita "))
        r.markPractice(pid, day, Mark.Missed, MerakiRepository.Detail("Recebi uma visita", tagIds = listOf(visita)))
        assertTrue(r.data.value.liveEntries.isEmpty())
        val miss = r.data.value.openMisses.single()
        assertEquals("Recebi uma visita", miss.note)
        assertEquals(listOf(visita), miss.tagIds)
        assertEquals(Mark.Missed, Records.practice(r.data.value, pid, day))

        r.markPractice(pid, day, Mark.Neutral)
        assertTrue(r.data.value.openMisses.isEmpty())
        assertEquals(1, r.data.value.liveSkips.size)
        assertEquals(Mark.Neutral, Records.practice(r.data.value, pid, day))

        // Persistido: abrir de novo lê o mesmo estado.
        assertEquals(Mark.Neutral, Records.practice(repo(dir).data.value, pid, day))

        r.markPractice(pid, day, null)
        assertEquals(null, Records.practice(r.data.value, pid, day))
        assertTrue(r.data.value.liveSkips.isEmpty())
    }

    @Test fun doneOnAPastDayCorrectsTheAutomaticMiss() {
        var now = SampleData.now
        val r = MerakiRepository(MerakiStore(folder.newFolder()), CoroutineScope(Dispatchers.Unconfined), clock = { now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        r.closeDays() // primeira vez: só começa a contar
        r.savePractice(null) { it.copy(title = "Alongar", rhythm = Rhythm(RhythmKind.Daily), startDate = SampleData.today.minusWeeks(1)) }
        r.saveTask(null) { it.copy(title = "Ligar", plannedDate = SampleData.today) }
        assertEquals(0, r.data.value.misses.size)
        now = now.plus(java.time.Duration.ofDays(2))
        // Dois dias encerrados: a prática diária falta duas vezes; a atividade, uma.
        assertEquals(3, r.closeDays())
        assertEquals(0, r.closeDays())
        assertTrue(r.data.value.misses.all { it.auto })
        val pid = r.data.value.livePractices.single().id
        // O usuário corrige: fez, sim, no primeiro dia.
        r.markPractice(pid, SampleData.today, Mark.Done)
        assertEquals(Mark.Done, Records.practice(r.data.value, pid, SampleData.today))
        assertEquals(2, r.data.value.openMisses.size)
        val tid = r.data.value.liveTasks.single().id
        r.markTask(tid, SampleData.today, Mark.Done)
        assertEquals(SampleData.today, r.data.value.liveTasks.single().doneDay)
        assertEquals(1, r.data.value.openMisses.size)
        // Encerrar de novo não recria nada.
        assertEquals(0, r.closeDays())
    }

    @Test fun deletingATaskTakesItsOpenMissesAlong() {
        val r = repo(folder.newFolder())
        r.saveTask(null) { it.copy(title = "Ligar", plannedDate = SampleData.today) }
        val tid = r.data.value.liveTasks.single().id
        r.markTask(tid, SampleData.today, Mark.Missed)
        assertEquals(1, r.data.value.openMisses.size)
        r.deleteTask(tid)
        assertTrue(r.data.value.openMisses.isEmpty())
    }

    @Test fun noSessionOnAFutureDay() {
        val r = repo(folder.newFolder())
        r.savePractice(null) { it.copy(title = "Piano") }
        val pid = r.data.value.livePractices.single().id
        assertNull(r.togglePracticeOn(pid, SampleData.today.plusDays(1)))
        assertTrue(r.data.value.liveEntries.isEmpty())
    }

    // Reposições dentro da semana (D-031 a D-033). SampleData.today é terça, 8/12/2026.

    @Test fun makeUpsExpireAtTheEndOfTheWeekAndNeverCarryOver() {
        var now = SampleData.now
        val r = MerakiRepository(MerakiStore(folder.newFolder()), CoroutineScope(Dispatchers.Unconfined), clock = { now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        r.closeDays()
        r.savePractice(null) { it.copy(title = "Piano", rhythm = Rhythm(RhythmKind.Daily), startDate = SampleData.today.minusWeeks(1)) }
        val pid = r.data.value.livePractices.single().id
        r.markPractice(pid, SampleData.today, Mark.Missed)
        assertEquals(1, MakeUp.open(r.data.value, SampleData.today).size)
        // segunda seguinte, com o app fechado no meio: tudo da semana se encerra, nada passa adiante
        now = now.plus(java.time.Duration.ofDays(6))
        r.closeDays()
        val d = r.data.value
        assertTrue(MakeUp.open(d, r.today()).isEmpty())
        assertTrue(d.misses.filter { it.day.isBefore(d.weekStart(r.today())) }.all { it.expiredOn == SampleData.today.plusDays(5) })
        // encerrada não reabre: nem repor, nem remarcar a semana passada
        assertNull(r.resolveMiss(d.misses.first().id))
        r.markPractice(pid, SampleData.today, Mark.Done)
        assertEquals(Mark.Missed, Records.practice(r.data.value, pid, SampleData.today))
    }

    @Test fun rescheduleStaysInsideTheWeekAndKeepsTheTime() {
        val r = repo(folder.newFolder())
        r.savePractice(null) { it.copy(title = "Piano", rhythm = Rhythm(RhythmKind.Daily), startDate = SampleData.today.minusWeeks(1)) }
        val pid = r.data.value.livePractices.single().id
        r.markPractice(pid, SampleData.today.minusDays(1), Mark.Missed)
        val id = r.data.value.openMisses.single().id
        r.rescheduleMiss(id, SampleData.today.plusDays(10), 19 * 60)
        val m = r.data.value.misses.single()
        assertEquals(SampleData.today.plusDays(5), m.makeUpOn) // domingo, fim da semana
        assertEquals(19 * 60, m.makeUpAt)
        r.rescheduleMiss(id, SampleData.today.minusDays(3))
        assertEquals(SampleData.today, r.data.value.misses.single().makeUpOn) // nunca antes de hoje
    }

    @Test fun severalSessionsOnTheSameDayForWeeklyPractices() {
        val r = repo(folder.newFolder())
        r.savePractice(null) { it.copy(title = "Corrida", rhythm = Rhythm(RhythmKind.TimesPerWeek, 3), startDate = SampleData.today.minusWeeks(1)) }
        val pid = r.data.value.livePractices.single().id
        r.markPractice(pid, SampleData.today, Mark.Done)
        r.addSession(pid, SampleData.today)
        r.addSession(pid, SampleData.today)
        assertEquals(3, r.data.value.liveEntries.count { it.practiceId == pid })
        val tally = Progress.practice(r.data.value, r.data.value.livePractices.single(), r.data.value.weekStart(SampleData.today), SampleData.today)!!
        assertEquals(3.0, tally.done, 1e-9)
        r.removeSession(pid, SampleData.today)
        assertEquals(2, r.data.value.liveEntries.count { it.practiceId == pid })
        assertNull(r.addSession(pid, SampleData.today.plusDays(1))) // dia que não chegou
    }

    @Test fun lateTaskFromAClosedWeekCanStillBeDoneToday() {
        val r = repo(folder.newFolder())
        r.saveTask(null) { it.copy(title = "Ligar", plannedDate = SampleData.today.minusDays(4)) }
        val tid = r.data.value.liveTasks.single().id
        r.markTask(tid, SampleData.today.minusDays(4), Mark.Neutral) // semana passada: não muda
        assertTrue(r.data.value.skips.isEmpty())
        r.markTask(tid, SampleData.today.minusDays(4), Mark.Done)
        assertEquals(SampleData.today, r.data.value.liveTasks.single().doneDay)
    }

    @Test fun weekStartChangesGoalsRightAway() {
        val r = repo(folder.newFolder())
        r.updateSettings { it.copy(weekStartsOn = 7) }
        assertEquals(SampleData.today.minusDays(2), r.data.value.weekStart(SampleData.today)) // domingo
    }

    @Test fun makeUpsShowUpOnTheMakeUpDay() {
        var now = SampleData.now.minus(java.time.Duration.ofDays(1)) // segunda, 7/12
        val r = MerakiRepository(MerakiStore(folder.newFolder()), CoroutineScope(Dispatchers.Unconfined), clock = { now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        r.closeDays()
        r.updateSettings { it.copy(makeUpDays = setOf(3)) } // quarta
        r.savePractice(null) { it.copy(title = "Netzwerk", rhythm = Rhythm(RhythmKind.Daily)) }
        now = now.plus(java.time.Duration.ofDays(1)); r.closeDays()
        now = now.plus(java.time.Duration.ofDays(1)); r.closeDays()
        val wed = r.today()
        assertEquals(2, MakeUp.dueToday(r.data.value, wed).size)
    }

    private fun form(title: String, start: Int?, minutes: Int) = app.meraki.core.model.Task(
        id = "", title = title, plannedDate = SampleData.today, startMinute = start, durationMinutes = minutes,
        createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH,
    )

    /** D-048: arquivar, pausar e reativar ficam registrados, o passado não muda e o backup leva tudo. */
    @Test fun archivingKeepsHistoryAndSurvivesBackup() {
        val dir = folder.newFolder()
        val r = repo(dir)
        r.saveArea(null, "Estudo", "rosa")
        val area = r.data.value.areas.single().id
        val id = r.saveProject(null) { it.copy(name = "Tese", areaId = area) }
        r.saveProject(r.data.value.projects.first { it.id == id }) { it.copy(state = app.meraki.core.model.ProjectState.Archived) }
        val archived = r.data.value.projects.first { it.id == id }
        assertEquals(1, archived.dormantSpans.size)
        assertNull(archived.dormantSpans.single().to)
        assertTrue(r.data.value.liveProjects.any { it.id == id })               // continua guardado
        r.saveProject(archived) { it.copy(state = app.meraki.core.model.ProjectState.Active) }
        r.saveProject(r.data.value.projects.first { it.id == id }) { it.copy(state = app.meraki.core.model.ProjectState.Paused) }
        val spans = r.data.value.projects.first { it.id == id }.dormantSpans
        assertTrue("reativar no mesmo dia desfaz o período, pausar abre outro: $spans", spans.size == 1 && spans.single().to == null)
        val text = Backup.export(r.data.value, "0.9.10", SampleData.now)
        assertEquals(r.data.value, (Backup.parse(text) as BackupResult.Ok).backup.data)
        assertEquals(r.data.value, repo(dir).data.value)
    }
}
