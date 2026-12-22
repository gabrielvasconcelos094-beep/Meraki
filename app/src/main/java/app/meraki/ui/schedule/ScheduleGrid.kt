package app.meraki.ui.schedule

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Practice
import app.meraki.core.model.RhythmKind
import app.meraki.core.model.Schedule
import app.meraki.core.model.ScheduleEdit
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MarkColors
import app.meraki.designsystem.ProjectColor
import app.meraki.designsystem.pixelLabel
import app.meraki.ui.common.*
import app.meraki.ui.rows.colorOf
import app.meraki.ui.rows.hhmm
import java.time.LocalDate
import kotlin.math.abs

/** A altura que o painel do bloco escolhido ocupa embaixo da tela. */
internal val PANEL_SPACE = 270.dp

/** Uma sessão do cronograma: a prática e o dia da semana (1 = segunda … 7 = domingo). */
data class SessionRef(val practiceId: String, val day: Int)

/** As medidas da grade em pixels: é por elas que o dedo vira dia e hora. */
private data class Metrics(val left: Float, val colW: Float, val stripTop: Float, val stripRow: Float, val gridTop: Float, val hourH: Float, val firstHour: Int, val lastHour: Int, val firstDay: Int) {
    val right: Float get() = left + 7 * colW
    fun column(day: Int): Int = (day - firstDay + 7) % 7
    fun x(day: Int): Float = left + column(day) * colW
    fun y(minute: Int): Float = gridTop + (minute - firstHour * 60) / 60f * hourH
    fun minute(y: Float): Float = firstHour * 60 + (y - gridTop) / hourH * 60f
    fun day(x: Float): Int = (firstDay - 1 + ((x - left) / colW).toInt().coerceIn(0, 6)) % 7 + 1
}

private enum class Act { Move, Resize }

/** Um arraste em curso. [grab] é a distância, em minutos, entre o dedo e o que ele segura (início ou término). */
private data class Drag(val ref: SessionRef, val act: Act, val grab: Float, val finger: Offset, val day: Int, val start: Int, val minutes: Int, val from: Int = start, val moved: Boolean = false, val fromStrip: Boolean = false, val onGrid: Boolean = true)

/** O que está desenhado e pode ser tocado. */
private data class Piece(val ref: SessionRef, val rect: Rect, val start: Int?, val minutes: Int, val abbr: String, val title: String) {
    /** O que atravessa a meia-noite termina fora da grade: esse término se muda no relógio. */
    val hasHandle: Boolean get() = start != null && start + minutes <= 24 * 60
}

/**
 * O cronograma como um planner: segurar e arrastar um bloco muda a hora (de 15 em 15 min) ou o dia;
 * tocar o seleciona, e a alça embaixo do selecionado muda o término (D-059). O gesto fica na grade
 * inteira, não em cada bloco: um bloco que anda debaixo do dedo faria as próprias coordenadas tremerem.
 */
@Composable
fun ScheduleGrid(
    data: MerakiData,
    schedule: Schedule,
    showNight: Boolean,
    scroll: ScrollState,
    selected: SessionRef?,
    onSelect: (SessionRef?) -> Unit,
    onEdit: (SessionRef, SessionRef, (Practice) -> Practice?) -> Unit,
    onRefused: (Practice, Int) -> Unit,
    onDragging: (Boolean) -> Unit,
) {
    val blocks = schedule.blocks
    val firstHour = if (showNight) 0 else (blocks.minOfOrNull { it.start / 60 } ?: 6).coerceAtMost(6)
    val lastHour = 24
    val firstDay = data.settings.weekStartsOn
    val untimed = remember(schedule) { schedule.untimed.groupBy { it.weekday } }
    val rows = untimed.values.maxOfOrNull { it.size } ?: 0
    val headH = 34.dp; val rowH = 28.dp; val hourH = 48.dp; val hoursW = 30.dp
    val stripH = if (rows == 0) 0.dp else rowH * rows + 8.dp
    val gridTop = headH + stripH
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val c = Meraki.colors
    val radius = if (Meraki.isPixel) 4.dp else 8.dp

    BoxWithConstraints(Modifier.fillMaxWidth().height(gridTop + hourH * (lastHour - firstHour) + 6.dp)) {
        val colW = (maxWidth - hoursW) / 7
        val m = with(density) { Metrics(hoursW.toPx(), colW.toPx(), headH.toPx() + 4.dp.toPx(), rowH.toPx(), gridTop.toPx(), hourH.toPx(), firstHour, lastHour, firstDay) }
        val minH = with(density) { 20.dp.toPx() }
        val gap = with(density) { 2.dp.toPx() }
        val pieces = remember(schedule, m) {
            blocks.groupBy { it.weekday }.values.flatMap { day ->
                Schedule.lanes(day).map { (b, lane, n) ->
                    val w = (m.colW - 2 * gap) / n
                    val left = m.x(b.weekday) + gap + lane * w
                    // o que passa da meia-noite termina na borda da grade
                    val top = m.y(b.start) + gap / 2
                    val bottom = maxOf(m.y(minOf(b.end, 24 * 60)) - gap / 2, top + minH)
                    Piece(SessionRef(b.practiceId, b.weekday), Rect(left, top, left + w - gap / 2, bottom), b.start, b.minutes, b.abbr, b.title)
                }
            } + untimed.values.flatMap { day ->
                day.mapIndexed { i, item ->
                    val left = m.x(item.weekday) + gap
                    val top = m.stripTop + i * m.stripRow
                    val p = data.practice(item.practiceId)
                    Piece(SessionRef(item.practiceId, item.weekday), Rect(left, top, left + m.colW - 2 * gap, top + m.stripRow - 2 * gap), null, p?.let(ScheduleEdit::defaultMinutes) ?: 60, item.abbr, item.title)
                }
            }
        }

        var drag by remember { mutableStateOf<Drag?>(null) }
        var gridY by remember { mutableFloatStateOf(0f) }
        val currentPieces by rememberUpdatedState(pieces)
        val metrics by rememberUpdatedState(m)
        val currentData by rememberUpdatedState(data)
        val currentSelected by rememberUpdatedState(selected)
        val select by rememberUpdatedState(onSelect)
        val edit by rememberUpdatedState(onEdit)
        val refused by rememberUpdatedState(onRefused)
        val slack = with(density) { 12.dp.toPx() }
        val handleReach = with(density) { 24.dp.toPx() }
        val slop = with(density) { 6.dp.toPx() }

        /** Recalcula dia e hora para o dedo em [finger]; serve ao movimento e à rolagem com o dedo parado. */
        fun follow(d: Drag, finger: Offset): Drag {
            val g = metrics
            val target = ScheduleEdit.snap((g.minute(finger.y) - d.grab).toInt())
            if (d.act == Act.Resize) return d.copy(finger = finger, moved = true, minutes = (target.coerceAtMost(24 * 60) - d.start).coerceAtLeast(ScheduleEdit.STEP))
            // o dia só troca quando o dedo entra de fato na outra coluna: subir e descer não escorrega para o lado
            val x = g.x(d.day)
            val day = if (finger.x < x - slack || finger.x > x + g.colW + slack) g.day(finger.x) else d.day
            val daily = currentData.practice(d.ref.practiceId)?.rhythm?.kind == RhythmKind.Daily
            // de lado, sem subir nem descer, a hora fica como estava (06:40 não vira 06:45)
            val sideways = !d.fromStrip && abs(g.minute(finger.y) - d.grab - d.from) < ScheduleEdit.STEP / 2f
            return d.copy(
                finger = finger, moved = true, day = if (daily) d.ref.day else day,
                start = if (sideways) d.from else target.coerceIn(g.firstHour * 60, 24 * 60 - ScheduleEdit.STEP),
                onGrid = !d.fromStrip || finger.y >= g.gridTop,
            )
        }

        fun move(finger: Offset) {
            val d = drag ?: return
            val next = follow(d, finger)
            if (next.day != d.day || next.start != d.start || next.minutes != d.minutes) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            drag = next
        }

        fun drop() {
            val d = drag ?: return
            drag = null
            val p = currentData.practice(d.ref.practiceId) ?: return
            if (!d.moved || !d.onGrid) { select(d.ref); return }
            if (d.act == Act.Resize) { edit(d.ref, d.ref) { ScheduleEdit.resize(it, d.ref.day, d.start + d.minutes) }; return }
            if (!ScheduleEdit.canMove(p, d.ref.day, d.day)) { refused(p, d.day); return }
            edit(d.ref, SessionRef(d.ref.practiceId, d.day)) { ScheduleEdit.move(it, d.ref.day, d.day, d.start) }
        }

        val dragging by remember { derivedStateOf { drag?.moved == true } }
        LaunchedEffect(dragging) { onDragging(dragging) }

        // Perto das bordas da tela, a grade rola sozinha enquanto o dedo segura o bloco.
        val screenH = LocalWindowInfo.current.containerSize.height
        val edge = with(density) { 96.dp.toPx() }
        val pull by remember(screenH) {
            derivedStateOf {
                val d = drag
                if (d == null || !d.moved) 0
                else { val y = gridY + d.finger.y; if (y < edge) -1 else if (y > screenH - edge) 1 else 0 }
            }
        }
        LaunchedEffect(pull) {
            if (pull == 0) return@LaunchedEffect
            val step = with(density) { 7.dp.toPx() } * pull
            while (true) {
                withFrameNanos { }
                val went = scroll.dispatchRawDelta(step)
                if (went == 0f) break
                drag?.let { move(it.finger.copy(y = it.finger.y + went)) }
            }
        }

        // O painel do bloco escolhido abre embaixo: a grade sobe o que for preciso para o bloco não ficar atrás dele.
        val chosen = pieces.firstOrNull { it.ref == selected }
        LaunchedEffect(selected, chosen?.rect?.bottom) {
            val piece = chosen ?: return@LaunchedEffect
            val hidden = gridY + piece.rect.bottom - (screenH - with(density) { PANEL_SPACE.toPx() })
            if (hidden > 0) scroll.animateScrollBy(hidden)
        }

        // fundo: dias, faixa sem hora e linhas das horas
        val weekendTint = c.sunken.copy(alpha = 0.45f); val lineColor = c.ink.copy(alpha = 0.11f)
        val cardR = with(density) { 14.dp.toPx() }
        Canvas(Modifier.matchParentSize()) {
            drawRoundRect(c.surface, Offset(m.left, 0f), Size(m.right - m.left, size.height), CornerRadius(cardR))
            for (i in 0..6) {
                val day = (firstDay - 1 + i) % 7 + 1
                val x = m.left + i * m.colW
                if (day >= 6) drawRect(weekendTint, Offset(x, m.gridTop), Size(m.colW, m.y(24 * 60) - m.gridTop))
                if (i > 0) drawLine(lineColor, Offset(x, m.stripTop), Offset(x, m.y(24 * 60)), 1f)
            }
            for (h in firstHour..lastHour) drawLine(lineColor, Offset(m.left, m.y(h * 60)), Offset(m.right, m.y(h * 60)), 1f)
            drawRoundRect(c.line, Offset(m.left, 0f), Size(m.right - m.left, size.height), CornerRadius(cardR), style = Stroke(1.dp.toPx()))
        }
        val label = Meraki.type.caption.copy(fontSize = 11.sp, lineHeight = 13.sp)
        for (h in firstHour until lastHour) {
            Text("${h}h", style = label, color = c.ink3, textAlign = TextAlign.End, modifier = Modifier.offset(y = gridTop + hourH * (h - firstHour) - (if (h == firstHour) 0.dp else 6.dp)).width(hoursW - 5.dp))
        }
        if (rows > 0) Text(stringResource(R.string.pdf_no_time), style = label.copy(fontSize = 10.sp, lineHeight = 11.sp), color = c.ink3, textAlign = TextAlign.End, modifier = Modifier.offset(y = headH + 4.dp).width(hoursW - 5.dp))

        // blocos
        pieces.forEach { piece ->
            key(piece.ref) {
                val p = data.practice(piece.ref.practiceId)
                if (p != null) {
                    val lifted = drag?.let { it.ref == piece.ref && it.moved } == true
                    val isSel = selected == piece.ref
                    val say = stringResource(R.string.schedule_block_a11y, piece.title, weekdayFull(piece.ref.day), piece.start?.let { range(it, piece.minutes) } ?: stringResource(R.string.pdf_no_time))
                    BlockFace(
                        data.colorOf(p), piece.abbr, piece.start, piece.minutes, radius, isSel && drag == null,
                        Modifier.place(piece.rect, density.density).alpha(if (lifted) 0.3f else 1f).semantics {
                            contentDescription = say; role = Role.Button; this.selected = isSel
                            onClick { select(piece.ref); true }
                        },
                    )
                }
            }
        }
        // alça do término, no bloco selecionado
        val handleOf = pieces.firstOrNull { it.ref == selected && it.hasHandle }?.takeIf { drag == null }
        if (handleOf != null) {
            Box(
                Modifier.offset(x = with(density) { handleOf.rect.center.x.toDp() } - 15.dp, y = with(density) { handleOf.rect.bottom.toDp() } - 5.dp)
                    .size(30.dp, 11.dp).clip(RoundedCornerShape(6.dp)).background(c.surface).padding(1.5.dp).clip(RoundedCornerShape(6.dp)).background(c.brand),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(12.dp, 2.dp).background(c.onBrand)) }
        }

        // o bloco na mão, com a hora que ele vai ter
        drag?.takeIf { it.moved }?.let { d ->
            val p = data.practice(d.ref.practiceId)
            val piece = pieces.firstOrNull { it.ref == d.ref }
            if (p != null && piece != null) {
                val ok = d.act == Act.Resize || ScheduleEdit.canMove(p, d.ref.day, d.day)
                val top = m.y(d.start)
                if (d.onGrid) {
                    val rect = Rect(m.x(d.day) + gap, top, m.x(d.day) + m.colW - gap, maxOf(m.y(minOf(d.start + d.minutes, 24 * 60)), top + minH))
                    BlockFace(data.colorOf(p), piece.abbr, d.start, d.minutes, radius, true, Modifier.place(rect, density.density).alpha(if (ok) 1f else 0.55f), refused = !ok)
                }
                val labelW = 156.dp
                val x = with(density) { (m.x(d.day) + m.colW / 2).toDp() } - labelW / 2
                val y = with(density) { (if (d.onGrid) top else d.finger.y).toDp() } - 40.dp
                Box(Modifier.offset(x.coerceIn(0.dp, this@BoxWithConstraints.maxWidth - labelW), y.coerceAtLeast(0.dp)).width(labelW), contentAlignment = Alignment.Center) {
                    val text = when {
                        !d.onGrid -> stringResource(R.string.schedule_drop_hint)
                        ok -> shortDay(d.day) + " " + range(d.start, d.minutes)
                        else -> stringResource(R.string.schedule_day_taken, shortDay(d.day))
                    }
                    Text(
                        text, style = Meraki.type.label, color = c.ground, textAlign = TextAlign.Center, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(if (Meraki.isPixel) 6.dp else 14.dp)).background(if (ok) c.ink else MarkColors.Missed).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Os dias acompanham a rolagem, presos no alto da tela: lá embaixo ainda se sabe em que coluna se está.
        val inset = WindowInsets.statusBars.getTop(density)
        val sticks by remember(inset) { derivedStateOf { gridY < inset } }
        Row(
            Modifier
                .offset { IntOffset(hoursW.roundToPx(), (inset - gridY).coerceIn(0f, m.y(24 * 60) - headH.toPx()).toInt()) }
                .size(colW * 7, headH)
                .then(if (sticks) Modifier.background(c.surface).drawBehind { drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0..6) {
                val day = (firstDay - 1 + i) % 7 + 1
                Text(shortDay(day).uppercase(PtBr), style = pixelLabel(0.8f), color = if (drag?.day == day && drag?.moved == true) c.brand else c.ink2, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }

        // O gesto, por cima de tudo. Rolar a tela continua sendo só deslizar o dedo.
        Box(
            Modifier.matchParentSize().testTag("schedule-grid").onGloballyPositioned { gridY = it.positionInRoot().y }.pointerInput(Unit) {
                fun hit(at: Offset): Piece? = currentPieces.filter { it.rect.inflate(4.dp.toPx()).contains(at) }.minByOrNull { abs(it.rect.center.x - at.x) + abs(it.rect.center.y - at.y) }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val at = down.position
                    // a alça alcança um pouco além do que se vê, mas nunca toma o toque de um bloco vizinho
                    val held = currentPieces.firstOrNull { it.ref == currentSelected && it.hasHandle }?.takeIf { s ->
                        val near = abs(at.x - s.rect.center.x) < maxOf(s.rect.width / 2, handleReach) && at.y > s.rect.bottom - handleReach / 3 && at.y < s.rect.bottom + handleReach
                        val onHandle = abs(at.x - s.rect.center.x) < 15.dp.toPx() && abs(at.y - s.rect.bottom) < 8.dp.toPx()
                        onHandle || near && currentPieces.none { it.ref != s.ref && it.rect.contains(at) }
                    }
                    val from: Offset
                    if (held != null) {
                        down.consume()
                        from = at
                        drag = Drag(held.ref, Act.Resize, metrics.minute(at.y) - (held.start!! + held.minutes), at, held.ref.day, held.start, held.minutes)
                    } else {
                        val long = awaitLongPressOrCancellation(down.id)
                        if (long == null) {
                            // soltou rápido e sem sair do lugar: é um toque
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up != null && up.changedToUpIgnoreConsumed() && !up.isConsumed && (up.position - at).getDistance() < viewConfiguration.touchSlop) select(hit(at)?.ref)
                            return@awaitEachGesture
                        }
                        val piece = hit(long.position) ?: return@awaitEachGesture
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        from = long.position
                        val grab = piece.start?.let { metrics.minute(from.y) - it } ?: (piece.minutes / 2f).coerceAtMost(30f)
                        drag = Drag(piece.ref, Act.Move, grab, from, piece.ref.day, piece.start ?: 0, piece.minutes, fromStrip = piece.start == null)
                    }
                    try {
                        val finished = drag(down.id) { change ->
                            change.consume()
                            // segurar sem mover não muda nada, nem arredonda a hora
                            if (drag?.moved == true || (change.position - from).getDistance() > slop) move(change.position)
                        }
                        if (finished) { currentEvent.changes.forEach { it.consume() }; drop() }
                    } finally {
                        drag = null
                    }
                }
            },
        )
    }
}

/** O bloco: a cor da área, a abreviação e, se couber, as horas. */
@Composable
private fun BlockFace(color: ProjectColor, abbr: String, start: Int?, minutes: Int, radius: Dp, strong: Boolean, modifier: Modifier, refused: Boolean = false) {
    val dark = Meraki.colors.isDark
    val fill = if (dark) color.darkSurface else color.tint
    val ink = if (dark) color.tint else color.deep
    val edge = if (refused) MarkColors.Missed else color.accent
    BoxWithConstraints(
        modifier.drawBehind {
            val r = CornerRadius(radius.toPx())
            drawRoundRect(fill, cornerRadius = r)
            drawRoundRect(edge, size = Size(4.dp.toPx(), size.height), cornerRadius = CornerRadius(2.dp.toPx()))
            drawRoundRect(edge, cornerRadius = r, style = Stroke((if (strong) 2.5.dp else 1.2.dp).toPx()))
        }.padding(start = 5.dp, end = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        // três linhas quando a altura deixa: a abreviação, o começo e o fim
        val roomy = start != null && maxHeight >= 44.dp && maxWidth >= 32.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(abbr, style = Meraki.type.label.copy(fontSize = 11.sp, lineHeight = 13.sp), color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
            if (roomy) {
                val small = Meraki.type.caption.copy(fontSize = 9.5.sp, lineHeight = 11.sp)
                Text(start!!.hhmm(), style = small, color = ink, maxLines = 1, softWrap = false)
                Text((start + minutes).hhmm(), style = small, color = ink, maxLines = 1, softWrap = false)
            }
        }
    }
}

private fun Modifier.place(r: Rect, density: Float): Modifier = offset((r.left / density).dp, (r.top / density).dp).size((r.width / density).dp, (r.height / density).dp)

internal fun range(start: Int, minutes: Int): String = start.hhmm() + "–" + (start + minutes).hhmm()

internal fun shortDay(day: Int): String = LocalDate.of(2026, 1, 4).plusDays(day.toLong()).weekdayShort()
internal fun weekdayFull(day: Int): String = LocalDate.of(2026, 1, 4).plusDays(day.toLong()).weekdayName()
