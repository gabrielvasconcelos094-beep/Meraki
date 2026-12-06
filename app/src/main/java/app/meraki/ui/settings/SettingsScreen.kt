package app.meraki.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.BuildConfig
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.data.Backup
import app.meraki.data.BackupFile
import app.meraki.data.BackupResult
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIcons
import app.meraki.ui.common.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(data: MerakiData, repo: MerakiRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<BackupFile?>(null) }
    val exportedMsg = stringResource(R.string.backup_exported)
    val failedMsg = stringResource(R.string.backup_failed)
    val notBackupMsg = stringResource(R.string.backup_not_a_backup)
    val newerMsg = stringResource(R.string.backup_newer)
    val restoredMsg = stringResource(R.string.backup_restored)

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            message = runCatching {
                val text = Backup.export(repo.data.value, BuildConfig.VERSION_NAME, Instant.now())
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.encodeToByteArray()) }
                exportedMsg
            }.getOrElse { failedMsg }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()
            when (val r = text?.let { Backup.parse(it) } ?: BackupResult.NotABackup) {
                is BackupResult.Ok -> pending = r.backup
                BackupResult.NotABackup -> message = notBackupMsg
                BackupResult.NewerVersion -> message = newerMsg
            }
        }
    }

    ScreenColumn(bottomSpace = 48.dp) {
        TopBar(onBack, stringResource(R.string.action_back))
        ScreenTitle(stringResource(R.string.settings_title))

        SectionLabel(stringResource(R.string.backup_title), icon = PixelIcons.Inbox)
        SurfaceCard(padding = PaddingValues(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.backup_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                val c = Backup.counts(data)
                Text(
                    stringResource(R.string.backup_counts, c["areas"] ?: 0, c["projects"] ?: 0, c["tasks"] ?: 0, c["practices"] ?: 0, c["entries"] ?: 0),
                    style = Meraki.type.caption, color = Meraki.colors.ink3,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(stringResource(R.string.backup_export), {
                        val date = DateTimeFormatter.ISO_LOCAL_DATE.format(Instant.now().atZone(ZoneId.systemDefault()))
                        exporter.launch("meraki-backup-$date.json")
                    })
                    PillButton(stringResource(R.string.backup_import), { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) }, primary = false)
                }
                message?.let { Text(it, style = Meraki.type.support, color = Meraki.colors.ink) }
            }
        }

        SectionLabel(stringResource(R.string.about_title), icon = PixelIcons.Flower)
        SurfaceCard(padding = PaddingValues(20.dp)) {
            Text(stringResource(R.string.about_body), style = Meraki.type.support, color = Meraki.colors.ink2)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = Meraki.type.caption, color = Meraki.colors.ink3)
        }
    }

    pending?.let { backup ->
        val when_ = backup.exportedAt.atZone(ZoneId.systemDefault()).toLocalDate().dayMonth()
        val c = Backup.counts(backup.data)
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = Meraki.colors.surface,
            title = { Text(stringResource(R.string.restore_title), style = Meraki.type.title, color = Meraki.colors.ink) },
            text = {
                Text(
                    stringResource(R.string.restore_body, when_, backup.appVersion, c["areas"] ?: 0, c["projects"] ?: 0, c["tasks"] ?: 0, c["practices"] ?: 0, c["entries"] ?: 0),
                    style = Meraki.type.support, color = Meraki.colors.ink2,
                )
            },
            confirmButton = {
                TextButton(onClick = { repo.replaceAll(backup.data); pending = null; message = restoredMsg }) {
                    Text(stringResource(R.string.restore_confirm), color = Meraki.colors.ink)
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.action_cancel), color = Meraki.colors.ink2) } },
        )
    }
}
