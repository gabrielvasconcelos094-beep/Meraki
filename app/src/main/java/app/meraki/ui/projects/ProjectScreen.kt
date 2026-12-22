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
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import app.meraki.core.model.*
import app.meraki.core.model.MerakiData
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.*
import app.meraki.ui.art.ProjectPlant
import app.meraki.ui.common.*
import app.meraki.ui.rows.*
import app.meraki.ui.journal.DiaryDays
import app.meraki.ui.journal.SearchField
import app.meraki.ui.journal.DiarySearch
import java.time.LocalDate

interface ProjectActions {
    fun back()
    fun editProject(id: String)
    fun markTask(id: String)
    fun openTask(id: String)
    fun markPractice(id: String, day: LocalDate)
    fun openPractice(id: String)
    fun openEntry(id: String)
    fun addTask(projectId: String?, sectionId: String? = null)
    fun openSection(projectId: String, sectionId: String?)
    fun finishSection(projectId: String, section: Section, today: LocalDate)
    fun addPractice(projectId: String)
    fun addNote(projectId: String)
    fun openGoal(projectId: String, goalId: String?)
    fun updateGoal(projectId: String, goalId: String, change: (Goal) -> Goal)
    fun repeatGoal(projectId: String, goalId: String)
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
            val bg = if (Meraki.colors.isDark) color.darkSurface else color.tint
            Column(
                Modifier.fillMaxWidth().pixelPanel(bg, darken(bg, 0.18f), darken(bg, 0.25f), radius = 18.dp).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val sub = listOfNotNull(project.state.label(), data.area(project.areaId)?.name).joinToString(" · ")
                        Text(sub.uppercase(), style = PixelLabel, color = if (Meraki.colors.isDark) color.tint else color.deep)
                        Text(project.name, style = Meraki.type.display.copy(fontSize = Meraki.type.display.fontSize * 0.82f, lineHeight = Meraki.type.display.lineHeight * 0.85f), color = Meraki.colors.ink)
                    }
                    ProjectPlant(project, data, today, Modifier.size(width = 92.dp, height = 108.dp))
                }
                if (tasks.isNotEmpty()) {
                    ProgressBar(done.size.toFloat() / tasks.size, color)
                    Text(plural(R.plurals.project_tasks_done_long, tasks.size, done.size, tasks.size), style = Meraki.type.caption, color = Meraki.colors.ink2)
                }
                // Andamento da semana (D-035), à parte do total de atividades: a mesma conta da aba Semana.
                val week = remember(data, today, project.id) { app.meraki.core.model.Progress.week(data, today, today).byProject[project.id] }
                if (week != null) {
                    val pct = week.percent
                    Text(
                        if (pct == null) stringResource(R.string.project_week_none)
                        else stringResource(R.string.project_week_line, "$pct%", (week.done + 1e-9).toInt(), (week.due + 1e-9).toInt()),
                        style = Meraki.type.caption, color = Meraki.colors.ink2,
                    )
                }
            }
            if (project.description.isNotBlank()) {
                Text(project.description, style = Meraki.type.reading, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 4.dp))
            }
            GoalsSection(project, today, actions)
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
        val sections = project?.sections.orEmpty()
        val sectionIds = sections.map { it.id }.toSet()
        val loose = pending.filter { it.sectionId !in sectionIds }
        SurfaceCard {
            loose.forEachIndexed { i, t ->
                if (i > 0) Divider()
                TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showProject = false, showPlanned = true)
            }
            if (loose.isNotEmpty()) Divider()
            AddRow(stringResource(R.string.action_add_task)) { actions.addTask(projectId) }
        }
        sections.forEach { s -> key(s.id) { SectionBlock(project!!, s, tasks, data, today, actions) } }
        if (project != null) PillButton(stringResource(R.string.section_new), { actions.openSection(project.id, null) }, primary = false, icon = PixelIcons.Add)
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
                val search = remember(data, project.id) { DiarySearch(all, data) }
                val found = remember(search, query) { search.find(query) }
                if (found.isEmpty()) Text(stringResource(R.string.search_nothing), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
                DiaryDays(found, data, today, showProject = false, onOpen = actions::openEntry)
            }
        }
    }
}

/** Uma seção do projeto com as atividades dela. Concluída, fica recolhida, e um toque a abre. */
@Composable
private fun SectionBlock(project: Project, section: Section, tasks: List<Task>, data: MerakiData, today: LocalDate, actions: ProjectActions) {
    val mine = tasks.filter { it.sectionId == section.id }
    val open = mine.filter { !it.isDone }.sortedWith(compareBy(nullsLast()) { it.plannedDate ?: it.deadline })
    val finished = section.completedOn != null
    var expanded by rememberSaveable(finished) { mutableStateOf(!finished) }
    SurfaceCard {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { expanded = !expanded }) {
                Text(section.name, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                val count = if (mine.isEmpty()) stringResource(R.string.section_empty) else stringResource(R.string.section_count, mine.size - open.size, mine.size)
                Text(section.completedOn?.let { stringResource(R.string.section_finished, it.relative(today)) + " · " + count } ?: count, style = Meraki.type.support, color = Meraki.colors.ink2)
            }
            Spacer(Modifier.width(8.dp))
            if (!finished && mine.isNotEmpty() && open.isEmpty()) {
                Chip(stringResource(R.string.section_finish), false, { actions.finishSection(project.id, section, today) })
                Spacer(Modifier.width(8.dp))
            }
            IconTile(PixelIcons.Edit, stringResource(R.string.a11y_section_edit, section.name), { actions.openSection(project.id, section.id) }, size = 40.dp, tint = Meraki.colors.ink2)
        }
        if (expanded) {
            open.forEach { t ->
                Divider()
                TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showProject = false, showPlanned = true)
            }
            if (!finished) {
                Divider()
                AddRow(stringResource(R.string.action_add_task)) { actions.addTask(project.id, section.id) }
            }
        }
    }
}

@Composable
private fun SectionHelp(text: String) {
    Text(text, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp).offset(y = (-6).dp))
}

/**
 * As metas do projeto: as atuais (em andamento ou atrasadas), cada uma com o seu período e o
 * andamento, e o histórico das que passaram. Uma meta não conclui o projeto.
 */
@Composable
private fun GoalsSection(project: Project, today: LocalDate, actions: ProjectActions) {
    val current = project.goals.filter { it.isCurrent(today) }.sortedWith(compareBy(nullsLast()) { it.end })
    val past = project.goals.filter { !it.isCurrent(today) }.sortedByDescending { it.achievedOn ?: it.closedOn ?: it.end }
    var showPast by rememberSaveable { mutableStateOf(false) }
    SectionLabel(stringResource(R.string.goals_title), icon = PixelIcons.Goal)
    SectionHelp(stringResource(R.string.goals_help))
    if (current.isEmpty()) {
        SurfaceCard(padding = PaddingValues(16.dp)) {
            Text(stringResource(if (past.isEmpty()) R.string.goal_empty else R.string.goal_empty_now), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
    current.forEach { g -> GoalCard(project, g, today, actions) }
    PillButton(stringResource(R.string.goal_new), { actions.openGoal(project.id, null) }, primary = false, icon = PixelIcons.Add)
    if (past.isNotEmpty()) {
        Text(
            stringResource(if (showPast) R.string.goals_history_hide else R.string.goals_history_show, past.size),
            style = Meraki.type.bodyStrong, color = Meraki.colors.accent,
            modifier = Modifier.padding(start = 4.dp).clickable { showPast = !showPast }.padding(vertical = 6.dp),
        )
        if (showPast) SurfaceCard {
            past.forEachIndexed { i, g ->
                if (i > 0) Divider()
                PastGoalRow(project, g, today, actions)
            }
        }
    }
}

@Composable
fun goalStatusLabel(status: GoalStatus): Pair<String, Color> = when (status) {
    GoalStatus.InProgress -> stringResource(R.string.goal_status_progress) to Meraki.colors.ink2
    GoalStatus.Late -> stringResource(R.string.goal_status_late) to Color(0xFFB0762A)
    GoalStatus.Achieved -> stringResource(R.string.goal_status_achieved) to MarkColors.Done
    GoalStatus.NotAchieved -> stringResource(R.string.goal_status_missed) to MarkColors.Missed
}

@Composable
private fun goalPeriodText(g: Goal, today: LocalDate): String = when {
    g.period == GoalPeriod.Week -> stringResource(R.string.goal_period_week_of, g.start?.dayMonth().orEmpty())
    g.period == GoalPeriod.Month -> g.start?.month?.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, PtBr)?.replaceFirstChar { it.uppercase() }.orEmpty() + " " + (g.start?.year ?: "")
    g.end != null -> stringResource(R.string.goal_until, g.end!!.relative(today))
    else -> stringResource(R.string.deadline_none)
}

@Composable
private fun GoalCard(project: Project, goal: Goal, today: LocalDate, actions: ProjectActions) {
    val status = goal.status(today)
    val (statusText, statusColor) = goalStatusLabel(status)
    val change = { f: (Goal) -> Goal -> actions.updateGoal(project.id, goal.id, f) }
    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goalPeriodText(goal, today).uppercase(PtBr), style = pixelLabel(0.75f), color = Meraki.colors.accent, modifier = Modifier.weight(1f))
                Text(statusText, style = Meraki.type.caption, color = statusColor)
                Spacer(Modifier.width(6.dp))
                IconTile(PixelIcons.Edit, stringResource(R.string.sheet_edit_goal), { actions.openGoal(project.id, goal.id) }, size = 40.dp, tint = Meraki.colors.ink2)
            }
            if (goal.text.isNotBlank()) Text(goal.text, style = Meraki.type.reading, color = Meraki.colors.ink)
            val target = goal.target
            if (goal.kind == GoalKind.Quantitative && target != null && target > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(PixelIcons.Previous, stringResource(R.string.a11y_goal_minus), { change { it.withCurrent(it.current - 1, today) } }, size = 40.dp, tint = Meraki.colors.ink2)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // de um em um serve para 3 capítulos, não para a página 312: tocar no número abre o valor exato
                        var typing by rememberSaveable { mutableStateOf(false) }
                        Text(
                            stringResource(R.string.goal_progress, goal.current, target, goal.unit) + " · " + ((goal.progress ?: 0.0) * 100).toInt() + "%",
                            style = Meraki.type.bodyStrong, color = Meraki.colors.ink, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            modifier = Modifier.clickable(onClickLabel = stringResource(R.string.goal_type_value)) { typing = true }.padding(vertical = 8.dp),
                        )
                        if (typing) GoalValueDialog(goal, { n -> change { it.withCurrent(n, today) }; typing = false }) { typing = false }
                        ProgressBar(goal.progress?.toFloat() ?: 0f, ProjectPalette.byKey(project.colorKey), segments = target.coerceIn(4, 20))
                    }
                    Spacer(Modifier.width(10.dp))
                    IconTile(PixelIcons.Add, stringResource(R.string.a11y_goal_plus), {
                        change { it.withCurrent(it.current + 1, today) }
                    }, size = 40.dp, tint = Meraki.colors.ink2)
                }
            }
            ChipRow {
                Chip(stringResource(R.string.goal_mark_achieved), false, { change { it.copy(achievedOn = today) } }, leading = { Sparkle(Modifier.size(14.dp)) })
                if (status == GoalStatus.Late) Chip(stringResource(R.string.goal_close), false, { change { it.copy(closedOn = today) } })
            }
        }
    }
}

/** O valor exato de uma meta numérica: a página em que se está, os quilômetros já corridos. */
@Composable
private fun GoalValueDialog(goal: Goal, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Meraki.colors.surface,
        title = { Text(stringResource(R.string.goal_type_value), style = Meraki.type.title, color = Meraki.colors.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.goal_progress, goal.current, goal.target ?: 0, goal.unit), style = Meraki.type.support, color = Meraki.colors.ink2)
                MerakiTextField(text, { v -> text = v.filter { it.isDigit() }.take(6) }, goal.current.toString(), singleLine = true, number = true)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { text.toIntOrNull()?.let(onSave) ?: onDismiss() }) { Text(stringResource(R.string.action_save), color = Meraki.colors.ink) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = Meraki.colors.ink2) } },
    )
}

@Composable
private fun PastGoalRow(project: Project, goal: Goal, today: LocalDate, actions: ProjectActions) {
    val (statusText, statusColor) = goalStatusLabel(goal.status(today))
    Column(Modifier.fillMaxWidth().clickable { actions.openGoal(project.id, goal.id) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(goalPeriodText(goal, today), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.weight(1f))
            Text(statusText, style = Meraki.type.caption, color = statusColor)
        }
        Text(goal.text.ifBlank { stringResource(R.string.goal_title) }, style = Meraki.type.body, color = Meraki.colors.ink)
        val target = goal.target
        if (goal.kind == GoalKind.Quantitative && target != null) Text(stringResource(R.string.goal_progress, goal.current, target, goal.unit), style = Meraki.type.caption, color = Meraki.colors.ink2)
        ChipRow {
            if (goal.status(today) == GoalStatus.Achieved) Chip(stringResource(R.string.goal_reopen), false, { actions.updateGoal(project.id, goal.id) { it.copy(achievedOn = null, closedOn = null) } })
            if (goal.period != GoalPeriod.Custom) Chip(stringResource(R.string.goal_repeat), false, { actions.repeatGoal(project.id, goal.id) })
        }
    }
}
