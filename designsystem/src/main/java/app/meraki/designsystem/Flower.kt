package app.meraki.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

/**
 * A flor: o ritmo semanal de uma prática. Uma pétala por sessão esperada na semana;
 * as pétalas das sessões feitas ficam na cor plena, as outras no tom claro.
 */
@Composable
fun Flower(
    petals: Int,
    open: Int,
    color: ProjectColor,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val dark = Meraki.colors.isDark
    val fill = if (dark) color.tint else color.accent
    val pale = if (dark) color.darkSurface else color.tint
    val center = if (dark) color.darkSurface else color.deep
    Canvas(modifier.size(size)) {
        drawFlower(petals.coerceIn(1, 7), open.coerceIn(0, 7), fill, pale, center)
    }
}

/** Desenha uma flor centrada na área atual. Reutilizada pelo jardim. */
fun DrawScope.drawFlower(petals: Int, open: Int, fill: Color, pale: Color, center: Color, centerAt: Offset = this.center, radius: Float = size.minDimension / 2f) {
    val petalLength = radius * 0.92f
    val petalWidth = radius * (if (petals <= 3) 0.62f else if (petals <= 5) 0.52f else 0.42f)
    val step = 360f / petals
    for (i in 0 until petals) {
        rotate(-90f + i * step, pivot = centerAt) {
            val path = petalPath(centerAt, petalLength, petalWidth)
            if (i < open) {
                drawPath(path, fill)
            } else {
                drawPath(path, pale)
                drawPath(path, fill.copy(alpha = 0.7f), style = Stroke(width = radius * 0.06f))
            }
        }
    }
    drawCircle(center, radius = radius * 0.2f, center = centerAt)
}

/** Pétala apontando para a direita a partir do centro (a rotação define a direção). */
private fun petalPath(c: Offset, length: Float, width: Float): Path = Path().apply {
    val base = Offset(c.x + length * 0.12f, c.y)
    val tip = Offset(c.x + length, c.y)
    moveTo(base.x, base.y)
    cubicTo(base.x + length * 0.25f, base.y - width * 0.75f, tip.x - length * 0.15f, tip.y - width * 0.55f, tip.x, tip.y)
    cubicTo(tip.x - length * 0.15f, tip.y + width * 0.55f, base.x + length * 0.25f, base.y + width * 0.75f, base.x, base.y)
    close()
}

