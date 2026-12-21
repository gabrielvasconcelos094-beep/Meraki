package app.meraki.ui.garden

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
import app.meraki.core.model.Mood
import app.meraki.designsystem.OrganicScenes
import app.meraki.ui.focus.care.rememberCareClock
import app.meraki.ui.focus.care.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()
private fun frac(x: Float) = x - floor(x)

/**
 * O que se move no jardim vetorial, numa única tela por cima da cena parada: borboletas de dia,
 * vaga-lumes à noite, o beija-flor e a chuva de flores. Só o desenho corre a cada quadro (nada é
 * recomposto); com as animações do sistema desligadas, tudo fica parado num quadro só.
 */
@Composable
internal fun GardenLife(mood: Mood, care: Int, night: Boolean, unit: Float, modifier: Modifier = Modifier) {
    val moving = !rememberReducedMotion()
    val clock = rememberCareClock(moving, 33L)
    val still = 2600L
    Canvas(modifier) {
        val t = if (moving) clock.value % 3_600_000L else still
        val s = t / 1000f
        if (night) repeat(4 + care) { i ->
            val x = size.width * frac(0.13f + i * 0.31f) + sin(s * 0.35f + i * 2.1f) * 9 * unit
            val y = size.height * (0.42f + 0.11f * (i % 4)) + sin(s * 0.5f + i * 1.3f) * 5 * unit
            OrganicScenes.firefly(this, Offset(x, y), unit, 0.35f + 0.65f * abs(sin(s * 0.8f + i * 1.7f)))
        } else repeat(when (care) { 3 -> 3; 2 -> 2; 1 -> 1; else -> 0 }) { i ->
            // voo em oito, preguiçoso, sobre o gramado
            val x = size.width * (0.2f + 0.3f * i) + sin(s * 0.23f + i * 2f) * 24 * unit
            val y = size.height * (0.5f + 0.12f * (i % 2)) + sin(s * 0.46f + i) * 10 * unit
            OrganicScenes.flutter(this, Offset(x, y), unit, abs(sin(s * 7f + i)), i)
        }
        if (mood == Mood.FlowerRain) repeat(30) { i ->
            val speed = 0.10f + (i % 5) * 0.018f
            val p = frac(s * speed + frac(i * 0.618f))
            val depth = 0.62f + (i % 3) * 0.24f
            val x = size.width * frac(i * 0.381f + 0.03f * sin(p * TAU * 1.5f + i))
            val y = (size.height + 10 * unit) * p - 5 * unit
            val k = unit * depth
            translate(x - 3.5f * k, y - 3.5f * k) {
                rotate(p * 300f * (if (i % 2 == 0) 1 else -1), Offset(3.5f * k, 3.5f * k)) {
                    // gira também sobre si mesma, como uma flor que cai de verdade
                    scale(1f, 0.55f + 0.45f * abs(sin(s * 1.6f + i)), Offset(3.5f * k, 3.5f * k)) { OrganicScenes.petal(this, k, i) }
                }
            }
        }
        if (mood == Mood.FlowerRain || mood == Mood.Hummingbird) {
            val leg = s / 11f
            val p = frac(leg); val back = floor(leg).toInt() % 2 == 1
            // atravessa em três voos curtos e paira entre eles, como beija-flor faz
            val hop = (p * 3f).let { val f = frac(it); (floor(it) + (if (f < 0.45f) { val e = f / 0.45f; e * e * (3 - 2 * e) } else 1f)) / 3f }
            val across = if (back) 1f - hop else hop
            val x = (size.width - 22 * unit) * across
            val y = size.height * 0.2f + (6 * sin(hop * TAU) + 0.7f * sin(s * 5f)) * unit
            translate(x, y) { scale(if (back) -1f else 1f, 1f, Offset(10 * unit, 8 * unit)) { OrganicScenes.hummingbird(this, 1.25f * unit, sin(s * 38f)) } }
        }
    }
}
