package app.meraki.ui.editors

import app.meraki.ui.rows.hhmm
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.Meraki
import app.meraki.ui.common.*
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.ui.garden.HealthTag
import app.meraki.ui.garden.speciesName
import app.meraki.ui.garden.stageName
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SheetValue
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** O que está aberto na folha inferior. */
@Serializable
sealed interface Sheet {
    @Serializable data class Capture(val tab: CaptureTab = CaptureTab.Task, val projectId: String? = null, @Serializable(LocalDateSerializer::class) val date: LocalDate? = null, val areaId: String? = null, val sectionId: String? = null) : Sheet
    @Serializable data class EditTask(val id: String) : Sheet
    @Serializable data class EditProject(val id: String) : Sheet
    @Serializable data class EditPractice(val id: String) : Sheet
    @Serializable data class EditEntry(val id: String) : Sheet
    @Serializable data class Area(val id: String?) : Sheet
    /** Depois de concluir: o que foi feito, como no diário. */
    @Serializable data class Describe(val entryId: String) : Sheet
    @Serializable data class MissInfo(val id: String) : Sheet
    /** Registro em três estados de uma prática (num dia) ou de uma atividade (no seu dia). */
    @Serializable data class Mark(val practiceId: String? = null, val taskId: String? = null, @Serializable(LocalDateSerializer::class) val day: LocalDate? = null) : Sheet
    @Serializable data class Plant(val areaId: String) : Sheet
    /** Uma meta de um projeto (nova, com [goalId] nulo). */
    @Serializable data class Goal(val projectId: String, val goalId: String? = null) : Sheet
    /** Uma seção de um projeto (nova, com [sectionId] nulo). */
    @Serializable data class Section(val projectId: String, val sectionId: String? = null) : Sheet
    @Serializable data object Guide : Sheet
    /** Como são calculadas as porcentagens (Ajustes › Sobre). */
    @Serializable data object Percent : Sheet
    /** Períodos de exceção (D-053). */
    @Serializable data object Respite : Sheet
}

enum class CaptureTab { Task, Practice, Note, Project }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheet(
    sheet: Sheet,
    data: MerakiData,
    repo: MerakiRepository,
    today: LocalDate,
    onClose: () -> Unit,
    onProjectCreated: (String) -> Unit = {},
    onDescribe: (String) -> Unit = {},
    onOpen: (Sheet) -> Unit = {},
) {
    val drafts = remember { mutableStateMapOf<String, Boolean>() }
    var asking by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Arrastar para baixo, tocar fora ou voltar não joga fora o que se escreveu sem perguntar.
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { v ->
        val lose = v == SheetValue.Hidden && drafts.values.any { it }
        if (lose) asking = true
        !lose
    })
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        containerColor = Meraki.colors.surface,
        title = { Text(stringResource(R.string.draft_title), style = Meraki.type.title, color = Meraki.colors.ink) },
        text = { Text(stringResource(R.string.draft_body), style = Meraki.type.support, color = Meraki.colors.ink2) },
        confirmButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.draft_keep), color = Meraki.colors.ink) } },
        dismissButton = { TextButton(onClick = { asking = false; onClose() }) { Text(stringResource(R.string.draft_discard), color = Meraki.colors.accent) } },
    )
    ModalBottomSheet(
        onDismissRequest = { if (drafts.values.any { it }) { asking = true; scope.launch { state.show() } } else onClose() },
        sheetState = state,
        containerColor = Meraki.colors.surface,
        contentColor = Meraki.colors.ink,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CompositionLocalProvider(LocalDrafts provides drafts) { when (sheet) {
                is Sheet.Capture -> CaptureContent(sheet, data, repo, today, onClose, onProjectCreated)
                is Sheet.EditTask -> data.liveTasks.firstOrNull { it.id == sheet.id }?.let { task ->
                    Heading(stringResource(R.string.sheet_edit_task))
                    TaskForm(data, task, null, null, today, { v ->
                        repo.saveTask(task) { it.fromForm(v) }
                        onClose()
                    }, { repo.deleteTask(task.id); onClose() }, onCheck = { steps ->
                        // riscar um passo já vale na hora, sem precisar salvar o resto
                        repo.saveTask(task) { t -> if (t.checklist.map { it.text } == steps.map { it.text }) t.copy(checklist = steps) else t }
                    })
                }
                is Sheet.EditProject -> data.liveProjects.firstOrNull { it.id == sheet.id }?.let { project ->
                    Heading(stringResource(R.string.sheet_edit_project))
                    ProjectForm(data, project, null, today, { v ->
                        repo.saveProject(project) { it.fromForm(v) }
                        onClose()
                    }, { repo.deleteProject(project.id); onClose() })
                }
                is Sheet.EditPractice -> data.livePractices.firstOrNull { it.id == sheet.id }?.let { practice ->
                    Heading(stringResource(R.string.sheet_edit_practice))
                    PracticeForm(data, practice, null, { v ->
                        repo.savePractice(practice) { it.fromForm(v) }
                        onClose()
                    }, { repo.deletePractice(practice.id); onClose() })
                }
                is Sheet.EditEntry -> data.liveEntries.firstOrNull { it.id == sheet.id }?.let { entry ->
                    Heading(stringResource(R.string.sheet_edit_entry))
                    NoteForm(data, entry, null, today, { v ->
                        repo.saveNote(entry, v.day, v.text, v.projectId, v.minutes)
                        onClose()
                    }, { repo.deleteEntry(entry.id); onClose() })
                }
                is Sheet.Area -> {
                    val area = sheet.id?.let { id -> data.liveAreas.firstOrNull { it.id == id } }
                    Heading(stringResource(if (area == null) R.string.sheet_new_area else R.string.sheet_edit_area))
                    AreaForm(area, { name, color, plant -> repo.saveArea(area?.id, name, color, plant); onClose() }, area?.let { a -> { repo.deleteArea(a.id); onClose() } }, suggestedColor = data.unusedColor())
                }
                is Sheet.Describe -> data.liveEntries.firstOrNull { it.id == sheet.entryId }?.let { entry ->
                    DescribeContent(entry, repo, onClose)
                }
                is Sheet.MissInfo -> data.misses.firstOrNull { it.id == sheet.id && it.isOpen }?.let { miss ->
                    MissContent(miss, data, repo, today, onClose, onDescribe)
                }
                is Sheet.Mark -> MarkContent(sheet, data, repo, today, onClose)
                Sheet.Guide -> GuideContent()
                Sheet.Percent -> PercentContent()
                Sheet.Respite -> RespiteContent(data, repo, today)
                is Sheet.Goal -> data.project(sheet.projectId)?.let { project ->
                    val goal = project.goals.firstOrNull { it.id == sheet.goalId }
                    Heading(stringResource(if (goal == null) R.string.sheet_new_goal else R.string.sheet_edit_goal))
                    Text(project.name, style = Meraki.type.support, color = Meraki.colors.ink2)
                    GoalForm(goal, today, { g -> repo.saveGoal(project.id, g); onClose() }, goal?.let { g -> { repo.deleteGoal(project.id, g.id); onClose() } }, data.settings.weekStartsOn)
                }
                is Sheet.Section -> data.project(sheet.projectId)?.let { project ->
                    val section = project.sections.firstOrNull { it.id == sheet.sectionId }
                    if (section == null && sheet.sectionId != null) return@let
                    Heading(stringResource(if (section == null) R.string.sheet_new_section else R.string.sheet_edit_section))
                    Text(project.name, style = Meraki.type.support, color = Meraki.colors.ink2)
                    SectionForm(
                        project, section, today,
                        onSave = { name, done -> repo.saveSection(project.id, section?.id, name, done); onClose() },
                        onMove = { by -> section?.let { repo.moveSection(project.id, it.id, by) } },
                        onDelete = section?.let { s -> { repo.deleteSection(project.id, s.id); onClose() } },
                    )
                }
                is Sheet.Plant -> data.area(sheet.areaId)?.let { area ->
                    PlantContent(area, data, today, repo, onClose, onEditArea = { onOpen(Sheet.Area(area.id)) })
                }
            } }
        }
    }
}

/*
 * O que o formulário edita passa inteiro para o item salvo (id, datas de criação, conclusão e início
 * ficam como estão). Copiar campo a campo à mão fez horários, abreviações e áreas se perderem.
 */
internal fun Task.fromForm(v: Task) = copy(
    title = v.title, projectId = v.projectId, notes = v.notes, plannedDate = v.plannedDate, deadline = v.deadline,
    startMinute = v.startMinute, durationMinutes = v.durationMinutes,
    sectionId = v.sectionId, checklist = v.checklist, remindBefore = v.remindBefore,
)

internal fun Project.fromForm(v: Project) = copy(
    name = v.name, areaId = v.areaId, colorKey = v.colorKey, state = v.state, description = v.description,
    targetDate = v.targetDate,
)

internal fun Practice.fromForm(v: Practice) = copy(
    title = v.title, projectId = v.projectId, colorKey = v.colorKey, rhythm = v.rhythm, paused = v.paused,
    areaId = v.areaId, abbr = v.abbr, slots = v.slots, remindBefore = v.remindBefore, remindAt = v.remindAt,
)

@Composable
private fun Heading(text: String) {
    Text(text, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
}

@Composable
private fun CaptureContent(sheet: Sheet.Capture, data: MerakiData, repo: MerakiRepository, today: LocalDate, onClose: () -> Unit, onProjectCreated: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(sheet.tab) }
    ChipRow {
        Chip(stringResource(R.string.capture_task), tab == CaptureTab.Task, { tab = CaptureTab.Task })
        Chip(stringResource(R.string.capture_practice), tab == CaptureTab.Practice, { tab = CaptureTab.Practice })
        Chip(stringResource(R.string.capture_note), tab == CaptureTab.Note, { tab = CaptureTab.Note })
        Chip(stringResource(R.string.capture_project), tab == CaptureTab.Project, { tab = CaptureTab.Project })
    }
    Text(
        stringResource(
            when (tab) {
                CaptureTab.Task -> R.string.capture_task_help
                CaptureTab.Practice -> R.string.capture_practice_help
                CaptureTab.Note -> R.string.capture_note_help
                CaptureTab.Project -> R.string.capture_project_help
            },
        ),
        style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp),
    )
    Spacer(Modifier.height(4.dp))
    // trocar de aba para olhar e voltar não apaga o que já foi escrito
    rememberSaveableStateHolder().SaveableStateProvider(tab.name) { when (tab) {
        CaptureTab.Task -> key("task") {
            TaskForm(data, null, sheet.projectId, sheet.date ?: today, today, { v ->
                repo.saveTask(null) { it.fromForm(v) }
                onClose()
            }, null, defaultSectionId = sheet.sectionId)
        }
        CaptureTab.Practice -> key("practice") {
            PracticeForm(data, null, sheet.projectId, { v ->
                repo.savePractice(null) { it.fromForm(v).copy(paused = false) }
                onClose()
            }, null)
        }
        CaptureTab.Note -> key("note") {
            NoteForm(data, null, sheet.projectId, sheet.date ?: today, { v ->
                repo.saveNote(null, v.day, v.text, v.projectId, v.minutes)
                onClose()
            }, null)
        }
        CaptureTab.Project -> key("project") {
            ProjectForm(data, null, sheet.areaId, today, { v ->
                val id = repo.saveProject(null) { it.fromForm(v) }
                onClose()
                onProjectCreated(id)
            }, null)
        }
    } }
}

@Composable
private fun DescribeContent(entry: Entry, repo: MerakiRepository, onClose: () -> Unit) {
    var note by rememberSaveable { mutableStateOf(entry.note) }
    var minutes by rememberSaveable { mutableStateOf(entry.minutes?.toString() ?: "") }
    TrackChanges("describe", listOf(note, minutes))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).pixelPanel(Meraki.colors.brand, darken(Meraki.colors.brand, 0.3f), darken(Meraki.colors.brand, 0.45f), radius = 10.dp, depth = 3.dp), contentAlignment = Alignment.Center) {
            PixelIcon(PixelIcons.Check, Meraki.colors.onBrand, size = 20.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(R.string.describe_title), style = Meraki.type.title, color = Meraki.colors.ink)
            Text(entry.text, style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
    MerakiTextField(note, { note = it }, stringResource(R.string.describe_hint), style = Meraki.type.reading, minLines = 3)
    FieldLabel(stringResource(R.string.field_minutes))
    ChipRow {
        listOf(15, 30, 45, 60, 90, 120).forEach { m -> Chip(app.meraki.ui.rows.formatMinutes(m), minutes == m.toString(), { minutes = if (minutes == m.toString()) "" else m.toString() }) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(stringResource(R.string.describe_skip), onClose, primary = false)
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.action_save), { repo.describeEntry(entry.id, note.trim(), minutes.toIntOrNull()); onClose() }, icon = PixelIcons.Check)
    }
}

@Composable
private fun MissContent(miss: Miss, data: MerakiData, repo: MerakiRepository, today: LocalDate, onClose: () -> Unit, onDescribe: (String) -> Unit) {
    val title = data.practice(miss.practiceId)?.title ?: data.task(miss.taskId)?.title ?: ""
    val end = MakeUp.deadline(data, miss)
    Heading(stringResource(R.string.miss_sheet_title))
    Text(title, style = Meraki.type.reading, color = Meraki.colors.ink)
    Text(
        stringResource(R.string.miss_sheet_body, miss.day.weekdayName() + ", " + miss.day.dayMonth(), app.meraki.ui.rows.makeUpWhen(miss, data, today), end.weekdayName()),
        style = Meraki.type.support, color = Meraki.colors.ink2,
    )
    MakeUpScheduler(miss, data, repo, today)
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.miss_do_now), {
            val id = repo.resolveMiss(miss.id)
            onClose()
            if (id != null) onDescribe(id)
        }, icon = PixelIcons.Check)
    }
    Text(stringResource(R.string.miss_week_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
}

@Composable
private fun PlantContent(area: app.meraki.core.model.Area, data: MerakiData, today: LocalDate, repo: MerakiRepository, onClose: () -> Unit, onEditArea: () -> Unit) {
    val plant = data.areaPlants(today)[area.id] ?: return
    val look = plant.look()
    Row(verticalAlignment = Alignment.Bottom) {
        SpeciesPlant(look, Modifier.size(width = 110.dp, height = 128.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(area.name, style = Meraki.type.title, color = Meraki.colors.ink)
            Text(speciesName(plant.species) + " · " + stageName(plant.stage, plant.species), style = Meraki.type.support, color = Meraki.colors.ink2)
            HealthTag(plant)
        }
    }
    FieldLabel(stringResource(R.string.plant_care))
    ProgressBar(plant.care.toFloat(), ProjectPalette.byKey("salvia"), segments = 20)
    Text(stringResource(R.string.plant_care_help, (plant.care * 100).toInt(), plant.week?.percent?.let { "$it%" } ?: "–"), style = Meraki.type.support, color = Meraki.colors.ink2)
    Text(
        stringResource(if (plant.species.fruits) R.string.plant_peak_fruit else R.string.plant_peak_flower),
        style = Meraki.type.support, color = Meraki.colors.ink2,
    )
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(stringResource(R.string.plant_change), onEditArea, primary = false, icon = PixelIcons.Edit)
        Spacer(Modifier.weight(1f))
        if (plant.health == Health.Dead) PillButton(stringResource(R.string.plant_replant), { repo.replant(area.id); onClose() }, icon = PixelIcons.Flower)
    }
}

/**
 * Como são calculadas as porcentagens (D-028/D-029): o que conta, por que o futuro fica de fora,
 * como hoje entra, a regra do "N× por semana", projetos e áreas, e um exemplo com números.
 */
@Composable
private fun PercentContent() {
    Heading(stringResource(R.string.about_percent_title))
    listOf(
        R.string.pct_what to R.string.pct_what_body,
        R.string.pct_future to R.string.pct_future_body,
        R.string.pct_today to R.string.pct_today_body,
        R.string.pct_times to R.string.pct_times_body,
        R.string.pct_scopes to R.string.pct_scopes_body,
        R.string.pct_makeup to R.string.pct_makeup_body,
    ).forEach { (title, body) ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            Text(stringResource(body), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
    Text(stringResource(R.string.pct_formula), style = Meraki.type.bodyStrong, color = Meraki.colors.accent)
    Spacer(Modifier.height(4.dp))
    Text(stringResource(R.string.pct_example_title), style = Meraki.type.title, color = Meraki.colors.ink)
    Text(stringResource(R.string.pct_example_intro), style = Meraki.type.support, color = Meraki.colors.ink2)
    val bg = Meraki.colors.sunken
    Column(
        Modifier.fillMaxWidth().pixelPanel(bg, darken(bg, 0.1f), Color.Transparent, radius = 16.dp, depth = 0.dp).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            R.string.pct_ex_1 to "1 / 2",
            R.string.pct_ex_2 to "1 / 1",
            R.string.pct_ex_3 to "1 / 1",
            R.string.pct_ex_4 to "1 / 1",
            R.string.pct_ex_5 to "0 / 1",
            R.string.pct_ex_6 to "—",
        ).forEach { (line, value) ->
            Row(verticalAlignment = Alignment.Top) {
                Text(stringResource(line), style = Meraki.type.support, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Text(value, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            }
        }
        Divider()
        Row {
            Text(stringResource(R.string.pct_ex_total), style = Meraki.type.bodyStrong, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
            Text("4 / 6 = 66%", style = Meraki.type.bodyStrong, color = Meraki.colors.accent)
        }
    }
    Text(stringResource(R.string.pct_example_after), style = Meraki.type.support, color = Meraki.colors.ink2)
}

/** Como o Meraki se organiza: cada elemento com a pergunta que ele responde. */
@Composable
private fun GuideContent() {
    Heading(stringResource(R.string.guide_title))
    val items = listOf(
        Triple(PixelIcons.Garden, R.string.guide_area, R.string.guide_area_body),
        Triple(PixelIcons.Projects, R.string.guide_project, R.string.guide_project_body),
        Triple(PixelIcons.Goal, R.string.guide_goal, R.string.guide_goal_body),
        Triple(PixelIcons.Flower, R.string.guide_practice, R.string.guide_practice_body),
        Triple(PixelIcons.Check, R.string.guide_task, R.string.guide_task_body),
        Triple(PixelIcons.Note, R.string.guide_record, R.string.guide_record_body),
    )
    items.forEachIndexed { i, (icon, title, body) ->
        Row(Modifier.padding(start = (if (i in 1..4) 14 * minOf(i, 2) else 0).dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).pixelPanel(Meraki.colors.sunken, Meraki.colors.line, Meraki.colors.shadow, radius = 10.dp, depth = 0.dp), contentAlignment = Alignment.Center) {
                PixelIcon(icon, Meraki.colors.accent, size = 18.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                Text(stringResource(body), style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
    }
    GuideExample()
}

/**
 * Um exemplo inteiro, com dados fictícios: um estudo de literatura do jeito que ele fica no app,
 * da área até o registro, mostrando onde cada coisa mora e como a meta e a frequência se separam.
 */
@Composable
private fun GuideExample() {
    val accent = ProjectPalette.byKey("ameixa")
    Spacer(Modifier.height(6.dp))
    Text(stringResource(R.string.guide_example_title), style = Meraki.type.title, color = Meraki.colors.ink)
    Text(stringResource(R.string.guide_example_intro), style = Meraki.type.support, color = Meraki.colors.ink2)
    val bg = if (Meraki.colors.isDark) accent.darkSurface else accent.tint
    Column(
        Modifier.fillMaxWidth().pixelPanel(bg, darken(bg, 0.15f), darken(bg, 0.22f), radius = 18.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExampleLine(PixelIcons.Garden, R.string.guide_ex_area_label, R.string.guide_ex_area)
        ExampleLine(PixelIcons.Projects, R.string.guide_ex_project_label, R.string.guide_ex_project, indent = 1)
        ExampleLine(PixelIcons.Goal, R.string.guide_ex_goal_label, R.string.guide_ex_goal, indent = 2)
        Row(Modifier.padding(start = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ShareBar(0.5, 0.0, height = 6.dp) }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.guide_ex_goal_progress), style = Meraki.type.caption, color = Meraki.colors.ink2)
        }
        ExampleLine(PixelIcons.Flower, R.string.guide_ex_practice_label, R.string.guide_ex_practice, indent = 2)
        Row(Modifier.padding(start = 64.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(MarkColors.Done, MarkColors.Neutral, MarkColors.Done, Meraki.colors.surface, Meraki.colors.surface, Meraki.colors.surface, Meraki.colors.surface).forEachIndexed { i, c ->
                Box(Modifier.size(22.dp).pixelPanel(c, darken(c, 0.25f), Color.Transparent, radius = 7.dp, depth = 0.dp), contentAlignment = Alignment.Center) {
                    when (i) {
                        0, 2 -> PixelIcon(PixelIcons.Check, Color.White, size = 12.dp)
                        1 -> PixelIcon(PixelIcons.Dash, Color.White, size = 11.dp)
                    }
                }
            }
        }
        ExampleLine(PixelIcons.Check, R.string.guide_ex_task_label, R.string.guide_ex_task, indent = 2)
        ExampleLine(PixelIcons.Note, R.string.guide_ex_record_label, R.string.guide_ex_record, indent = 2)
    }
    Text(stringResource(R.string.guide_ex_reading), style = Meraki.type.support, color = Meraki.colors.ink2)
}

@Composable
private fun ExampleLine(icon: PixelIconData, label: Int, text: Int, indent: Int = 0) {
    Row(Modifier.padding(start = (indent * 16).dp), verticalAlignment = Alignment.Top) {
        PixelIcon(icon, Meraki.colors.accent, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(label).uppercase(PtBr), style = pixelLabel(0.7f), color = Meraki.colors.ink2)
            Text(stringResource(text), style = Meraki.type.body, color = Meraki.colors.ink)
        }
    }
}

/** Dia (só os que restam na semana da falta, D-033) e horário livre para repor. */
@Composable
internal fun MakeUpScheduler(miss: Miss, data: MerakiData, repo: MerakiRepository, today: LocalDate) {
    val end = MakeUp.deadline(data, miss)
    // Só os dias que restam na semana da falta (D-033): a reposição não atravessa a semana.
    val days = generateSequence(today) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
    if (days.size > 1) {
        FieldLabel(stringResource(R.string.miss_choose_day))
        var picked by remember { mutableStateOf(MakeUp.dueOn(data, miss)?.coerceAtLeast(today) ?: end) }
        ChipRow {
            days.forEach { d ->
                val isMakeUpDay = d.dayOfWeek.value in data.settings.makeUpDays
                Chip(
                    (if (d == today) stringResource(R.string.day_today) else d.weekdayShort()) + " " + d.dayOfMonth + (if (isMakeUpDay) " ★" else ""),
                    d == picked,
                    { picked = d; repo.rescheduleMiss(miss.id, d, miss.makeUpAt) },
                )
            }
        }
        Text(stringResource(R.string.miss_star_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
    }
    FieldLabel(stringResource(R.string.miss_choose_time))
    var at by remember { mutableStateOf(miss.makeUpAt) }
    var pickingTime by remember { mutableStateOf(false) }
    val day = (MakeUp.dueOn(data, miss) ?: end).coerceAtLeast(today)
    ChipRow {
        Chip(stringResource(R.string.miss_time_none), at == null, { at = null; repo.rescheduleMiss(miss.id, day, null) })
        // qualquer horário, escolhido no relógio
        Chip(at?.hhmm() ?: stringResource(R.string.time_pick), at != null, { pickingTime = true })
    }
    if (pickingTime) TimeDialog(at ?: 19 * 60, { m -> at = m; pickingTime = false; repo.rescheduleMiss(miss.id, day, m) }, { pickingTime = false })
}
