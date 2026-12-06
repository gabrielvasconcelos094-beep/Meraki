package app.meraki.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.Entry
import app.meraki.core.model.MerakiData
import app.meraki.designsystem.*
import app.meraki.ui.common.*
import app.meraki.ui.rows.EntryRow
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun norm(s: String) = Normalizer.normalize(s.lowercase(PtBr), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()

private val dateForms = listOf("d/M", "dd/MM", "d/M/yyyy", "dd/MM/yyyy", "d/M/yy", "yyyy-MM-dd", "d 'de' MMMM", "MMMM", "MMMM yyyy", "EEEE")
    .map { DateTimeFormatter.ofPattern(it, PtBr) }

/** Busca no diário: palavras do texto, da descrição ou do projeto, ou uma data ("12/3", "março", "terça"). */
fun Entry.matches(query: String, data: MerakiData): Boolean {
    val q = norm(query)
    if (q.isEmpty()) return true
    val haystack = norm(listOf(text, note, data.project(projectId)?.name.orEmpty()).joinToString(" "))
    if (q.split(Regex("\\s+")).all { it in haystack }) return true
    return dateForms.any { f -> norm(day.format(f)).let { it == q || it.removeSuffix("-feira") == q } }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.Search, Meraki.colors.ink2, size = 20.dp, modifier = Modifier.padding(end = 8.dp))
        Box(Modifier.weight(1f)) { MerakiTextField(value, onChange, stringResource(R.string.search_hint), singleLine = true) }
    }
}

/** Registros agrupados por dia, do mais recente para o mais antigo. */
@Composable
fun DiaryDays(entries: List<Entry>, data: MerakiData, today: LocalDate, showProject: Boolean, onOpen: (String) -> Unit) {
    val byDay = entries.sortedByDescending { it.at }.groupBy { it.day }.toSortedMap(compareByDescending { it })
    byDay.forEach { (day, list) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.Calendar, Meraki.colors.accent, size = 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    ((if (day == today || day == today.minusDays(1)) day.relative(today).replaceFirstChar { it.uppercase() } + " · " + day.dayMonth()
                    else day.weekdayName().replaceFirstChar { it.uppercase() } + ", " + day.dayMonth())).uppercase(PtBr),
                    style = PixelLabel,
                    color = Meraki.colors.ink2,
                )
            }
            SurfaceCard {
                list.forEachIndexed { i, e ->
                    if (i > 0) Divider()
                    EntryRow(e, data, { onOpen(e.id) }, showProject = showProject)
                }
            }
        }
    }
}
