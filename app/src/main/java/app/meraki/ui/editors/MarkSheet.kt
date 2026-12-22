package app.meraki.ui.editors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.*
import app.meraki.ui.common.*
import java.time.LocalDate

/**
 * Registro em três estados, numa folha só: ✓ feito, ✗ não feito, — hoje não. Tocar num estado já
 * registra; a descrição (e, na falta, os marcadores) é opcional e é salva ao fechar.
 */
@Composable
internal fun MarkContent(sheet: Sheet.Mark, data: MerakiData, repo: MerakiRepository, today: LocalDate, onClose: () -> Unit) {
    val practice = data.practice(sheet.practiceId)
    val task = data.task(sheet.taskId)
    if (practice == null && task == null) return
    val day = sheet.day ?: task?.let { Records.dayOf(it, today) } ?: today
    val current = if (practice != null) Records.practice(data, practice.id, day) else Records.task(data, task!!, day)
    val record = remember(sheet) { CurrentRecord.of(data, practice, task, day) }

    var mark by remember(sheet) { mutableStateOf(current) }
    var note by rememberSaveable(sheet) { mutableStateOf(record.note) }
    var minutes by rememberSaveable(sheet) { mutableStateOf(record.minutes) }
    var tags by rememberSaveable(sheet, stateSaver = jsonSaver<List<String>>()) { mutableStateOf(record.tagIds) }
    val future = day.isAfter(today)
    // Semana encerrada fica como ficou (D-032); uma atividade atrasada ainda pode ser feita hoje.
    val frozen = day.isBefore(data.weekStart(today))
    // em pousio não se cobra: não há o que marcar como "não feito" (D-053)
    val resting = if (practice != null) Respites.modeOf(data, practice.id, day) != null else Respites.tasksResting(data, task!!, day)

    fun detail() = MerakiRepository.Detail(note.trim(), minutes, if (mark == Mark.Missed) tags else emptyList())
    fun save(m: Mark?) {
        if (practice != null) repo.markPractice(practice.id, day, m, detail()) else repo.markTask(task!!.id, day, m, detail())
    }
    // Fechar a folha (deslizando ou em "Pronto") guarda a descrição do estado escolhido.
    val latest by rememberUpdatedState({ if (mark != null) save(mark) })
    DisposableEffect(sheet) { onDispose { latest() } }

    val title = practice?.title ?: task!!.title
    val dayText = if (day == today) stringResource(R.string.day_today).lowercase(PtBr) else day.weekdayShort() + ", " + day.dayMonth()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 4.dp)) {
        Text(stringResource(if (practice != null) R.string.mark_kind_practice else R.string.mark_kind_task, dayText).uppercase(PtBr), style = pixelLabel(0.8f), color = Meraki.colors.accent)
        Text(title, style = Meraki.type.title, color = Meraki.colors.ink)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val doneEnabled = !(future && practice != null) && !(frozen && (practice != null || mark == Mark.Done))
        StateButton(Mark.Done, stringResource(R.string.mark_done_label), PixelIcons.Check, mark == Mark.Done, doneEnabled, Modifier.weight(1f)) { mark = Mark.Done; save(Mark.Done) }
        StateButton(Mark.Missed, stringResource(R.string.mark_missed_label), PixelIcons.Close, mark == Mark.Missed, !future && !frozen && !resting, Modifier.weight(1f)) { mark = Mark.Missed; save(Mark.Missed) }
        StateButton(Mark.Neutral, stringResource(R.string.mark_neutral_label), PixelIcons.Dash, mark == Mark.Neutral, !frozen, Modifier.weight(1f)) { mark = Mark.Neutral; save(Mark.Neutral) }
    }
    if (future) Text(stringResource(R.string.mark_future_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
    if (resting) Text(stringResource(R.string.mark_resting_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
    if (frozen) Text(stringResource(if (practice == null && mark != Mark.Done) R.string.mark_frozen_task else R.string.mark_frozen), style = Meraki.type.caption, color = Meraki.colors.ink3)

    when (mark) {
        null -> Text(stringResource(R.string.mark_choose), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        Mark.Done -> {
            // "N× por semana": várias sessões no mesmo dia valem para a meta (D-029).
            if (practice != null && practice.rhythm.kind == RhythmKind.TimesPerWeek && !frozen) {
                val count = data.liveEntries.count { it.practiceId == practice.id && it.countsOn == day }
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(plural(R.plurals.habit_sessions_count, count, count), style = Meraki.type.bodyStrong, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
                    if (count > 1) Chip(stringResource(R.string.habit_sessions_remove), false, { repo.removeSession(practice.id, day) })
                    Chip(stringResource(R.string.habit_sessions_add), false, { repo.addSession(practice.id, day) })
                }
            }
            MerakiTextField(note, { note = it }, stringResource(R.string.mark_done_hint), style = Meraki.type.reading, minLines = 2)
            FieldLabel(stringResource(R.string.field_minutes))
            MinutesPicker(listOf(15, 30, 45, 60, 90, 120), minutes, { minutes = it }, { app.meraki.ui.rows.formatMinutes(it) }, allowClear = true)
        }
        Mark.Missed -> {
            Text(stringResource(R.string.mark_missed_help), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            if (record.auto) Text(stringResource(R.string.mark_auto), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
            MerakiTextField(note, { note = it }, stringResource(R.string.mark_missed_hint), style = Meraki.type.reading, minLines = 2)
            TagPicker(data, repo, tags) { tags = it }
            // Já dá para combinar a reposição aqui mesmo: dia e horário (D-033).
            val miss = data.misses.lastOrNull { m ->
                m.isOpen && (if (practice != null) m.practiceId == practice.id && m.day == day else m.taskId == task!!.id)
            }
            if (miss != null && !frozen) {
                FieldLabel(stringResource(R.string.mark_schedule_title))
                MakeUpScheduler(miss, data, repo, today)
            }
        }
        Mark.Neutral -> {
            val help = when {
                practice == null -> stringResource(R.string.mark_neutral_help_task)
                practice.rhythm.kind == RhythmKind.TimesPerWeek -> stringResource(R.string.mark_neutral_help_flexible, practice.rhythm.timesPerWeek)
                else -> stringResource(R.string.mark_neutral_help_fixed)
            }
            Text(help, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
            MerakiTextField(note, { note = it }, stringResource(R.string.mark_neutral_hint), style = Meraki.type.reading, minLines = 1)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mark != null) PillButton(stringResource(R.string.mark_clear), { mark = null; save(null); onClose() }, primary = false)
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.mark_ready), onClose, icon = PixelIcons.Check)
    }
}

/** O que já estava registrado: para a folha abrir com a descrição e os marcadores de antes. */
private data class CurrentRecord(val note: String, val minutes: Int?, val tagIds: List<String>, val auto: Boolean) {
    companion object {
        fun of(data: MerakiData, practice: Practice?, task: Task?, day: LocalDate): CurrentRecord {
            val entry = when {
                practice != null -> data.liveEntries.lastOrNull { it.practiceId == practice.id && it.countsOn == day }
                else -> data.liveEntries.lastOrNull { it.taskId == task!!.id }
            }
            val miss = data.misses.lastOrNull { m ->
                m.deletedAt == null && m.resolvedOn == null &&
                    (if (practice != null) m.practiceId == practice.id && m.day == day else m.taskId == task!!.id)
            }
            val skip = data.liveSkips.lastOrNull { s -> s.day == day && (if (practice != null) s.practiceId == practice.id else s.taskId == task!!.id) }
            val note = entry?.note ?: miss?.note ?: skip?.note ?: ""
            return CurrentRecord(note, entry?.minutes, miss?.tagIds.orEmpty(), miss?.auto == true)
        }
    }
}

/** Um dos três estados, grande o bastante para o dedo e com cor própria. */
@Composable
private fun StateButton(mark: Mark, label: String, icon: PixelIconData, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = markColor(mark)!!
    val c = Meraki.colors
    val bg = if (selected) color else c.surface
    val fg = if (selected) Color.White else if (enabled) color else c.ink3
    Column(
        modifier
            .heightIn(min = 84.dp)
            .pixelPanel(bg, if (selected) darken(color, 0.25f) else if (enabled) color.copy(alpha = 0.55f) else c.line, if (selected) darken(color, 0.4f) else c.shadow, radius = 18.dp, depth = 3.dp, borderWidth = 1.5.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label; this.selected = selected }
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PixelIcon(icon, fg, size = 24.dp)
        Text(label, style = Meraki.type.label, color = fg, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** Marcadores de obstáculo: escolher os que já existem ou criar um novo ali mesmo. */
@Composable
private fun TagPicker(data: MerakiData, repo: MerakiRepository, selected: List<String>, onChange: (List<String>) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    FieldLabel(stringResource(R.string.tags_title))
    ChipRow {
        data.liveTags.forEach { t ->
            Chip(t.name, t.id in selected, { onChange(if (t.id in selected) selected - t.id else selected + t.id) }, leading = {
                PixelIcon(PixelIcons.Tag, if (t.id in selected) Meraki.colors.onBrand else Meraki.colors.ink2, size = 14.dp)
            })
        }
        Chip(stringResource(R.string.tags_new), adding, { adding = !adding }, leading = {
            PixelIcon(PixelIcons.Add, if (adding) Meraki.colors.onBrand else Meraki.colors.ink2, size = 14.dp)
        })
    }
    if (adding) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MerakiTextField(name, { name = it.take(40) }, stringResource(R.string.tags_new_hint), singleLine = true) }
            PillButton(stringResource(R.string.tags_add), {
                repo.createTag(name)?.let { id -> if (id !in selected) onChange(selected + id) }
                name = ""; adding = false
            }, enabled = name.isNotBlank(), primary = false)
        }
    }
    Text(stringResource(R.string.tags_help), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.padding(start = 4.dp))
}
