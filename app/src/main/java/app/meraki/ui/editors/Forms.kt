package app.meraki.ui.editors

import androidx.compose.foundation.layout.*
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiIcons
import app.meraki.designsystem.Pebble
import app.meraki.designsystem.ProjectPalette
import app.meraki.ui.common.*
import app.meraki.ui.rows.colorOf
import app.meraki.ui.rows.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
private fun FormButtons(saveEnabled: Boolean, onSave: () -> Unit, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onDelete != null) {
            var confirm by remember { mutableStateOf(false) }
            PillButton(
                stringResource(if (confirm) R.string.action_confirm_delete else R.string.action_delete),
                onClick = { if (confirm) onDelete() else confirm = true },
                primary = false, danger = true, icon = MerakiIcons.Delete,
            )
        }
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.action_save), onSave, enabled = saveEnabled, icon = MerakiIcons.Check)
    }
}

/** Escolha de data por atalhos e calendário. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateChooser(value: LocalDate?, onChange: (LocalDate?) -> Unit, today: LocalDate, noneLabel: String?, quick: List<LocalDate> = listOf(today, today.plusDays(1))) {
    var picking by remember { mutableStateOf(false) }
    ChipRow {
        if (noneLabel != null) Chip(noneLabel, value == null, { onChange(null) })
        quick.forEach { d -> Chip(d.relative(today), value == d, { onChange(d) }) }
        val custom = value != null && value !in quick
        Chip(if (custom) value!!.relative(today) else stringResource(R.string.date_pick), custom, { picking = true }, leading = {
            androidx.compose.material3.Icon(MerakiIcons.Calendar, null, tint = if (custom) Meraki.colors.ground else Meraki.colors.ink2, modifier = Modifier.size(16.dp))
        })
    }
    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (value ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) {
            DatePicker(state = state, colors = DatePickerDefaults.colors())
        }
    }
}

@Composable
fun ProjectChooser(data: MerakiData, value: String?, onChange: (String?) -> Unit, noneLabel: String) {
    ChipRow {
        Chip(noneLabel, value == null, { onChange(null) })
        data.liveProjects.filter { it.isOpen || it.id == value }.sortedBy { it.name.lowercase() }.forEach { p ->
            Chip(p.name, value == p.id, { onChange(p.id) }, leading = { Pebble(p.id, data.colorOf(p), size = 12.dp) })
        }
    }
}

@Composable
fun TaskForm(data: MerakiData, initial: Task?, defaultProjectId: String?, defaultDate: LocalDate?, today: LocalDate, onSave: (Task) -> Unit, onDelete: (() -> Unit)?) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var projectId by remember { mutableStateOf(initial?.projectId ?: defaultProjectId) }
    var planned by remember { mutableStateOf(if (initial != null) initial.plannedDate else defaultDate) }
    var deadline by remember { mutableStateOf(initial?.deadline) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(title, { title = it }, stringResource(R.string.task_title_hint), style = Meraki.type.reading)
        FieldLabel(stringResource(R.string.field_project))
        ProjectChooser(data, projectId, { projectId = it }, stringResource(R.string.inbox_title))
        FieldLabel(stringResource(R.string.field_planned))
        DateChooser(planned, { planned = it }, today, stringResource(R.string.date_none))
        FieldLabel(stringResource(R.string.field_deadline))
        DateChooser(deadline, { deadline = it }, today, stringResource(R.string.deadline_none), quick = emptyList())
        FieldLabel(stringResource(R.string.field_notes))
        MerakiTextField(notes, { notes = it }, stringResource(R.string.notes_hint), minLines = 2)
        FormButtons(title.isNotBlank(), {
            onSave(Task(id = "", title = title.trim(), projectId = projectId, notes = notes.trim(), plannedDate = planned, deadline = deadline, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH))
        }, onDelete)
    }
}

@Composable
fun ProjectForm(data: MerakiData, initial: Project?, defaultAreaId: String?, onSave: (Project) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var areaId by remember { mutableStateOf(initial?.areaId ?: defaultAreaId) }
    val suggested = remember { ProjectPalette.all[(data.projects.size * 5 + 1) % ProjectPalette.all.size].key }
    var colorKey by remember { mutableStateOf(initial?.colorKey ?: data.area(defaultAreaId)?.colorKey ?: suggested) }
    var state by remember { mutableStateOf(initial?.state ?: ProjectState.Active) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(name, { name = it }, stringResource(R.string.project_name_hint), style = Meraki.type.reading, singleLine = true)
        FieldLabel(stringResource(R.string.field_area))
        ChipRow {
            Chip(stringResource(R.string.area_none), areaId == null, { areaId = null })
            data.liveAreas.forEach { a -> Chip(a.name, areaId == a.id, { areaId = a.id }) }
        }
        FieldLabel(stringResource(R.string.field_color))
        ColorPicker(colorKey) { colorKey = it }
        FieldLabel(stringResource(R.string.field_state))
        ChipRow { ProjectState.entries.forEach { s -> Chip(s.label(), state == s, { state = s }) } }
        FieldLabel(stringResource(R.string.field_description))
        MerakiTextField(description, { description = it }, stringResource(R.string.project_description_hint), minLines = 2)
        FormButtons(name.isNotBlank(), {
            onSave(Project(id = "", name = name.trim(), areaId = areaId, colorKey = colorKey, state = state, description = description.trim(), createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH))
        }, onDelete)
    }
}

@Composable
fun AreaForm(initial: Area?, onSave: (String, String) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var colorKey by remember { mutableStateOf(initial?.colorKey ?: "salvia") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(name, { name = it }, stringResource(R.string.area_name_hint), style = Meraki.type.reading, singleLine = true)
        FieldLabel(stringResource(R.string.field_color))
        ColorPicker(colorKey) { colorKey = it }
        Text(stringResource(R.string.area_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FormButtons(name.isNotBlank(), { onSave(name.trim(), colorKey) }, onDelete)
    }
}

@Composable
fun PracticeForm(data: MerakiData, initial: Practice?, defaultProjectId: String?, onSave: (Practice) -> Unit, onDelete: (() -> Unit)?) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var projectId by remember { mutableStateOf(initial?.projectId ?: defaultProjectId) }
    var colorKey by remember { mutableStateOf(initial?.colorKey ?: "salvia") }
    var kind by remember { mutableStateOf(initial?.rhythm?.kind ?: RhythmKind.TimesPerWeek) }
    var times by remember { mutableIntStateOf(initial?.rhythm?.timesPerWeek ?: 3) }
    var days by remember { mutableStateOf(initial?.rhythm?.days ?: setOf(1, 3, 5)) }
    var paused by remember { mutableStateOf(initial?.paused ?: false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(title, { title = it }, stringResource(R.string.practice_title_hint), style = Meraki.type.reading, singleLine = true)
        FieldLabel(stringResource(R.string.field_rhythm))
        ChipRow {
            Chip(stringResource(R.string.rhythm_times), kind == RhythmKind.TimesPerWeek, { kind = RhythmKind.TimesPerWeek })
            Chip(stringResource(R.string.rhythm_weekdays), kind == RhythmKind.Weekdays, { kind = RhythmKind.Weekdays })
            Chip(stringResource(R.string.rhythm_daily), kind == RhythmKind.Daily, { kind = RhythmKind.Daily })
        }
        when (kind) {
            RhythmKind.TimesPerWeek -> ChipRow { (1..7).forEach { n -> Chip("$n×", times == n, { times = n }) } }
            RhythmKind.Weekdays -> ChipRow {
                (1..7).forEach { d ->
                    val label = LocalDate.of(2026, 1, 5).plusDays((d - 1).toLong()).weekdayShort()
                    Chip(label, d in days, { days = if (d in days && days.size > 1) days - d else days + d })
                }
            }
            RhythmKind.Daily -> {}
        }
        FieldLabel(stringResource(R.string.field_project))
        ProjectChooser(data, projectId, { projectId = it }, stringResource(R.string.project_none))
        if (projectId == null) {
            FieldLabel(stringResource(R.string.field_color))
            ColorPicker(colorKey) { colorKey = it }
        }
        if (initial != null) {
            FieldLabel(stringResource(R.string.field_status))
            ChipRow {
                Chip(stringResource(R.string.practice_running), !paused, { paused = false })
                Chip(stringResource(R.string.practice_paused), paused, { paused = true })
            }
        }
        Text(stringResource(R.string.practice_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FormButtons(title.isNotBlank(), {
            onSave(
                Practice(
                    id = "", title = title.trim(), projectId = projectId, colorKey = colorKey,
                    rhythm = Rhythm(kind, times, days), startDate = LocalDate.MIN, paused = paused,
                    createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
                ),
            )
        }, onDelete)
    }
}

data class NoteValues(val text: String, val projectId: String?, val day: LocalDate, val minutes: Int?)

@Composable
fun NoteForm(data: MerakiData, initial: Entry?, defaultProjectId: String?, today: LocalDate, onSave: (NoteValues) -> Unit, onDelete: (() -> Unit)?) {
    var text by remember { mutableStateOf(initial?.text ?: "") }
    var projectId by remember { mutableStateOf(initial?.projectId ?: defaultProjectId) }
    var day by remember { mutableStateOf(initial?.day ?: today) }
    var minutes by remember { mutableStateOf(initial?.minutes?.toString() ?: "") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(text, { text = it }, stringResource(R.string.note_hint), style = Meraki.type.reading, minLines = 3)
        FieldLabel(stringResource(R.string.field_project))
        ProjectChooser(data, projectId, { projectId = it }, stringResource(R.string.project_none))
        FieldLabel(stringResource(R.string.field_day))
        DateChooser(day, { day = it ?: today }, today, null, quick = listOf(today, today.minusDays(1)))
        FieldLabel(stringResource(R.string.field_minutes))
        ChipRow {
            listOf(15, 30, 45, 60, 90, 120).forEach { m -> Chip(app.meraki.ui.rows.formatMinutes(m), minutes == m.toString(), { minutes = if (minutes == m.toString()) "" else m.toString() }) }
        }
        MerakiTextField(minutes, { v -> minutes = v.filter { it.isDigit() }.take(4) }, stringResource(R.string.minutes_hint), singleLine = true, number = true)
        FormButtons(text.isNotBlank(), { onSave(NoteValues(text.trim(), projectId, day, minutes.toIntOrNull()?.takeIf { it > 0 })) }, onDelete)
    }
}
