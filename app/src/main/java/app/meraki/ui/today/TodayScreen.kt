package app.meraki.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.ui.editors.RespiteBanner
import app.meraki.core.model.BackupReminder
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Task
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.*
import app.meraki.ui.art.CachedScene
import app.meraki.ui.art.PixelScene
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.core.model.MakeUp
import app.meraki.core.model.RespiteMode
import app.meraki.core.model.Timetable
import app.meraki.core.model.Respites
import app.meraki.ui.rows.MakeUpRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import app.meraki.ui.common.*
import app.meraki.ui.rows.PracticeRow
import app.meraki.ui.rows.TaskRow
import java.time.DayOfWeek
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.time.LocalDate

interface TodayActions {
    fun markTask(id: String)
    fun openTask(id: String)
    fun moveTaskTo(task: Task, day: LocalDate)
    fun markPractice(id: String, day: LocalDate)
    fun openPractice(id: String)
    fun openSettings()
    fun openBackup()
    fun setTimeline(on: Boolean)
    fun snoozeBackup()
    fun addTask(day: LocalDate)
    fun resolveMiss(id: String)
    fun openMiss(id: String)
    fun openFocus()
    fun openRespite()
}

@Composable
fun TodayScreen(data: MerakiData, today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit, actions: TodayActions, nowMinute: Int = 10 * 60) {
    val isToday = selected == today
    val tasks = data.liveTasks
    val planned = tasks.filter { it.plannedDate == selected }.sortedWith(compareBy({ it.isDone }, { it.startMinute ?: Int.MAX_VALUE }, { it.createdAt }))
    // em pousio tudo continua à vista, como opcional; no ritmo leve, qualquer dia serve (D-055)
    val resting = Respites.open(data, selected)
    val practices = data.livePractices
        .filter { p ->
            data.isActive(p) && !p.startDate.isAfter(selected) && when (Respites.modeOf(data, p.id, selected)) {
                RespiteMode.Minimum -> true
                else -> p.rhythm.isScheduledOn(selected)
            }
        }
        .sortedBy { p -> p.slots.firstOrNull { it.day == selected.dayOfWeek.value }?.start ?: Int.MAX_VALUE }
    val makeUps = MakeUp.on(data, selected, today)
    val earlier = if (isToday) tasks.filter { t -> !t.isDone && t.plannedDate?.isBefore(today) == true && data.openMisses.none { it.taskId == t.id } }.sortedBy { it.plannedDate } else emptyList()
    val deadlines = if (isToday) {
        tasks.filter { t -> !t.isDone && t.plannedDate != today && t.plannedDate?.isBefore(today) != true && t.deadline?.let { !it.isAfter(today.plusDays(7)) } == true }
            .sortedBy { it.deadline }
    } else emptyList()

    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    (if (isToday) selected.weekdayName() else selected.relative(today)).uppercase(PtBr),
                    style = PixelLabel,
                    color = Meraki.colors.accent,
                )
                Text(selected.dayMonth(), style = Meraki.type.display, color = Meraki.colors.ink)
            }
            IconTile(PixelIcons.Timer, stringResource(R.string.focus_title), actions::openFocus, background = Meraki.colors.brand, tint = Meraki.colors.onBrand)
            Spacer(Modifier.width(8.dp))
            IconTile(PixelIcons.Settings, stringResource(R.string.settings_title), actions::openSettings)
        }
        TodayBannerCard(data, today, nowMinute / 60)
        RespiteBanner(data, today, actions::openRespite)
        if (isToday && BackupReminder.isDue(data, today)) {
            SurfaceCard(padding = PaddingValues(16.dp)) {
                Text(stringResource(R.string.backup_due_title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                Text(data.settings.lastBackupOn?.let { stringResource(R.string.backup_due_since, it.relative(today)) } ?: stringResource(R.string.backup_due_never), style = Meraki.type.support, color = Meraki.colors.ink2)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.backup_due_do), true, actions::openBackup)
                    Chip(stringResource(R.string.backup_due_later), false, actions::snoozeBackup)
                }
            }
        }
        CapFontScale(1.15f) { WeekStrip(today, selected, data, onSelect) }
        if (!isToday) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.today_planning_other), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.weight(1f).padding(start = 4.dp))
                Chip(stringResource(R.string.today_back), false, { onSelect(today) })
            }
        }

        if (planned.isEmpty() && practices.isEmpty() && earlier.isEmpty() && deadlines.isEmpty() && makeUps.isEmpty()) {
            EmptyCard(
                stringResource(if (isToday) R.string.today_empty_title else R.string.day_empty_title),
                stringResource(R.string.today_empty_body),
            )
        }

        if (makeUps.isNotEmpty()) {
            SectionLabel(stringResource(R.string.makeup_title), icon = PixelIcons.Flower)
            Text(stringResource(if (isToday) R.string.makeup_help_day else R.string.makeup_planned_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            SurfaceCard {
                makeUps.forEachIndexed { i, m ->
                    if (i > 0) Divider()
                    MakeUpRow(m, data, selected, today, if (isToday) ({ actions.resolveMiss(m.id) }) else null, { actions.openMiss(m.id) })
                }
            }
        }

        // na linha do tempo, o que tem hora vai para a grade; o resto continua nas listas de baixo
        val timeline = data.settings.todayTimeline
        if (planned.isNotEmpty() || practices.isNotEmpty()) {
            ChipRow {
                Chip(stringResource(R.string.today_view_list), !timeline, { actions.setTimeline(false) }, level = 1)
                Chip(stringResource(R.string.today_view_timeline), timeline, { actions.setTimeline(true) }, level = 1)
            }
            if (timeline) CapFontScale(1.3f) { TodayTimeline(data, selected, today, nowMinute, actions) }
        }
        // sai da lista só o que a grade de fato mostra: assim nada some das duas
        val blocks = if (timeline) Timetable.day(data, selected) else emptyList()
        val listed = practices.filter { p -> blocks.none { it.practiceId == p.id } }
        val listedTasks = planned.filter { t -> blocks.none { it.taskId == t.id } }

        if (listed.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_practices), icon = PixelIcons.Flower)
            Text(stringResource(if (resting) R.string.respite_today_help else R.string.mark_hint), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            SurfaceCard {
                listed.forEachIndexed { i, p ->
                    if (i > 0) Divider()
                    PracticeRow(p, data, selected, { actions.markPractice(p.id, selected) }, { actions.openPractice(p.id) }, today = today)
                }
            }
        }

        if (planned.isNotEmpty() || practices.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_tasks), icon = PixelIcons.Check)
            SurfaceCard {
                listedTasks.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) })
                }
                if (listedTasks.isNotEmpty()) Divider()
                AddRow(stringResource(R.string.action_add_task)) { actions.addTask(selected) }
            }
        }

        if (earlier.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_earlier), icon = PixelIcons.Previous)
            Text(stringResource(R.string.today_earlier_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            SurfaceCard {
                earlier.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showPlanned = true, trailing = {
                        Chip(stringResource(R.string.day_today), false, { actions.moveTaskTo(t, today) })
                    })
                }
            }
        }

        if (deadlines.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_deadlines), icon = PixelIcons.Calendar)
            SurfaceCard {
                deadlines.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showPlanned = true)
                }
            }
        }
    }
}

/** Faixa ilustrada: o céu acompanha a hora e as plantas são as práticas do usuário. */
@Composable
private fun TodayBannerCard(data: MerakiData, today: LocalDate, hour: Int) {
    val looks = remember(data, today) { data.areaPlants(today).values.map { it.look() } }
    val night = Meraki.colors.isDark
    if (!Meraki.isPixel) {
        // Orgânico: a mesma faixa, ilustrada em vetor, com cantos macios e sem moldura pesada.
        Box(
            Modifier
                .fillMaxWidth()
                .pixelPanel(Meraki.colors.sunken, Meraki.colors.line, Meraki.colors.shadow, radius = 24.dp, depth = 5.dp, borderWidth = 1.dp)
                .clip(RoundedCornerShape(29.dp)),
        ) {
            val tropical = Meraki.isIllustrated
            CachedScene("hoje", hour, night, looks, tropical, modifier = Modifier.fillMaxWidth().aspectRatio(2.35f)) { OrganicScenes.banner(this, hour, night, looks, tropical) }
        }
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .pixelPanel(Meraki.colors.sunken, Meraki.colors.ink, Meraki.colors.shadow, radius = 14.dp, depth = 4.dp, borderWidth = 3.dp)
            .padding(3.dp)
            .clip(RoundedCornerShape(11.dp)),
    ) {
        PixelScene(key = Triple(looks, hour, night), height = { TodayBanner.H }, draw = { TodayBanner.draw(this, hour, night, looks) })
    }
}

/** A semana do dia escolhido, a partir do primeiro dia escolhido em Ajustes. Um ponto marca dias com atividades planejadas. */
@Composable
private fun WeekStrip(today: LocalDate, selected: LocalDate, data: MerakiData, onSelect: (LocalDate) -> Unit) {
    val first = data.weekStart(selected)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp, 44.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onSelect(selected.minusWeeks(1)) },
            contentAlignment = Alignment.Center,
        ) { PixelIcon(PixelIcons.Previous, Meraki.colors.ink2, size = 16.dp, description = stringResource(R.string.a11y_previous_week)) }
        for (offset in 0L..6L) {
            val day = first.plusDays(offset)
            val isSel = day == selected
            val isToday = day == today
            val hasTasks = data.liveTasks.any { it.plannedDate == day && !it.isDone } || MakeUp.on(data, day, today).isNotEmpty()
            val c = Meraki.colors
            val description = day.weekdayName() + ", " + day.dayMonth()
            val bg = when { isSel -> c.brand; isToday -> c.surface; else -> c.ground }
            val ink = if (isSel) c.onBrand else c.ink
            Column(
                Modifier
                    .width(40.dp)
                    .then(if (isSel || isToday) Modifier.pixelPanel(bg, if (isSel) darken(c.brand, 0.3f) else c.line, if (isSel) darken(c.brand, 0.45f) else c.shadow, radius = 10.dp, depth = 3.dp) else Modifier.padding(bottom = 3.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Tab) { onSelect(day) }
                    .semantics { contentDescription = description; this.selected = isSel }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(day.weekdayShort().take(3).uppercase(PtBr), style = pixelLabel(0.85f), color = ink.copy(alpha = 0.8f))
                Text(day.dayOfMonth.toString(), style = Meraki.type.title.copy(fontSize = Meraki.type.title.fontSize * 0.9f), color = ink)
                Box(Modifier.padding(top = 2.dp).size(5.dp).background(if (hasTasks) (if (isSel) c.onBrand else c.accent) else Color.Transparent))
            }
        }
        Box(
            Modifier.size(28.dp, 44.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onSelect(selected.plusWeeks(1)) },
            contentAlignment = Alignment.Center,
        ) { PixelIcon(PixelIcons.Next, Meraki.colors.ink2, size = 16.dp, description = stringResource(R.string.a11y_next_week)) }
    }
}
