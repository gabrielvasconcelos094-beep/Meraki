package app.meraki.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Motivos do logotipo (folha que vira um ✓, círculo aberto dourado e a estrela de quatro pontas),
 * para a interface conversar com a marca.
 */
object LogoColors {
    val OliveDeep = Color(0xFF55601D)
    val Olive = Color(0xFF7A8128)
    val OliveLight = Color(0xFFB4AE4E)
    val Gold = Color(0xFFC9A03A)
    val GoldLight = Color(0xFFE0B65A)
    val Cream = Color(0xFFF6EADF)
}

/** A estrela de quatro pontas do logotipo. */
fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color = LogoColors.Gold) {
    val r = radius
    val w = r * 0.22f
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + w * 0.35f, center.y - w * 0.35f, center.x + r, center.y)
        quadraticTo(center.x + w * 0.35f, center.y + w * 0.35f, center.x, center.y + r)
        quadraticTo(center.x - w * 0.35f, center.y + w * 0.35f, center.x - r, center.y)
        quadraticTo(center.x - w * 0.35f, center.y - w * 0.35f, center.x, center.y - r)
        close()
    }
    drawPath(p, Brush.radialGradient(listOf(LogoColors.GoldLight, color), center, r))
}

@Composable
fun Sparkle(modifier: Modifier, color: Color = LogoColors.Gold) {
    Canvas(modifier) { drawSparkle(Offset(size.width / 2, size.height / 2), size.minDimension / 2, color) }
}
