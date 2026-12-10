package app.meraki.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * O gramado do jardim orgânico: mais de um verde, manchas de sol e sombra, leves ondulações do
 * terreno, lâminas curvas em quatro tons (mais densas e maiores na frente), touceiras, trevos,
 * dentes-de-leão e sombras das plantas. A luz vem do alto à esquerda, como no resto da cena.
 * Tudo é determinístico a partir do [Random] da cena, para o jardim não "tremer" entre desenhos.
 */
internal object OrganicLawn {
    private fun c(hex: Long) = Color(0xFF000000 or hex)

    /** Verdes do gramado: do fundo da sombra ao brilho do sol, já ajustados a noite e dia nublado. */
    class Palette(val far: Color, val near: Color, val shade: Color, val deep: Color, val mid: Color, val light: Color, val tip: Color, val warm: Color) {
        companion object {
            fun of(night: Boolean, grey: Boolean, tropical: Boolean = false): Palette = when {
                night -> Palette(c(0x2F4A36), c(0x1F3326), c(0x16261D), c(0x1D3226), c(0x2E4A35), c(0x3F6144), c(0x56794F), c(0x4A6044))
                grey -> Palette(c(0xB1BB9A), c(0x859470), c(0x6F7E5E), c(0x7A8967), c(0x95A47F), c(0xAAB892), c(0xBCC7A2), c(0xB3B48F))
                tropical -> Palette(c(0xB8E58A), c(0x2E9A4E), c(0x1C7040), c(0x2A8A48), c(0x58C05A), c(0x86DD6A), c(0xC9F27A), c(0xF3E27A))
                else -> Palette(c(0xA9CE86), c(0x5F9A4A), c(0x3E7440), c(0x4E8845), c(0x73AC55), c(0x95CB68), c(0xC4E08A), c(0xD8DC8A))
            }
        }
    }

    /** Base do terreno: degradê com neblina ao longe, manchas, ondulações e faixas do cortador bem suaves. */
    fun base(scope: DrawScope, w: Float, h: Float, k: Float, lawnY: Float, night: Boolean, grey: Boolean, haze: Color, r: Random, tropical: Boolean = false): Palette = with(scope) {
        val p = Palette.of(night, grey, tropical)
        val span = h - lawnY
        drawRect(Brush.verticalGradient(0f to p.far, 0.35f to lerp(p.far, p.mid, 0.7f), 1f to p.near, startY = lawnY, endY = h), Offset(0f, lawnY), Size(w, span))

        // manchas largas de sol e de sombra: o gramado nunca tem um tom só
        repeat(16) {
            val x = r.nextFloat() * w
            val y = lawnY + (0.08f + r.nextFloat() * 0.92f) * span
            val rx = (10f + r.nextFloat() * 16f) * k
            val ry = rx * (0.28f + r.nextFloat() * 0.15f)
            val sunny = r.nextFloat() < 0.5f
            val col = (if (sunny) p.warm else p.shade).copy(alpha = if (night) 0.14f else if (sunny) 0.22f else 0.20f)
            drawOval(Brush.radialGradient(listOf(col, Color.Transparent), Offset(x, y), rx), Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
        }
        // ondulações: uma encosta clara voltada para a luz e uma sombra suave do lado oposto
        repeat(4) { i ->
            val x = w * (0.12f + 0.27f * i) + (r.nextFloat() - 0.5f) * 10f * k
            val y = lawnY + (0.30f + 0.2f * r.nextFloat() + 0.12f * (i % 2)) * span
            val rx = (20f + r.nextFloat() * 10f) * k; val ry = rx * 0.17f
            drawOval(Brush.radialGradient(listOf(p.light.copy(alpha = if (night) 0.05f else 0.16f), Color.Transparent), Offset(x - rx * 0.2f, y - ry * 0.4f), rx), Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
            drawOval(Brush.radialGradient(listOf(p.shade.copy(alpha = if (night) 0.14f else 0.15f), Color.Transparent), Offset(x + rx * 0.25f, y + ry * 0.6f), rx), Offset(x - rx * 0.8f, y), Size(rx * 1.8f, ry * 1.5f))
        }
        // faixas do cortador: quase imperceptíveis, só para dar direção ao desenho
        var band = -h; var even = false
        while (band < w + h) {
            if (even) {
                val s = Path().apply {
                    moveTo(band, h); lineTo(band + 12 * k, h)
                    lineTo(band + 12 * k + span * 0.35f, lawnY); lineTo(band + span * 0.35f, lawnY); close()
                }
                drawPath(s, Color.White.copy(alpha = if (night) 0.012f else 0.045f))
            }
            band += 12 * k; even = !even
        }

        blades(this, p, w, k, lawnY, h, r, night)

        // neblina leve onde o gramado encontra o muro: dá distância
        drawRect(Brush.verticalGradient(listOf(haze.copy(alpha = if (night) 0.10f else 0.30f), Color.Transparent), lawnY, lawnY + span * 0.32f), Offset(0f, lawnY), Size(w, span * 0.32f))
        // a sombra do muro, que cai mais curta que a do canteiro
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.13f), Color.Transparent), lawnY, lawnY + 5 * k), Offset(0f, lawnY), Size(w, 5 * k))
        p
    }

    /** Lâminas finas e curvas, em quatro tons; cada tom é um único [Path]. */
    private fun blades(scope: DrawScope, p: Palette, w: Float, k: Float, lawnY: Float, h: Float, r: Random, night: Boolean) = with(scope) {
        val span = h - lawnY
        val tones = listOf(p.shade, p.deep, p.light, p.tip)
        val paths = tones.map { Path() }
        val count = ((w / k) * (span / k) * 0.5f).toInt().coerceIn(600, 3400)
        repeat(count) {
            val x = r.nextFloat() * w
            val depth = r.nextFloat().let { it * it * 0.4f + it * 0.6f }   // mais folhas perto do observador
            val y = lawnY + 1.5f * k + depth * (span - 1.5f * k)
            val l = (0.8f + depth * 1.9f) * k * (0.7f + r.nextFloat() * 0.6f)
            val lean = (r.nextFloat() - 0.45f) * l * 0.7f      // cai um pouco para a direita, empurrado pela brisa
            val bw = (0.09f + depth * 0.1f) * k
            val t = r.nextFloat().let { if (it < 0.30f) 0 else if (it < 0.62f) 1 else if (it < 0.90f) 2 else 3 }
            val path = paths[t]
            path.moveTo(x - bw, y)
            path.quadraticTo(x + lean * 0.25f - bw * 0.5f, y - l * 0.6f, x + lean, y - l)
            path.quadraticTo(x + lean * 0.35f + bw * 0.6f, y - l * 0.55f, x + bw, y)
            path.close()
        }
        val alpha = if (night) 0.55f else 0.72f
        paths.forEachIndexed { i, path -> drawPath(path, tones[i].copy(alpha = alpha * (if (i == 3) 0.8f else 1f))) }
    }

    /** Touceiras de capim alto: nas bordas do gramado, junto ao caminho e na beira do canteiro do muro. */
    fun tufts(scope: DrawScope, p: Palette, w: Float, h: Float, k: Float, lawnY: Float, pathX: Float, r: Random, night: Boolean) = with(scope) {
        val span = h - lawnY
        val n = (w / (5 * k)).toInt().coerceIn(8, 60)
        repeat(n) {
            val nearEdge = r.nextFloat() < 0.35f
            val y: Float; val x: Float
            if (nearEdge) { x = r.nextFloat() * w; y = lawnY + (0.9f + r.nextFloat() * 1.4f) * k }          // transborda sobre o meio-fio
            else {
                val dd = 0.25f + r.nextFloat() * 0.75f
                y = lawnY + dd * span
                x = if (r.nextFloat() < 0.4f) pathX + (r.nextFloat() - 0.5f) * 22f * k else r.nextFloat() * w
            }
            val depth = ((y - lawnY) / span).coerceIn(0f, 1f)
            tuft(this, x, y, (1.7f + depth * 2.6f) * k, p, r, night)
        }
    }

    private fun tuft(scope: DrawScope, x: Float, y: Float, len: Float, p: Palette, r: Random, night: Boolean) = with(scope) {
        drawOval(Color.Black.copy(alpha = if (night) 0.22f else 0.14f), Offset(x - len * 0.45f, y - len * 0.08f), Size(len * 0.9f, len * 0.22f))
        val blades = 7
        for (i in 0 until blades) {
            val ang = -0.75f + i * (1.5f / (blades - 1)) + (r.nextFloat() - 0.5f) * 0.2f
            val l = len * (0.65f + r.nextFloat() * 0.5f) * (1f - 0.18f * kotlin.math.abs(ang))
            val ex = x + sin(ang) * l * 0.9f + len * 0.12f; val ey = y - cos(ang) * l
            val bw = len * 0.075f
            val blade = Path().apply {
                moveTo(x - bw, y)
                quadraticTo(x + sin(ang) * l * 0.35f - bw, y - l * 0.6f, ex, ey)
                quadraticTo(x + sin(ang) * l * 0.4f + bw, y - l * 0.5f, x + bw, y)
                close()
            }
            val base = if (i % 2 == 0) p.deep else p.mid
            drawPath(blade, Brush.verticalGradient(listOf(lerp(base, p.tip, 0.7f), base, p.shade), ey, y))
        }
    }

    /** Pequenos achados do chão: trevos, dentes-de-leão, pedrinhas e folhas caídas. [free] diz se o ponto está livre. */
    fun details(scope: DrawScope, p: Palette, w: Float, h: Float, k: Float, lawnY: Float, night: Boolean, grey: Boolean, free: (Float, Float) -> Boolean, r: Random) = with(scope) {
        val span = h - lawnY
        fun spot(): Offset? {
            repeat(12) {
                val x = r.nextFloat() * w; val y = lawnY + (0.12f + r.nextFloat() * 0.84f) * span
                if (free(x, y)) return Offset(x, y)
            }
            return null
        }
        val clover = lerp(p.deep, p.mid, 0.4f)
        // trevos: três folhas redondas, às vezes com a flor branca
        repeat(((w / k) / 12).toInt().coerceIn(3, 12)) {
            val o = spot() ?: return@repeat
            val d = ((o.y - lawnY) / span).coerceIn(0f, 1f)
            val s = (0.55f + d * 0.6f) * k
            repeat(5 + r.nextInt(4)) {
                val cx = o.x + (r.nextFloat() - 0.5f) * 5 * s; val cy = o.y + (r.nextFloat() - 0.5f) * 1.6f * s
                for (a in 0 until 3) {
                    val ang = a * 2 * PI.toFloat() / 3 - PI.toFloat() / 2
                    drawCircle(clover.copy(alpha = 0.9f), s * 0.55f, Offset(cx + cos(ang) * s * 0.55f, cy + sin(ang) * s * 0.4f))
                }
                drawCircle(lerp(clover, p.light, 0.5f).copy(alpha = 0.8f), s * 0.2f, Offset(cx - s * 0.1f, cy - s * 0.15f))
            }
            if (r.nextFloat() < 0.5f) {
                val fx = o.x + (r.nextFloat() - 0.5f) * 3 * s; val fy = o.y - s * 1.6f
                drawLine(p.deep, Offset(fx, fy + s * 1.6f), Offset(fx, fy), strokeWidth = 0.12f * k)
                for (a in 0 until 6) drawCircle(Color.White.copy(alpha = if (night) 0.6f else 0.95f), s * 0.28f, Offset(fx + cos(a * PI / 3).toFloat() * s * 0.32f, fy + sin(a * PI / 3).toFloat() * s * 0.28f))
                drawCircle(c(0xF2DC8A), s * 0.2f, Offset(fx, fy))
            }
        }
        // dentes-de-leão: um amarelo e um já em plumas, flutuando
        repeat(3) { i ->
            val o = spot() ?: return@repeat
            val d = ((o.y - lawnY) / span).coerceIn(0f, 1f)
            val s = (0.8f + d * 0.9f) * k
            drawLine(p.deep, Offset(o.x, o.y), Offset(o.x + 0.2f * s, o.y - 3.2f * s), strokeWidth = 0.14f * k)
            val top = Offset(o.x + 0.2f * s, o.y - 3.2f * s)
            if (i == 1) {
                // pluma: pontinhos brancos num globo claro
                drawCircle(Color.White.copy(alpha = if (night) 0.18f else 0.38f), 1.15f * s, top)
                repeat(14) {
                    val a = r.nextFloat() * 2 * PI.toFloat(); val rr = r.nextFloat() * 1.05f * s
                    drawCircle(Color.White.copy(alpha = if (night) 0.55f else 0.9f), 0.11f * s, Offset(top.x + cos(a) * rr, top.y + sin(a) * rr))
                }
            } else {
                for (a in 0 until 9) drawOval(c(0xF3C73A).copy(alpha = if (night) 0.7f else 1f), Offset(top.x + cos(a * 2 * PI / 9).toFloat() * 0.5f * s - 0.3f * s, top.y + sin(a * 2 * PI / 9).toFloat() * 0.4f * s - 0.3f * s), Size(0.6f * s, 0.6f * s))
                drawCircle(c(0xF9DE6A).copy(alpha = if (night) 0.7f else 1f), 0.45f * s, top)
            }
        }
        // pedrinhas e uma ou duas folhas secas caídas
        val stone = if (night) c(0x6A665E) else if (grey) c(0xB9B4A8) else c(0xD9D0BD)
        repeat(((w / k) / 22).toInt().coerceIn(2, 6)) {
            val o = spot() ?: return@repeat
            val d = ((o.y - lawnY) / span).coerceIn(0f, 1f)
            val s = (0.7f + d * 0.8f) * k
            drawOval(Color.Black.copy(alpha = 0.18f), Offset(o.x - s * 0.9f, o.y - s * 0.1f), Size(s * 2.1f, s * 0.8f))
            drawOval(Brush.verticalGradient(listOf(lerp(stone, Color.White, 0.35f), lerp(stone, Color.Black, 0.2f)), o.y - s * 0.6f, o.y + s * 0.4f), Offset(o.x - s * 0.9f, o.y - s * 0.6f), Size(s * 1.9f, s * 1.0f))
        }
        val leaf = if (night) c(0x6B5A3A) else c(0xC48A3C)
        repeat(2) {
            val o = spot() ?: return@repeat
            val d = ((o.y - lawnY) / span).coerceIn(0f, 1f)
            val s = (1.0f + d * 0.9f) * k
            val a = r.nextFloat() * PI.toFloat()
            val lf = Path().apply {
                moveTo(o.x - cos(a) * s, o.y - sin(a) * s * 0.4f)
                quadraticTo(o.x + sin(a) * s * 0.5f, o.y - cos(a) * s * 0.5f, o.x + cos(a) * s, o.y + sin(a) * s * 0.4f)
                quadraticTo(o.x - sin(a) * s * 0.4f, o.y + cos(a) * s * 0.4f, o.x - cos(a) * s, o.y - sin(a) * s * 0.4f)
                close()
            }
            drawPath(lf, leaf.copy(alpha = 0.85f))
        }
    }

    /**
     * Sombra de uma planta no chão: uma mancha macia que se alonga para a direita (a luz vem da
     * esquerda). [width] é a largura da copa; a base fica em [base].
     */
    fun castShadow(scope: DrawScope, base: Offset, width: Float, k: Float, night: Boolean, grey: Boolean) = with(scope) {
        if (grey) {
            drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent), base, width * 0.42f), Offset(base.x - width * 0.42f, base.y - width * 0.1f), Size(width * 0.84f, width * 0.2f))
            return@with
        }
        val col = (if (night) c(0x0A1410) else c(0x1D3B22)).copy(alpha = if (night) 0.38f else 0.36f)
        val cx = base.x + width * 0.20f; val cy = base.y + 0.5f * k
        val rx = width * 0.56f; val ry = width * 0.12f
        drawOval(Brush.radialGradient(listOf(col, col.copy(alpha = col.alpha * 0.5f), Color.Transparent), Offset(cx, cy), rx), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
        // um núcleo mais escuro junto ao tronco
        drawOval(Brush.radialGradient(listOf(col.copy(alpha = col.alpha * 1.2f), Color.Transparent), Offset(base.x, base.y), width * 0.16f), Offset(base.x - width * 0.16f, base.y - width * 0.04f), Size(width * 0.32f, width * 0.1f))
    }

    /** Pontos de luz que passam pelas folhas, caindo no gramado em volta das plantas. */
    fun dapple(scope: DrawScope, centers: List<Offset>, width: Float, k: Float, r: Random) = with(scope) {
        centers.forEach { o ->
            repeat(7) {
                val a = r.nextFloat() * 2 * PI.toFloat(); val d = (0.25f + r.nextFloat() * 0.75f) * width * 0.75f
                val x = o.x + cos(a) * d; val y = o.y + sin(a) * d * 0.22f + 0.5f * k
                val rr = (0.5f + r.nextFloat() * 0.9f) * k
                drawOval(Brush.radialGradient(listOf(c(0xFFF3C0).copy(alpha = 0.34f), Color.Transparent), Offset(x, y), rr * 1.6f), Offset(x - rr * 1.6f, y - rr * 0.8f), Size(rr * 3.2f, rr * 1.6f))
            }
        }
    }
}
