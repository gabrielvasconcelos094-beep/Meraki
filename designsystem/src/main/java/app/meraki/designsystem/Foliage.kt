package app.meraki.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Folhagem pintada folha a folha: cada cacho de copa é feito de dezenas de folhas pequenas,
 * apontando para fora na borda, e cada folha recebe um de cinco tons conforme a luz (do alto à
 * esquerda). Sombras puxam para o azul, luzes para o amarelo quente, como na pintura de paisagem.
 * As folhas de um mesmo tom vão num único [Path], para desenhar centenas delas sem custo.
 */
internal object Foliage {
    /** Cinco tons, do mais fundo (sombra) ao brilho. */
    class Tones(val c: List<Color>) {
        fun toward(color: Color, f: Float) = Tones(c.map { lerp(it, color, f) })
        fun darker(f: Float) = Tones(c.mapIndexed { i, it -> if (i == 0) it else lerp(it, c[i - 1], f) })
    }

    private val cool = Color(0xFF1C3A4E)
    private val warm = Color(0xFFFFF1B0)

    fun tones(light: Color, mid: Color, dark: Color): Tones = Tones(
        listOf(
            lerp(lerp(dark, cool, 0.32f), Color.Black, 0.18f),
            lerp(dark, cool, 0.1f),
            lerp(mid, dark, 0.2f),
            lerp(mid, light, 0.6f),
            lerp(light, warm, 0.38f),
        ),
    )

    /**
     * Forma das folhas: comprimento e largura (em unidades do desenho), quanto apontam para fora
     * na borda (0–1), quanto pendem para baixo (negativo: para cima) e se são redondas (pétalas).
     */
    class Shape(val len: Float, val wid: Float, val outward: Float = 0.75f, val droop: Float = 0.15f)

    /** Uma folha em amêndoa centrada em ([x], [y]), apontando para [ang] (radianos). */
    fun Path.leaf(x: Float, y: Float, ang: Float, len: Float, wid: Float) {
        val dx = cos(ang); val dy = sin(ang)
        val bx = x - dx * len * 0.45f; val by = y - dy * len * 0.45f
        val tx = x + dx * len * 0.55f; val ty = y + dy * len * 0.55f
        val mx = bx + dx * len * 0.42f; val my = by + dy * len * 0.42f
        moveTo(bx, by)
        quadraticTo(mx - dy * wid, my + dx * wid, tx, ty)
        quadraticTo(mx + dy * wid, my - dx * wid, bx, by)
        close()
    }

    /**
     * Um cacho de folhagem com centro ([cx], [cy]) e raio [rad]. [bias] clareia (positivo) ou
     * escurece o cacho inteiro, conforme a posição dele na copa; [squash] achata na vertical.
     * Devolve nada: desenha direto em [d].
     */
    fun cluster(
        d: DrawScope, r: Random, cx: Float, cy: Float, rad: Float, t: Tones, shape: Shape,
        density: Float = 1f, bias: Float = 0f, squash: Float = 0.88f, core: Boolean = true,
    ) {
        val area = (PI * rad * rad * squash).toFloat()
        val n = (area / (shape.len * shape.wid * 0.62f) * density).toInt().coerceIn(5, 420)
        if (core && density > 0.55f) {
            val k = 0.74f
            d.drawOval(t.c[1], Offset(cx - rad * k, cy - rad * k * squash + rad * 0.06f), Size(rad * 2 * k, rad * 2 * k * squash))
        }
        val paths = List(5) { Path() }
        repeat(n) {
            val a = r.nextFloat() * 2 * PI.toFloat()
            val m = sqrt(r.nextFloat())
            val nx = cos(a) * m; val ny = sin(a) * m
            val x = cx + nx * rad; val y = cy + ny * rad * squash
            // luz do alto à esquerda; o centro do cacho fica no meio-tom, a borda de baixo na sombra
            val sh = (-0.5f * nx - 0.86f * ny) * 1.05f + (r.nextFloat() - 0.5f) * 0.55f + bias
            val tone = when {
                sh < -0.62f -> 0
                sh < -0.2f -> 1
                sh < 0.18f -> 2
                sh < 0.55f -> 3
                else -> 4
            }
            var ang = if (r.nextFloat() < shape.outward * m) a + (r.nextFloat() - 0.5f) * 1.1f else r.nextFloat() * 2 * PI.toFloat()
            if (shape.droop != 0f) ang = atan2(sin(ang) + shape.droop, cos(ang))
            val len = shape.len * (0.72f + r.nextFloat() * 0.56f)
            paths[tone].leaf(x, y, ang, len, shape.wid * (0.8f + r.nextFloat() * 0.4f))
        }
        paths.forEachIndexed { i, p -> d.drawPath(p, t.c[i]) }
    }
}
