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
import app.meraki.ui.focus.ToggleRow
import app.meraki.focus.Focus
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(data: MerakiData, repo: MerakiRepository, onExportPdf: () -> Unit = {}, onBack: () -> Unit) {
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

        val st = data.settings
        SectionLabel(stringResource(R.string.settings_makeup_title), icon = PixelIcons.Week)
        SurfaceCard(padding = PaddingValues(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settings_makeup_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                ChipRow {
                    DayOfWeek.entries.forEach { d ->
                        val name = d.getDisplayName(TextStyle.SHORT, PtBr).removeSuffix(".").replaceFirstChar { it.uppercase() }
                        Chip(name, d.value in st.makeUpDays, {
                            repo.updateSettings { s -> s.copy(makeUpDays = if (d.value in s.makeUpDays) s.makeUpDays - d.value else s.makeUpDays + d.value) }
                        })
                    }
                }
                if (st.makeUpDays.isEmpty()) Text(stringResource(R.string.settings_makeup_none), style = Meraki.type.caption, color = Meraki.colors.ink3)
            }
        }

        SectionLabel(stringResource(R.string.settings_habits_title), icon = PixelIcons.Journal)
        SurfaceCard(padding = PaddingValues(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ToggleRow(stringResource(R.string.settings_ask_on_done), stringResource(R.string.settings_ask_on_done_body), st.askOnDone) { on ->
                    repo.updateSettings { it.copy(askOnDone = on) }
                }
                ToggleRow(stringResource(R.string.settings_teasing), stringResource(R.string.settings_teasing_body), st.teasing) { on ->
                    repo.updateSettings { it.copy(teasing = on) }
                }
            }
        }

        SectionLabel(stringResource(R.string.focus_title), icon = PixelIcons.Timer)
        SurfaceCard(padding = PaddingValues(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FieldLabel(stringResource(R.string.settings_break))
                ChipRow { listOf(3, 5, 10, 15).forEach { m -> Chip("$m min", st.breakMinutes == m, { repo.updateSettings { it.copy(breakMinutes = m) } }) } }
                ToggleRow(stringResource(R.string.focus_silence_toggle), stringResource(R.string.focus_silence_help), st.silenceOnFocus) { on ->
                    repo.updateSettings { it.copy(silenceOnFocus = on) }
                }
                if (st.silenceOnFocus && !Focus.canSilence(context)) {
                    PillButton(stringResource(R.string.focus_allow), { context.startActivity(Focus.permissionIntent()) }, primary = false)
                }
            }
        }

        SectionLabel(stringResource(R.string.pdf_title), icon = PixelIcons.Print)
        SurfaceCard(padding = PaddingValues(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.pdf_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                PillButton(stringResource(R.string.pdf_export), onExportPdf, icon = PixelIcons.Print)
            }
        }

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
