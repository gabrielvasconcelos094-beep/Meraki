package app.meraki.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import app.meraki.core.model.Mood
import app.meraki.core.model.RewardLimits
import app.meraki.core.model.Settings
import app.meraki.core.model.ThemeMode
import app.meraki.core.model.VisualStyle
import app.meraki.designsystem.PixelIcon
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
import app.meraki.core.model.Respites
import app.meraki.ui.editors.respiteStatus
import app.meraki.core.model.BackupReminder
import app.meraki.core.model.MerakiData
import app.meraki.data.Backup
import app.meraki.data.BackupFile
import app.meraki.data.BackupResult
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIconData
import app.meraki.designsystem.PixelIcons
import app.meraki.ui.common.*
import app.meraki.ui.focus.ToggleRow
import app.meraki.focus.Focus
import app.meraki.ui.week.MakeUpDaysChips
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Os assuntos dos Ajustes, um por página (D-060). */
enum class SettingsPage(val title: Int) {
    Look(R.string.settings_page_look),
    Garden(R.string.settings_page_garden),
    Week(R.string.settings_page_week),
    Records(R.string.settings_page_records),
    Focus(R.string.settings_page_focus),
    Backup(R.string.backup_title),
    Help(R.string.settings_page_help),
}

/** O índice dos Ajustes: cada assunto com o que está valendo agora, para achar sem procurar. */
@Composable
private fun SettingsIndex(data: MerakiData, today: LocalDate, onPage: (SettingsPage) -> Unit, onOpenRespite: () -> Unit, onOpenSchedule: () -> Unit, onBack: () -> Unit) {
    val st = data.settings
    val week = data.weekStart(today)
    @Composable
    fun Page(icon: PixelIconData, page: SettingsPage, now: String) = SettingsRow(icon, stringResource(page.title), now) { onPage(page) }
    ScreenColumn(bottomSpace = 48.dp) {
        TopBar(onBack, stringResource(R.string.action_back))
        ScreenTitle(stringResource(R.string.settings_title))
        SurfaceCard {
            Page(
                PixelIcons.Flower, SettingsPage.Look,
                stringResource(when (st.style) { VisualStyle.Illustrated -> R.string.style_illustrated; VisualStyle.Organic -> R.string.style_organic; VisualStyle.Pixel -> R.string.style_pixel }) + " · " +
                    stringResource(when (st.themeMode) { ThemeMode.System -> R.string.settings_now_theme_auto; ThemeMode.Light -> R.string.settings_now_theme_light; ThemeMode.Dark -> R.string.settings_now_theme_dark }),
            )
            Divider()
            Page(PixelIcons.Garden, SettingsPage.Garden, stringResource(R.string.settings_now_garden, data.careLimit(week), data.toleranceWeeks(week)))
            Divider()
            SettingsRow(PixelIcons.Pause, stringResource(R.string.respite_title), respiteStatus(data, today) ?: stringResource(R.string.respite_open), onOpenRespite)
        }
        SurfaceCard {
            Page(
                PixelIcons.Week, SettingsPage.Week,
                stringResource(
                    R.string.settings_now_week,
                    if (st.dayStartHour == 0) stringResource(R.string.settings_now_midnight) else stringResource(R.string.settings_now_hour, st.dayStartHour),
                    LocalDate.of(2026, 1, 4).plusDays(st.weekStartsOn.toLong()).weekdayName(),
                ),
            )
            Divider()
            SettingsRow(PixelIcons.Calendar, stringResource(R.string.pdf_title), stringResource(R.string.settings_now_schedule), onOpenSchedule)
            Divider()
            Page(PixelIcons.Journal, SettingsPage.Records, (if (st.askOnDone) stringResource(R.string.settings_now_ask) + " · " else "") + plural(R.plurals.settings_now_tags, data.liveTags.size, data.liveTags.size))
            Divider()
            Page(PixelIcons.Timer, SettingsPage.Focus, stringResource(R.string.settings_now_break, st.breakMinutes) + (if (st.silenceOnFocus) " · " + stringResource(R.string.settings_now_silence) else ""))
        }
        SurfaceCard {
            Page(PixelIcons.Inbox, SettingsPage.Backup, st.lastBackupOn?.let { stringResource(R.string.backup_last, it.relative(today)) } ?: stringResource(R.string.backup_never))
            Divider()
            Page(PixelIcons.Projects, SettingsPage.Help, stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
        }
    }
}

@Composable
private fun SettingsRow(icon: PixelIconData, title: String, now: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(icon, Meraki.colors.accent, size = 22.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            if (now != null) Text(now, style = Meraki.type.support, color = Meraki.colors.ink2)
        }
        Spacer(Modifier.width(8.dp))
        PixelIcon(PixelIcons.Next, Meraki.colors.ink3, size = 16.dp)
    }
}

@Composable
fun SettingsScreen(data: MerakiData, repo: MerakiRepository, page: SettingsPage?, onPage: (SettingsPage) -> Unit, onOpenSchedule: () -> Unit = {}, onOpenGuide: () -> Unit = {}, onOpenPercent: () -> Unit = {}, onOpenRespite: () -> Unit = {}, today: LocalDate = LocalDate.now(), onBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<BackupFile?>(null) }
    var pendingCopy by remember { mutableStateOf<Pair<String, MerakiData>?>(null) }
    val exportedMsg = stringResource(R.string.backup_exported)
    val failedMsg = stringResource(R.string.backup_failed)
    val notBackupMsg = stringResource(R.string.backup_not_a_backup)
    val newerMsg = stringResource(R.string.backup_newer)
    val noSpaceMsg = stringResource(R.string.restore_no_space)
    val restoredMsg = stringResource(R.string.backup_restored)

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            message = runCatching {
                val text = Backup.export(repo.data.value, BuildConfig.VERSION_NAME, Instant.now())
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.encodeToByteArray()) }
                repo.updateSettings { it.copy(lastBackupOn = repo.today(), backupSnoozedUntil = null) } // só depois de escrito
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

    if (page == null) {
        SettingsIndex(data, today, onPage, onOpenRespite, onOpenSchedule, onBack)
    } else key(page) {
        ScreenColumn(bottomSpace = 48.dp) {
            TopBar(onBack, stringResource(R.string.action_back))
            ScreenTitle(stringResource(page.title))
            val st = data.settings
            when (page) {
                SettingsPage.Look -> {
                        SectionLabel(stringResource(R.string.settings_style_title), icon = PixelIcons.Flower)
                        SurfaceCard(padding = PaddingValues(vertical = 6.dp)) {
                            Text(stringResource(R.string.settings_style_body), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                            StyleOption(stringResource(R.string.style_illustrated), stringResource(R.string.style_illustrated_body), st.style == VisualStyle.Illustrated, true) {
                                repo.updateSettings { it.copy(style = VisualStyle.Illustrated) }
                            }
                            Divider()
                            StyleOption(stringResource(R.string.style_organic), stringResource(R.string.style_organic_body), st.style == VisualStyle.Organic, true) {
                                repo.updateSettings { it.copy(style = VisualStyle.Organic) }
                            }
                            Divider()
                            StyleOption(stringResource(R.string.style_pixel), stringResource(R.string.style_pixel_body), st.style == VisualStyle.Pixel, true) {
                                repo.updateSettings { it.copy(style = VisualStyle.Pixel) }
                            }
                        }

                        SectionLabel(stringResource(R.string.settings_theme_title), icon = PixelIcons.Today)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                WrapChips {
                                    Chip(stringResource(R.string.theme_system), st.themeMode == ThemeMode.System, { repo.updateSettings { it.copy(themeMode = ThemeMode.System) } })
                                    Chip(stringResource(R.string.theme_light), st.themeMode == ThemeMode.Light, { repo.updateSettings { it.copy(themeMode = ThemeMode.Light) } })
                                    Chip(stringResource(R.string.theme_dark), st.themeMode == ThemeMode.Dark, { repo.updateSettings { it.copy(themeMode = ThemeMode.Dark) } })
                                }
                                Text(stringResource(R.string.settings_theme_body), style = Meraki.type.caption, color = Meraki.colors.ink3)
                            }
                        }

                        SectionLabel(stringResource(R.string.settings_widget_title), icon = PixelIcons.Today)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(stringResource(R.string.settings_widget_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                                WrapChips {
                                    listOf(80, 100, 120, 140, 170).forEach { p ->
                                        Chip("$p%", st.widgetTextPercent == p, { repo.updateSettings { it.copy(widgetTextPercent = p) } })
                                    }
                                }
                                Text(stringResource(R.string.settings_widget_now, st.widgetTextPercent), style = Meraki.type.caption, color = Meraki.colors.ink3)
                            }
                        }
                }
                SettingsPage.Garden -> {
                        SectionLabel(stringResource(R.string.tolerance_title), icon = PixelIcons.Garden)
                        SurfaceCard(padding = PaddingValues(20.dp)) { GardenCareSettings(data, repo, today) }

                        SectionLabel(stringResource(R.string.rewards_title), icon = PixelIcons.Flower)
                        SurfaceCard(padding = PaddingValues(20.dp)) { RewardSettings(st, repo) }

                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            ToggleRow(stringResource(R.string.settings_teasing), stringResource(R.string.settings_teasing_body), st.teasing) { on ->
                                repo.updateSettings { it.copy(teasing = on) }
                            }
                        }
                }
                SettingsPage.Week -> {
                        SectionLabel(stringResource(R.string.settings_day_title), icon = PixelIcons.Today)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(stringResource(R.string.settings_day_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                                WrapChips {
                                    listOf(0, 2, 4, 6).forEach { h ->
                                        val label = if (h == 0) stringResource(R.string.settings_day_midnight) else stringResource(R.string.settings_day_hour, h)
                                        Chip(label, st.dayStartHour == h, { repo.updateSettings { it.copy(dayStartHour = h) } })
                                    }
                                }
                                Text(stringResource(R.string.settings_day_close), style = Meraki.type.caption, color = Meraki.colors.ink3)
                            }
                        }

                        SectionLabel(stringResource(R.string.settings_week_title), icon = PixelIcons.Week)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                WrapChips {
                                    listOf(1, 7).forEach { d ->
                                        Chip(java.time.DayOfWeek.of(d).getDisplayName(java.time.format.TextStyle.FULL, PtBr).replaceFirstChar { it.uppercase() }, st.weekStartsOn == d, {
                                            repo.updateSettings { it.copy(weekStartsOn = d) }
                                        })
                                    }
                                }
                                Text(stringResource(R.string.settings_week_body), style = Meraki.type.caption, color = Meraki.colors.ink3)
                            }
                        }

                        SectionLabel(stringResource(R.string.settings_makeup_title), icon = PixelIcons.Week)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(stringResource(R.string.settings_makeup_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                                MakeUpDaysChips(st.makeUpDays, { d ->
                                    repo.updateSettings { s -> s.copy(makeUpDays = if (d in s.makeUpDays) s.makeUpDays - d else s.makeUpDays + d) }
                                }, st.weekStartsOn)
                                if (st.makeUpDays.isEmpty()) Text(stringResource(R.string.settings_makeup_none), style = Meraki.type.caption, color = Meraki.colors.ink3)
                            }
                        }
                }
                SettingsPage.Records -> {
                        SectionLabel(stringResource(R.string.settings_ask_title), icon = PixelIcons.Journal)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                ToggleRow(stringResource(R.string.settings_ask_on_done), stringResource(R.string.settings_ask_on_done_body), st.askOnDone) { on ->
                                    repo.updateSettings { it.copy(askOnDone = on) }
                                }
                            }
                        }

                        SectionLabel(stringResource(R.string.settings_tags_title), icon = PixelIcons.Tag)
                        TagManager(data, repo)
                }
                SettingsPage.Focus -> {
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                FieldLabel(stringResource(R.string.settings_break))
                                WrapChips { listOf(3, 5, 10, 15).forEach { m -> Chip("$m min", st.breakMinutes == m, { repo.updateSettings { it.copy(breakMinutes = m) } }) } }
                                ToggleRow(stringResource(R.string.focus_silence_toggle), stringResource(R.string.focus_silence_help), st.silenceOnFocus) { on ->
                                    repo.updateSettings { it.copy(silenceOnFocus = on) }
                                }
                                if (st.silenceOnFocus && !Focus.canSilence(context)) {
                                    PillButton(stringResource(R.string.focus_allow), { runCatching { context.startActivity(Focus.permissionIntent()) } }, primary = false)
                                }
                            }
                        }
                }
                SettingsPage.Backup -> {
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
                                Text(
                                    data.settings.lastBackupOn?.let { stringResource(R.string.backup_last, it.relative(today)) } ?: stringResource(R.string.backup_never),
                                    style = Meraki.type.bodyStrong, color = Meraki.colors.ink,
                                )
                                message?.let { Text(it, style = Meraki.type.support, color = Meraki.colors.ink) }
                                Divider()
                                Text(stringResource(R.string.backup_remind), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                                WrapChips {
                                    BackupReminder.INTERVALS.forEach { d ->
                                        Chip(
                                            stringResource(when (d) { 14 -> R.string.backup_every_14; 30 -> R.string.backup_every_30; 90 -> R.string.backup_every_90; else -> R.string.backup_every_0 }),
                                            data.settings.backupEveryDays == d, { repo.updateSettings { it.copy(backupEveryDays = d, backupSnoozedUntil = null) } },
                                        )
                                    }
                                }
                            }
                        }
                        SectionLabel(stringResource(R.string.copies_title), icon = PixelIcons.Calendar)
                        SurfaceCard {
                            Text(stringResource(R.string.copies_body), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                            val copies = remember(data) { repo.localCopies() }
                            copies.forEach { copy ->
                                val at = copy.at.atZone(ZoneId.systemDefault())
                                val label = at.toLocalDate().relative(today).replaceFirstChar { it.uppercase() } + ", " + "%02d:%02d".format(at.hour, at.minute)
                                Divider()
                                SettingsRow(PixelIcons.Inbox, label, null) {
                                    repo.readCopy(copy)?.let { pendingCopy = label to it } ?: run { message = failedMsg }
                                }
                            }
                            if (copies.isEmpty()) Text(stringResource(R.string.copies_empty), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
                        }
                }
                SettingsPage.Help -> {
                        SurfaceCard {
                            SettingsRow(PixelIcons.Projects, stringResource(R.string.guide_title), null, onOpenGuide)
                            Divider()
                            SettingsRow(PixelIcons.Week, stringResource(R.string.about_percent_button), null, onOpenPercent)
                        }

                        SectionLabel(stringResource(R.string.about_title), icon = PixelIcons.Flower)
                        SurfaceCard(padding = PaddingValues(20.dp)) {
                            Text(stringResource(R.string.about_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.about_word_title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(R.string.about_word_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.about_creator_title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(R.string.about_creator_name), style = Meraki.type.support, color = Meraki.colors.ink2)
                            val email = stringResource(R.string.about_creator_email)
                            Text(
                                email, style = Meraki.type.support, color = Meraki.colors.brand,
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(android.content.Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
                                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }.padding(vertical = 4.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = Meraki.type.caption, color = Meraki.colors.ink3)
                        }
                }
            }
        }
    }

    pendingCopy?.let { (label, copy) ->
        val c = Backup.counts(copy)
        AlertDialog(
            onDismissRequest = { pendingCopy = null },
            containerColor = Meraki.colors.surface,
            title = { Text(stringResource(R.string.copy_restore_title), style = Meraki.type.title, color = Meraki.colors.ink) },
            text = {
                Text(
                    stringResource(R.string.copy_restore_body, label.replaceFirstChar { it.lowercase() }, c["areas"] ?: 0, c["projects"] ?: 0, c["tasks"] ?: 0, c["practices"] ?: 0, c["entries"] ?: 0),
                    style = Meraki.type.support, color = Meraki.colors.ink2,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val last = repo.data.value.settings.lastBackupOn
                    message = if (repo.replaceAll(copy.copy(settings = copy.settings.copy(lastBackupOn = last)))) restoredMsg else noSpaceMsg
                    pendingCopy = null
                }) { Text(stringResource(R.string.restore_confirm), color = Meraki.colors.ink) }
            },
            dismissButton = { TextButton(onClick = { pendingCopy = null }) { Text(stringResource(R.string.action_cancel), color = Meraki.colors.ink2) } },
        )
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
                TextButton(onClick = { 
                    // o arquivo restaurado é, ele mesmo, um backup guardado
                    val on = backup.exportedAt.atZone(ZoneId.systemDefault()).toLocalDate()
                    val ok = repo.replaceAll(backup.data.copy(settings = backup.data.settings.copy(lastBackupOn = maxOf(on, backup.data.settings.lastBackupOn ?: on))))
                    pending = null; message = if (ok) restoredMsg else noSpaceMsg
                }) {
                    Text(stringResource(R.string.restore_confirm), color = Meraki.colors.ink)
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.action_cancel), color = Meraki.colors.ink2) } },
        )
    }
}

@Composable
private fun StyleOption(title: String, body: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            Text(body, style = Meraki.type.support, color = Meraki.colors.ink2)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.size(22.dp).clip(CircleShape).border(1.5.dp, if (selected) Meraki.colors.brand else Meraki.colors.ink3, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(Meraki.colors.brand))
        }
    }
}

/** Lista dos marcadores de obstáculo, com quantos registros cada um tem; renomear e apagar. */
@Composable
private fun TagManager(data: MerakiData, repo: MerakiRepository) {
    var editing by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    SurfaceCard(padding = PaddingValues(vertical = 6.dp)) {
        Text(stringResource(R.string.settings_tags_body), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
        val tags = data.liveTags
        if (tags.isEmpty()) {
            Text(stringResource(R.string.settings_tags_empty), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        tags.forEachIndexed { i, t ->
            if (i > 0) Divider()
            val uses = data.misses.count { it.deletedAt == null && t.id in it.tagIds }
            if (editing == t.id) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { MerakiTextField(name, { name = it.take(40) }, t.name, singleLine = true) }
                    PillButton(stringResource(R.string.settings_tags_save), { repo.renameTag(t.id, name); editing = null }, enabled = name.isNotBlank())
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.Tag, Meraki.colors.ink2, size = 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.name, style = Meraki.type.body, color = Meraki.colors.ink)
                        Text(plural(R.plurals.settings_tags_count, uses, uses), style = Meraki.type.caption, color = Meraki.colors.ink3)
                    }
                    IconTile(PixelIcons.Edit, stringResource(R.string.action_edit) + " " + t.name, { editing = t.id; name = t.name }, size = 40.dp, tint = Meraki.colors.ink2)
                    Spacer(Modifier.width(8.dp))
                    IconTile(PixelIcons.Delete, stringResource(R.string.action_delete) + " " + t.name, { repo.deleteTag(t.id) }, size = 40.dp, tint = Meraki.colors.ink2)
                }
            }
        }
    }
}

/** Quando uma planta adoece (D-057) e em quanto tempo morre (D-054). */
@Composable
private fun GardenCareSettings(data: MerakiData, repo: MerakiRepository, today: LocalDate) {
    val week = data.weekStart(today)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val limit = data.careLimit(week)
        val pendingLimit = data.pendingCareLimit(today)
        Text(stringResource(R.string.care_limit_label), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
        Text(stringResource(R.string.care_limit_body), style = Meraki.type.support, color = Meraki.colors.ink2)
        WrapChips {
            MerakiData.CARE_LIMITS.forEach { p -> Chip("$p%", (pendingLimit?.percent ?: limit) == p, { repo.setCareLimit(p) }) }
        }
        Text(
            if (pendingLimit != null) stringResource(R.string.care_limit_pending, pendingLimit.from.dayMonth(), limit) else stringResource(R.string.care_limit_now, limit),
            style = Meraki.type.caption, color = Meraki.colors.ink3,
        )
        Text(stringResource(R.string.care_limit_floor), style = Meraki.type.caption, color = Meraki.colors.ink3)

        Divider()
        val current = data.toleranceWeeks(week)
        val pending = data.pendingTolerance(today)
        Text(stringResource(R.string.tolerance_label), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
        Text(stringResource(R.string.tolerance_body), style = Meraki.type.support, color = Meraki.colors.ink2)
        WrapChips {
            listOf(3 to R.string.tolerance_3, 4 to R.string.tolerance_4, 5 to R.string.tolerance_5).forEach { (weeks, label) ->
                Chip(stringResource(label), (pending?.weeks ?: current) == weeks, { repo.setTolerance(weeks) })
            }
        }
        Text(
            if (pending != null) stringResource(R.string.tolerance_pending, pending.from.dayMonth(), current)
            else stringResource(R.string.tolerance_now, current),
            style = Meraki.type.caption, color = Meraki.colors.ink3,
        )
    }
}

/** Os limites das visitas da semana (D-056). As opções que quebrariam a ordem nem aparecem. */
@Composable
private fun RewardSettings(st: Settings, repo: MerakiRepository) {
    val now = st.rewards.valid()
    fun save(change: (RewardLimits) -> RewardLimits) = repo.updateSettings { it.copy(rewards = change(it.rewards.valid()).valid()) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.rewards_body), style = Meraki.type.support, color = Meraki.colors.ink2)
        RewardRow(Mood.FlowerRain, stringResource(R.string.rewards_rain), if (now.rain == 100) stringResource(R.string.rewards_rain_help_full) else stringResource(R.string.rewards_rain_help, now.rain), RewardLimits.RAIN, now.rain) { p -> save { it.copy(rain = p) } }
        RewardRow(Mood.Hummingbird, stringResource(R.string.rewards_bird), stringResource(R.string.rewards_bird_help, now.bird), RewardLimits.BIRD.filter { it < now.rain }, now.bird) { p -> save { it.copy(bird = p) } }
        RewardRow(
            Mood.Ghost,
            stringResource(R.string.rewards_ghost),
            if (st.teasing) stringResource(R.string.rewards_ghost_help, now.ghost) else stringResource(R.string.rewards_ghost_off),
            RewardLimits.GHOST, now.ghost,
        ) { p -> save { it.copy(ghost = p) } }
        Text(stringResource(R.string.rewards_order), style = Meraki.type.caption, color = Meraki.colors.ink3)
    }
}

@Composable
private fun RewardRow(mood: Mood, title: String, help: String, options: List<Int>, chosen: Int, onChoose: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            app.meraki.ui.garden.MoodIcon(mood, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                Text(help, style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
        WrapChips { options.forEach { p -> Chip("$p%", chosen == p, { onChoose(p) }) } }
    }
}
