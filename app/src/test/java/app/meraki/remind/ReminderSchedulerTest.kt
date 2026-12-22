package app.meraki.remind

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import app.meraki.MerakiApplication
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Rhythm
import app.meraki.core.model.RhythmKind
import app.meraki.core.model.Slot
import app.meraki.core.model.Task
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** O alarme do próximo lembrete e o aviso que ele mostra. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class) // sem o app de verdade, que refaria o alarme com os dados dele no meio do teste
class ReminderSchedulerTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val day = LocalDate.of(2026, 12, 8)
    private fun at(h: Int, m: Int = 0) = day.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun task(id: String, start: Int, before: Int = 0) =
        Task(id = id, title = "Atividade $id", plannedDate = day, startMinute = start, remindBefore = before, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
    private fun refresh(d: MerakiData, now: Long) = ReminderScheduler.refresh(app, d, now, zone)

    @Before fun allow() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        app.getSharedPreferences("lembretes", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun oneAlarmAtATimeFollowingTheData() {
        val d = MerakiData(tasks = listOf(task("a", 600), task("b", 900, 30)))
        refresh(d, at(8))
        assertEquals(at(10), alarms.single().triggerAtMs)
        refresh(d.copy(tasks = d.tasks.drop(1)), at(8))
        assertEquals(at(14, 30), alarms.single().triggerAtMs)
        refresh(MerakiData(), at(8))
        assertTrue(alarms.isEmpty())
    }

    @Test fun ringsOnceAndMovesOn() {
        val d = MerakiData(tasks = listOf(task("a", 600), task("b", 900)))
        refresh(d, at(8))
        refresh(d, at(10))
        assertEquals(1, shown.size)
        assertEquals("Atividade a", shadowOf(shown.single()).contentTitle)
        assertEquals("Às 10:00", shadowOf(shown.single()).contentText)
        assertEquals(at(15), alarms.single().triggerAtMs)
        refresh(d, at(10, 5))
        assertEquals(1, shown.size)
    }

    @Test fun lateByMinutesStillRingsButNotByHours() {
        val d = MerakiData(tasks = listOf(task("a", 600)))
        refresh(d, at(8)); refresh(d, at(10, 40))
        assertEquals(1, shown.size)
        app.getSystemService(NotificationManager::class.java).cancelAll()
        app.getSharedPreferences("lembretes", Context.MODE_PRIVATE).edit().clear().commit()
        refresh(d, at(8)); refresh(d, at(13))
        assertTrue(shown.isEmpty())
    }

    @Test fun aReminderCreatedForAnHourAlreadyGoneStaysQuiet() {
        refresh(MerakiData(), at(8))
        refresh(MerakiData(tasks = listOf(task("a", 600))), at(10, 20))
        assertTrue(shown.isEmpty())
    }

    @Test fun theNoticeLeavesWhenTheItemIsMarked() {
        val d = MerakiData(tasks = listOf(task("a", 600)))
        refresh(d, at(8)); refresh(d, at(10))
        assertEquals(1, shown.size)
        refresh(d.copy(tasks = d.tasks.map { it.copy(doneAt = Instant.EPOCH, doneDay = day) }), at(10, 1))
        assertTrue(shown.isEmpty())
    }
}

/** O "Feito" da notificação, no app de verdade. */
@RunWith(RobolectricTestRunner::class)
class ReminderReceiverTest {
    @Test fun doneOnTheNoticeMarksThePracticeOnce() {
        val app = RuntimeEnvironment.getApplication() as MerakiApplication
        val repo = app.repository
        val today = repo.today()
        repo.savePractice(null) { it.copy(title = "Piano", startDate = today, rhythm = Rhythm(RhythmKind.Daily), slots = (1..7).map { d -> Slot(d, 600, 30) }, remindBefore = 0) }
        val p = repo.data.value.livePractices.single()
        val done = Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DONE)
            .putExtra(ReminderReceiver.KEY, "${p.id}@$today").putExtra(ReminderReceiver.PRACTICE, p.id).putExtra(ReminderReceiver.DAY, today.toString())
        ReminderReceiver().onReceive(app, done)
        assertEquals(p.id, repo.data.value.liveEntries.single().practiceId)
        ReminderReceiver().onReceive(app, done)
        assertEquals(1, repo.data.value.liveEntries.size)
    }

    // Depois da meia-noite: o app já criou a falta automática de ontem quando o toque chega.
    @get:org.junit.Rule val folder = org.junit.rules.TemporaryFolder()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val tuesday = LocalDate.of(2026, 12, 8)

    private fun late(day: LocalDate, tapped: LocalDate, setup: (app.meraki.data.MerakiRepository) -> Unit): Pair<app.meraki.data.MerakiRepository, () -> Unit> {
        var clock = day.atTime(22, 0).atZone(zone).toInstant()
        val ctx = RuntimeEnvironment.getApplication()
        val un = kotlinx.coroutines.Dispatchers.Unconfined
        val repo = app.meraki.data.MerakiRepository(app.meraki.data.MerakiStore(folder.newFolder()), kotlinx.coroutines.CoroutineScope(un), clock = { clock }, zone = { zone }, io = un)
        setup(repo); repo.closeDays()
        clock = tapped.atTime(0, 10).atZone(zone).toInstant()
        repo.closeDays()
        val p = repo.data.value.livePractices.firstOrNull()?.id; val t = repo.data.value.liveTasks.firstOrNull()?.id
        val intent = Intent().putExtra(ReminderReceiver.KEY, "${p ?: t}@$day").putExtra(ReminderReceiver.PRACTICE, p).putExtra(ReminderReceiver.TASK, t).putExtra(ReminderReceiver.DAY, day.toString())
        return repo to { ReminderReceiver().done(ctx, repo, intent) }
    }
    private fun reading(r: app.meraki.data.MerakiRepository, day: LocalDate) =
        r.savePractice(null) { it.copy(title = "Leitura", startDate = day, rhythm = Rhythm(RhythmKind.Daily), slots = (1..7).map { d -> Slot(d, 1320, 30) }, remindBefore = 0) }

    @Test fun doneAfterMidnightReplacesTheAutomaticMiss() {
        val (repo, tap) = late(tuesday, tuesday.plusDays(1)) { reading(it, tuesday) }
        assertTrue(repo.data.value.openMisses.single().auto)
        tap(); tap()
        assertEquals(tuesday, repo.data.value.liveEntries.single().countsOn)
        assertTrue(repo.data.value.openMisses.isEmpty())
    }

    @Test fun taskDoneAfterMidnightIsDone() {
        val (repo, tap) = late(tuesday, tuesday.plusDays(1)) { r -> r.saveTask(null) { it.copy(title = "Enviar", plannedDate = tuesday, startMinute = 1320, remindBefore = 0) } }
        tap(); tap()
        assertTrue(repo.data.value.liveTasks.single().isDone)
        assertEquals(1, repo.data.value.liveEntries.size)
        assertTrue(repo.data.value.openMisses.isEmpty())
    }

    @Test fun afterTheWeekTurnsThePersonIsTold() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val sunday = LocalDate.of(2026, 12, 13)
        val (repo, tap) = late(sunday, sunday.plusDays(1)) { reading(it, sunday) }
        tap()
        assertTrue(repo.data.value.liveEntries.isEmpty())
        val notice = shadowOf(RuntimeEnvironment.getApplication().getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertTrue(shadowOf(notice).contentText.toString().startsWith("Não foi registrado"))
    }
}
