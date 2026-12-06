package app.meraki.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.common.*
import app.meraki.ui.rows.MissRow
import app.meraki.ui.rows.Missed
import app.meraki.ui.rows.TaskRow
import app.meraki.ui.rows.colorOf
import java.time.LocalDate
import kotlin.math.roundToInt

interface WeekActions {
    fun cycleDay(practiceId: String, day: LocalDate)
    fun openPractice(id: String)
    fun toggleTask(id: String)
    fun openTask(id: String)
    fun missTask(task: Task, day: LocalDate)
    fun resolveMiss(id: String)
    fun openMiss(id: String)
    fun exportPdf(weekStart: LocalDate)
    fun toggleMakeUpDay(day: Int)
}

@Composable
fun WeekScreen(data: MerakiData, today: LocalDate, weekStart: LocalDate, onWeek: (LocalDate) -> Unit, actions: WeekActions) {
    val end = weekStart.plusDays(6)
    val summary = remember(data, weekStart, today) { Week.summary(data, weekStart, today) }
    val practices = data.livePractices.filter { !it.paused && !it.startDate.isAfter(end) }.sortedBy { it.createdAt }
    val tasks = data.liveTasks.filter { t ->
        val d = t.plannedDate ?: t.doneDay
        d != null && !d.isBefore(weekStart) && !d.isAfter(end)
    }.sortedWith(compareBy({ it.plannedDate ?: it.doneDay }, { it.startMinute ?: Int.MAX_VALUE }))
    val misses = data.openMisses.sortedBy { it.day }

    ScreenColumn {
        // Cabeçalho: a semana e quanto dela foi feito até agora
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.week_label).uppercase(PtBr), style = PixelLabel, color = Meraki.colors.accent)
                Text(weekRange(weekStart), style = Meraki.type.title, color = Meraki.colors.ink)
            }
            IconTile(PixelIcons.Previous, stringResource(R.string.a11y_previous_week), { onWeek(weekStart.minusWeeks(1)) }, size = 38.dp, tint = Meraki.colors.ink2)
            Spacer(Modifier.width(8.dp))
            IconTile(PixelIcons.Next, stringResource(R.string.a11y_next_week), { onWeek(weekStart.plusWeeks(1)) }, size = 38.dp, tint = Meraki.colors.ink2)
        }
        WeekScore(summary, today)

        if (practices.isEmpty() && tasks.isEmpty()) {
            EmptyCard(stringResource(R.string.week_empty_title), stringResource(R.string.week_empty_body))
        }

        if (practices.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_practices), icon = PixelIcons.Flower)
            Text(stringResource(R.string.week_legend), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            practices.forEach { p -> HabitCard(p, data, weekStart, today, actions) }
        }

        if (tasks.isNotEmpty()) {
            SectionLabel(stringResource(R.string.today_tasks), icon = PixelIcons.Check)
            SurfaceCard {
                tasks.forEachIndexed { i, t ->
                    if (i > 0) Divider()
                    val day = t.plannedDate ?: t.doneDay!!
                    TaskRow(t, data, today, { actions.toggleTask(t.id) }, { actions.openTask(t.id) }, showPlanned = true, trailing = {
                        if (!t.isDone && !day.isAfter(today)) Chip(stringResource(R.string.miss_not_done), false, { actions.missTask(t, day) })
                    })
                }
            }
        }

        // Reposição: sempre à vista, com a escolha dos dias da semana reservados para repor.
        SectionLabel(stringResource(R.string.makeup_title), icon = PixelIcons.Close)
        SurfaceCard(padding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.makeup_choose_days), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                MakeUpDaysChips(data.settings.makeUpDays, actions::toggleMakeUpDay)
                Text(makeUpDaysText(data.settings), style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
        if (misses.isNotEmpty()) {
            SurfaceCard {
                misses.forEachIndexed { i, m ->
                    if (i > 0) Divider()
                    MissRow(m, data, today, { actions.resolveMiss(m.id) }, { actions.openMiss(m.id) })
                }
            }
        } else {
            Text(stringResource(R.string.makeup_nothing), style = Meraki.type.support, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
        }

        Review(data, summary, weekStart, today)
        PillButton(stringResource(R.string.pdf_export), { actions.exportPdf(weekStart) }, primary = false, icon = PixelIcons.Print)
    }
}

@Composable
fun weekRange(weekStart: LocalDate): String {
    val end = weekStart.plusDays(6)
    return if (weekStart.month == end.month) "${weekStart.dayOfMonth}–${end.dayMonth()}" else "${weekStart.dayMonth()} – ${end.dayMonth()}"
}

/** Os dias da semana (seg…dom) reservados para repor; toque marca ou desmarca. */
@Composable
fun MakeUpDaysChips(selected: Set<Int>, onToggle: (Int) -> Unit) {
    ChipRow {
        (1..7).forEach { d ->
            Chip(LocalDate.of(2026, 1, 4).plusDays(d.toLong()).weekdayShort(), d in selected, { onToggle(d) })
        }
    }
}

@Composable
private fun makeUpDaysText(s: Settings): String =
    if (s.makeUpDays.isEmpty()) stringResource(R.string.makeup_days_none)
    else stringResource(R.string.makeup_days, s.makeUpDays.sorted().joinToString(", ") { LocalDate.of(2026, 1, 4).plusDays(it.toLong()).weekdayShort() })

/** O placar da semana: porcentagem feita até agora, em blocos, e o humor do jardim. */
@Composable
private fun WeekScore(summary: WeekSummary, today: LocalDate) {
    val pct = summary.total.percent
    val mood = Week.mood(summary, today)
    Column(
        Modifier.fillMaxWidth().panel().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.week_done_so_far), style = Meraki.type.support, color = Meraki.colors.ink2)
                Text(
                    when (mood) {
                        Mood.FlowerRain -> stringResource(R.string.mood_rain)
                        Mood.Hummingbird -> stringResource(R.string.mood_hummingbird)
                        Mood.Ghost -> stringResource(R.string.mood_ghost)
                        Mood.None -> if (pct == null) stringResource(R.string.week_nothing_yet) else stringResource(R.string.mood_none)
                    },
                    style = Meraki.type.bodyStrong,
                    color = Meraki.colors.ink,
                )
            }
            Text(pct?.let { "$it%" } ?: "–", style = Meraki.type.display, color = scoreColor(pct))
        }
        ProgressBar((pct ?: 0) / 100f, ProjectPalette.byKey(if ((pct ?: 0) <= 30) "argila" else "salvia"), segments = 20)
    }
}

@Composable
private fun scoreColor(pct: Int?): Color = when {
    pct == null -> Meraki.colors.ink3
    pct >= 90 -> Meraki.colors.brand
    pct <= 30 -> Missed
    else -> Meraki.colors.ink
}

/** Um hábito como no "My Habits": o nome, o desempenho e os sete dias da semana. */
@Composable
private fun HabitCard(p: Practice, data: MerakiData, weekStart: LocalDate, today: LocalDate, actions: WeekActions) {
    val color = data.colorOf(p)
    val exec = Week.practice(data, p, weekStart, today)
    val sessions = Constancy.sessionsInWeek(p.id, data.liveEntries, weekStart)
    val overall = (Constancy.of(p, data.liveEntries, today) * 100).roundToInt()
    Column(
        Modifier.fillMaxWidth().panel().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.clickable { actions.openPractice(p.id) }, verticalAlignment = Alignment.CenterVertically) {
            ColorSwatch(color, 12.dp)
            Spacer(Modifier.width(8.dp))
            Text(p.title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            val abbr = p.abbr.ifBlank { data.project(p.projectId)?.abbr.orEmpty() }
            if (abbr.isNotBlank()) Text(abbr, style = PixelLabel.copy(fontSize = PixelLabel.fontSize * 0.8f), color = Meraki.colors.ink2)
        }
        Text(
            stringResource(R.string.habit_stats, sessions, p.rhythm.expectedPerWeek, exec.percent?.let { "$it%" } ?: "–", "$overall%"),
            style = Meraki.type.caption,
            color = Meraki.colors.ink2,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (i in 0L..6L) {
                val day = weekStart.plusDays(i)
                DayCircle(day, Week.mark(data, p, day, today), color, day == today) { actions.cycleDay(p.id, day) }
            }
        }
    }
}

@Composable
private fun DayCircle(day: LocalDate, mark: DayMark, color: ProjectColor, isToday: Boolean, onClick: () -> Unit) {
    val c = Meraki.colors
    val enabled = mark == DayMark.Open || mark == DayMark.Done || mark == DayMark.Missed
    val accent = color.accentColor()
    val (bg, border, ink) = when (mark) {
        DayMark.Done -> Triple(accent, darken(accent, 0.3f), Color.White)
        DayMark.Missed -> Triple(Missed, darken(Missed, 0.3f), Color.White)
        DayMark.Open -> Triple(c.surface, accent, c.ink)
        DayMark.Future -> Triple(c.surface, c.line, c.ink3)
        DayMark.Off, DayMark.Locked -> Triple(c.sunken, c.sunken, c.ink3.copy(alpha = 0.55f))
    }
    val label = day.weekdayShort().take(3).replaceFirstChar { it.uppercase() }
    val state = stringResource(
        when (mark) {
            DayMark.Done -> R.string.mark_done
            DayMark.Missed -> R.string.mark_missed
            DayMark.Open -> R.string.mark_open
            DayMark.Future -> R.string.mark_future
            DayMark.Off, DayMark.Locked -> R.string.mark_off
        },
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .border(2.dp, border, RoundedCornerShape(12.dp))
                .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics { contentDescription = "${day.weekdayName()}, $state"; if (!enabled) disabled() },
            contentAlignment = Alignment.Center,
        ) {
            when (mark) {
                DayMark.Done -> PixelIcon(PixelIcons.Check, ink, size = 18.dp)
                DayMark.Missed -> PixelIcon(PixelIcons.Close, ink, size = 16.dp)
                else -> Text(label, style = PixelLabel.copy(fontSize = PixelLabel.fontSize * 0.78f), color = ink)
            }
        }
        Text(
            if (isToday) stringResource(R.string.day_today).uppercase(PtBr) else day.dayOfMonth.toString(),
            style = Meraki.type.caption.copy(fontSize = Meraki.type.caption.fontSize * 0.85f),
            color = if (isToday) Meraki.colors.accent else Meraki.colors.ink3,
        )
    }
}

/** Revisão da semana, para os encontros de sábado: números e comparação com as semanas anteriores. */
@Composable
private fun Review(data: MerakiData, summary: WeekSummary, weekStart: LocalDate, today: LocalDate) {
    val history = remember(data, weekStart, today) {
        (5 downTo 0).map { k -> val ws = weekStart.minusWeeks(k.toLong()); ws to Week.summary(data, ws, today) }
    }
    val previous = history.getOrNull(history.size - 2)?.second
    SectionLabel(stringResource(R.string.review_title), icon = PixelIcons.Note)
    Text(stringResource(R.string.review_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // barras das últimas seis semanas
            Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                history.forEach { (ws, s) ->
                    val pct = s.total.percent
                    val current = ws == weekStart
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(pct?.let { "$it" } ?: "–", style = Meraki.type.caption, color = if (current) Meraki.colors.ink else Meraki.colors.ink3)
                        Spacer(Modifier.height(3.dp))
                        Box(
                            Modifier.fillMaxWidth().height((70 * ((pct ?: 0) / 100f)).dp.coerceAtLeast(3.dp))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (current) Meraki.colors.brand else Meraki.colors.line),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("${ws.dayOfMonth}/${ws.monthValue}", style = Meraki.type.caption.copy(fontSize = Meraki.type.caption.fontSize * 0.8f), color = Meraki.colors.ink3, textAlign = TextAlign.Center)
                    }
                }
            }
            Divider()
            // por área, comparando com a semana anterior
            val areas = data.liveAreas
            areas.forEach { a ->
                val now = summary.byArea[a.id]?.percent
                val before = previous?.byArea?.get(a.id)?.percent
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorSwatch(ProjectPalette.byKey(a.colorKey), 12.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(a.name, style = Meraki.type.body, color = Meraki.colors.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(now?.let { "$it%" } ?: "–", style = Meraki.type.bodyStrong, color = scoreColor(now))
                    Spacer(Modifier.width(10.dp))
                    val delta = if (now != null && before != null) now - before else null
                    Text(
                        when { delta == null -> "  "; delta > 0 -> "▲$delta"; delta < 0 -> "▼${-delta}"; else -> "=" },
                        style = Meraki.type.caption,
                        color = when { delta == null -> Meraki.colors.ink3; delta > 0 -> Meraki.colors.brand; delta < 0 -> Missed; else -> Meraki.colors.ink3 },
                        modifier = Modifier.width(40.dp),
                        textAlign = TextAlign.End,
                    )
                }
            }
            if (areas.isNotEmpty()) Divider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(summary.sessions.toString(), stringResource(R.string.review_sessions))
                Stat(summary.tasksDone.toString(), stringResource(R.string.review_tasks))
                Stat(summary.misses.toString(), stringResource(R.string.review_misses))
                Stat(formatHours(summary.focusMinutes), stringResource(R.string.review_minutes))
            }
        }
    }
}

private fun formatHours(m: Int) = if (m < 60) "${m}min" else "${m / 60}h${if (m % 60 > 0) "%02d".format(m % 60) else ""}"

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Meraki.type.title, color = Meraki.colors.ink)
        Text(label, style = Meraki.type.caption, color = Meraki.colors.ink2)
    }
}
