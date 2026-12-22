package app.meraki.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Records
import app.meraki.core.model.Schedule
import app.meraki.core.model.TimeBlock
import app.meraki.core.model.Timetable
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.NeutralColor
import app.meraki.designsystem.ProjectPalette
import app.meraki.ui.common.*
import app.meraki.ui.rows.hhmm
import java.time.LocalDate

/** Um bloco mais curto que isto ainda ocupa este espaço, para caber o nome e o dedo. */
private const val MIN_SPAN = 45
private val HOUR = 72.dp

/**
 * O dia em horas (D-065): só o que tem horário, com a duração à vista e uma linha em "agora". Tocar no bloco abre o item;
 * o círculo registra, como na lista. Com o dia virando às 4h, o que é de madrugada fica no fim, que é quando acontece.
 */
@Composable
internal fun TodayTimeline(data: MerakiData, day: LocalDate, today: LocalDate, nowMinute: Int, actions: TodayActions) {
    val turn = data.settings.dayStartHour.coerceIn(0, 6) * 60
    val hoursWidth = 46.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    fun line(minute: Int) = if (minute < turn) minute + 24 * 60 else minute
    val blocks = remember(data, day) { Timetable.day(data, day) }
    val now = if (day == today) line(nowMinute) else null
    if (blocks.isEmpty()) {
        Text(stringResource(R.string.timeline_empty), style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp))
        return
    }
    val start = { b: TimeBlock -> line(b.start) }
    val end = { b: TimeBlock -> maxOf(line(b.start) + b.minutes, line(b.start) + MIN_SPAN) }
    val first = minOf(blocks.minOf(start), now ?: Int.MAX_VALUE) / 60
    val last = maxOf(maxOf(blocks.maxOf(end), now ?: 0).let { (it + 59) / 60 }, first + 3)
    fun y(minute: Int) = HOUR * ((minute - first * 60) / 60f)

    SurfaceCard(padding = PaddingValues(start = 12.dp, end = 10.dp, top = 14.dp, bottom = 10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(HOUR * (last - first) + 8.dp)) {
            val width = maxWidth - hoursWidth
            for (h in first..last) {
                Text(((h % 24) * 60).hhmm(), style = Meraki.type.caption, color = Meraki.colors.ink3, modifier = Modifier.offset(y = y(h * 60) - 8.dp))
                Box(Modifier.offset(x = hoursWidth, y = y(h * 60)).width(width).height(1.dp).background(Meraki.colors.lineInCard))
            }
            Schedule.lanes(blocks, start, end).forEach { (b, lane, n) ->
                val w = width / n
                Block(b, data, day, today, n > 2, actions, Modifier.offset(x = hoursWidth + w * lane + 2.dp, y = y(start(b)) + 1.dp).size(w - 4.dp, HOUR * ((end(b) - start(b)) / 60f) - 2.dp))
            }
            if (now != null) {
                val label = stringResource(R.string.timeline_now, nowMinute.hhmm())
                Row(Modifier.offset(x = hoursWidth - 5.dp, y = y(now) - 5.dp).semantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Meraki.colors.accent))
                    Box(Modifier.width(width).height(2.dp).background(Meraki.colors.accent))
                }
            }
        }
    }
}

@Composable
private fun Block(b: TimeBlock, data: MerakiData, day: LocalDate, today: LocalDate, narrow: Boolean, actions: TodayActions, modifier: Modifier) {
    val color = if (b.colorKey == NeutralColor.key) NeutralColor else ProjectPalette.byKey(b.colorKey)
    val dark = Meraki.colors.isDark
    val bg = if (dark) color.darkSurface else color.tint
    val task = data.task(b.taskId)
    val mark = if (task != null) Records.task(data, task, day) else Records.practice(data, b.practiceId!!, day)
    val time = b.start.hhmm() + "–" + b.end.hhmm()
    val open = { if (b.practiceId != null) actions.openPractice(b.practiceId!!) else actions.openTask(b.taskId!!) }
    Row(
        modifier.pixelPanel(bg, darken(bg, 0.18f), androidx.compose.ui.graphics.Color.Transparent, radius = 10.dp, depth = 0.dp).clip(panelShape(10.dp)).clickable(onClick = open),
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(color.accentColor()))
        Column(Modifier.weight(1f).padding(start = 8.dp, top = 6.dp, end = 2.dp)) {
            Text(if (narrow) b.abbr else b.title, style = Meraki.type.label, color = if (dark) color.tint else color.deep, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(time + if (b.optional) stringResource(R.string.widget_optional).let { " · $it" } else "", style = Meraki.type.caption, color = Meraki.colors.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val label = stringResource(if (task != null) R.string.a11y_mark_task else R.string.a11y_mark_practice, b.title)
        CheckMark(mark, label, { if (task != null) actions.markTask(task.id) else actions.markPractice(b.practiceId!!, day) })
    }
}
