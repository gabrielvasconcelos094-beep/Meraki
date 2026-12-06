package app.meraki.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Task
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiIcons
import app.meraki.designsystem.MerakiShapes
import app.meraki.ui.common.*
import app.meraki.ui.rows.PracticeRow
import app.meraki.ui.rows.TaskRow
import java.time.DayOfWeek
import java.time.LocalDate

interface TodayActions {
    fun toggleTask(id: String)
    fun openTask(id: String)
    fun moveTaskTo(task: Task, day: LocalDate)
    fun togglePractice(id: String, day: LocalDate)
    fun openPractice(id: String)
    fun openSettings()
    fun addTask(day: LocalDate)
}

@Composable
fun TodayScreen(data: MerakiData, today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit, actions: TodayActions) {
    val isToday = selected == today
    val tasks = data.liveTasks
    val planned = tasks.filter { it.plannedDate == selected }.sortedWith(compareBy({ it.isDone }, { it.createdAt }))
    val practices = data.livePractices.filter { !it.paused && it.rhythm.isScheduledOn(selected) && !it.startDate.isAfter(selected) }
    val earlier = if (isToday) tasks.filter { !it.isDone && it.plannedDate?.isBefore(today) == true }.sortedBy { it.plannedDate } else emptyList()
    val deadlines = if (isToday) {
        tasks.filter { t -> !t.isDone && t.plannedDate != today && t.plannedDate?.isBefore(today) != true && t.deadline?.let { !it.isAfter(today.plusDays(7)) } == true }
            .sortedBy { it.deadline }
    } else emptyList()

    ScreenColumn {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (isToday) selected.weekdayName() else selected.relative(today).replaceFirstChar { it.uppercase() },
                    style = Meraki.type.label.copy(fontWeight = FontWeight.SemiBold),
                    color = Meraki.colors.ink2,
                )
                Text(selected.dayMonth(), style = Meraki.type.display, color = Meraki.colors.ink)
            }
            RoundIconButton(MerakiIcons.Settings, stringResource(R.string.settings_title), actions::openSettings)
        }
        WeekStrip(today, selected, data, onSelect)
        if (!isToday) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.today_planning_other), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.weight(1f).padding(start = 4.dp))
                Chip(stringResource(R.string.today_back), false, { onSelect(today) })
            }
        }

        if (planned.isEmpty() && practices.isEmpty() && earlier.isEmpty() && deadlines.isEmpty()) {
            EmptyCard(
                stringResource(if (isToday) R.string.today_empty_title else R.string.day_empty_title),
                stringResource(R.string.today_empty_body),
            )
        }

        if (practices.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_practices))
            SurfaceCard {
                practices.forEachIndexed { i, p ->
                    if (i > 0) Divider()
                    PracticeRow(p, data, selected, { actions.togglePractice(p.id, selected) }, { actions.openPractice(p.id) })
                }
            }
        }

        if (planned.isNotEmpty() || practices.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_tasks))
            SurfaceCard {
                planned.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.toggleTask(t.id) }, { actions.openTask(t.id) })
                }
                if (planned.isNotEmpty()) Divider()
                AddRow(stringResource(R.string.action_add_task)) { actions.addTask(selected) }
            }
        }

        if (earlier.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_earlier))
            Text(stringResource(R.string.today_earlier_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            SurfaceCard {
                earlier.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.toggleTask(t.id) }, { actions.openTask(t.id) }, showPlanned = true, trailing = {
                        Chip(stringResource(R.string.day_today), false, { actions.moveTaskTo(t, today) })
                    })
                }
            }
        }

        if (deadlines.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_deadlines))
            SurfaceCard {
                deadlines.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.toggleTask(t.id) }, { actions.openTask(t.id) }, showPlanned = true)
                }
            }
        }
    }
}

/** A semana do dia escolhido, de segunda a domingo. Um ponto marca dias com atividades planejadas. */
@Composable
private fun WeekStrip(today: LocalDate, selected: LocalDate, data: MerakiData, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(DayOfWeek.MONDAY)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(MerakiIcons.Back, stringResource(R.string.a11y_previous_week), { onSelect(selected.minusWeeks(1)) }, Modifier.size(32.dp), background = Meraki.colors.ground, tint = Meraki.colors.ink3)
        for (offset in 0L..6L) {
            val day = monday.plusDays(offset)
            val isSel = day == selected
            val isToday = day == today
            val hasTasks = data.liveTasks.any { it.plannedDate == day && !it.isDone }
            val c = Meraki.colors
            val description = day.weekdayName() + ", " + day.dayMonth()
            Column(
                Modifier
                    .width(40.dp)
                    .clip(MerakiShapes.row)
                    .background(if (isSel) c.ink else c.ground)
                    .clickable(role = Role.Tab) { onSelect(day) }
                    .semantics { contentDescription = description; this.selected = isSel }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ink = if (isSel) c.ground else c.ink
                Text(day.weekdayShort().take(1).uppercase(PtBr), style = Meraki.type.caption, color = ink.copy(alpha = 0.75f))
                Text(day.dayOfMonth.toString(), style = Meraki.type.bodyStrong, color = ink, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium)
                Box(Modifier.padding(top = 3.dp).size(5.dp).clip(CircleShape).background(if (hasTasks) (if (isSel) c.ground else c.ink2) else c.ground.copy(alpha = 0f)))
            }
        }
        RoundIconButton(MerakiIcons.ChevronRight, stringResource(R.string.a11y_next_week), { onSelect(selected.plusWeeks(1)) }, Modifier.size(32.dp), background = Meraki.colors.ground, tint = Meraki.colors.ink3)
    }
}
