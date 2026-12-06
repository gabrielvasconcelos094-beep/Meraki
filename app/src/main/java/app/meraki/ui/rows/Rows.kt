package app.meraki.ui.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.Constancy
import app.meraki.core.model.Entry
import app.meraki.core.model.EntryKind
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Practice
import app.meraki.core.model.Project
import app.meraki.core.model.ProjectState
import app.meraki.core.model.RhythmKind
import app.meraki.core.model.Task
import app.meraki.designsystem.Flower
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiIcons
import app.meraki.designsystem.NeutralPebble
import app.meraki.designsystem.Pebble
import app.meraki.designsystem.PebbleState
import app.meraki.designsystem.ProjectColor
import app.meraki.designsystem.ProjectPalette
import app.meraki.ui.common.CheckMark
import app.meraki.ui.common.ProgressBar
import app.meraki.ui.common.relative
import app.meraki.ui.common.weekdayShort
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun MerakiData.colorOf(project: Project?): ProjectColor = project?.let { ProjectPalette.byKey(it.colorKey) } ?: NeutralPebble
fun MerakiData.colorOf(practice: Practice): ProjectColor = ProjectPalette.byKey(project(practice.projectId)?.colorKey ?: practice.colorKey)

fun ProjectState.pebble(): PebbleState = when (this) {
    ProjectState.Planned -> PebbleState.Planned
    ProjectState.Active -> PebbleState.Active
    ProjectState.Paused -> PebbleState.Paused
    ProjectState.Done, ProjectState.Archived -> PebbleState.Done
}

@Composable
fun ProjectState.label(): String = stringResource(
    when (this) {
        ProjectState.Planned -> R.string.state_planned
        ProjectState.Active -> R.string.state_active
        ProjectState.Paused -> R.string.state_paused
        ProjectState.Done -> R.string.state_done
        ProjectState.Archived -> R.string.state_archived
    },
)

@Composable
private fun RowShell(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun TaskRow(
    task: Task,
    data: MerakiData,
    today: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    showProject: Boolean = true,
    showPlanned: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val project = data.project(task.projectId)
    val color = data.colorOf(project)
    RowShell(onClick) {
        CheckMark(task.isDone, color, stringResource(if (task.isDone) R.string.a11y_reopen else R.string.a11y_complete), onToggle)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                task.title,
                style = Meraki.type.body,
                color = if (task.isDone) Meraki.colors.ink3 else Meraki.colors.ink,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val parts = buildList {
                if (showProject && project != null) add(project.name)
                if (showPlanned && task.plannedDate != null && !task.isDone) add(task.plannedDate!!.relative(today))
                if (task.deadline != null && !task.isDone) add(stringResource(R.string.task_deadline_short, task.deadline!!.relative(today)))
            }
            if (parts.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showProject && project != null) {
                        Pebble(project.id, color, size = 9.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    val overdue = task.deadline?.isBefore(today) == true && !task.isDone
                    Text(
                        parts.joinToString(" · "),
                        style = Meraki.type.support,
                        color = if (overdue) Meraki.colors.ink else Meraki.colors.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun rhythmText(practice: Practice): String = when (practice.rhythm.kind) {
    RhythmKind.Daily -> stringResource(R.string.rhythm_daily_short)
    RhythmKind.TimesPerWeek -> pluralStringResource(R.plurals.rhythm_times_short, practice.rhythm.timesPerWeek, practice.rhythm.timesPerWeek)
    RhythmKind.Weekdays -> practice.rhythm.days.sorted().joinToString(", ") { LocalDate.of(2026, 1, 5).plusDays((it - 1).toLong()).weekdayShort() }
}

@Composable
fun PracticeRow(
    practice: Practice,
    data: MerakiData,
    day: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val color = data.colorOf(practice)
    val sessions = Constancy.sessionsInWeek(practice.id, data.liveEntries, day)
    val expected = practice.rhythm.expectedPerWeek
    val doneToday = data.liveEntries.any { it.practiceId == practice.id && it.day == day }
    RowShell(onClick) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Flower(expected, sessions, color, size = 34.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(practice.title, style = Meraki.type.body, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.practice_week_progress, sessions, expected, rhythmText(practice)),
                style = Meraki.type.support,
                color = Meraki.colors.ink2,
            )
        }
        CheckMark(doneToday, color, stringResource(R.string.a11y_session), onToggle)
    }
}

@Composable
fun ProjectRow(project: Project, data: MerakiData, onClick: () -> Unit) {
    val color = data.colorOf(project)
    val tasks = data.liveTasks.filter { it.projectId == project.id }
    val done = tasks.count { it.isDone }
    val practices = data.livePractices.count { it.projectId == project.id }
    RowShell(onClick) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Pebble(project.id, color, size = 30.dp, state = project.state.pebble())
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(project.name, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val summary = buildList {
                if (project.state != ProjectState.Active) add(project.state.label())
                if (tasks.isNotEmpty()) add(stringResource(R.string.project_tasks_progress, done, tasks.size))
                if (practices > 0) add(pluralStringResource(R.plurals.project_practices, practices, practices))
            }
            if (summary.isNotEmpty()) Text(summary.joinToString(" · "), style = Meraki.type.support, color = Meraki.colors.ink2)
            if (tasks.isNotEmpty()) ProgressBar(done.toFloat() / tasks.size, color, Modifier.padding(top = 2.dp, end = 8.dp))
        }
        Icon(MerakiIcons.ChevronRight, null, tint = Meraki.colors.ink3, modifier = Modifier.size(18.dp))
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun EntryRow(entry: Entry, data: MerakiData, onClick: () -> Unit, showProject: Boolean = true) {
    val project = data.project(entry.projectId)
    val practice = entry.practiceId?.let { id -> data.practices.firstOrNull { it.id == id } }
    val color = practice?.let { data.colorOf(it) } ?: data.colorOf(project)
    RowShell(onClick) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            when (entry.kind) {
                EntryKind.Task -> Box(Modifier.size(22.dp).clip(CircleShape).background(if (Meraki.colors.isDark) color.tint else color.accent), contentAlignment = Alignment.Center) {
                    Icon(MerakiIcons.Check, null, tint = if (Meraki.colors.isDark) color.deep else androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(13.dp))
                }
                EntryKind.Practice -> Flower(1, 1, color, size = 24.dp)
                EntryKind.Note -> Icon(MerakiIcons.Note, null, tint = Meraki.colors.ink2, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            val title = entry.text.ifBlank { stringResource(R.string.entry_untitled) }
            Text(title, style = if (entry.kind == EntryKind.Note) Meraki.type.reading else Meraki.type.body, color = Meraki.colors.ink)
            val zone = runCatching { ZoneId.of(entry.zone) }.getOrDefault(ZoneId.systemDefault())
            val parts = buildList {
                add(entry.at.atZone(zone).format(timeFormat))
                if (showProject && project != null) add(project.name)
                entry.minutes?.let { add(formatMinutes(it)) }
            }
            Text(parts.joinToString(" · "), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
}

fun formatMinutes(m: Int): String = when {
    m < 60 -> "$m min"
    m % 60 == 0 -> "${m / 60} h"
    else -> "${m / 60} h ${m % 60}"
}
