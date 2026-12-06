package app.meraki.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.Constancy
import app.meraki.core.model.MerakiData
import app.meraki.designsystem.*
import androidx.compose.ui.Alignment
import app.meraki.designsystem.Spacing
import app.meraki.ui.common.*
import app.meraki.ui.rows.EntryRow
import app.meraki.ui.rows.formatMinutes
import java.time.LocalDate

@Composable
fun JournalScreen(data: MerakiData, today: LocalDate, onOpenEntry: (String) -> Unit) {
    val byDay = remember(data) { data.liveEntries.sortedByDescending { it.at }.groupBy { it.day }.toSortedMap(compareByDescending { it }) }
    val weekStart = Constancy.weekStart(today)
    val week = data.liveEntries.filter { !it.day.isBefore(weekStart) && !it.day.isAfter(today) }
    val minutes = week.sumOf { it.minutes ?: 0 }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ScreenTitle(stringResource(R.string.journal_title))
                val summary = buildList {
                    add(pluralStringResource(R.plurals.journal_week_entries, week.size, week.size))
                    if (minutes > 0) add(formatMinutes(minutes))
                }.joinToString(" · ")
                Text(summary, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (byDay.isEmpty()) {
            item { EmptyCard(stringResource(R.string.journal_empty_title), stringResource(R.string.journal_empty_body)) }
        }
        byDay.forEach { (day, entries) ->
            item(key = day.toString()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.Calendar, Meraki.colors.accent, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        (if (day == today || day == today.minusDays(1)) day.relative(today).replaceFirstChar { it.uppercase() } + " · " + day.dayMonth()
                        else day.weekdayName().replaceFirstChar { it.uppercase() } + ", " + day.dayMonth()).uppercase(PtBr),
                        style = PixelLabel,
                        color = Meraki.colors.ink2,
                    )
                    }
                    SurfaceCard {
                        entries.forEachIndexed { i, e ->
                            if (i > 0) Divider()
                            EntryRow(e, data, { onOpenEntry(e.id) })
                        }
                    }
                }
            }
        }
    }
}
