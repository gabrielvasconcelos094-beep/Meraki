package app.meraki.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.common.*
import app.meraki.ui.rows.Missed
import app.meraki.ui.rows.hhmm
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/** As quatro leituras do Balanço. O "Resumo" é a revisão da semana, que já existia. */
private enum class View { Summary, Tags, Item, Time }

/**
 * Balanço da semana e análises do período (D-037 a D-040). Tudo sai dos registros: onde falta dado,
 * a tela diz que falta, em vez de preencher. Os números mostram associações, não causas.
 */
@Composable
fun Balanco(data: MerakiData, weekStart: LocalDate, today: LocalDate, summary: @Composable () -> Unit) {
    var view by rememberSaveable { mutableStateOf(View.Summary.ordinal) }
    var weeks by rememberSaveable { mutableStateOf(12) }
    var areaId by rememberSaveable { mutableStateOf<String?>(null) }
    var itemKey by rememberSaveable { mutableStateOf<String?>(null) }

    // Três níveis: a aba "Balanço" (WeekScreen), as visões (sub-abas) e, dentro delas, período e área (filtros).
    SubLevel(1) {
        ChipRow {
            listOf(R.string.insight_view_summary, R.string.insight_view_tags, R.string.insight_view_item, R.string.insight_view_time).forEachIndexed { i, r ->
                Chip(stringResource(r), view == i, { view = i }, level = 1)
            }
        }
        if (view != View.Summary.ordinal) {
            // Período e área numa linha só, separados por um fio, para não empilhar quatro fileiras de chips.
            SubLevel(2) {
                ChipRow {
                    listOf(4, 12, 26).forEach { w -> Chip(stringResource(R.string.insight_weeks_short, w), weeks == w, { weeks = w }, level = 2) }
                    if (view != View.Item.ordinal && data.liveAreas.size > 1) {
                        Box(Modifier.align(Alignment.CenterVertically).width(1.dp).height(24.dp).background(Meraki.colors.line))
                        Chip(stringResource(R.string.insight_all_areas), areaId == null, { areaId = null }, level = 2)
                        data.liveAreas.forEach { a -> Chip(a.name, areaId == a.id, { areaId = a.id }, level = 2) }
                    }
                }
            }
        }
    }
    // O período termina na semana atual (a em curso não fecha como falta) e vai `weeks` semanas para trás.
    val from = weekStart.minusWeeks((weeks - 1).toLong())
    val to = weekStart.plusDays(6)
    when (view) {
        View.Tags.ordinal -> TagsView(data, from, to, weekStart, weeks, areaId)
        View.Item.ordinal -> ItemView(data, from, to, weekStart, weeks, today, itemKey) { itemKey = it }
        View.Time.ordinal -> TimeView(data, from, to, weekStart, weeks, today, areaId, itemKey) { itemKey = it }
        else -> summary()
    }
}

// ---------------------------------------------------------------------------------------------
// Marcadores

@Composable
private fun TagsView(data: MerakiData, from: LocalDate, to: LocalDate, weekStart: LocalDate, weeks: Int, areaId: String?) {
    val misses = remember(data, from, to, areaId) {
        Insights.missesIn(data, from, to) { m -> areaId == null || areaOf(data, m) == areaId }
    }
    val report = remember(data, misses) { Insights.tagReport(data, misses) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    SectionLabel(stringResource(R.string.insight_tags_title), icon = PixelIcons.Tag)
    Text(stringResource(R.string.insight_tags_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
    if (report.misses == 0) { EmptyNote(stringResource(R.string.insight_no_misses)); return }

    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(report.misses.toString(), stringResource(R.string.insight_misses))
                Stat(report.tagged.toString(), stringResource(R.string.insight_tagged))
                Stat(report.untagged.toString(), stringResource(R.string.insight_untagged))
                Stat(report.automatic.toString(), stringResource(R.string.insight_automatic))
            }
            Text(stringResource(R.string.insight_coverage_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
        }
    }
    if (report.tags.isEmpty()) { EmptyNote(stringResource(R.string.insight_no_tags)); return }
    val top = report.tags.maxOf { it.count }
    SurfaceCard {
        report.tags.forEachIndexed { i, s ->
            if (i > 0) Divider()
            val expanded = open == s.tag.id
            Column(Modifier.fillMaxWidth().tapFeel(androidx.compose.ui.semantics.Role.Button, true) { open = if (expanded) null else s.tag.id }.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.width(22.dp))
                    Text(s.tag.name, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pluralStringResource(R.plurals.insight_n_misses, s.count, s.count), style = Meraki.type.label, color = Meraki.colors.ink)
                }
                Bar(s.count.toFloat() / top, Meraki.colors.accent)
                Text(
                    pluralStringResource(R.plurals.insight_n_items, s.items, s.items) + " · " + stringResource(R.string.insight_share, (s.share * 100).toInt()) + " · " + makeUpText(s.madeUp),
                    style = Meraki.type.support, color = if (s.madeUp.low) Meraki.colors.ink3 else Meraki.colors.ink2,
                )
                if (expanded) TagDetail(data, s.tag, misses, weekStart, weeks)
            }
        }
    }
    Text(stringResource(R.string.insight_tags_footer), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun TagDetail(data: MerakiData, tag: Tag, misses: List<Miss>, weekStart: LocalDate, weeks: Int) {
    val mine = misses.filter { tag.id in it.tagIds }
    val perItem = mine.groupBy { it.practiceId ?: it.taskId }.mapNotNull { (id, l) -> itemName(data, id)?.let { it to l.size } }.sortedByDescending { it.second }.take(5)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
        FieldLabel(stringResource(R.string.insight_where))
        perItem.forEach { (name, n) ->
            Row { Text(name, style = Meraki.type.support, color = Meraki.colors.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text("$n", style = Meraki.type.support, color = Meraki.colors.ink2) }
        }
        FieldLabel(stringResource(R.string.insight_over_time))
        CountBars(Insights.missesPerWeek(data, mine, weekStart, weeks.coerceAtMost(12)))
    }
}

@Composable
private fun makeUpText(r: Rate): String = when {
    r.n == 0 -> stringResource(R.string.insight_makeup_none)
    r.low -> stringResource(R.string.insight_makeup_few, r.k, r.n)
    else -> stringResource(R.string.insight_makeup_rate, r.k, r.n, r.percent ?: 0)
}

// ---------------------------------------------------------------------------------------------
// Por item

@Composable
private fun ItemView(data: MerakiData, from: LocalDate, to: LocalDate, weekStart: LocalDate, weeks: Int, today: LocalDate, key: String?, onPick: (String?) -> Unit) {
    SectionLabel(stringResource(R.string.insight_item_title), icon = PixelIcons.Flower)
    Text(stringResource(R.string.insight_item_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
    ItemPicker(data, key, onPick)
    val sel = parseKey(data, key)
    if (sel == null) { EmptyNote(stringResource(R.string.insight_pick_item)); return }
    val (title, series, itemMisses, practice) = remember(data, key, weekStart, weeks, today) {
        val misses = Insights.missesIn(data, from, to) { m ->
            when (sel) {
                is Sel.Proj -> data.practice(m.practiceId)?.projectId == sel.id || data.task(m.taskId)?.projectId == sel.id
                is Sel.Prac -> m.practiceId == sel.id
            }
        }
        when (sel) {
            is Sel.Proj -> Item(data.project(sel.id)?.name.orEmpty(), Insights.projectSeries(data, sel.id, weekStart, weeks, today), misses, null)
            is Sel.Prac -> Item(data.practice(sel.id)?.title.orEmpty(), data.practice(sel.id)?.let { Insights.practiceSeries(data, it, weekStart, weeks, today) }.orEmpty(), misses, data.practice(sel.id))
        }
    }
    val closed = series.filter { !it.open && it.due > 0 }
    val total = Rate(closed.sumOf { it.done }, closed.sumOf { it.due })
    val changes = practice?.let { p -> Schedules.records(data, p.id).drop(1).filter { !it.from.isBefore(from) } }.orEmpty()

    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = Meraki.type.title, color = Meraki.colors.ink)
            val dormant = when (sel) { is Sel.Proj -> data.project(sel.id)?.isDormant == true; is Sel.Prac -> practice?.let { !data.isActive(it) } == true }
            if (dormant) Text(stringResource(R.string.insight_item_dormant), style = Meraki.type.caption, color = Meraki.colors.ink3)
            if (total.n == 0) Text(stringResource(R.string.insight_item_nodata), style = Meraki.type.support, color = Meraki.colors.ink3)
            else {
                Text(rateLine(total), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                if (total.low) Text(stringResource(R.string.insight_low_sample), style = Meraki.type.caption, color = Meraki.colors.ink3)
            }
            RateBars(series, changes.map { it.from })
            if (changes.isNotEmpty()) changes.forEach { c ->
                Text(stringResource(R.string.insight_change_line, c.from.short(), slotsText(c.slots)), style = Meraki.type.caption, color = Meraki.colors.accent)
            }
            Text(stringResource(R.string.insight_bars_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
        }
    }
    val report = remember(data, itemMisses) { Insights.tagReport(data, itemMisses) }
    SectionLabel(stringResource(R.string.insight_hard_title))
    if (itemMisses.isEmpty()) EmptyNote(stringResource(R.string.insight_item_no_misses))
    else SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pluralStringResource(R.plurals.insight_n_misses, itemMisses.size, itemMisses.size) + " · " + stringResource(R.string.insight_without_tag, report.untagged + report.automatic), style = Meraki.type.support, color = Meraki.colors.ink2)
            report.tags.take(5).forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.tag.name, style = Meraki.type.body, color = Meraki.colors.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pluralStringResource(R.plurals.insight_tag_in_item, itemMisses.size, s.count, itemMisses.size), style = Meraki.type.support, color = Meraki.colors.ink2)
                }
                Bar(s.count.toFloat() / itemMisses.size, Meraki.colors.accent)
            }
            FieldLabel(stringResource(R.string.insight_over_time))
            CountBars(Insights.missesPerWeek(data, itemMisses, weekStart, weeks.coerceAtMost(12)))
        }
    }
}

private data class Item(val title: String, val series: List<Insights.WeekPoint>, val misses: List<Miss>, val practice: Practice?)

private sealed interface Sel { data class Proj(val id: String) : Sel; data class Prac(val id: String) : Sel }
private fun parseKey(data: MerakiData, key: String?): Sel? = when {
    key == null -> null
    key.startsWith("j:") -> key.drop(2).takeIf { data.project(it) != null }?.let(Sel::Proj)
    key.startsWith("p:") -> key.drop(2).takeIf { data.practice(it) != null }?.let(Sel::Prac)
    else -> null
}

@Composable
private fun ItemPicker(data: MerakiData, key: String?, onPick: (String?) -> Unit) {
    // Arquivados também: o histórico deles é o que alimenta as estatísticas de longo prazo (D-048).
    val projects = data.liveProjects.sortedWith(compareBy({ it.state == ProjectState.Archived }, { it.name.lowercase() }))
    if (projects.isNotEmpty()) {
        FieldLabel(stringResource(R.string.nav_projects))
        ChipRow { projects.forEach { p -> Chip(p.name, key == "j:${p.id}", { onPick(if (key == "j:${p.id}") null else "j:${p.id}") }) } }
    }
    val practices = data.livePractices
    if (practices.isNotEmpty()) {
        FieldLabel(stringResource(R.string.week_tab_practices))
        ChipRow { practices.forEach { p -> Chip(p.title, key == "p:${p.id}", { onPick(if (key == "p:${p.id}") null else "p:${p.id}") }) } }
    }
}

// ---------------------------------------------------------------------------------------------
// Horários

@Composable
private fun TimeView(data: MerakiData, from: LocalDate, to: LocalDate, weekStart: LocalDate, weeks: Int, today: LocalDate, areaId: String?, key: String?, onPick: (String?) -> Unit) {
    val occ = remember(data, from, to, today, areaId) { Insights.occurrences(data, from, to, today).filter { areaId == null || it.areaId == areaId } }
    val split = remember(occ) { Insights.fixedVsFree(occ) }
    val intervals = remember(occ) { Insights.byInterval(occ) }
    val best = remember(intervals) { Insights.bestInterval(intervals) }
    val skipped = remember(data, areaId) { data.livePractices.count { it.rhythm.kind == RhythmKind.TimesPerWeek && (areaId == null || data.areaIdOf(it) == areaId) } }

    SectionLabel(stringResource(R.string.insight_time_title), icon = PixelIcons.Calendar)
    Text(stringResource(R.string.insight_time_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
    if (occ.isEmpty()) { EmptyNote(stringResource(R.string.insight_time_empty)); return }

    // 1. horário fixo × sem horário
    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.insight_fixed_title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RateBox(stringResource(R.string.insight_fixed), split.fixed, Modifier.weight(1f))
                RateBox(stringResource(R.string.insight_free), split.free, Modifier.weight(1f))
            }
            Text(
                when {
                    split.fixed.low || split.free.low -> stringResource(R.string.insight_verdict_few)
                    Stats.clearlyDifferent(split.fixed, split.free) -> stringResource(R.string.insight_verdict_diff)
                    else -> stringResource(R.string.insight_verdict_same)
                },
                style = Meraki.type.support, color = Meraki.colors.ink2,
            )
            if (split.sameItem.isNotEmpty()) {
                FieldLabel(stringResource(R.string.insight_same_item))
                split.sameItem.forEach { s ->
                    val name = (if (s.kind == ItemKind.Practice) data.practice(s.id)?.title else data.task(s.id)?.title) ?: return@forEach
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = Meraki.type.support, color = Meraki.colors.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.insight_same_item_line, s.fixed.percent ?: 0, s.fixed.n, s.free.percent ?: 0, s.free.n), style = Meraki.type.caption, color = if (s.fixed.low || s.free.low) Meraki.colors.ink3 else Meraki.colors.ink2)
                    }
                }
            }
            if (split.unknown > 0) Text(pluralStringResource(R.plurals.insight_unknown_time, split.unknown, split.unknown), style = Meraki.type.caption, color = Meraki.colors.ink3)
            if (skipped > 0) Text(pluralStringResource(R.plurals.insight_times_excluded, skipped, skipped), style = Meraki.type.caption, color = Meraki.colors.ink3)
            Text(stringResource(R.string.insight_confound), style = Meraki.type.caption, color = Meraki.colors.ink3)
        }
    }

    // 2. por horário exato (início e término), sem faixas
    SectionLabel(stringResource(R.string.insight_band_title))
    if (intervals.isEmpty()) EmptyNote(stringResource(R.string.insight_band_empty))
    else SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            best.stat?.let { b ->
                Text(
                    stringResource(if (best.clear) R.string.insight_interval_best_clear else R.string.insight_interval_best_soft, intervalText(b.interval)),
                    style = Meraki.type.support, color = Meraki.colors.ink,
                )
            } ?: Text(stringResource(R.string.insight_interval_best_none), style = Meraki.type.support, color = Meraki.colors.ink2)
            intervals.forEach { st -> IntervalRow(st) }
            Text(stringResource(R.string.insight_band_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
        }
    }

    // 3. mudanças de horário de uma prática
    SectionLabel(stringResource(R.string.insight_changes_title))
    val withHistory = data.livePractices.filter { p -> p.rhythm.kind != RhythmKind.TimesPerWeek && Schedules.records(data, p.id).size > 1 }
    if (withHistory.isEmpty()) EmptyNote(stringResource(R.string.insight_changes_empty))
    else {
        ChipRow { withHistory.forEach { p -> Chip(p.title, key == "p:${p.id}", { onPick(if (key == "p:${p.id}") null else "p:${p.id}") }) } }
        val p = (parseKey(data, key) as? Sel.Prac)?.let { data.practice(it.id) }?.takeIf { it in withHistory }
        if (p == null) EmptyNote(stringResource(R.string.insight_changes_pick))
        else {
            val periods = remember(data, p.id, occ) { Insights.periods(data, p.id, occ) }
            val series = remember(data, p.id, weekStart, weeks, today) { Insights.practiceSeries(data, p, weekStart, weeks, today) }
            val changes = Schedules.records(data, p.id).drop(1).map { it.from }
            SurfaceCard(padding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RateBars(series, changes)
                    periods.forEach { per ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.insight_period_line, per.from.short(), per.to?.short() ?: stringResource(R.string.insight_now), slotsText(per.slots)),
                                style = Meraki.type.bodyStrong, color = Meraki.colors.ink,
                            )
                            per.intervals.forEach { st -> IntervalRow(st, compact = true) }
                            Text(if (per.rate.n == 0) stringResource(R.string.insight_period_none) else rateLine(per.rate) + " · " + stringResource(R.string.insight_on_the_day, per.onTime.percent ?: 0), style = Meraki.type.support, color = if (per.rate.low) Meraki.colors.ink3 else Meraki.colors.ink2)
                        }
                    }
                    Text(stringResource(R.string.insight_changes_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Peças

@Composable
private fun RateBox(label: String, r: Rate, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Meraki.colors.sunken).padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = Meraki.type.caption, color = Meraki.colors.ink2)
        Text(r.percent?.let { "$it%" } ?: "–", style = Meraki.type.title, color = if (r.low) Meraki.colors.ink3 else Meraki.colors.ink)
        Text(pluralStringResource(R.plurals.insight_n_occurrences, r.n, r.n), style = Meraki.type.caption, color = Meraki.colors.ink3)
        r.interval?.let { (lo, hi) -> if (!r.low) Text(stringResource(R.string.insight_interval, (lo * 100).toInt(), (hi * 100).toInt()), style = Meraki.type.caption, color = Meraki.colors.ink3) }
    }
}

@Composable
private fun rateLine(r: Rate): String = when {
    r.n == 0 -> "–"
    r.low -> stringResource(R.string.insight_rate_few, r.k, r.n)
    else -> stringResource(R.string.insight_rate_line, r.percent ?: 0, r.k, r.n)
}

private fun slotsText(slots: List<Slot>): String {
    if (slots.isEmpty()) return "–"
    return slots.groupBy { it.start to it.minutes }.toSortedMap(compareBy({ it.first }, { it.second })).entries.joinToString(" · ") { (iv, l) ->
        l.sortedBy { it.day }.joinToString(", ") { DayOfWeek.of(it.day).getDisplayName(TextStyle.SHORT, PtBr).removeSuffix(".") } + " " + intervalText(TimeInterval(iv.first, iv.second))
    }
}

/** "15:00–16:00": o intervalo exato, com início e término. */
private fun intervalText(iv: TimeInterval): String = iv.start.hhmm() + "–" + iv.end.hhmm()

@Composable
private fun IntervalRow(st: Insights.IntervalStat, compact: Boolean = false) {
    val low = st.rate.low
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row {
            Text(intervalText(st.interval), style = if (compact) Meraki.type.support else Meraki.type.body, color = if (low) Meraki.colors.ink3 else Meraki.colors.ink, modifier = Modifier.weight(1f))
            Text(rateLine(st.rate), style = Meraki.type.support, color = if (low) Meraki.colors.ink3 else Meraki.colors.ink2)
        }
        Bar((st.rate.value ?: 0.0).toFloat(), if (low) Meraki.colors.ink3 else Meraki.colors.brand)
        if (!compact) Text(stringResource(R.string.insight_interval_dates, st.first.short(), st.last.short()), style = Meraki.type.caption, color = Meraki.colors.ink3)
    }
}

private fun areaOf(data: MerakiData, m: Miss): String? =
    m.practiceId?.let { data.practice(it) }?.let(data::areaIdOf) ?: m.taskId?.let { data.task(it) }?.let(data::areaIdOf)

private fun itemName(data: MerakiData, id: String?): String? = data.practice(id)?.title ?: data.task(id)?.title

@Composable
private fun EmptyNote(text: String) {
    Text(text, style = Meraki.type.support, color = Meraki.colors.ink3, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
}

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Meraki.colors.sunken)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Meraki.type.title, color = Meraki.colors.ink)
        Text(label, style = Meraki.type.caption, color = Meraki.colors.ink2, textAlign = TextAlign.Center)
    }
}

/**
 * Barras semanais de feito ÷ devido. A semana em curso aparece só em contorno (ainda não fechou);
 * semana sem nada devido fica como um traço. As linhas tracejadas marcam as mudanças de horário.
 */
@Composable
private fun RateBars(points: List<Insights.WeekPoint>, changes: List<LocalDate>) {
    val dense = points.size > 12
    val line = Meraki.colors.accent
    Row(Modifier.fillMaxWidth().height(if (dense) 96.dp else 112.dp), horizontalArrangement = Arrangement.spacedBy(if (dense) 3.dp else 8.dp), verticalAlignment = Alignment.Bottom) {
        points.forEach { pt ->
            val changed = changes.any { c -> !c.isBefore(pt.weekStart) && !c.isAfter(pt.weekStart.plusDays(6)) }
            val pct = pt.rate?.let { Math.round(it * 100).toInt() }
            Column(
                Modifier.weight(1f).then(if (changed) Modifier.drawBehind { drawLine(line, Offset(0f, 0f), Offset(0f, size.height), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))) } else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!dense) Text(pct?.toString() ?: "–", style = Meraki.type.caption, color = if (pt.open) Meraki.colors.ink3 else Meraki.colors.ink)
                Spacer(Modifier.height(3.dp))
                val h = ((if (dense) 56 else 66) * (pct ?: 0) / 100f).dp.coerceAtLeast(3.dp)
                Box(
                    Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(when { pct == null -> Meraki.colors.line; pt.open -> Meraki.colors.brand.copy(alpha = 0.35f); pt.due < 3 -> Meraki.colors.brand.copy(alpha = 0.6f); else -> Meraki.colors.brand }),
                )
                Spacer(Modifier.height(4.dp))
                WeekLabel(pt.weekStart, show = !dense || points.indexOf(pt) % 4 == points.size % 4)
            }
        }
    }
}

/** Contagem de faltas por semana: barras simples, na cor de aviso do app. */
@Composable
private fun CountBars(points: List<Pair<LocalDate, Int>>) {
    val max = maxOf(1, points.maxOf { it.second })
    Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        points.forEach { (ws, n) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height((44 * n / max.toFloat()).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(if (n == 0) Meraki.colors.line else Missed.copy(alpha = 0.8f)))
                WeekLabel(ws, show = points.size <= 8 || points.indexOf(ws to n) % 2 == 0)
            }
        }
    }
}

/** Data curta de uma semana, numa linha só: nas barras estreitas só algumas aparecem, para não quebrar. */
@Composable
private fun WeekLabel(weekStart: LocalDate, show: Boolean) {
    Text(
        if (show) "${weekStart.dayOfMonth}/${weekStart.monthValue}" else " ",
        style = Meraki.type.caption.copy(fontSize = Meraki.type.caption.fontSize * 0.78f),
        color = Meraki.colors.ink3, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible, textAlign = TextAlign.Center,
    )
}
