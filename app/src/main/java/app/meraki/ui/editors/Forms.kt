package app.meraki.ui.editors

import androidx.compose.foundation.layout.*
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import app.meraki.ui.garden.SpeciesPicker
import app.meraki.ui.rows.hhmm
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIcon
import app.meraki.designsystem.PixelIcons
import app.meraki.designsystem.ProjectPalette
import app.meraki.ui.common.*
import app.meraki.ui.rows.colorOf
import app.meraki.ui.rows.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun FormButtons(saveEnabled: Boolean, onSave: () -> Unit, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onDelete != null) {
            var confirm by remember { mutableStateOf(false) }
            PillButton(
                stringResource(if (confirm) R.string.action_confirm_delete else R.string.action_delete),
                onClick = { if (confirm) onDelete() else confirm = true },
                primary = false, danger = true, icon = PixelIcons.Delete,
            )
        }
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.action_save), onSave, enabled = saveEnabled, icon = PixelIcons.Check)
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
            PixelIcon(PixelIcons.Calendar, if (custom) Meraki.colors.onBrand else Meraki.colors.ink2, size = 16.dp)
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
            Chip(p.name, value == p.id, { onChange(p.id) }, leading = { ColorSwatch(data.colorOf(p), 12.dp) })
        }
    }
}

@Composable
fun TaskForm(data: MerakiData, initial: Task?, defaultProjectId: String?, defaultDate: LocalDate?, today: LocalDate, onSave: (Task) -> Unit, onDelete: (() -> Unit)?, defaultSectionId: String? = null, onCheck: (List<ChecklistItem>) -> Unit = {}) {
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var notes by rememberSaveable { mutableStateOf(initial?.notes ?: "") }
    var projectId by rememberSaveable { mutableStateOf(initial?.projectId ?: defaultProjectId) }
    var planned by rememberSaveable { mutableStateOf(if (initial != null) initial.plannedDate else defaultDate) }
    var deadline by rememberSaveable { mutableStateOf(initial?.deadline) }
    var start by rememberSaveable { mutableStateOf(initial?.startMinute) }
    var duration by rememberSaveable { mutableIntStateOf(initial?.durationMinutes ?: 60) }
    var sectionId by rememberSaveable { mutableStateOf(initial?.sectionId ?: defaultSectionId) }
    var remind by rememberSaveable { mutableStateOf(initial?.remindBefore) }
    var steps by rememberSaveable(stateSaver = jsonSaver<List<ChecklistItem>>()) { mutableStateOf(initial?.checklist ?: emptyList()) }
    var newStep by rememberSaveable { mutableStateOf("") }
    TrackChanges("task", listOf(title, notes, projectId, planned, deadline, start, duration, sectionId, remind, steps.map { it.text }, newStep))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(title, { title = it }, stringResource(R.string.task_title_hint), style = Meraki.type.reading)
        FieldLabel(stringResource(R.string.field_project))
        ProjectChooser(data, projectId, { if (it != projectId) sectionId = null; projectId = it }, stringResource(R.string.inbox_title))
        val sections = data.project(projectId)?.sections.orEmpty()
        if (sections.isNotEmpty()) {
            FieldLabel(stringResource(R.string.field_section))
            ChipRow {
                Chip(stringResource(R.string.section_none), sections.none { it.id == sectionId }, { sectionId = null })
                sections.filter { it.completedOn == null || it.id == sectionId }.forEach { s -> Chip(s.name, sectionId == s.id, { sectionId = s.id }) }
            }
        }
        FieldLabel(stringResource(R.string.field_planned))
        DateChooser(planned, { planned = it }, today, stringResource(R.string.date_none))
        if (planned != null) {
            FieldLabel(stringResource(R.string.field_time))
            TimeChooser(start, duration, { start = it }, { duration = it })
            if (start != null) {
                FieldLabel(stringResource(R.string.field_reminder))
                BeforeChooser(remind) { remind = it }
            }
        }
        if (initial != null) {
            FieldLabel(stringResource(R.string.field_checklist))
            ChecklistEditor(steps, newStep, { newStep = it }, { steps = it }, { steps = it; onCheck(it) })
        }
        MoreOptions(stringResource(if (initial == null) R.string.more_task else R.string.more_task_edit), startOpen = initial?.deadline != null || !initial?.notes.isNullOrBlank()) {
            FieldLabel(stringResource(R.string.field_deadline))
            DateChooser(deadline, { deadline = it }, today, stringResource(R.string.deadline_none), quick = emptyList())
            FieldLabel(stringResource(R.string.field_notes))
            MerakiTextField(notes, { notes = it }, stringResource(R.string.notes_hint), minLines = 2)
            if (initial == null) {
                FieldLabel(stringResource(R.string.field_checklist))
                ChecklistEditor(steps, newStep, { newStep = it }, { steps = it }, { steps = it })
            }
        }
        FormButtons(title.isNotBlank(), {
            onSave(Task(id = "", title = title.trim(), projectId = projectId, notes = notes.trim(), plannedDate = planned, deadline = deadline, startMinute = start.takeIf { planned != null }, durationMinutes = duration,
                sectionId = sectionId, remindBefore = remind.takeIf { planned != null && start != null },
                // um passo escrito e não adicionado entra também: ninguém perde o que digitou
                checklist = (steps + ChecklistItem(newStep)).map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() },
                createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH))
        }, onDelete)
    }
}

@Composable
fun ProjectForm(data: MerakiData, initial: Project?, defaultAreaId: String?, today: LocalDate, onSave: (Project) -> Unit, onDelete: (() -> Unit)?) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var description by rememberSaveable { mutableStateOf(initial?.description ?: "") }
    var areaId by rememberSaveable { mutableStateOf(initial?.areaId ?: defaultAreaId) }
    val suggested = rememberSaveable { data.unusedColor() }
    var colorKey by rememberSaveable { mutableStateOf(initial?.colorKey ?: data.area(defaultAreaId)?.colorKey ?: suggested) }
    var state by rememberSaveable { mutableStateOf(initial?.state ?: ProjectState.Active) }
    var targetDate by rememberSaveable { mutableStateOf(initial?.targetDate) }
    TrackChanges("project", listOf(name, description, areaId, colorKey, state, targetDate))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(name, { name = it }, stringResource(R.string.project_name_hint), style = Meraki.type.reading, singleLine = true)
        FieldLabel(stringResource(R.string.field_area))
        ChipRow {
            Chip(stringResource(R.string.area_none), areaId == null, { areaId = null })
            data.liveAreas.forEach { a -> Chip(a.name, areaId == a.id, { areaId = a.id }) }
        }
        FieldLabel(stringResource(R.string.field_color))
        ColorPicker(colorKey) { colorKey = it }
        if (initial != null) StateChooser(state) { state = it }
        MoreOptions(stringResource(R.string.more_project), startOpen = initial?.targetDate != null || !initial?.description.isNullOrBlank()) {
            if (initial == null) StateChooser(state) { state = it }
            FieldLabel(stringResource(R.string.field_description))
            MerakiTextField(description, { description = it }, stringResource(R.string.project_description_hint), minLines = 2)
            FieldLabel(stringResource(R.string.field_project_deadline))
            DateChooser(targetDate, { targetDate = it }, today, stringResource(R.string.deadline_none), quick = emptyList())
        }
        if (initial == null) Text(stringResource(R.string.project_goals_later), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        FormButtons(name.isNotBlank(), {
            onSave(Project(id = "", name = name.trim(), areaId = areaId, colorKey = colorKey, state = state, description = description.trim(), targetDate = targetDate, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH))
        }, onDelete)
    }
}

@Composable
private fun StateChooser(state: ProjectState, onChange: (ProjectState) -> Unit) {
    FieldLabel(stringResource(R.string.field_state))
    ChipRow { ProjectState.entries.forEach { s -> Chip(s.label(), state == s, { onChange(s) }) } }
}

/**
 * O que é opcional num formulário, recolhido e dizendo o que há dentro. Já vem aberto quando algum
 * desses campos está preenchido, para nada do que foi escrito parecer que sumiu.
 */
@Composable
private fun MoreOptions(summary: String, startOpen: Boolean, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    if (!open) {
        AddRow(stringResource(R.string.more_options, summary)) { open = true }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/**
 * Uma meta do projeto: o que se quer alcançar num período (esta semana, este mês ou datas
 * escolhidas). Separada da frequência, que fica nas práticas: uma diz "para quê", a outra "quanto".
 * Qualitativa (desenvolver algo), concreta (uma entrega) ou quantitativa (um número).
 */
@Composable
fun GoalForm(initial: Goal?, today: LocalDate, onSave: (Goal) -> Unit, onDelete: (() -> Unit)?, firstDay: Int = 1) {
    var goal by rememberSaveable(stateSaver = jsonSaver<Goal>()) { mutableStateOf(initial ?: Goal(period = GoalPeriod.Week).let { g -> Goal.range(GoalPeriod.Week, today, firstDay).let { (a, b) -> g.copy(start = a, end = b) } }) }
    TrackChanges("goal", listOf(goal))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.goal_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        ChipRow {
            Chip(stringResource(R.string.goal_qualitative), goal.kind == GoalKind.Qualitative, { goal = goal.copy(kind = GoalKind.Qualitative) })
            Chip(stringResource(R.string.goal_concrete), goal.kind == GoalKind.Concrete, { goal = goal.copy(kind = GoalKind.Concrete) })
            Chip(stringResource(R.string.goal_quantitative), goal.kind == GoalKind.Quantitative, { goal = goal.copy(kind = GoalKind.Quantitative) })
        }
        MerakiTextField(
            goal.text, { goal = goal.copy(text = it) },
            stringResource(
                when (goal.kind) {
                    GoalKind.Qualitative -> R.string.goal_hint_qualitative
                    GoalKind.Concrete -> R.string.goal_hint_concrete
                    GoalKind.Quantitative -> R.string.goal_hint_quantitative
                },
            ),
            minLines = 2,
        )
        if (goal.kind == GoalKind.Quantitative) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Box(Modifier.width(110.dp)) {
                    MerakiTextField(goal.target?.toString() ?: "", { v -> goal = goal.copy(target = v.filter { it.isDigit() }.take(6).toIntOrNull()) }, stringResource(R.string.goal_target_hint), singleLine = true, number = true)
                }
                Box(Modifier.weight(1f)) {
                    MerakiTextField(goal.unit, { goal = goal.copy(unit = it.take(24)) }, stringResource(R.string.goal_unit_hint), singleLine = true)
                }
            }
        }
        FieldLabel(stringResource(R.string.field_goal_period))
        ChipRow {
            listOf(GoalPeriod.Week to R.string.goal_period_week, GoalPeriod.Month to R.string.goal_period_month, GoalPeriod.Custom to R.string.goal_period_custom).forEach { (p, label) ->
                Chip(stringResource(label), goal.period == p, {
                    goal = if (p == GoalPeriod.Custom) goal.copy(period = p, start = goal.start ?: today, end = goal.end)
                    else Goal.range(p, goal.start ?: today, firstDay).let { (a, b) -> goal.copy(period = p, start = a, end = b) }
                })
            }
        }
        if (goal.period == GoalPeriod.Custom) {
            FieldLabel(stringResource(R.string.field_goal_start))
            DateChooser(goal.start ?: today, { goal = goal.copy(start = it ?: today) }, today, null, quick = listOf(today))
            FieldLabel(stringResource(R.string.field_goal_deadline))
            DateChooser(goal.end, { goal = goal.copy(end = it) }, today, stringResource(R.string.deadline_none), quick = emptyList())
        } else {
            Text(stringResource(R.string.goal_period_range, goal.start?.dayMonth().orEmpty(), goal.end?.dayMonth().orEmpty()), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        }
        FormButtons(!goal.copy(text = goal.text.trim()).isBlank, {
            onSave(goal.copy(text = goal.text.trim(), unit = goal.unit.trim(), target = goal.target.takeIf { goal.kind == GoalKind.Quantitative }))
        }, onDelete)
    }
}

@Composable
fun AreaForm(initial: Area?, onSave: (String, String, String) -> Unit, onDelete: (() -> Unit)?, suggestedColor: String = "salvia") {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var colorKey by rememberSaveable { mutableStateOf(initial?.colorKey ?: suggestedColor) }
    val fallback = rememberSaveable { Species.of(initial?.plant ?: "", initial?.id ?: java.util.UUID.randomUUID().toString()).key }
    var plant by rememberSaveable { mutableStateOf(initial?.plant?.ifBlank { null } ?: fallback) }
    TrackChanges("area", listOf(name, colorKey, plant))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MerakiTextField(name, { name = it }, stringResource(R.string.area_name_hint), style = Meraki.type.reading, singleLine = true)
        FieldLabel(stringResource(R.string.field_plant))
        Text(stringResource(R.string.area_plant_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        SpeciesPicker(plant) { plant = it }
        FieldLabel(stringResource(R.string.field_color))
        ColorPicker(colorKey) { colorKey = it }
        Text(stringResource(R.string.area_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FormButtons(name.isNotBlank(), { onSave(name.trim(), colorKey, plant) }, onDelete)
    }
}

@Composable
fun PracticeForm(data: MerakiData, initial: Practice?, defaultProjectId: String?, onSave: (Practice) -> Unit, onDelete: (() -> Unit)?) {
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var projectId by rememberSaveable { mutableStateOf(initial?.projectId ?: defaultProjectId) }
    var colorKey by rememberSaveable { mutableStateOf(initial?.colorKey ?: data.project(defaultProjectId)?.colorKey ?: data.unusedColor()) }
    var kind by rememberSaveable { mutableStateOf(initial?.rhythm?.kind ?: RhythmKind.TimesPerWeek) }
    var times by rememberSaveable { mutableIntStateOf(initial?.rhythm?.timesPerWeek ?: 3) }
    var days by rememberSaveable { mutableStateOf(initial?.rhythm?.days ?: setOf(1, 3, 5)) }
    var paused by rememberSaveable { mutableStateOf(initial?.paused ?: false) }
    var areaId by rememberSaveable { mutableStateOf(initial?.areaId ?: data.project(defaultProjectId)?.areaId) }
    var abbr by rememberSaveable { mutableStateOf(initial?.abbr ?: "") }
    var slots by rememberSaveable(stateSaver = jsonSaver<List<Slot>>()) { mutableStateOf(initial?.slots ?: emptyList()) }
    var remindBefore by rememberSaveable { mutableStateOf(initial?.remindBefore) }
    var remindAt by rememberSaveable { mutableStateOf(initial?.remindAt) }
    TrackChanges("practice", listOf(title, projectId, colorKey, kind, times, days.sorted(), paused, areaId, abbr, slots, remindBefore, remindAt))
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
        FieldLabel(stringResource(R.string.field_times))
        if (kind == RhythmKind.TimesPerWeek) {
            Text(stringResource(R.string.slots_need_days), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        } else {
            SlotsEditor(if (kind == RhythmKind.Daily) (1..7).toSet() else days, slots) { slots = it }
        }
        val used = when (kind) { RhythmKind.TimesPerWeek -> emptySet(); RhythmKind.Daily -> (1..7).toSet(); RhythmKind.Weekdays -> days }
        val timed = used.count { d -> slots.any { it.day == d } }
        FieldLabel(stringResource(R.string.field_reminder))
        if (timed > 0) BeforeChooser(remindBefore) { remindBefore = it }
        if (timed == 0 || timed < used.size) {
            if (timed > 0) Text(stringResource(R.string.remind_untimed), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            HourChooser(remindAt) { remindAt = it }
        }
        FieldLabel(stringResource(R.string.field_project))
        ProjectChooser(data, projectId, { projectId = it }, stringResource(R.string.project_none))
        if (projectId == null && data.liveAreas.isNotEmpty()) {
            FieldLabel(stringResource(R.string.field_area))
            ChipRow {
                Chip(stringResource(R.string.area_none), areaId == null, { areaId = null })
                data.liveAreas.forEach { a -> Chip(a.name, areaId == a.id, { areaId = a.id }) }
            }
        }
        if (initial != null) {
            FieldLabel(stringResource(R.string.field_status))
            ChipRow {
                Chip(stringResource(R.string.practice_running), !paused, { paused = false })
                Chip(stringResource(R.string.practice_paused), paused, { paused = true })
            }
        }
        MoreOptions(stringResource(if (projectId == null) R.string.more_practice else R.string.more_practice_project), startOpen = initial != null && initial.abbr.isNotBlank() && initial.abbr != suggestAbbr(initial.title)) {
            AbbrField(abbr, { abbr = it }, title)
            if (projectId == null) {
                FieldLabel(stringResource(R.string.field_color))
                ColorPicker(colorKey) { colorKey = it }
            }
        }
        Text(stringResource(R.string.practice_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FormButtons(title.isNotBlank(), {
            onSave(
                Practice(
                    id = "", title = title.trim(), projectId = projectId, colorKey = data.project(projectId)?.colorKey ?: colorKey,
                    rhythm = Rhythm(kind, times, days), startDate = LocalDate.MIN, paused = paused,
                    areaId = if (projectId == null) areaId else null,
                    abbr = abbr.trim().ifBlank { suggestAbbr(title) },
                    slots = when (kind) {
                        RhythmKind.TimesPerWeek -> emptyList()
                        RhythmKind.Daily -> slots
                        RhythmKind.Weekdays -> slots.filter { it.day in days }
                    },
                    remindBefore = remindBefore.takeIf { timed > 0 }, remindAt = remindAt.takeIf { timed == 0 || timed < used.size },
                    createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
                ),
            )
        }, onDelete)
    }
}

data class NoteValues(val text: String, val projectId: String?, val day: LocalDate, val minutes: Int?)

@Composable
fun NoteForm(data: MerakiData, initial: Entry?, defaultProjectId: String?, today: LocalDate, onSave: (NoteValues) -> Unit, onDelete: (() -> Unit)?) {
    var text by rememberSaveable { mutableStateOf(initial?.text ?: "") }
    var projectId by rememberSaveable { mutableStateOf(initial?.projectId ?: defaultProjectId) }
    var day by rememberSaveable { mutableStateOf(initial?.day ?: today) }
    var minutes by rememberSaveable { mutableStateOf(initial?.minutes?.toString() ?: "") }
    TrackChanges("note", listOf(text, projectId, day, minutes))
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

/** Sugestão de abreviação (regra em [app.meraki.core.model.Abbr]). */
fun suggestAbbr(name: String): String = app.meraki.core.model.Abbr.suggest(name)

@Composable
private fun AbbrField(value: String, onChange: (String) -> Unit, name: String) {
    FieldLabel(stringResource(R.string.field_abbr))
    MerakiTextField(value, { onChange(it.take(8)) }, suggestAbbr(name).ifBlank { stringResource(R.string.abbr_hint) }, singleLine = true)
    Text(stringResource(R.string.abbr_help), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
}

/** Início e término do horário (as horas vêm do relógio; o término precisa ser depois do início). */
@Composable
fun TimeRangeChips(start: Int, minutes: Int, onChange: (start: Int, minutes: Int) -> Unit, modifier: Modifier = Modifier) {
    var picking by remember { mutableStateOf<Int?>(null) } // 0 = início, 1 = término
    var bad by remember { mutableStateOf(false) }
    val end = start + minutes // pode passar da meia-noite: hhmm() mostra a hora do dia seguinte
    Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(start.hhmm(), true, { bad = false; picking = 0 })
        Text("–", style = Meraki.type.label, color = Meraki.colors.ink2)
        Chip(end.hhmm(), true, { bad = false; picking = 1 })
    }
    if (bad) Text(stringResource(R.string.time_end_before), style = Meraki.type.caption, color = Meraki.colors.accent)
    when (picking) {
        0 -> TimeDialog(start, { s -> onChange(s, minutes); picking = null }, { picking = null }) // o término anda junto: a duração fica
        1 -> TimeDialog(end % (24 * 60), { e ->
            // término depois do início; antes dele vale como "no dia seguinte" (até 12 h), senão é recusado
            val m = if (e > start) e - start else e + 24 * 60 - start
            if (e > start || m <= 12 * 60) onChange(start, m) else bad = true
            picking = null
        }, { picking = null })
    }
}

/** Horário opcional de uma atividade: sem horário, ou início e término. */
@Composable
fun TimeChooser(start: Int?, duration: Int, onStart: (Int?) -> Unit, onDuration: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    ChipRow {
        Chip(stringResource(R.string.time_none), start == null, { onStart(null) })
        if (start == null) Chip(stringResource(R.string.time_pick), false, { picking = true })
    }
    if (start != null) TimeRangeChips(start, duration, { s, m -> onStart(s); onDuration(m) })
    if (picking) TimeDialog(9 * 60, { onStart(it); picking = false }, { picking = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Meraki.colors.surface,
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        text = { TimePicker(state = state) },
    )
}

/** Horário de cada dia da prática: aparece no widget e no quadro semanal. */
@Composable
private fun SlotsEditor(days: Set<Int>, slots: List<Slot>, onChange: (List<Slot>) -> Unit) {
    var picking by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        days.sorted().forEach { d ->
            val slot = slots.firstOrNull { it.day == d }
            val label = LocalDate.of(2026, 1, 5).plusDays((d - 1).toLong()).weekdayShort()
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = app.meraki.designsystem.PixelLabel, color = Meraki.colors.ink2, modifier = Modifier.width(44.dp))
                if (slot == null) Chip(stringResource(R.string.time_none), false, { picking = d })
                else {
                    TimeRangeChips(slot.start, slot.minutes, { s, m -> onChange(slots.map { if (it.day == d) it.copy(start = s, minutes = m) else it }) })
                    Chip("×", false, { onChange(slots.filter { it.day != d }) })
                }
            }
        }
        val first = slots.firstOrNull { it.day in days }
        if (first != null && days.size > 1 && days.any { d -> slots.none { it.day == d } }) {
            Chip(stringResource(R.string.slots_copy_all), false, { onChange(days.map { d -> slots.firstOrNull { it.day == d } ?: first.copy(day = d) }) })
        }
    }
    picking?.let { d ->
        val current = slots.firstOrNull { it.day == d }
        TimeDialog(current?.start ?: slots.firstOrNull()?.start ?: 9 * 60, { m ->
            val minutes = current?.minutes ?: slots.firstOrNull()?.minutes ?: 60
            onChange(slots.filter { it.day != d } + Slot(d, m, minutes))
            picking = null
        }, { picking = null })
    }
}

/** Uma cor da paleta que nenhuma área, projeto ou prática usa ainda (ou a menos usada). */
fun MerakiData.unusedColor(): String {
    val used = (liveAreas.map { it.colorKey } + liveProjects.map { it.colorKey } + livePractices.filter { it.projectId == null }.map { it.colorKey })
        .groupingBy { it }.eachCount()
    return ProjectPalette.all.minByOrNull { used[it.key] ?: 0 }!!.key
}
