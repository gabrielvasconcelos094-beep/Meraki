package app.meraki.ui.projects

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.*
import app.meraki.ui.art.planterLook
import app.meraki.ui.common.*
import app.meraki.ui.rows.*
import app.meraki.ui.journal.DiaryDays
import app.meraki.ui.journal.SearchField
import app.meraki.ui.journal.matches
import java.time.LocalDate

interface ProjectActions {
    fun back()
    fun editProject(id: String)
    fun toggleTask(id: String)
    fun openTask(id: String)
    fun togglePractice(id: String, day: LocalDate)
    fun openPractice(id: String)
    fun openEntry(id: String)
    fun addTask(projectId: String?)
    fun addPractice(projectId: String)
    fun addNote(projectId: String)
}

/** Detalhe de um projeto; com `projectId` nulo, mostra "A organizar" (atividades sem projeto). */
@Composable
fun ProjectScreen(data: MerakiData, projectId: String?, today: LocalDate, actions: ProjectActions) {
    val project = data.project(projectId)
    if (projectId != null && project == null) {
        LaunchedEffect(Unit) { actions.back() }
        return
    }
    val tasks = data.liveTasks.filter { it.projectId == projectId }
    val pending = tasks.filter { !it.isDone }.sortedWith(compareBy(nullsLast()) { it.plannedDate ?: it.deadline })
    val done = tasks.filter { it.isDone }.sortedByDescending { it.doneAt }
    var showDone by rememberSaveable { mutableStateOf(false) }

    ScreenColumn(bottomSpace = 48.dp) {
        TopBar(actions::back, stringResource(R.string.action_back)) {
            if (project != null) IconTile(PixelIcons.Edit, stringResource(R.string.sheet_edit_project), { actions.editProject(project.id) })
        }
        if (project == null) {
            ScreenTitle(stringResource(R.string.inbox_title))
            Text(stringResource(R.string.inbox_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        } else {
            val color = data.colorOf(project)
            val planter = remember(data, today, project.id) { data.planterLook(project, today.minusDays(29)) }
            val bg = if (Meraki.colors.isDark) color.darkSurface else color.tint
            Column(
                Modifier.fillMaxWidth().pixelPanel(bg, darken(bg, 0.18f), darken(bg, 0.25f), radius = 18.dp).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val sub = listOfNotNull(project.abbr.ifBlank { null }, project.state.label(), data.area(project.areaId)?.name).joinToString(" · ")
                        Text(sub.uppercase(), style = PixelLabel, color = if (Meraki.colors.isDark) color.tint else color.deep)
                        Text(project.name, style = Meraki.type.display.copy(fontSize = Meraki.type.display.fontSize * 0.82f, lineHeight = Meraki.type.display.lineHeight * 0.85f), color = Meraki.colors.ink)
                    }
                    PixelArt(planter, 32, 22, Modifier.size(width = 96.dp, height = 66.dp), alignBottom = true) { GardenScene.planter(this, 1, 21, planter) }
                }
                if (tasks.isNotEmpty()) {
                    ProgressBar(done.size.toFloat() / tasks.size, color)
                    Text(stringResource(R.string.project_tasks_done_long, done.size, tasks.size), style = Meraki.type.caption, color = Meraki.colors.ink2)
                }
            }
            if (project.description.isNotBlank()) {
                Text(project.description, style = Meraki.type.reading, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 4.dp))
            }
            val practices = data.livePractices.filter { it.projectId == project.id }
            SectionLabel(stringResource(R.string.today_practices), icon = PixelIcons.Flower)
            SurfaceCard {
                practices.forEachIndexed { i, p ->
                    if (i > 0) Divider()
                    PracticeRow(p, data, today, { actions.togglePractice(p.id, today) }, { actions.openPractice(p.id) })
                }
                if (practices.isNotEmpty()) Divider()
                AddRow(stringResource(R.string.action_add_practice)) { actions.addPractice(project.id) }
            }
        }

        SectionLabel(stringResource(R.string.today_tasks), icon = PixelIcons.Check)
        SurfaceCard {
            pending.forEachIndexed { i, t ->
                if (i > 0) Divider()
                TaskRow(t, data, today, { actions.toggleTask(t.id) }, { actions.openTask(t.id) }, showProject = false, showPlanned = true)
            }
            if (pending.isNotEmpty()) Divider()
            AddRow(stringResource(R.string.action_add_task)) { actions.addTask(projectId) }
        }
        if (pending.isEmpty() && project == null) {
            Text(stringResource(R.string.inbox_empty), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        }
        if (done.isNotEmpty()) {
            SectionLabel(stringResource(R.string.project_done_count, done.size), trailing = {
                Chip(stringResource(if (showDone) R.string.action_hide else R.string.action_show), false, { showDone = !showDone })
            })
            if (showDone) SurfaceCard {
                done.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.toggleTask(t.id) }, { actions.openTask(t.id) }, showProject = false)
                }
            }
        }

        if (project != null) {
            val all = data.liveEntries.filter { it.projectId == project.id || data.practice(it.practiceId)?.projectId == project.id }
            SectionLabel(stringResource(R.string.project_diary), icon = PixelIcons.Note, trailing = {
                Chip(stringResource(R.string.action_add_note), false, { actions.addNote(project.id) })
            })
            if (all.isEmpty()) {
                Text(stringResource(R.string.project_diary_empty), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            } else {
                var query by rememberSaveable { mutableStateOf("") }
                SearchField(query) { query = it }
                val found = all.filter { it.matches(query, data) }
                if (found.isEmpty()) Text(stringResource(R.string.search_nothing), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
                DiaryDays(found, data, today, showProject = false, onOpen = actions::openEntry)
            }
        }
    }
}
