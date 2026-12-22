package app.meraki.ui.schedule

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.Abbr
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Practice
import app.meraki.core.model.RhythmKind
import app.meraki.core.model.Schedule
import app.meraki.core.model.ScheduleEdit
import app.meraki.core.model.weekdaysSet
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIcons
import app.meraki.designsystem.PixelLabel
import app.meraki.designsystem.Spacing
import app.meraki.export.WeekPdf
import app.meraki.ui.editors.TimeDialog
import app.meraki.ui.editors.TimeRangeChips
import app.meraki.ui.common.*
import app.meraki.ui.rows.colorOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/** A última mudança feita na grade, para desfazer: como a prática estava antes. */
private data class Undo(val before: Practice, val now: SessionRef)

/**
 * O cronograma semanal: o que a pessoa costuma fazer em cada dia, nos seus horários. Duas vistas da
 * mesma coisa: a grade em que se arrasta (D-059) e a folha como sai impressa.
 */
@Composable
fun ScheduleScreen(
    data: MerakiData,
    today: LocalDate,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onOpenPractice: (String) -> Unit,
    onAddPractice: () -> Unit,
    onEdit: (id: String, change: (Practice) -> Practice?) -> Unit,
) {
    val ctx = LocalContext.current
    val schedule = remember(data) { Schedule.of(data) }
    val practices = data.livePractices.filter { data.isActive(it) }
    val withDays = practices.filter { it.rhythm.kind != RhythmKind.TimesPerWeek }
    val flexible = schedule.flexible
    val scroll = rememberScrollState()
    var printed by rememberSaveable { mutableStateOf(false) }
    var night by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<SessionRef?>(null) }
    var undo by remember { mutableStateOf<Undo?>(null) }
    var refused by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val notice = refused?.let { (title, day) -> stringResource(R.string.schedule_refused, title, weekdayFull(day)) }
    var dragging by remember { mutableStateOf(false) }
    // no formulário a prática pode mudar de outro jeito: desfazer depois disso apagaria o que se escreveu lá
    val open: (String) -> Unit = { undo = null; onOpenPractice(it) }

    /** Grava uma vez só, sobre a prática como ela está agora, e guarda como era para desfazer. */
    fun edit(id: String, now: SessionRef, change: (Practice) -> Practice?) {
        val before = data.practice(id) ?: return
        selected = now
        refused = null
        val after = change(before)
        if (after == null || after == before) return
        undo = Undo(before, now)
        onEdit(id, change)
    }

    BackHandler(enabled = selected != null) { selected = null }

    Box(Modifier.fillMaxSize()) {
        ScreenColumn(bottomSpace = if (selected != null && !printed) PANEL_SPACE else 48.dp, scroll = scroll) {
            TopBar(onBack, stringResource(R.string.action_back))
            ScreenTitle(stringResource(R.string.schedule_title))
            WrapChips {
                Chip(stringResource(R.string.schedule_view_adjust), !printed, { printed = false })
                Chip(stringResource(R.string.schedule_view_printed), printed, { printed = true; selected = null })
            }

            if (printed) {
                Text(stringResource(R.string.pdf_body), style = Meraki.type.support, color = Meraki.colors.ink2)
                val preview = remember(data, today) { runCatching { WeekPdf.bitmap(ctx, data, today, 1.5f).asImageBitmap() }.getOrNull() }
                if (preview != null) {
                    Image(
                        preview,
                        contentDescription = stringResource(R.string.schedule_preview),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(WeekPdf.W / WeekPdf.H)
                            .pixelPanel(Meraki.colors.surface, if (Meraki.isPixel) Meraki.colors.ink else Meraki.colors.line, Meraki.colors.shadow, radius = 6.dp, depth = 4.dp, borderWidth = 2.dp)
                            .padding(2.dp),
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.Medium,
                    )
                }
            } else if (withDays.isEmpty()) {
                EmptyCard(stringResource(R.string.schedule_empty_title), stringResource(R.string.schedule_empty_body))
            } else {
                Text(stringResource(R.string.schedule_drag_help), style = Meraki.type.support, color = Meraki.colors.ink2)
                if (schedule.untimed.isNotEmpty()) Text(stringResource(R.string.schedule_untimed_help), style = Meraki.type.support, color = Meraki.colors.ink2)
                if (night || schedule.blocks.none { it.start < 60 }) {
                    TextLink(stringResource(if (night) R.string.schedule_night_hide else R.string.schedule_night_show)) { night = !night }
                }
                ScheduleGrid(
                    data, schedule, night, scroll, selected,
                    onSelect = { selected = it; refused = null },
                    onEdit = { from, to, change -> edit(from.practiceId, to, change) },
                    onDragging = { dragging = it },
                    onRefused = { p, day -> selected = null; refused = p.title to day },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.pdf_export), onExport, Modifier.weight(1f), icon = PixelIcons.Print)
                PillButton(stringResource(R.string.schedule_add), onAddPractice, Modifier.weight(1f), primary = false, icon = PixelIcons.Add)
            }

            if (withDays.isNotEmpty()) {
                SectionLabel(stringResource(R.string.schedule_fixed), icon = PixelIcons.Timer)
                SurfaceCard {
                    withDays.forEachIndexed { i, p ->
                        if (i > 0) Divider()
                        ScheduleRow(p, data, slotsText(p), open)
                    }
                }
                Text(stringResource(R.string.schedule_edit_hint), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
            }
            if (flexible.isNotEmpty()) {
                SectionLabel(stringResource(R.string.schedule_flexible), icon = PixelIcons.Flower)
                SurfaceCard {
                    flexible.forEachIndexed { i, p ->
                        if (i > 0) Divider()
                        ScheduleRow(p, data, stringResource(R.string.schedule_times_week, p.rhythm.timesPerWeek), open)
                    }
                }
                Text(stringResource(R.string.schedule_flexible_help), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
            }
        }

        val ref = selected
        val practice = ref?.let { data.practice(it.practiceId) }?.takeIf { p -> ref.day in p.rhythm.weekdaysSet() }
        if (!printed && !dragging && (practice != null || notice != null)) {
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(Spacing.screen).fillMaxWidth().panel(radius = 20.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                notice?.let { Text(it, style = Meraki.type.support, color = Meraki.colors.ink) }
                if (practice != null) SessionPanel(
                    practice, ref, data,
                    canUndo = undo?.now == ref,
                    onTime = { s, m -> edit(practice.id, ref) { ScheduleEdit.setTime(it, ref.day, s, m) } },
                    onFirstTime = { s -> edit(practice.id, ref) { ScheduleEdit.move(it, ref.day, ref.day, s) } },
                    onAllDays = { edit(practice.id, ref) { ScheduleEdit.useOnAllDays(it, ref.day) } },
                    onUndo = {
                        undo?.let { u -> onEdit(u.before.id) { it.copy(rhythm = u.before.rhythm, slots = u.before.slots, remindBefore = u.before.remindBefore) } }
                        undo = null
                        selected = null
                    },
                    onOpen = { open(practice.id) },
                    onClose = { selected = null; refused = null },
                ) else PillButton(stringResource(R.string.action_ok), { refused = null }, primary = false)
            }
        }
    }
}

/** O bloco escolhido: a hora exata, os outros dias e desfazer. É também o caminho de quem não arrasta. */
@Composable
private fun SessionPanel(
    p: Practice, ref: SessionRef, data: MerakiData, canUndo: Boolean,
    onTime: (Int, Int) -> Unit, onFirstTime: (Int) -> Unit, onAllDays: () -> Unit, onUndo: () -> Unit, onOpen: () -> Unit, onClose: () -> Unit,
) {
    val slot = p.slots.firstOrNull { it.day == ref.day }
    var picking by remember(ref) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        ColorSwatch(data.colorOf(p), 12.dp)
        Spacer(Modifier.width(8.dp))
        Text(p.title + " · " + weekdayFull(ref.day), style = Meraki.type.bodyStrong, color = Meraki.colors.ink, maxLines = 2, modifier = Modifier.weight(1f))
        IconTile(PixelIcons.Close, stringResource(R.string.action_close), onClose, size = 40.dp, tint = Meraki.colors.ink2)
    }
    if (slot != null) TimeRangeChips(slot.start, slot.minutes, onTime)
    else Chip(stringResource(R.string.time_pick), false, { picking = true })
    WrapChips {
        if (canUndo) Chip(stringResource(R.string.action_undo), false, onUndo, level = 1)
        if (ScheduleEdit.differsOnOtherDays(p, ref.day)) Chip(stringResource(R.string.schedule_all_days), false, onAllDays, level = 1)
        Chip(stringResource(R.string.schedule_open_practice), false, onOpen, level = 1)
    }
    if (picking) TimeDialog(9 * 60, { onFirstTime(it); picking = false }, { picking = false })
}

@Composable
private fun ScheduleRow(p: Practice, data: MerakiData, detail: String, onOpen: (String) -> Unit) {
    val color = data.colorOf(p)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(p.id) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(52.dp).pixelPanel(color.tint, color.accent, androidx.compose.ui.graphics.Color.Transparent, radius = 6.dp, depth = 0.dp).padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) { Text(Abbr.of(data, p), style = PixelLabel, color = color.deep) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            Text(detail, style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
}

/** "seg, qua 07:00–08:00 · sex sem hora", agrupando dias com o mesmo horário. */
@Composable
private fun slotsText(p: Practice): String {
    val noTime = stringResource(R.string.pdf_no_time)
    val days = p.rhythm.weekdaysSet().sorted()
    val groups = days.groupBy { d -> p.slots.firstOrNull { it.day == d }?.let { it.start to it.minutes } }
    return groups.entries.sortedBy { it.value.first() }.joinToString(" · ") { (slot, ds) ->
        val names = ds.joinToString(", ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, PtBr).removeSuffix(".") }
        if (slot == null) "$names $noTime" else {
            val (start, minutes) = slot
            val end = start + minutes
            "$names %02d:%02d–%02d:%02d".format(start / 60, start % 60, (end / 60) % 24, end % 60)
        }
    }
}
