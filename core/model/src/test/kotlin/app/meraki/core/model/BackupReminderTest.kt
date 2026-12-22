package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BackupReminderTest {
    private val day = LocalDate.of(2026, 1, 1)
    private val at = Instant.parse("2026-01-01T12:00:00Z")
    private val data = MerakiData(tasks = listOf(Task(id = "t", title = "x", createdAt = at, updatedAt = at)))
    private fun MerakiData.with(f: (Settings) -> Settings) = copy(settings = f(settings))

    @Test fun asksOnlyAfterTheChosenDays() {
        assertFalse(BackupReminder.isDue(MerakiData(), day.plusYears(1)))
        assertFalse(BackupReminder.isDue(data, day.plusDays(29)))
        assertTrue(BackupReminder.isDue(data, day.plusDays(30)))
        val saved = data.with { it.copy(lastBackupOn = day.plusDays(30)) }
        assertFalse(BackupReminder.isDue(saved, day.plusDays(59)))
        assertTrue(BackupReminder.isDue(saved, day.plusDays(60)))
        assertFalse(BackupReminder.isDue(saved.with { it.copy(backupEveryDays = 0) }, day.plusYears(5)))
    }

    @Test fun laterMeansLater() {
        val s = data.with { it.copy(backupSnoozedUntil = day.plusDays(40)) }
        assertFalse(BackupReminder.isDue(s, day.plusDays(39)))
        assertTrue(BackupReminder.isDue(s, day.plusDays(40)))
    }
}
