package app.meraki.ui.editors

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIcons
import app.meraki.remind.ReminderScheduler
import app.meraki.ui.common.*
import app.meraki.ui.rows.hhmm
import java.time.LocalDate

/** Quantos minutos antes do horário lembrar; nulo = sem lembrete. */
@Composable
internal fun BeforeChooser(value: Int?, onChange: (Int?) -> Unit) {
    val ask = rememberNotificationAsk()
    WrapChips {
        Chip(stringResource(R.string.remind_none), value == null, { onChange(null) })
        Reminders.BEFORE.forEach { m ->
            Chip(if (m == 0) stringResource(R.string.remind_on_time) else stringResource(R.string.remind_before, app.meraki.ui.rows.formatMinutes(m)), value == m, { onChange(m); ask() })
        }
    }
    if (value != null) SilencedHint()
}

/** A que hora lembrar, nos dias sem horário; nulo = sem lembrete. */
@Composable
internal fun HourChooser(value: Int?, onChange: (Int?) -> Unit) {
    val ask = rememberNotificationAsk()
    var picking by remember { mutableStateOf(false) }
    WrapChips {
        Chip(stringResource(R.string.remind_none), value == null, { onChange(null) })
        Chip(value?.let { stringResource(R.string.remind_at, it.hhmm()) } ?: stringResource(R.string.time_pick), value != null, { picking = true })
    }
    if (value != null) SilencedHint()
    if (picking) TimeDialog(value ?: 20 * 60, { onChange(it); picking = false; ask() }, { picking = false })
}

/** Pede a permissão de notificar na primeira vez em que um lembrete é escolhido, e não ao abrir o app. */
@Composable
private fun rememberNotificationAsk(): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderScheduler.canNotify(ctx)) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

/** Com as notificações desligadas o lembrete não aparece, e sem alarme exato ele atrasa: dizer isso aqui, com o caminho para mudar. */
@Composable
private fun SilencedHint() {
    val ctx = LocalContext.current
    var can by remember { mutableStateOf(ReminderScheduler.canNotify(ctx)) }
    var exact by remember { mutableStateOf(ReminderScheduler.canBeExact(ctx)) }
    LifecycleResumeEffect(Unit) { can = ReminderScheduler.canNotify(ctx); exact = ReminderScheduler.canBeExact(ctx); onPauseOrDispose { } }
    if (can && exact) return
    if (can) {
        Text(stringResource(R.string.remind_inexact), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        TextLink(stringResource(R.string.remind_exact_allow)) {
            runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        return
    }
    Text(stringResource(R.string.remind_silenced), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
    TextLink(stringResource(R.string.remind_allow)) {
        runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(SystemSettings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** Os passos de uma atividade: riscar, reescrever, tirar e acrescentar. */
@Composable
internal fun ChecklistEditor(steps: List<ChecklistItem>, draft: String, onDraft: (String) -> Unit, onChange: (List<ChecklistItem>) -> Unit, onCheck: (List<ChecklistItem>) -> Unit) {
    fun add() { if (draft.isNotBlank()) { onChange(steps + ChecklistItem(draft.trim())); onDraft("") } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        steps.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CheckMark(if (s.done) Mark.Done else null, stringResource(R.string.a11y_step, s.text), { onCheck(steps.mapIndexed { j, x -> if (j == i) x.copy(done = !x.done) else x }) }, size = 20.dp)
                Box(Modifier.weight(1f)) { MerakiTextField(s.text, { t -> onChange(steps.mapIndexed { j, x -> if (j == i) x.copy(text = t) else x }) }, stringResource(R.string.checklist_step), style = Meraki.type.support) }
                Spacer(Modifier.width(6.dp))
                IconTile(PixelIcons.Close, stringResource(R.string.a11y_step_remove, s.text), { onChange(steps.filterIndexed { j, _ -> j != i }) }, size = 40.dp, tint = Meraki.colors.ink2)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MerakiTextField(draft, onDraft, stringResource(R.string.checklist_new), singleLine = true, keyboardActions = KeyboardActions(onDone = { add() })) }
            IconTile(PixelIcons.Add, stringResource(R.string.checklist_add), { add() }, size = 40.dp)
        }
    }
}

/** Uma seção: nome, lugar na lista e se já foi concluída. */
@Composable
internal fun SectionForm(project: Project, initial: Section?, today: LocalDate, onSave: (String, LocalDate?) -> Unit, onMove: (Int) -> Unit, onDelete: (() -> Unit)?) {
    var name by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var done by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial?.completedOn) }
    TrackChanges("section", listOf(name, done))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.section_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        MerakiTextField(name, { name = it }, stringResource(R.string.section_name_hint), style = Meraki.type.reading, singleLine = true)
        if (initial != null) {
            FieldLabel(stringResource(R.string.field_status))
            ChipRow {
                Chip(stringResource(R.string.section_open), done == null, { done = null })
                Chip(stringResource(R.string.section_done), done != null, { done = done ?: today })
            }
            val i = project.sections.indexOfFirst { it.id == initial.id }
            if (project.sections.size > 1) {
                FieldLabel(stringResource(R.string.section_place, i + 1, project.sections.size))
                ChipRow {
                    if (i > 0) Chip(stringResource(R.string.section_up), false, { onMove(-1) })
                    if (i < project.sections.lastIndex) Chip(stringResource(R.string.section_down), false, { onMove(1) })
                }
            }
        }
        FormButtons(name.isNotBlank(), { onSave(name.trim(), done) }, onDelete)
    }
}
