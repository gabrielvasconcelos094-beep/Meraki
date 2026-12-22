package app.meraki.core.model

import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Quando lembrar de guardar um backup (D-061): passados os dias escolhidos desde o último; sem nenhum, desde o primeiro
 * conteúdo. Um app vazio ou recém-começado não pede nada.
 */
object BackupReminder {
    val INTERVALS = listOf(14, 30, 90, 0)
    const val SNOOZE_DAYS = 7L

    fun isDue(data: MerakiData, today: LocalDate): Boolean {
        val st = data.settings
        if (st.backupEveryDays <= 0 || st.backupSnoozedUntil?.isAfter(today) == true) return false
        val since = st.lastBackupOn ?: firstDay(data) ?: return false
        return !since.plusDays(st.backupEveryDays.toLong()).isAfter(today)
    }

    private fun firstDay(d: MerakiData): LocalDate? = listOfNotNull(
        d.liveProjects.minOfOrNull { it.createdAt }, d.livePractices.minOfOrNull { it.createdAt }, d.liveEntries.minOfOrNull { it.createdAt }, d.liveTasks.minOfOrNull { it.createdAt },
    ).minOrNull()?.atZone(ZoneOffset.UTC)?.toLocalDate()
}
