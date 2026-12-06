package app.meraki.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.Constancy
import app.meraki.core.model.MerakiData
import app.meraki.designsystem.Meraki
import app.meraki.ui.common.*
import app.meraki.ui.rows.formatMinutes
import java.time.LocalDate

@Composable
fun JournalScreen(data: MerakiData, today: LocalDate, onOpenEntry: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val weekStart = Constancy.weekStart(today)
    val week = data.liveEntries.filter { !it.day.isBefore(weekStart) && !it.day.isAfter(today) }
    val minutes = week.sumOf { it.minutes ?: 0 }
    val found = remember(data, query) { data.liveEntries.filter { it.matches(query, data) } }
    ScreenColumn {
        ScreenTitle(stringResource(R.string.journal_title))
        val summary = buildList {
            add(pluralStringResource(R.plurals.journal_week_entries, week.size, week.size))
            if (minutes > 0) add(formatMinutes(minutes))
        }.joinToString(" · ")
        Text(summary, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        if (data.liveEntries.isEmpty()) {
            EmptyCard(stringResource(R.string.journal_empty_title), stringResource(R.string.journal_empty_body))
        } else {
            SearchField(query) { query = it }
            if (found.isEmpty()) Text(stringResource(R.string.search_nothing), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            DiaryDays(found.take(if (query.isBlank()) 200 else 1000), data, today, showProject = true, onOpen = onOpenEntry)
        }
    }
}
