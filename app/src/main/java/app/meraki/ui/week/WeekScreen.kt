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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.time.LocalDate
import kotlin.math.roundToInt

interface WeekActions {
    fun markPractice(id: String, day: LocalDate)
    fun openPractice(id: String)
    fun markTask(id: String)
    fun openTask(id: String)
    fun resolveMiss(id: String)
    fun openMiss(id: String)
    fun openSchedule()
    fun toggleMakeUpDay(day: Int)
}

@Composable
fun WeekScreen(data: MerakiData, today: LocalDate, weekStart: LocalDate, onWeek: (LocalDate) -> Unit, actions: WeekActions) {
    val end = weekStart.plusDays(6)
    val summary = remember(data, weekStart, today) { Progress.week(data, weekStart, today) }
    val practices = data.livePractices.filter { p -> !p.startDate.isAfter(end) && (0L..6L).any { data.isRunning(p, weekStart.plusDays(it)) } }.sortedBy { it.createdAt }
    val tasks = data.liveTasks.filter { t ->
        val d = t.plannedDate ?: t.doneDay
        d != null && !d.isBefore(weekStart) && !d.isAfter(end)
    }.sortedWith(compareBy({ it.plannedDate ?: it.doneDay }, { it.startMinute ?: Int.MAX_VALUE }))
    val misses = MakeUp.open(data, today)
    val closed = weekStart.isBefore(data.weekStart(today))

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
        WeekScore(data, summary, today)
        ScheduleLink(actions::openSchedule)

        // Abas para não rolar sem fim: o plano da semana fica como padrão.
        var tab by rememberSaveable { mutableStateOf(0) }
        // as quatro sempre à vista: numa fileira só, o Balanço ficava escondido fora da tela
        val pending = tasks.count { !it.isDone }
        listOf(
            listOf(0 to stringResource(R.string.week_tab_practices), 3 to stringResource(R.string.week_tab_tasks) + if (pending > 0) " ($pending)" else ""),
            listOf(1 to stringResource(R.string.week_tab_makeup) + if (misses.isNotEmpty()) " (${misses.size})" else "", 2 to stringResource(R.string.week_tab_review)),
        ).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (i, label) -> Chip(label, tab == i, { tab = i }, Modifier.weight(1f)) }
            }
        }
        when (tab) {
            0 -> {
                if (practices.isEmpty() && tasks.isEmpty()) {
                    EmptyCard(stringResource(R.string.week_empty_title), stringResource(R.string.week_empty_body))
                }

                if (practices.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.today_practices), icon = PixelIcons.Flower)
                    Text(stringResource(R.string.week_legend), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
                    practices.forEach { p -> HabitCard(p, data, weekStart, today, actions, readOnly = closed) }
                }

            }
            3 -> {
                if (tasks.isEmpty()) Text(stringResource(R.string.week_tasks_none), style = Meraki.type.support, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
                if (tasks.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.today_tasks), icon = PixelIcons.Check)
                    SurfaceCard {
                        tasks.forEachIndexed { i, t ->
                            if (i > 0) Divider()
                            TaskRow(t, data, today, { actions.markTask(t.id) }, { actions.openTask(t.id) }, showPlanned = true)
                        }
                    }
                }
            }
            1 -> {
                // Reposição, com a escolha dos dias da semana reservados para repor.
                SectionLabel(stringResource(R.string.makeup_title), icon = PixelIcons.Close)
                SurfaceCard(padding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.makeup_choose_days), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                        MakeUpDaysChips(data.settings.makeUpDays, actions::toggleMakeUpDay, data.settings.weekStartsOn)
                        Text(makeUpDaysText(data.settings), style = Meraki.type.support, color = Meraki.colors.ink2)
                    }
                }
                if (misses.isNotEmpty()) {
                    SurfaceCard {
                        misses.forEachIndexed { i, m ->
                            if (i > 0) Divider()
                            MissRow(m, data, today, null, { actions.openMiss(m.id) }, onSchedule = { actions.openMiss(m.id) })
                        }
                    }
                } else {
                    Text(stringResource(R.string.makeup_nothing), style = Meraki.type.support, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
                }
            }
            else -> Balanco(data, weekStart, today) { Review(data, summary, weekStart, today) }
        }
    }
}

/** O caminho para o cronograma, à vista logo no começo da Semana. */
@Composable
private fun ScheduleLink(onClick: () -> Unit) {
    SurfaceCard(padding = PaddingValues(0.dp)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.Calendar, Meraki.colors.accent, size = 22.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.schedule_open), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                Text(stringResource(R.string.settings_now_schedule), style = Meraki.type.support, color = Meraki.colors.ink2)
            }
            PixelIcon(PixelIcons.Next, Meraki.colors.ink3, size = 16.dp)
        }
    }
}

@Composable
fun weekRange(weekStart: LocalDate): String {
    val end = weekStart.plusDays(6)
    return if (weekStart.month == end.month) "${weekStart.dayOfMonth}–${end.dayMonth()}" else "${weekStart.dayMonth()} – ${end.dayMonth()}"
}

/** Os dias da semana (seg…dom) reservados para repor; toque marca ou desmarca. */
@Composable
fun MakeUpDaysChips(selected: Set<Int>, onToggle: (Int) -> Unit, firstDay: Int = 1) {
    ChipRow {
        (0..6).map { (firstDay - 1 + it) % 7 + 1 }.forEach { d ->
            Chip(LocalDate.of(2026, 1, 4).plusDays(d.toLong()).weekdayShort(), d in selected, { onToggle(d) })
        }
    }
}

@Composable
private fun makeUpDaysText(s: Settings): String =
    if (s.makeUpDays.isEmpty()) stringResource(R.string.makeup_days_none)
    else stringResource(R.string.makeup_days, s.makeUpDays.sorted().joinToString(", ") { LocalDate.of(2026, 1, 4).plusDays(it.toLong()).weekdayShort() })

/**
 * O placar da semana (D-028): feito ÷ devido até hoje, somando ocorrências (cada sessão e cada
 * atividade). O que ainda vem na semana aparece à parte e não pesa; sem nada devido, não há número.
 */
@Composable
private fun WeekScore(data: MerakiData, week: WeekProgress, today: LocalDate) {
    val plan = week.plan
    val mood = Progress.mood(data, week, today)
    var details by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().panel().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.week_plan_label), style = Meraki.type.support, color = Meraki.colors.ink2)
                Text(
                    when (mood) {
                        Mood.FlowerRain, Mood.Hummingbird, Mood.Ghost -> app.meraki.ui.garden.moodText(mood, data.settings.rewards)
                        Mood.None -> if (plan == null) stringResource(R.string.week_nothing_yet) else stringResource(R.string.mood_none)
                    },
                    style = Meraki.type.bodyStrong,
                    color = Meraki.colors.ink,
                )
            }
            // vermelho só quando muito já se perdeu: o que ainda vem na semana não é fracasso
            val tone = when {
                plan?.ratio == null -> Meraki.colors.ink3
                plan.ratio!! >= 0.9 -> Meraki.colors.brand
                plan.lostRatio >= 0.5 -> Missed
                else -> Meraki.colors.ink
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(plan?.percent?.let { "$it%" } ?: "–", style = Meraki.type.display, color = tone)
                Text(stringResource(if (week.cut == week.weekStart.plusDays(6) && today.isAfter(week.cut)) R.string.week_score_whole else R.string.week_score_so_far), style = Meraki.type.caption, color = Meraki.colors.ink3)
            }
        }
        if (plan != null) {
            ShareBar(plan.ratio ?: 0.0, 0.0)
            Text(scoreLine(plan, week.weekStart.plusDays(6)), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
        if (plan != null && details) {
            Divider()
            week.practices?.let { s ->
                IndicatorLine(stringResource(R.string.week_practices_label), plural(R.plurals.week_practices_value, s.due.n, s.done.n, s.due.n, s.target.n), s)
            }
            week.tasks?.let { s ->
                IndicatorLine(stringResource(R.string.week_tasks_label), stringResource(R.string.week_tasks_value, s.done.n, s.due.n, s.target.n), s)
            }
            if (week.extraTasks > 0) Text(plural(R.plurals.week_extra_tasks, week.extraTasks, week.extraTasks), style = Meraki.type.caption, color = Meraki.colors.ink2)
        }
        if (details) Text(stringResource(R.string.week_how), style = Meraki.type.caption, color = Meraki.colors.ink3)
        TextLink(stringResource(if (details) R.string.week_details_hide else R.string.week_details_show)) { details = !details }
    }
}

/** Ocorrências são inteiras; a soma em Double só evita arredondar no caminho. */
val Double.n: Int get() = (this + 1e-9).toInt()

@Composable
private fun scoreLine(s: Share, end: LocalDate): String =
    if (s.ahead < 0.5) plural(R.plurals.week_score_line, s.due.n, s.done.n, s.due.n)
    else plural(R.plurals.week_score_line_ahead, s.due.n, s.done.n, s.due.n, s.ahead.n, end.weekdayShort())

@Composable
private fun IndicatorLine(label: String, value: String, s: Share) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = Meraki.type.body, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
            Text(value, style = Meraki.type.caption, color = Meraki.colors.ink2)
        }
        ShareBar(s.ratio ?: 0.0, 0.0, height = 6.dp)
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
private fun HabitCard(p: Practice, data: MerakiData, weekStart: LocalDate, today: LocalDate, actions: WeekActions, readOnly: Boolean) {
    val color = data.colorOf(p)
    val tally = Progress.practice(data, p, weekStart, today)
    val overall = (Constancy.of(data, p, today) * 100).roundToInt()
    Column(
        Modifier.fillMaxWidth().panel().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.clickable { actions.openPractice(p.id) }, verticalAlignment = Alignment.CenterVertically) {
            ColorSwatch(color, 12.dp)
            Spacer(Modifier.width(8.dp))
            Text(p.title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            val abbr = p.abbr
            if (abbr.isNotBlank()) Text(abbr, style = pixelLabel(0.8f), color = Meraki.colors.ink2)
        }
        Text(
            if (tally == null && (0L..6L).any { Respites.modeOf(data, p.id, weekStart.plusDays(it)) != null }) stringResource(R.string.habit_stats_resting, "$overall%")
            else if (tally == null) stringResource(R.string.habit_stats_none, "$overall%")
            else stringResource(
                R.string.habit_stats, tally.done.n, tally.target.n,
                when {
                    tally.lost > 0 -> plural(R.plurals.habit_lost, tally.lost.n, tally.lost.n)
                    tally.pending > 0 -> stringResource(R.string.habit_pending, tally.pending.n)
                    tally.ahead > 0 -> stringResource(R.string.habit_open, tally.ahead.n)
                    else -> stringResource(R.string.habit_complete)
                },
                "$overall%",
            ),
            style = Meraki.type.caption,
            color = Meraki.colors.ink2,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (i in 0L..6L) {
                val day = weekStart.plusDays(i)
                val count = if (p.rhythm.kind == RhythmKind.TimesPerWeek) data.liveEntries.count { it.practiceId == p.id && it.countsOn == day } else 0
                DayCircle(day, Week.mark(data, p, day, today), color, day == today, count, readOnly) { actions.markPractice(p.id, day) }
            }
        }
    }
}

@Composable
private fun DayCircle(day: LocalDate, mark: DayMark, color: ProjectColor, isToday: Boolean, count: Int, readOnly: Boolean, onClick: () -> Unit) {
    val c = Meraki.colors
    val enabled = !readOnly && mark != DayMark.Off && mark != DayMark.Locked
    val accent = color.accentColor()
    val (bg, border, ink) = when (mark) {
        DayMark.Done -> Triple(MarkColors.Done, darken(MarkColors.Done, 0.3f), Color.White)
        DayMark.Missed -> Triple(Missed, darken(Missed, 0.3f), Color.White)
        DayMark.Neutral -> Triple(MarkColors.Neutral, darken(MarkColors.Neutral, 0.3f), Color.White)
        DayMark.Open -> Triple(c.surface, accent, c.ink)
        DayMark.Future -> Triple(c.surface, c.line, c.ink3)
        DayMark.Off, DayMark.Locked -> Triple(c.sunken, c.sunken, c.ink3.copy(alpha = 0.55f))
        DayMark.Resting -> Triple(c.sunken, c.line, c.ink3)
    }
    val label = day.weekdayShort().take(3).replaceFirstChar { it.uppercase() }
    val state = stringResource(
        when (mark) {
            DayMark.Done -> R.string.mark_done
            DayMark.Missed -> R.string.mark_missed
            DayMark.Neutral -> R.string.mark_neutral
            DayMark.Open -> R.string.mark_open
            DayMark.Future -> R.string.mark_future
            DayMark.Off, DayMark.Locked -> R.string.mark_off
            DayMark.Resting -> R.string.mark_resting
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
                DayMark.Done -> if (count > 1) Text("×$count", style = Meraki.type.bodyStrong, color = ink) else PixelIcon(PixelIcons.Check, ink, size = 18.dp)
                DayMark.Missed -> PixelIcon(PixelIcons.Close, ink, size = 16.dp)
                DayMark.Neutral -> PixelIcon(PixelIcons.Dash, ink, size = 16.dp)
                DayMark.Resting -> PixelIcon(PixelIcons.Pause, ink, size = 14.dp)
                else -> Text(label, style = pixelLabel(0.78f), color = ink)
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
private fun Review(data: MerakiData, summary: WeekProgress, weekStart: LocalDate, today: LocalDate) {
    val history = remember(data, weekStart, today) {
        (5 downTo 0).map { k -> val ws = weekStart.minusWeeks(k.toLong()); ws to Progress.week(data, ws, today) }
    }
    val previous = history.getOrNull(history.size - 2)?.second
    SectionLabel(stringResource(R.string.review_title), icon = PixelIcons.Note)
    Text(stringResource(R.string.review_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // barras das últimas seis semanas
            Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                history.forEach { (ws, s) ->
                    val pct = s.plan?.percent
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
