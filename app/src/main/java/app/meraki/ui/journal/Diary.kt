package app.meraki.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

/**
 * Busca no diário: palavras do texto, da descrição ou do projeto, ou uma data ("12/3", "março", "terça"). O texto e as
 * datas são preparados uma vez, na primeira busca, e não a cada letra digitada.
 */
class DiarySearch(private val entries: List<Entry>, private val data: MerakiData) {
    private val texts by lazy { entries.map { norm(listOf(it.text, it.note, data.project(it.projectId)?.name.orEmpty()).joinToString(" ")) } }
    private val dates by lazy { entries.map { it.day }.distinct().associateWith { day -> dateForms.map { norm(day.format(it)) }.flatMap { listOf(it, it.removeSuffix("-feira")) }.toSet() } }

    fun find(query: String): List<Entry> {
        val q = norm(query)
        if (q.isEmpty()) return entries
        val words = q.split(Regex("\\s+"))
        return entries.filterIndexed { i, e -> words.all { it in texts[i] } || q in dates.getValue(e.day) }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.Search, Meraki.colors.ink2, size = 20.dp, modifier = Modifier.padding(end = 8.dp))
        Box(Modifier.weight(1f)) { MerakiTextField(value, onChange, stringResource(R.string.search_hint), singleLine = true) }
    }
}

/** Registros agrupados por dia, do mais recente para o mais antigo. */
fun List<Entry>.byDay(): List<Pair<LocalDate, List<Entry>>> =
    sortedByDescending { it.at }.groupBy { it.day }.toList().sortedByDescending { it.first }

/** O diário dentro de outra tela: os dias mais recentes e um botão, com a contagem, para os anteriores. */
@Composable
fun DiaryDays(entries: List<Entry>, data: MerakiData, today: LocalDate, showProject: Boolean, onOpen: (String) -> Unit) {
    val days = remember(entries) { entries.byDay() }
    var shown by rememberSaveable { mutableIntStateOf(PAGE_DAYS) }
    days.take(shown).forEach { (day, list) -> DiaryDay(day, list, data, today, showProject, onOpen) }
    if (days.size > shown) {
        val left = days.drop(shown).sumOf { it.second.size }
        PillButton(plural(R.plurals.diary_older, left, left), { shown += PAGE_DAYS }, primary = false)
    }
}

private const val PAGE_DAYS = 20

@Composable
fun DiaryDay(day: LocalDate, list: List<Entry>, data: MerakiData, today: LocalDate, showProject: Boolean, onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.Calendar, Meraki.colors.accent, size = 16.dp)
            Spacer(Modifier.width(8.dp))
            val year = if (day.year == today.year) "" else " " + stringResource(R.string.diary_year, day.year)
            Text(
                ((if (day == today || day == today.minusDays(1)) day.relative(today).replaceFirstChar { it.uppercase() } + " · " + day.dayMonth()
                else day.weekdayName().replaceFirstChar { it.uppercase() } + ", " + day.dayMonth()) + year).uppercase(PtBr),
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
