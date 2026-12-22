package app.meraki.ui.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.ui.art.ProjectPlant
import app.meraki.ui.common.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun MerakiData.colorOf(project: Project?): ProjectColor = project?.let { ProjectPalette.byKey(it.colorKey) } ?: NeutralColor
fun MerakiData.colorOf(practice: Practice): ProjectColor = ProjectPalette.byKey(colorKeyOf(practice))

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
            .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp)
            .heightIn(min = 60.dp),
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
    val mark = Records.task(data, task, Records.dayOf(task, today))
    val missed = mark == Mark.Missed
    RowShell(onClick) {
        CheckMark(mark, stringResource(R.string.a11y_mark_task, task.title), onToggle)
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                task.title,
                style = Meraki.type.body,
                color = when { task.isDone -> Meraki.colors.ink3; missed -> MarkColors.Missed; else -> Meraki.colors.ink },
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val parts = buildList {
                task.startMinute?.let { add(it.hhmm() + "–" + (it + task.durationMinutes).hhmm()) }
                if (showProject && project != null) add(project.name)
                if (showPlanned && task.plannedDate != null && !task.isDone) add(task.plannedDate!!.relative(today))
                if (task.checklist.isNotEmpty()) add(stringResource(R.string.task_steps, task.checklist.count { it.done }, task.checklist.size))
                if (task.deadline != null && !task.isDone) add(stringResource(R.string.task_deadline_short, task.deadline!!.relative(today)))
                if (missed) add(stringResource(R.string.miss_in_makeup))
                if (mark == Mark.Neutral) add(stringResource(R.string.mark_neutral_short))
            }
            if (parts.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    if (showProject && project != null) {
                        ColorSwatch(color, 10.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    val overdue = task.deadline?.isBefore(today) == true && !task.isDone
                    Text(parts.joinToString(" · "), style = Meraki.type.support, color = if (overdue) Color.Overdue else Meraki.colors.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        trailing?.invoke()
    }
}

private object Color { val Overdue = androidx.compose.ui.graphics.Color(0xFFC0563A) }

@Composable
fun rhythmText(practice: Practice): String = when (practice.rhythm.kind) {
    RhythmKind.Daily -> stringResource(R.string.rhythm_daily_short)
    RhythmKind.TimesPerWeek -> plural(R.plurals.rhythm_times_short, practice.rhythm.timesPerWeek, practice.rhythm.timesPerWeek)
    RhythmKind.Weekdays -> practice.rhythm.days.sorted().joinToString(", ") { LocalDate.of(2026, 1, 5).plusDays((it - 1).toLong()).weekdayShort() }
}

/** Sessões da semana como quadradinhos: cheios os feitos, vazios os que faltam. */
@Composable
fun WeekDots(marks: List<DayMark>) {
    // Cores do registro, iguais para toda prática: verde feito, vermelho não feito, cinza neutro.
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        marks.forEach { m ->
            val c = when (m) {
                DayMark.Done -> MarkColors.Done
                DayMark.Missed -> MarkColors.Missed
                DayMark.Neutral -> MarkColors.Neutral
                else -> Meraki.colors.sunken
            }
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(c))
        }
    }
}

/**
 * Os quadradinhos da semana de uma prática. Dias marcados e todo dia: um por dia da prática, na
 * ordem da semana, com o registro daquele dia. "N× por semana": um por sessão da meta, verdes as
 * feitas; vermelhos só quando a semana acabou sem cumprir (antes disso, nada está perdido).
 */
fun weekMarks(data: MerakiData, practice: Practice, day: LocalDate, today: LocalDate): List<DayMark> {
    val start = data.weekStart(day)
    val p = data.asOf(practice, start, today)
    val days = (0L..6L).map { start.plusDays(it) }
    return when (p.rhythm.kind) {
        RhythmKind.TimesPerWeek -> {
            val normal = p.rhythm.timesPerWeek.coerceIn(1, 7)
            val sessions = data.entriesOf(p.id).count { e -> e.countsOn in days }
            // no pousio a meta encolhe, mas o que foi feito continua aparecendo
            val target = if (data.respites.isEmpty()) normal else maxOf(minOf(normal, Progress.chargedWeeklyTarget(data, p, start)), minOf(normal, sessions))
            val done = sessions.coerceAtMost(target)
            val ended = today.isAfter(start.plusDays(6))
            List(target) { i -> if (i < done) DayMark.Done else if (ended) DayMark.Missed else DayMark.Open }
        }
        else -> days.map { it to Week.mark(data, p, it, today) }
            .filter { (d, m) -> m != DayMark.Off && m != DayMark.Locked && !(m == DayMark.Resting && !p.rhythm.isScheduledOn(d)) }.map { it.second }
    }
}

@Composable
fun PracticeRow(
    practice: Practice,
    data: MerakiData,
    day: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    today: LocalDate = day,
) {
    val color = data.colorOf(practice)
    val mark = Records.practice(data, practice.id, day)
    val sessions = Constancy.sessionsInWeek(practice.id, data.entriesOf(practice.id), day, data.settings.weekStartsOn)
    val expected = practice.rhythm.expectedPerWeek
    val doneToday = data.entriesOf(practice.id).any { it.countsOn == day }
    val areaId = data.areaIdOf(practice)
    val plant = remember(data, day, areaId) { areaId?.let { data.areaPlants(day)[it] } }
    val slot = practice.slots.firstOrNull { it.day == day.dayOfWeek.value }
    RowShell(onClick) {
        Box(Modifier.size(width = 52.dp, height = 60.dp), contentAlignment = Alignment.BottomCenter) {
            if (plant != null) {
                val look = plant.look()
                SpeciesPlant(look, Modifier.fillMaxSize())
            } else {
                Box(Modifier.padding(bottom = 10.dp).size(36.dp).pixelPanel(Meraki.colors.sunken, Meraki.colors.line, androidx.compose.ui.graphics.Color.Transparent, radius = 9.dp, depth = 0.dp), contentAlignment = Alignment.Center) {
                    PixelIcon(PixelIcons.Flower, Meraki.colors.ink2, size = 20.dp, fill = color.accentColor())
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(practice.title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            WeekDots(weekMarks(data, practice, day, today))
            val time = slot?.let { it.start.hhmm() + "–" + it.end.hhmm() + " · " }.orEmpty()
            val minimum = Respites.minimumStatus(data, practice, day)
            Text(
                if (minimum != null) stringResource(R.string.respite_row_minimum, minimum.done, minimum.target, minimum.until.dayMonth())
                else if (Respites.modeOf(data, practice.id, day) == RespiteMode.Pause) stringResource(R.string.respite_row_resting, rhythmText(practice))
                else time + stringResource(R.string.practice_week_progress, sessions, expected, rhythmText(practice)),
                style = Meraki.type.support, color = Meraki.colors.ink2,
            )
        }
        CheckMark(mark, stringResource(R.string.a11y_mark_practice, practice.title), onToggle)
    }
}

/** Uma falta na reposição: o que era, de quando, e o botão para repor agora. */
@Composable
fun MissRow(miss: Miss, data: MerakiData, today: LocalDate, onResolve: (() -> Unit)?, onClick: () -> Unit, onSchedule: (() -> Unit)? = null) {
    val practice = data.practice(miss.practiceId)
    val task = data.task(miss.taskId)
    val title = practice?.title ?: task?.title ?: return
    val color = practice?.let { data.colorOf(it) } ?: data.colorOf(data.project(task?.projectId))
    RowShell(onClick) {
        Box(Modifier.padding(start = 10.dp).size(30.dp).pixelPanel(Missed, darken(Missed, 0.3f), androidx.compose.ui.graphics.Color.Transparent, radius = 8.dp, depth = 0.dp), contentAlignment = Alignment.Center) {
            PixelIcon(PixelIcons.Close, androidx.compose.ui.graphics.Color.White, size = 14.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorSwatch(color, 10.dp)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.miss_meta, miss.day.weekdayShort() + " " + miss.day.short(), makeUpWhen(miss, data, today)), style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (onResolve != null) Chip(stringResource(R.string.miss_do_now), false, onResolve)
            if (onSchedule != null) Chip(stringResource(R.string.miss_options), false, onSchedule)
        }
    }
}

/**
 * Uma reposição no dia de repor, com a cara de uma prática do dia: planta, quadradinhos da semana
 * e o círculo para marcar. Só uma linha avisa que é reposição (e de qual dia). Marcar repõe hoje;
 * num dia que ainda vem, o círculo fica apagado.
 */
@Composable
fun MakeUpRow(miss: Miss, data: MerakiData, day: LocalDate, today: LocalDate, onResolve: (() -> Unit)?, onClick: () -> Unit) {
    val practice = data.practice(miss.practiceId)
    val task = data.task(miss.taskId)
    val title = practice?.title ?: task?.title ?: return
    val color = practice?.let { data.colorOf(it) } ?: data.colorOf(data.project(task?.projectId))
    val areaId = practice?.let { data.areaIdOf(it) } ?: task?.let { data.areaIdOf(it) }
    val plant = remember(data, day, areaId) { areaId?.let { data.areaPlants(day)[it] } }
    RowShell(onClick) {
        Box(Modifier.size(width = 52.dp, height = 60.dp), contentAlignment = Alignment.BottomCenter) {
            if (plant != null) SpeciesPlant(plant.look(), Modifier.fillMaxSize())
            else Box(Modifier.padding(bottom = 10.dp).size(36.dp).pixelPanel(Meraki.colors.sunken, Meraki.colors.line, androidx.compose.ui.graphics.Color.Transparent, radius = 9.dp, depth = 0.dp), contentAlignment = Alignment.Center) {
                PixelIcon(PixelIcons.Flower, Meraki.colors.ink2, size = 20.dp, fill = color.accentColor())
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (practice != null) WeekDots(weekMarks(data, practice, miss.day, today))
            val time = miss.makeUpAt?.let { " · " + it.hhmm() }.orEmpty()
            Text(stringResource(R.string.makeup_of, miss.day.weekdayShort() + " " + miss.day.short()) + time, style = Meraki.type.support, color = Meraki.colors.accent)
        }
        CheckMark(null, stringResource(R.string.a11y_make_up, title), onResolve ?: {}, enabled = onResolve != null)
    }
}

/** Quando repor: "repor qua · 19:00", "repor hoje" ou "atrasada · repor até sáb". */
@Composable
fun makeUpWhen(miss: Miss, data: MerakiData, today: LocalDate): String {
    val end = MakeUp.deadline(data, miss)
    val due = MakeUp.dueOn(data, miss) ?: end
    return when {
        due.isBefore(today) -> stringResource(R.string.miss_late, end.relative(today))
        miss.makeUpAt != null -> stringResource(R.string.miss_when_at, due.relative(today), miss.makeUpAt!!.hhmm())
        else -> stringResource(R.string.miss_when, due.relative(today))
    }
}

val Missed = MarkColors.Missed

fun Int.hhmm(): String = "%02d:%02d".format((this / 60) % 24, this % 60)

/** Cartão de projeto: a planta do projeto (a espécie da área) à esquerda. */
@Composable
fun ProjectCard(project: Project, data: MerakiData, today: LocalDate, onClick: () -> Unit) {
    val color = data.colorOf(project)
    val tasks = data.liveTasks.filter { it.projectId == project.id }
    val done = tasks.count { it.isDone }
    val practices = data.livePractices.count { it.projectId == project.id }
    val bg = if (Meraki.colors.isDark) color.darkSurface else color.tint
    Row(
        Modifier
            .fillMaxWidth()
            .pixelPanel(bg, darken(if (Meraki.colors.isDark) color.darkSurface else color.tint, 0.18f), darken(bg, 0.25f), radius = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProjectPlant(project, data, today, Modifier.size(width = 72.dp, height = 84.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(project.name, style = Meraki.type.bodyStrong.copy(fontFamily = Meraki.type.accent, fontSize = Meraki.type.reading.fontSize), color = if (Meraki.colors.isDark) color.tint else color.deep, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val summary = buildList {
                if (project.state != ProjectState.Active) add(project.state.label())
                if (tasks.isNotEmpty()) add(plural(R.plurals.project_tasks_progress, tasks.size, done, tasks.size)) else add(stringResource(R.string.project_no_tasks))
                if (practices > 0) add(plural(R.plurals.project_practices, practices, practices))
            }
            // a meta atual mais próxima do prazo (o andamento dela, se há número) e, à parte, as atividades
            project.goals.filter { it.isCurrent(today) }.minByOrNull { it.end ?: LocalDate.MAX }?.let { g ->
                val pct = g.progress?.let { " · ${(it * 100).toInt()}%" }.orEmpty()
                Text(stringResource(R.string.goal_title) + ": " + g.text.ifBlank { "–" } + pct, style = Meraki.type.support, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(summary.joinToString(" · "), style = Meraki.type.support, color = Meraki.colors.ink2)
            if (tasks.isNotEmpty()) ProgressBar(done.toFloat() / tasks.size, color, segments = 10)
        }
        Spacer(Modifier.width(6.dp))
        PixelIcon(PixelIcons.Next, Meraki.colors.ink2, size = 16.dp)
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun EntryRow(entry: Entry, data: MerakiData, onClick: () -> Unit, showProject: Boolean = true) {
    val project = data.project(entry.projectId)
    val practice = entry.practiceId?.let { id -> data.practices.firstOrNull { it.id == id } }
    val color = practice?.let { data.colorOf(it) } ?: data.colorOf(project)
    RowShell(onClick) {
        Box(
            Modifier.padding(start = 8.dp).size(36.dp).pixelPanel(if (Meraki.colors.isDark) color.darkSurface else color.tint, darken(color.accentColor(), 0.1f), androidx.compose.ui.graphics.Color.Transparent, radius = 9.dp, depth = 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            val ic = when (entry.kind) {
                EntryKind.Task -> PixelIcons.Check
                EntryKind.Practice -> PixelIcons.Flower
                EntryKind.Note -> PixelIcons.Note
            }
            PixelIcon(ic, if (Meraki.colors.isDark) color.tint else color.deep, size = 18.dp, fill = color.accentColor())
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            val title = entry.text.ifBlank { stringResource(R.string.entry_untitled) }
            Text(title, style = Meraki.type.body, color = Meraki.colors.ink)
            if (entry.note.isNotBlank()) Text(entry.note, style = Meraki.type.reading.copy(fontSize = Meraki.type.body.fontSize), color = Meraki.colors.ink2, modifier = Modifier.padding(vertical = 2.dp))
            val zone = runCatching { ZoneId.of(entry.zone) }.getOrDefault(ZoneId.systemDefault())
            val parts = buildList {
                add(entry.at.atZone(zone).format(timeFormat))
                if (showProject && project != null) add(project.name)
                entry.minutes?.let { add(formatMinutes(it)) }
                entry.makeUpFor?.let { add(stringResourceMakeUp(it)) }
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

@Composable
private fun stringResourceMakeUp(day: LocalDate): String = stringResource(R.string.entry_make_up, day.short())
