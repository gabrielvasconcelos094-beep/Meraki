package app.meraki.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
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
    val weekStart = data.weekStart(today)
    val week = data.liveEntries.filter { !it.day.isBefore(weekStart) && !it.day.isAfter(today) }
    val minutes = week.sumOf { it.minutes ?: 0 }
    val search = remember(data) { DiarySearch(data.liveEntries, data) }
    val days = remember(search, query) { search.find(query).byDay() }
    // só os dias à vista são montados: anos de registros aparecem inteiros, sem corte
    ScreenList {
        item {
            ScreenTitle(stringResource(R.string.journal_title))
        }
        item {
            val summary = buildList {
                add(plural(R.plurals.journal_week_entries, week.size, week.size))
                if (minutes > 0) add(formatMinutes(minutes))
            }.joinToString(" · ")
            Text(summary, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        }
        if (data.liveEntries.isEmpty()) {
            item { EmptyCard(stringResource(R.string.journal_empty_title), stringResource(R.string.journal_empty_body)) }
            return@ScreenList
        }
        item(key = "busca") { SearchField(query) { query = it } }
        if (days.isEmpty()) item { Text(stringResource(R.string.search_nothing), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp)) }
        items(days, key = { it.first.toString() }) { (day, list) -> DiaryDay(day, list, data, today, showProject = true, onOpen = onOpenEntry) }
    }
}
