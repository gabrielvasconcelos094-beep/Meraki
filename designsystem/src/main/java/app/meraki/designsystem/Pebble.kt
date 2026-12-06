package app.meraki.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * O seixo: forma orgânica que identifica um projeto (docs/design.md).
 *
 * Funciona como o `border-radius` elíptico do CSS com os quatro cantos assimétricos.
 * Os raios vêm de uma semente (o id do projeto), então a forma é sempre a mesma para o
 * mesmo projeto e diferente entre projetos.
 */
class PebbleShape(seed: Long) : Shape {

    // Percentuais em [0,38 ; 0,62]. Pares complementares fazem cada lado ser uma curva contínua.
    private val a: Float
    private val b: Float
    private val c: Float
    private val d: Float

    init {
        var s = seed xor 0x5DEECE66DL
        fun next(): Float {
            s = (s * 6364136223846793005L + 1442695040888963407L)
            val unit = ((s ushr 33) and 0xFFFF).toFloat() / 0xFFFF
            return 0.38f + unit * 0.24f
        }
        a = next(); b = next(); c = next(); d = next()
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(pebblePath(size))

    fun pebblePath(size: Size): Path {
        val w = size.width
        val h = size.height
        // Raios horizontais: TL, TR, BR, BL. Raios verticais: TL, TR, BR, BL.
        val rxTL = a * w; val rxTR = (1 - a) * w
        val rxBR = b * w; val rxBL = (1 - b) * w
        val ryTL = c * h; val ryBL = (1 - c) * h
        val ryTR = d * h; val ryBR = (1 - d) * h
        val k = 0.5523f // aproximação de quarto de elipse por Bézier cúbica
        return Path().apply {
            moveTo(rxTL, 0f)
            lineTo(w - rxTR, 0f)
            cubicTo(w - rxTR + rxTR * k, 0f, w, ryTR - ryTR * k, w, ryTR)
            lineTo(w, h - ryBR)
            cubicTo(w, h - ryBR + ryBR * k, w - rxBR + rxBR * k, h, w - rxBR, h)
            lineTo(rxBL, h)
            cubicTo(rxBL - rxBL * k, h, 0f, h - ryBL + ryBL * k, 0f, h - ryBL)
            lineTo(0f, ryTL)
            cubicTo(0f, ryTL - ryTL * k, rxTL - rxTL * k, 0f, rxTL, 0f)
            close()
        }
    }

    companion object {
        fun forId(id: String): PebbleShape = PebbleShape(abs(id.hashCode().toLong()) * 2654435761L)
    }
}

enum class PebbleState { Active, Planned, Paused, Done }

/** Desenha um seixo de projeto no estado indicado. */
@Composable
fun Pebble(
    id: String,
    color: ProjectColor,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    state: PebbleState = PebbleState.Active,
) {
    val shape = remember(id) { PebbleShape.forId(id) }
    val dark = Meraki.colors.isDark
    val fill = if (dark) color.darkSurface else color.tint
    val accent = if (dark) color.tint else color.accent
    Canvas(modifier.size(size)) {
        val path = shape.pebblePath(this.size)
        val strokeWidth = (this.size.minDimension * 0.06f).coerceAtLeast(1.5f)
        when (state) {
            PebbleState.Active -> {
                if (size < 20.dp) {
                    drawPath(path, accent)
                } else {
                    drawPath(path, fill)
                    drawPath(path, accent, style = Stroke(strokeWidth))
                }
            }
            PebbleState.Planned -> drawPath(
                path, accent,
                style = Stroke(strokeWidth, pathEffect = PathEffect.dashPathEffect(floatArrayOf(strokeWidth * 2.2f, strokeWidth * 1.6f))),
            )
            PebbleState.Paused -> {
                drawPath(path, fill.copy(alpha = 0.55f))
                drawPath(path, accent.copy(alpha = 0.6f), style = Stroke(strokeWidth))
            }
            PebbleState.Done -> drawPath(path, accent)
        }
    }
}

/** Cor neutra para seixos sem projeto (atividades "A organizar"). */
val NeutralPebble = ProjectColor("neutro", "Neutro", Color(0xFFE6E3DA), Color(0xFF9AA298), Color(0xFF1E2721), Color(0xFF2B332D))
