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
import app.meraki.ui.art.PlanterArt
import app.meraki.ui.common.*
import app.meraki.ui.rows.*
import app.meraki.ui.journal.DiaryDays
import app.meraki.ui.journal.SearchField
import app.meraki.ui.journal.matches
import java.time.LocalDate

interface ProjectActions {
    fun back()
    fun editProject(id: String)
    fun markTask(id: String)
    fun openTask(id: String)
    fun markPractice(id: String, day: LocalDate)
    fun openPractice(id: String)
    fun openEntry(id: String)
    fun addTask(projectId: String?)
    fun addPractice(projectId: String)
    fun addNote(projectId: String)
    fun updateGoal(projectId: String, change: (app.meraki.core.model.Goal) -> app.meraki.core.model.Goal)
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
                    PlanterArt(planter, Modifier.size(width = 96.dp, height = 66.dp))
                }
                if (tasks.isNotEmpty()) {
                    ProgressBar(done.size.toFloat() / tasks.size, color)
                    Text(stringResource(R.string.project_tasks_done_long, done.size, tasks.size), style = Meraki.type.caption, color = Meraki.colors.ink2)
                }
            }
            if (project.description.isNotBlank()) {
                Text(project.description, style = Meraki.type.reading, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 4.dp))
            }
            GoalCard(project, today, { actions.editProject(project.id) }, { change -> actions.updateGoal(project.id, change) })
            val practices = data.livePractices.filter { it.projectId == project.id }
            SectionLabel(stringResource(R.string.section_rhythm), icon = PixelIcons.Flower)
            SectionHelp(stringResource(R.string.section_rhythm_help))
            SurfaceCard {
                practices.forEachIndexed { i, p ->
                    if (i > 0) Divider()
                    PracticeRow(p, data, today, { actions.markPractice(p.id, today) }, { actions.openPractice(p.id) })
                }
                if (practices.isNotEmpty()) Divider()
                AddRow(stringResource(R.string.action_add_practice)) { actions.addPractice(project.id) }
            }
        }

        SectionLabel(stringResource(R.string.today_tasks), icon = PixelIcons.Check)
        SectionHelp(stringResource(R.string.section_tasks_help))
        SurfaceCard {
            pending.forEachIndexed { i, t ->
                if (i > 0) Divider()
                TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showProject = false, showPlanned = true)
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
                    TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showProject = false)
                }
            }
        }

        if (project != null) {
            val all = data.liveEntries.filter { it.projectId == project.id || data.practice(it.practiceId)?.projectId == project.id }
            SectionLabel(stringResource(R.string.project_diary), icon = PixelIcons.Note, trailing = {
                Chip(stringResource(R.string.action_add_note), false, { actions.addNote(project.id) })
            })
            SectionHelp(stringResource(R.string.section_records_help))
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

@Composable
private fun SectionHelp(text: String) {
    Text(text, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp).offset(y = (-6).dp))
}

/** A meta do projeto: o que se quer alcançar, com o andamento quando há um número. */
@Composable
private fun GoalCard(project: app.meraki.core.model.Project, today: LocalDate, onEdit: () -> Unit, onChange: ((app.meraki.core.model.Goal) -> app.meraki.core.model.Goal) -> Unit) {
    val goal = project.goal
    SectionLabel(stringResource(R.string.goal_title), icon = PixelIcons.Goal)
    if (goal == null) {
        SurfaceCard(padding = PaddingValues(16.dp)) {
            Text(stringResource(R.string.goal_empty), style = Meraki.type.support, color = Meraki.colors.ink2)
            Spacer(Modifier.height(10.dp))
            PillButton(stringResource(R.string.goal_define), onEdit, primary = false, icon = PixelIcons.Goal)
        }
        return
    }
    val achieved = goal.achievedOn
    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(
                    when (goal.kind) {
                        app.meraki.core.model.GoalKind.Qualitative -> R.string.goal_kind_qualitative
                        app.meraki.core.model.GoalKind.Concrete -> R.string.goal_kind_concrete
                        app.meraki.core.model.GoalKind.Quantitative -> R.string.goal_kind_quantitative
                    },
                ).uppercase(PtBr) + (project.targetDate?.let { " · " + stringResource(R.string.goal_until, it.relative(today)) } ?: ""),
                style = pixelLabel(0.75f),
                color = Meraki.colors.accent,
            )
            if (goal.text.isNotBlank()) Text(goal.text, style = Meraki.type.reading, color = Meraki.colors.ink)
            val target = goal.target
            if (goal.kind == app.meraki.core.model.GoalKind.Quantitative && target != null && target > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(PixelIcons.Previous, stringResource(R.string.a11y_goal_minus), { onChange { it.copy(current = (it.current - 1).coerceAtLeast(0), achievedOn = null) } }, size = 34.dp, tint = Meraki.colors.ink2)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.goal_progress, goal.current, target, goal.unit), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                        ProgressBar(goal.progress?.toFloat() ?: 0f, ProjectPalette.byKey(project.colorKey), segments = target.coerceIn(4, 20))
                    }
                    Spacer(Modifier.width(10.dp))
                    IconTile(PixelIcons.Add, stringResource(R.string.a11y_goal_plus), {
                        onChange { g -> val n = g.current + 1; val t = g.target; g.copy(current = n, achievedOn = if (t != null && n >= t) (g.achievedOn ?: today) else g.achievedOn) }
                    }, size = 34.dp, tint = Meraki.colors.ink2)
                }
            }
            if (achieved != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sparkle(Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.goal_achieved, achieved.dayMonth()), style = Meraki.type.bodyStrong, color = MarkColors.Done, modifier = Modifier.weight(1f))
                    Chip(stringResource(R.string.goal_reopen), false, { onChange { it.copy(achievedOn = null) } })
                }
            } else {
                Chip(stringResource(R.string.goal_mark_achieved), false, { onChange { it.copy(achievedOn = today) } }, leading = { Sparkle(Modifier.size(14.dp)) })
            }
        }
    }
}
