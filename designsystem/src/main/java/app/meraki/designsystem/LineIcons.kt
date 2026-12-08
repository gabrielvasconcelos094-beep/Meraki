package app.meraki.designsystem

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Ícones de traço do estilo orgânico: os mesmos ícones do app, redesenhados numa grade de 24
 * unidades, com traço fino de pontas redondas. Cada ícone de pixels tem o seu par aqui.
 */
internal object LineIcons {
    private class Pen(val s: Float) {
        val path = Path()
        fun m(x: Float, y: Float) = path.moveTo(x * s, y * s)
        fun l(x: Float, y: Float) = path.lineTo(x * s, y * s)
        fun q(x1: Float, y1: Float, x: Float, y: Float) = path.quadraticTo(x1 * s, y1 * s, x * s, y * s)
        fun z() = path.close()
    }

    private class Ctx(val scope: DrawScope, val color: Color, val s: Float) {
        val stroke = Stroke(width = 1.7f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(build: Pen.() -> Unit) = scope.drawPath(Pen(s).apply(build).path, color, style = stroke)
        fun solid(build: Pen.() -> Unit) = scope.drawPath(Pen(s).apply(build).path, color)
        fun circle(x: Float, y: Float, r: Float, filled: Boolean = false) =
            if (filled) scope.drawCircle(color, r * s, Offset(x * s, y * s)) else scope.drawCircle(color, r * s, Offset(x * s, y * s), style = stroke)
        fun seg(x0: Float, y0: Float, x1: Float, y1: Float) = line { m(x0, y0); l(x1, y1) }
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, filled: Boolean = false) = scope.drawRoundRect(
            color, Offset(x * s, y * s), Size(w * s, h * s), CornerRadius(r * s), style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else stroke,
        )
    }

    private val drawings: Map<PixelIconData, Ctx.() -> Unit> by lazy {
        mapOf(
            PixelIcons.Today to {
                circle(12f, 12f, 4f)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = Math.cos(a).toFloat(); val sn = Math.sin(a).toFloat()
                    seg(12f + c * 7f, 12f + sn * 7f, 12f + c * 9.3f, 12f + sn * 9.3f)
                }
            },
            PixelIcons.Week to { calendar(); circle(7.5f, 15f, 1.1f, true); circle(12f, 15f, 1.1f, true); circle(16.5f, 15f, 1.1f, true) },
            PixelIcons.Calendar to { calendar(); box(13.5f, 13f, 4f, 4f, 1f, filled = true) },
            PixelIcons.Projects to {
                box(3f, 13.5f, 18f, 6.5f, 2.5f)
                listOf(7f, 12f, 17f).forEach { x ->
                    seg(x, 13.5f, x, 8.5f)
                    line { m(x, 10.5f); q(x + 3.2f, 10f, x + 3.2f, 6.8f); q(x + 0.3f, 7f, x, 10.5f) }
                }
            },
            PixelIcons.Garden to {
                seg(12f, 21f, 12f, 12.5f)
                for (i in 0 until 5) {
                    val a = Math.toRadians(-90.0 + i * 72.0)
                    circle(12f + Math.cos(a).toFloat() * 3.3f, 8.3f + Math.sin(a).toFloat() * 3.3f, 2.3f)
                }
                line { m(12f, 18f); q(16f, 17.5f, 17.5f, 14f); q(13.5f, 14.2f, 12f, 18f) }
            },
            PixelIcons.Flower to {
                line { m(7f, 5.5f); l(9.5f, 8.5f); l(12f, 4.5f); l(14.5f, 8.5f); l(17f, 5.5f); l(17f, 10f); q(17f, 14.5f, 12f, 14.5f); q(7f, 14.5f, 7f, 10f); z() }
                seg(12f, 14.5f, 12f, 21f)
                line { m(12f, 18.5f); q(8f, 18f, 6.5f, 14.5f) }
            },
            PixelIcons.Journal to {
                line { m(12f, 6.5f); q(8f, 4.3f, 3.5f, 5f); l(3.5f, 18.5f); q(8f, 18f, 12f, 20f); q(16f, 18f, 20.5f, 18.5f); l(20.5f, 5f); q(16f, 4.3f, 12f, 6.5f); z() }
                seg(12f, 6.5f, 12f, 20f)
            },
            PixelIcons.Add to { seg(12f, 5f, 12f, 19f); seg(5f, 12f, 19f, 12f) },
            PixelIcons.Check to { line { m(5f, 12.5f); l(10f, 17.5f); l(19f, 7f) } },
            PixelIcons.Close to { seg(6.5f, 6.5f, 17.5f, 17.5f); seg(17.5f, 6.5f, 6.5f, 17.5f) },
            PixelIcons.Dash to { seg(6f, 12f, 18f, 12f) },
            PixelIcons.Back to { seg(19f, 12f, 5f, 12f); line { m(11f, 6f); l(5f, 12f); l(11f, 18f) } },
            PixelIcons.Next to { line { m(9f, 5f); l(16f, 12f); l(9f, 19f) } },
            PixelIcons.Previous to { line { m(15f, 5f); l(8f, 12f); l(15f, 19f) } },
            PixelIcons.Edit to {
                line { m(4f, 20f); l(5f, 15.5f); l(15.5f, 5f); q(17f, 3.6f, 18.5f, 5f); l(19f, 5.5f); q(20.4f, 7f, 19f, 8.5f); l(8.5f, 19f); z() }
                seg(13.5f, 7f, 17f, 10.5f)
            },
            PixelIcons.Delete to {
                seg(4f, 7f, 20f, 7f)
                line { m(9f, 7f); l(9f, 4.5f); l(15f, 4.5f); l(15f, 7f) }
                line { m(6f, 7f); l(7f, 20f); l(17f, 20f); l(18f, 7f) }
                seg(10f, 10.5f, 10f, 16.5f); seg(14f, 10.5f, 14f, 16.5f)
            },
            PixelIcons.Note to {
                line { m(6f, 3f); l(14f, 3f); l(19f, 8f); l(19f, 21f); l(6f, 21f); z() }
                line { m(14f, 3f); l(14f, 8f); l(19f, 8f) }
                seg(9f, 13f, 16f, 13f); seg(9f, 17f, 14f, 17f)
            },
            PixelIcons.Inbox to {
                line { m(3f, 13f); l(5.5f, 5f); l(18.5f, 5f); l(21f, 13f); l(21f, 19f); q(21f, 20f, 20f, 20f); l(4f, 20f); q(3f, 20f, 3f, 19f); z() }
                line { m(3f, 13f); l(8f, 13f); l(9.5f, 16f); l(14.5f, 16f); l(16f, 13f); l(21f, 13f) }
            },
            PixelIcons.Settings to {
                seg(4f, 7f, 12.8f, 7f); seg(17.2f, 7f, 20f, 7f); circle(15f, 7f, 2.2f)
                seg(4f, 12f, 6.8f, 12f); seg(11.2f, 12f, 20f, 12f); circle(9f, 12f, 2.2f)
                seg(4f, 17f, 11.8f, 17f); seg(16.2f, 17f, 20f, 17f); circle(14f, 17f, 2.2f)
            },
            PixelIcons.Timer to { circle(12f, 13.5f, 7.5f); seg(12f, 13.5f, 12f, 9.5f); seg(12f, 13.5f, 15f, 15.5f); seg(10f, 3f, 14f, 3f) },
            PixelIcons.Search to { circle(10.5f, 10.5f, 6f); seg(15f, 15f, 20f, 20f) },
            PixelIcons.Print to {
                line { m(7f, 9f); l(7f, 4f); l(17f, 4f); l(17f, 9f) }
                line { m(7f, 16.5f); l(3.5f, 16.5f); l(3.5f, 11f); q(3.5f, 9f, 5.5f, 9f); l(18.5f, 9f); q(20.5f, 9f, 20.5f, 11f); l(20.5f, 16.5f); l(17f, 16.5f) }
                box(7f, 13f, 10f, 7f, 1f)
            },
            PixelIcons.Play to { solid { m(8f, 5f); l(19f, 12f); l(8f, 19f); z() } },
            PixelIcons.Pause to { box(6.5f, 5f, 4f, 14f, 1.5f, filled = true); box(13.5f, 5f, 4f, 14f, 1.5f, filled = true) },
            PixelIcons.Stop to { box(6f, 6f, 12f, 12f, 2.5f, filled = true) },
            PixelIcons.Bell to {
                line { m(6f, 16.5f); l(6f, 11f); q(6f, 5f, 12f, 5f); q(18f, 5f, 18f, 11f); l(18f, 16.5f) }
                seg(4f, 16.5f, 20f, 16.5f); seg(12f, 3f, 12f, 5f)
                line { m(10f, 19.5f); q(12f, 21.5f, 14f, 19.5f) }
            },
            PixelIcons.Tag to {
                line { m(3.5f, 12f); l(3.5f, 5f); q(3.5f, 3.5f, 5f, 3.5f); l(12f, 3.5f); l(20.5f, 12f); l(12f, 20.5f); z() }
                circle(8f, 8f, 1.4f, true)
            },
            PixelIcons.Share to {
                circle(17.5f, 5.5f, 2.6f); circle(6.5f, 12f, 2.6f); circle(17.5f, 18.5f, 2.6f)
                seg(8.8f, 10.7f, 15.2f, 6.8f); seg(8.8f, 13.3f, 15.2f, 17.2f)
            },
            PixelIcons.Goal to { circle(12f, 12f, 8.5f); circle(12f, 12f, 4.6f); circle(12f, 12f, 1.4f, true) },
        )
    }

    private fun Ctx.calendar() {
        box(3.5f, 5f, 17f, 15.5f, 3f)
        seg(3.5f, 9.5f, 20.5f, 9.5f)
        seg(8f, 3f, 8f, 6.5f); seg(16f, 3f, 16f, 6.5f)
    }

    fun has(icon: PixelIconData) = icon in drawings

    fun draw(scope: DrawScope, icon: PixelIconData, color: Color) {
        val d = drawings[icon] ?: return
        Ctx(scope, color, scope.size.minDimension / 24f).d()
    }
}
