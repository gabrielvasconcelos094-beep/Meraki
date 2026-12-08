package app.meraki.ui.schedule

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import app.meraki.core.model.weekdaysSet
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIcons
import app.meraki.designsystem.PixelLabel
import app.meraki.export.WeekPdf
import app.meraki.ui.common.*
import app.meraki.ui.rows.colorOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * O cronograma semanal: o que a pessoa costuma fazer em cada dia, nos seus horários.
 * A prévia é o próprio PDF desenhado; abaixo, as práticas que o compõem, para ajustar.
 */
@Composable
fun ScheduleScreen(
    data: MerakiData,
    today: LocalDate,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onOpenPractice: (String) -> Unit,
    onAddPractice: () -> Unit,
) {
    val ctx = LocalContext.current
    val preview = remember(data, today) { runCatching { WeekPdf.bitmap(ctx, data, today, 1.5f).asImageBitmap() }.getOrNull() }
    val schedule = remember(data) { Schedule.of(data) }
    val practices = data.livePractices.filter { data.isActive(it) }
    val withDays = practices.filter { it.rhythm.kind != RhythmKind.TimesPerWeek }
    val flexible = schedule.flexible

    ScreenColumn {
        TopBar(onBack, stringResource(R.string.action_back))
        ScreenTitle(stringResource(R.string.schedule_title))
        Text(stringResource(R.string.pdf_body), style = Meraki.type.support, color = Meraki.colors.ink2)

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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.pdf_export), onExport, Modifier.weight(1f), icon = PixelIcons.Print)
            PillButton(stringResource(R.string.schedule_add), onAddPractice, Modifier.weight(1f), primary = false, icon = PixelIcons.Add)
        }

        SectionLabel(stringResource(R.string.schedule_fixed), icon = PixelIcons.Timer)
        if (withDays.isEmpty()) {
            EmptyCard(stringResource(R.string.schedule_empty_title), stringResource(R.string.schedule_empty_body))
        } else {
            SurfaceCard {
                withDays.forEachIndexed { i, p ->
                    if (i > 0) Divider()
                    ScheduleRow(p, data, slotsText(p), onOpenPractice)
                }
            }
            Text(stringResource(R.string.schedule_edit_hint), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
        }
        if (flexible.isNotEmpty()) {
            SectionLabel(stringResource(R.string.schedule_flexible), icon = PixelIcons.Flower)
            SurfaceCard {
                flexible.forEachIndexed { i, p ->
                    if (i > 0) Divider()
                    ScheduleRow(p, data, stringResource(R.string.schedule_times_week, p.rhythm.timesPerWeek), onOpenPractice)
                }
            }
        }
    }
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
