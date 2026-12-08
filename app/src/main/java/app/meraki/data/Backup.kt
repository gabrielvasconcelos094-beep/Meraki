@file:UseSerializers(InstantSerializer::class)

package app.meraki.data

import app.meraki.core.model.InstantSerializer
import app.meraki.core.model.MerakiData
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import java.time.Instant

/** Arquivo de backup: um JSON legível com cabeçalho e todo o conteúdo (D-006, revisada em D-013). */
@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val formatVersion: Int = 1,
    val appVersion: String,
    val exportedAt: Instant,
    val counts: Map<String, Int>,
    val data: MerakiData,
) {
    companion object {
        const val FORMAT = "meraki-backup"
    }
}

sealed interface BackupResult {
    data class Ok(val backup: BackupFile) : BackupResult
    data object NotABackup : BackupResult
    data object NewerVersion : BackupResult
}

object Backup {
    private val pretty = Json(MerakiJson) { prettyPrint = true }

    fun counts(d: MerakiData) = mapOf(
        "areas" to d.liveAreas.size,
        "projects" to d.liveProjects.size,
        "tasks" to d.liveTasks.size,
        "practices" to d.livePractices.size,
        "entries" to d.liveEntries.size,
    )

    fun export(data: MerakiData, appVersion: String, now: Instant): String =
        pretty.encodeToString(BackupFile.serializer(), BackupFile(appVersion = appVersion, exportedAt = now, counts = counts(data), data = data))

    fun parse(text: String): BackupResult {
        val backup = try {
            MerakiJson.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            return BackupResult.NotABackup
        }
        if (backup.format != BackupFile.FORMAT) return BackupResult.NotABackup
        if (backup.data.schemaVersion > MerakiData.SCHEMA_VERSION) return BackupResult.NewerVersion
        return BackupResult.Ok(backup.copy(data = app.meraki.core.model.Migrations.upgrade(backup.data)))
    }
}
