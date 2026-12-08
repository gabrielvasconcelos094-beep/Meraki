package app.meraki.designsystem

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cenas do estilo orgânico, em vetor: o jardim das áreas, a faixa do Hoje, o canteiro de um
 * projeto e o vaso dos estados vazios. Usam as mesmas medidas (em unidades) das cenas de pixels,
 * para que o toque e os rótulos fiquem nos mesmos lugares.
 */
object OrganicScenes {
    private fun c(hex: Long) = Color(0xFF000000 or hex)

    private class Sky(val top: Color, val bottom: Color, val hillFar: Color, val hillNear: Color, val lawnTop: Color, val lawnBottom: Color)

    private fun sky(night: Boolean, hour: Int, grey: Boolean): Sky = when {
        night -> Sky(c(0x1D2A3A), c(0x3B4C63), c(0x34463F), c(0x2B3D33), c(0x36513A), c(0x2A4030))
        grey -> Sky(c(0xC9CCC6), c(0xE6E3D9), c(0xAFB7A0), c(0x98A588), c(0xA6B48C), c(0x8E9E77))
        hour in 5..7 -> Sky(c(0xF2C3A6), c(0xFBE7D3), c(0xC9CFA6), c(0xA9BC86), c(0xB5C98E), c(0x97B276))
        hour in 17..19 -> Sky(c(0xE9A98F), c(0xF7D9B8), c(0xC4C39A), c(0xA3B07E), c(0xAFC088), c(0x93A872))
        else -> Sky(c(0xBFDCE5), c(0xEEF2E6), c(0xC7D8B4), c(0xA8C48E), c(0xB7D198), c(0x9AB97C))
    }

    /** Céu em degradê, sol ou lua, nuvens macias e duas colinas. [horizon] em px. */
    private fun DrawScope.landscape(w: Float, horizon: Float, k: Float, sk: Sky, night: Boolean, hour: Int, care: Int, r: Random) {
        drawRect(Brush.verticalGradient(listOf(sk.top, sk.bottom), 0f, horizon), Offset.Zero, Size(w, horizon + 2 * k))
        if (night) {
            repeat((w / (9 * k)).toInt()) { drawCircle(c(0xFFF7D0).copy(alpha = 0.5f + r.nextFloat() * 0.5f), (0.35f + r.nextFloat() * 0.3f) * k, Offset(r.nextFloat() * w, r.nextFloat() * horizon * 0.7f)) }
            val m = Offset(w - 20 * k, 10 * k)
            drawCircle(c(0xF6EDC6).copy(alpha = 0.25f), 9 * k, m)
            drawCircle(c(0xF6EDC6), 5 * k, m)
            drawCircle(sk.top, 4.2f * k, Offset(m.x + 2.2f * k, m.y - 1.4f * k))
        } else if (care > 0) {
            val sy = if (hour in 5..7 || hour in 17..19) 17 * k else 10 * k
            val sun = Offset(w - 20 * k, sy)
            drawCircle(Brush.radialGradient(listOf(c(0xFFF1C0).copy(alpha = 0.7f), Color.Transparent), sun, 16 * k), 16 * k, sun)
            drawCircle(c(0xFFE7A6), 5.5f * k, sun)
            drawCircle(c(0xFFD679), 4.2f * k, sun)
            if (care >= 3) drawSparkle(Offset(sun.x - 12 * k, sun.y + 6 * k), 2.6f * k, LogoColors.Gold)
        }
        val clouds = if (care == 0 && !night) 4 else 2
        repeat(clouds) { i ->
            val cx = w * (0.18f + 0.24f * i) + r.nextFloat() * 10 * k; val cy = (6f + r.nextFloat() * 6f) * k
            val col = if (night) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.85f)
            drawOval(col, Offset(cx - 9 * k, cy - 1.5f * k), Size(18 * k, 5 * k))
            drawCircle(col, 3.6f * k, Offset(cx - 3 * k, cy))
            drawCircle(col, 4.4f * k, Offset(cx + 2.5f * k, cy - 1 * k))
        }
        fun hill(base: Float, amp: Float, freq: Float, phase: Float, color: Color) {
            val p = Path().apply {
                moveTo(0f, horizon + 4 * k)
                var x = 0f
                while (x <= w + 4 * k) { lineTo(x, base + amp * sin(x / (freq * k) + phase)); x += 3 * k }
                lineTo(w, horizon + 4 * k); close()
            }
            drawPath(p, color)
        }
        hill(horizon - 9 * k, 2.6f * k, 11f, 0.6f, sk.hillFar)
        hill(horizon - 4 * k, 2f * k, 7f, 2.1f, sk.hillNear)
    }

    /** Florzinha silvestre de cinco pétalas, em px. */
    private fun DrawScope.wildflower(x: Float, y: Float, rad: Float, color: Color) {
        for (i in 0 until 5) {
            val a = i * 2 * PI / 5
            drawCircle(color, rad * 0.55f, Offset(x + cos(a).toFloat() * rad * 0.55f, y + sin(a).toFloat() * rad * 0.55f))
        }
        drawCircle(c(0xF6D55C), rad * 0.38f, Offset(x, y))
    }

    private val wild = listOf(c(0xFFFFFF), c(0xF2B6C6), c(0xC9B6E6), c(0xF7D774), c(0xF4A98A))

    /**
     * O jardim das áreas, como uma paisagem com profundidade: céu em camadas, montanhas na névoa,
     * colinas com mata, um caminho que some no horizonte, capim mais graúdo perto de quem olha e
     * moldura de folhagem nos cantos. [k] é o tamanho de uma unidade da cena (em px); [left] o
     * recuo horizontal. As plantas vão em [slots], com as mesmas medidas da cena de pixels.
     */
    fun garden(scope: DrawScope, widthUnits: Int, heightUnits: Int, k: Float, left: Float, spec: GardenSpec, slots: List<SceneSlot>) = with(scope) {
        val r = Random(spec.seed)
        val w = size.width
        val h = heightUnits * k
        val horizon = GardenScene.LAWN_TOP * k - 10 * k
        val night = spec.night
        val sk = sky(night, 12, spec.care == 0)

        // céu: três tons, mais claro perto do horizonte
        drawRect(Brush.verticalGradient(listOf(sk.top, lerp(sk.top, sk.bottom, 0.55f), sk.bottom), 0f, horizon), Offset.Zero, Size(w, horizon + 2 * k))
        if (night) {
            repeat((w / (7 * k)).toInt()) { drawCircle(c(0xFFF7D0).copy(alpha = 0.35f + r.nextFloat() * 0.6f), (0.25f + r.nextFloat() * 0.35f) * k, Offset(r.nextFloat() * w, r.nextFloat() * horizon * 0.75f)) }
            val m = Offset(w - 22 * k, 11 * k)
            drawCircle(Brush.radialGradient(listOf(c(0xF6EDC6).copy(alpha = 0.35f), Color.Transparent), m, 18 * k), 18 * k, m)
            drawCircle(c(0xF6EDC6), 5 * k, m)
            drawCircle(sk.top, 4.2f * k, Offset(m.x + 2.2f * k, m.y - 1.4f * k))
        } else if (spec.care > 0) {
            val sun = Offset(w - 24 * k, 9 * k)
            // raios de luz suaves, em leque
            if (spec.care >= 2) repeat(4) { i ->
                val a0 = Math.toRadians(110.0 + i * 16 + r.nextFloat() * 4); val a1 = a0 + Math.toRadians(5.0)
                val far = w * 0.9f
                val ray = Path().apply {
                    moveTo(sun.x, sun.y)
                    lineTo(sun.x + cos(a0).toFloat() * far, sun.y + sin(a0).toFloat() * far)
                    lineTo(sun.x + cos(a1).toFloat() * far, sun.y + sin(a1).toFloat() * far)
                    close()
                }
                drawPath(ray, Brush.radialGradient(listOf(c(0xFFF6D8).copy(alpha = 0.22f), Color.Transparent), sun, far))
            }
            drawCircle(Brush.radialGradient(listOf(c(0xFFF4CC).copy(alpha = 0.85f), c(0xFFF4CC).copy(alpha = 0.2f), Color.Transparent), sun, 26 * k), 26 * k, sun)
            drawCircle(c(0xFFEFB8), 5.2f * k, sun)
            drawCircle(c(0xFFE08C), 4.2f * k, sun)
            if (spec.care >= 3) drawSparkle(Offset(sun.x - 13 * k, sun.y + 7 * k), 2.6f * k, LogoColors.Gold)
        }
        // nuvens com volume: luz em cima, sombra embaixo
        repeat(if (spec.care == 0 && !night) 5 else 3) { i ->
            val cx = w * (0.12f + 0.27f * i) + r.nextFloat() * 12 * k; val cy = (7f + r.nextFloat() * 7f) * k
            val sc = 0.8f + r.nextFloat() * 0.5f
            val top = if (night) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.95f)
            val under = if (night) Color.White.copy(alpha = 0.05f) else lerp(sk.top, Color.White, 0.55f)
            drawOval(under, Offset(cx - 11 * k * sc, cy - 0.5f * k * sc), Size(22 * k * sc, 4.6f * k * sc))
            listOf(Triple(-5f, 0f, 3.6f), Triple(0f, -2f, 5f), Triple(5f, -0.6f, 4f), Triple(8.5f, 0.6f, 2.8f)).forEach { (dx, dy, rr) ->
                drawCircle(Brush.verticalGradient(listOf(top, under), cy + (dy - rr) * k * sc, cy + (dy + rr) * k * sc), rr * k * sc, Offset(cx + dx * k * sc, cy + dy * k * sc))
            }
        }

        fun ridge(base: Float, parts: List<Triple<Float, Float, Float>>, color: Brush) {
            val p = Path().apply {
                moveTo(0f, horizon + 6 * k)
                var x = 0f
                while (x <= w + 3 * k) {
                    val y = base + parts.sumOf { (amp, f, ph) -> (amp * k * sin(x / (f * k) + ph)).toDouble() }.toFloat()
                    lineTo(x, y); x += 2 * k
                }
                lineTo(w, horizon + 6 * k); close()
            }
            drawPath(p, color)
        }
        val haze = sk.bottom
        // montanhas ao longe, azuladas pela distância
        val far = lerp(lerp(sk.hillFar, c(0x8FA6B8), 0.45f), haze, 0.45f)
        ridge(horizon - 16 * k, listOf(Triple(4.5f, 19f, 0.3f), Triple(2f, 7f, 1.7f), Triple(0.8f, 2.6f, 0.2f)), Brush.verticalGradient(listOf(far, lerp(far, haze, 0.6f)), horizon - 22 * k, horizon))
        // colina do meio, com uma fileira de árvores
        val midHill = lerp(sk.hillFar, haze, 0.18f)
        ridge(horizon - 8 * k, listOf(Triple(2.4f, 13f, 2.2f), Triple(0.9f, 4.5f, 0.5f)), Brush.verticalGradient(listOf(midHill, lerp(midHill, sk.hillNear, 0.5f)), horizon - 11 * k, horizon + 4 * k))
        // mata na colina: duas fileiras de copas em cachos, a de trás mais apagada pela névoa
        for (row in 0..1) {
            val back = row == 0
            val green = if (back) lerp(sk.hillNear, haze, 0.5f) else lerp(sk.hillNear, Color.Black, 0.12f)
            val lit = lerp(green, Color.White, if (back) 0.12f else 0.18f)
            var tx = -3 * k + (if (back) 2 * k else 0f)
            while (tx < w + 4 * k) {
                val ty = horizon - 8 * k + 2.4f * k * sin(tx / (13f * k) + 2.2f) + 0.9f * k * sin(tx / (4.5f * k) + 0.5f) + (if (back) -0.8f * k else 0.6f * k)
                val rr = ((if (back) 1.3f else 1.7f) + r.nextFloat() * 1.3f) * k
                if (r.nextFloat() < (if (back) 0.85f else 0.55f)) {
                    listOf(Triple(-0.55f, 0.1f, 0.75f), Triple(0.5f, 0.15f, 0.7f), Triple(0f, -0.45f, 0.85f)).forEach { (dx, dy, f) ->
                        val cc = Offset(tx + dx * rr, ty - rr * 0.6f + dy * rr)
                        drawCircle(Brush.verticalGradient(listOf(lit, green), cc.y - rr * f, cc.y + rr * f), rr * f, cc)
                    }
                }
                tx += rr * (if (back) 1.5f else 2.1f)
            }
        }
        // névoa sobre o horizonte
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, haze.copy(alpha = if (night) 0.18f else 0.45f), Color.Transparent), horizon - 9 * k, horizon + 3 * k), Offset(0f, horizon - 9 * k), Size(w, 12 * k))
        // colina perto
        ridge(horizon - 3 * k, listOf(Triple(1.6f, 9f, 4.1f)), Brush.verticalGradient(listOf(sk.hillNear, sk.lawnTop), horizon - 5 * k, horizon + 3 * k))

        // gramado
        drawRect(Brush.verticalGradient(listOf(sk.lawnTop, lerp(sk.lawnTop, sk.lawnBottom, 0.6f), sk.lawnBottom), horizon, h), Offset(0f, horizon), Size(w, h - horizon))
        // manchas de luz e de sombra (nuvens passando), em perspectiva
        repeat(6) { i ->
            val y = horizon + (h - horizon) * (0.1f + r.nextFloat() * 0.85f)
            val depth = (y - horizon) / (h - horizon)
            val cx = r.nextFloat() * w; val rx = (18 + 40 * depth) * k; val ry = rx * (0.18f + depth * 0.12f)
            val tone = if (i % 2 == 0) Color.White.copy(alpha = if (night) 0.03f else 0.13f) else Color.Black.copy(alpha = 0.06f)
            drawOval(Brush.radialGradient(listOf(tone, Color.Transparent), Offset(cx, y), rx), Offset(cx - rx, y - ry), Size(rx * 2, ry * 2))
        }
        // caminho de terra que sobe até o horizonte, mais estreito ao longe
        val pathTone = if (night) c(0x5E5A45) else c(0xD9C9A0)
        val pathEdge = lerp(pathTone, Color.Black, 0.12f)
        val px0 = w * (0.38f + r.nextFloat() * 0.24f)
        val trail = Path().apply {
            moveTo(px0 - 14 * k, h + 2 * k)
            cubicTo(px0 - 18 * k, h - (h - horizon) * 0.45f, px0 + 26 * k, h - (h - horizon) * 0.65f, px0 + 9 * k, horizon + 1 * k)
            lineTo(px0 + 11 * k, horizon + 1 * k)
            cubicTo(px0 + 30 * k, h - (h - horizon) * 0.65f, px0 - 2 * k, h - (h - horizon) * 0.45f, px0 + 14 * k, h + 2 * k)
            close()
        }
        drawPath(trail, Brush.verticalGradient(listOf(lerp(pathTone, sk.lawnTop, 0.55f), pathTone), horizon, h))
        drawPath(trail, pathEdge.copy(alpha = 0.35f), style = Stroke(0.5f * k))
        // pedrinhas na beira do caminho
        repeat(10) {
            val t = r.nextFloat()
            val yy = horizon + (h - horizon) * (0.2f + t * 0.8f)
            val depth = (yy - horizon) / (h - horizon)
            val xx = px0 + (if (r.nextBoolean()) -1 else 1) * (6 + 14 * depth) * k + (r.nextFloat() - 0.5f) * 4 * k - (0.3f - depth) * 10 * k
            val sz = (0.6f + 1.4f * depth) * k
            drawOval(c(0x000000).copy(alpha = 0.12f), Offset(xx - sz, yy - sz * 0.1f), Size(sz * 2.1f, sz * 0.7f))
            drawOval(Brush.verticalGradient(listOf(c(0xE4DDCE), c(0x9E9585)), yy - sz, yy + sz * 0.4f), Offset(xx - sz, yy - sz * 0.75f), Size(sz * 2f, sz * 1.3f))
        }
        // tufos de capim: maiores e mais escuros perto de quem olha
        val bladeBase = lerp(sk.lawnBottom, Color.Black, 0.18f)
        val bladeTip = lerp(sk.lawnTop, Color.White, 0.08f)
        repeat((widthUnits * heightUnits / 260).coerceAtMost(70)) {
            // mais tufos perto de quem olha (distribuição puxada para baixo)
            val y = horizon + 4 * k + kotlin.math.sqrt(r.nextFloat()) * (h - horizon - 4 * k)
            val depth = (y - horizon) / (h - horizon)
            val x = r.nextFloat() * w
            tuft(x, y, (1.2f + 2.6f * depth) * k, bladeBase.copy(alpha = 0.45f + depth * 0.4f), bladeTip, r)
        }
        // flores silvestres: uma por atividade concluída na semana
        var placed = 0; var tries = 0
        while (placed < spec.wildflowers * 2 && tries < 600) {
            tries++
            val ux = 2 + r.nextInt(maxOf(1, widthUnits - 4)); val uy = GardenScene.LAWN_TOP + 3 + r.nextInt(maxOf(1, heightUnits - GardenScene.LAWN_TOP - 5))
            if (slots.any { ux >= it.x - 2 && ux <= it.x + it.w + 1 && uy >= it.y + it.h - 12 && uy <= it.y + it.h + 1 }) continue
            val x = left + ux * k; val y = uy * k
            drawLine(lerp(sk.lawnBottom, Color.Black, 0.2f), Offset(x, y + 2.2f * k), Offset(x, y), strokeWidth = 0.3f * k)
            wildflower(x, y, 1.6f * k, if (night) wild[r.nextInt(wild.size)].copy(alpha = 0.7f) else wild[r.nextInt(wild.size)])
            placed++
        }
        // plantas, de trás para a frente
        slots.sortedBy { it.y + it.h }.forEach { s ->
            val item = s.item
            if (item is SceneItem.Tree) {
                val base = Offset(left + (s.x + s.w / 2f) * k, (s.y + s.h - 1.5f) * k)
                drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), base, s.w * 0.45f * k), Offset(base.x - s.w * 0.45f * k, base.y - 2.5f * k), Size(s.w * 0.9f * k, 5f * k))
                PlantPainter.draw(this, item.look, Offset(left + s.x * k, s.y * k), Size(s.w * k, s.h * k))
            }
        }
        // à noite, tudo sob o mesmo luar azulado
        if (night) drawRect(c(0x1B2840).copy(alpha = 0.32f), Offset(0f, horizon - 30 * k), Size(w, h - horizon + 30 * k))
        // moldura: folhagem nos cantos de baixo e capim alto na borda
        cornerBush(-4 * k, h + 2 * k, k, sk, r, flip = false)
        cornerBush(w + 4 * k, h + 2 * k, k, sk, r, flip = true)
        var gx = 0f
        while (gx < w) {
            tuft(gx, h + 1 * k, (3.5f + r.nextFloat() * 2.5f) * k, bladeBase.copy(alpha = 0.9f), bladeTip, r)
            gx += (5 + r.nextFloat() * 6) * k
        }
        // borboletas de dia, vaga-lumes à noite
        val critters = when (spec.care) { 3 -> 3; 2 -> 1; else -> 0 } + if (night) 3 else 0
        repeat(critters) {
            val x = left + (6 + r.nextInt(maxOf(1, widthUnits - 12))) * k
            val y = (GardenScene.LAWN_TOP - 6 + r.nextInt(maxOf(1, heightUnits - GardenScene.LAWN_TOP - 10))) * k
            if (night) {
                drawCircle(Brush.radialGradient(listOf(c(0xF6E58A).copy(alpha = 0.9f), Color.Transparent), Offset(x, y), 3.2f * k), 3.2f * k, Offset(x, y))
                drawCircle(c(0xFFF6C0), 0.45f * k, Offset(x, y))
            } else butterfly(x, y, k, wild[1 + r.nextInt(wild.size - 1)])
        }
        // vinheta leve: aproxima o olhar do centro
        val center = Offset(w / 2, h * 0.55f)
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = if (night) 0.28f else 0.1f)), center, maxOf(w, h) * 0.75f), Offset.Zero, Size(w, h))
        if (spec.care == 0 && !night) drawRect(c(0x8C8C80).copy(alpha = 0.12f), Offset.Zero, Size(w, h))
    }

    /** Tufo de capim: cinco folhas finas que se abrem a partir da base, com a ponta mais clara. */
    private fun DrawScope.tuft(x: Float, y: Float, len: Float, base: Color, tip: Color, r: Random) {
        for (i in 0 until 5) {
            val ang = -0.55f + i * 0.27f + (r.nextFloat() - 0.5f) * 0.2f
            val l = len * (0.7f + r.nextFloat() * 0.5f)
            val ex = x + sin(ang) * l; val ey = y - cos(ang) * l
            val bw = len * 0.09f
            val blade = Path().apply {
                moveTo(x - bw, y)
                quadraticTo(x + sin(ang) * l * 0.4f - bw, y - l * 0.55f, ex, ey)
                quadraticTo(x + sin(ang) * l * 0.4f + bw, y - l * 0.5f, x + bw, y)
                close()
            }
            drawPath(blade, Brush.verticalGradient(listOf(lerp(base, tip, 0.55f).copy(alpha = base.alpha), base), ey, y))
        }
    }

    /** Arbusto de canto, em primeiro plano: folhas grandes e escuras que emolduram a cena. */
    private fun DrawScope.cornerBush(x: Float, y: Float, k: Float, sk: Sky, r: Random, flip: Boolean) {
        val dark = lerp(sk.lawnBottom, Color.Black, 0.35f)
        val mid = lerp(sk.lawnBottom, Color.Black, 0.18f)
        val light = lerp(sk.lawnTop, Color.White, 0.05f)
        val dir = if (flip) -1f else 1f
        repeat(9) { i ->
            val ang = (-70f + i * 14f + (r.nextFloat() - 0.5f) * 8f) * dir
            val len = (20f + r.nextFloat() * 12f) * k
            val wid = len * 0.28f
            rotate(ang, Offset(x, y)) {
                val leaf = Path().apply {
                    moveTo(x, y)
                    cubicTo(x - wid, y - len * 0.3f, x - wid * 0.7f, y - len * 0.8f, x, y - len)
                    cubicTo(x + wid * 0.7f, y - len * 0.8f, x + wid, y - len * 0.3f, x, y)
                    close()
                }
                drawPath(leaf, Brush.linearGradient(listOf(if (i % 3 == 0) light else mid, dark), Offset(x - wid, y - len), Offset(x + wid, y)))
                drawLine(dark.copy(alpha = 0.6f), Offset(x, y - len * 0.05f), Offset(x, y - len * 0.85f), strokeWidth = 0.35f * k)
            }
        }
    }

    private fun DrawScope.butterfly(x: Float, y: Float, k: Float, color: Color) {
        drawOval(color, Offset(x - 3f * k, y - 2.4f * k), Size(2.8f * k, 2.4f * k))
        drawOval(color, Offset(x + 0.2f * k, y - 2.4f * k), Size(2.8f * k, 2.4f * k))
        drawOval(lerp(color, Color.White, 0.3f), Offset(x - 2.2f * k, y - 0.2f * k), Size(2f * k, 1.6f * k))
        drawOval(lerp(color, Color.White, 0.3f), Offset(x + 0.2f * k, y - 0.2f * k), Size(2f * k, 1.6f * k))
        drawLine(c(0x4A3B2E), Offset(x, y - 2.2f * k), Offset(x, y + 1.2f * k), strokeWidth = 0.5f * k, cap = StrokeCap.Round)
    }

    /** Faixa do Hoje: céu conforme a hora, colinas e as plantas das áreas lado a lado. */
    fun banner(scope: DrawScope, hour: Int, night: Boolean, plants: List<SpeciesLook>) = with(scope) {
        val h = size.height; val w = size.width
        val k = h / TodayBanner.H
        val isNight = night || hour < 5 || hour >= 20
        val sk = sky(isNight, hour, false)
        val horizon = 44 * k
        landscape(w, horizon, k, sk, isNight, hour, 2, Random(11))
        drawRect(Brush.verticalGradient(listOf(sk.lawnTop, sk.lawnBottom), horizon, h), Offset(0f, horizon), Size(w, h - horizon))
        val step = 40 * k
        val pw = 48 * k; val ph = 56 * k
        val max = maxOf(1, ((w - 8 * k) / step).toInt())
        val shown = plants.take(max)
        val totalW = (shown.size - 1) * step + pw
        var x0 = (w - totalW) / 2
        shown.forEach { look ->
            PlantPainter.draw(this, look, Offset(x0, h - ph - 2 * k), Size(pw, ph))
            x0 += step
        }
    }

    /**
     * Canteiro de um projeto: uma jardineira de madeira clara; as flores se abrem conforme as
     * atividades são concluídas (mesma lógica do canteiro de pixels).
     */
    fun planter(scope: DrawScope, look: PlanterLook) = with(scope) {
        val k = minOf(size.width / 34f, size.height / 24f)
        val ox = (size.width - 34f * k) / 2; val oy = size.height - 24f * k
        withTransform({ translate(ox, oy); scale(k, k, pivot = Offset.Zero) }) {
            val r = Random(look.seed)
            val flower = Color(look.flower)
            val slots = 6
            val total = look.total.coerceAtLeast(0)
            val shown = if (total == 0) 0 else minOf(slots, total)
            val opened = when {
                look.finished -> slots
                total == 0 -> 0
                else -> Math.round(look.done.toFloat() / total * shown)
            }
            val plants = if (look.finished) slots else maxOf(shown, 3)
            val top = 14f
            val leafPal = listOf(c(0xA9CC86), c(0x6E9E58), c(0x3F6B3C))
            drawOval(Color.Black.copy(alpha = 0.1f), Offset(1f, 21.5f), Size(32f, 3f))
            for (i in 0 until plants) {
                val x = 4f + i * 26f / maxOf(1, plants - 1)
                val ph = 5f + r.nextFloat() * 4f
                drawLine(leafPal[2], Offset(x, top + 1f), Offset(x, top - ph), strokeWidth = 0.7f, cap = StrokeCap.Round)
                rotate(-50f, Offset(x, top - ph * 0.45f)) { drawOval(Brush.linearGradient(leafPal, Offset(x - 1f, top - ph * 0.45f - 3.5f), Offset(x + 1f, top - ph * 0.45f)), Offset(x - 1f, top - ph * 0.45f - 3.5f), Size(2f, 3.5f)) }
                rotate(50f, Offset(x, top - ph * 0.6f)) { drawOval(Brush.linearGradient(leafPal, Offset(x - 1f, top - ph * 0.6f - 3.5f), Offset(x + 1f, top - ph * 0.6f)), Offset(x - 1f, top - ph * 0.6f - 3.5f), Size(2f, 3.5f)) }
                val fy = top - ph - 0.6f
                if (i < opened && !look.planned) {
                    for (p in 0 until 5) {
                        val a = p * 2 * PI / 5 + r.nextFloat()
                        drawCircle(lerp(flower, Color.White, 0.15f), 0.95f, Offset(x + cos(a).toFloat() * 1.1f, fy + sin(a).toFloat() * 1.1f))
                    }
                    drawCircle(c(0xF6D55C), 0.65f, Offset(x, fy))
                } else if (i < shown) {
                    drawOval(leafPal[0], Offset(x - 0.8f, fy - 1f), Size(1.6f, 2.2f))
                }
            }
            // jardineira: madeira clara, cantos macios, faixa com a cor do projeto
            drawRoundRect(Brush.verticalGradient(listOf(c(0xE2C49C), c(0xC59E72)), top, 22f), Offset(1f, top), Size(32f, 8f), CornerRadius(2.2f))
            drawRoundRect(c(0x7A5638), Offset(2f, top), Size(30f, 1.3f), CornerRadius(0.6f))
            drawLine(c(0xB38B60).copy(alpha = 0.6f), Offset(2.5f, top + 4.5f), Offset(31.5f, top + 4.5f), strokeWidth = 0.35f)
            drawRoundRect(flower, Offset(13.5f, top + 2.6f), Size(7f, 3.2f), CornerRadius(1.2f))
            // musgo dos registros recentes
            for (i in 0 until look.moss.coerceAtMost(8)) {
                val mx = 3f + (i * 7 + 3) % 28
                drawCircle(c(0x8DB26A), 0.8f, Offset(mx, top + 6.6f - (i % 2) * 0.8f))
            }
        }
    }

    /** Vaso de terracota com uma muda: a ilustração dos estados vazios. */
    fun pot(scope: DrawScope, bloom: Color = c(0xE7A0B0)) = with(scope) {
        val k = minOf(size.width / 24f, size.height / 34f)
        val ox = (size.width - 24f * k) / 2; val oy = size.height - 34f * k
        withTransform({ translate(ox, oy); scale(k, k, pivot = Offset.Zero) }) {
            val leaf = listOf(c(0xA9CC86), c(0x6E9E58), c(0x3F6B3C))
            drawLine(leaf[2], Offset(12f, 24f), Offset(12.3f, 12f), strokeWidth = 0.9f, cap = StrokeCap.Round)
            rotate(-48f, Offset(12f, 19f)) { drawOval(Brush.linearGradient(leaf, Offset(10.5f, 12f), Offset(13.5f, 19f)), Offset(10.4f, 12f), Size(3.2f, 7f)) }
            rotate(52f, Offset(12.2f, 16f)) { drawOval(Brush.linearGradient(leaf, Offset(10.6f, 9.5f), Offset(13.6f, 16f)), Offset(10.6f, 9.5f), Size(3f, 6.5f)) }
            for (p in 0 until 5) {
                val a = p * 2 * PI / 5
                drawCircle(bloom, 1.3f, Offset(12.3f + cos(a).toFloat() * 1.4f, 10.6f + sin(a).toFloat() * 1.4f))
            }
            drawCircle(c(0xF6D55C), 0.9f, Offset(12.3f, 10.6f))
            drawOval(Color.Black.copy(alpha = 0.1f), Offset(4f, 32f), Size(16f, 2.4f))
            val body = Path().apply { moveTo(5f, 24.5f); lineTo(19f, 24.5f); lineTo(17.2f, 33f); quadraticTo(12f, 34f, 6.8f, 33f); close() }
            drawPath(body, Brush.horizontalGradient(listOf(c(0xE39A72), c(0xC9714A), c(0xA85A3A)), 5f, 19f))
            drawRoundRect(Brush.horizontalGradient(listOf(c(0xEBA884), c(0xC9714A)), 4f, 20f), Offset(4f, 22.5f), Size(16f, 3f), CornerRadius(1.2f))
            drawOval(c(0x6B4A2E), Offset(5.2f, 22.6f), Size(13.6f, 1.4f))
        }
    }

    // --- bichos e humores do jardim, em vetor (unidades da cena: [k] px) ---

    fun hummingbird(scope: DrawScope, k: Float, flapUp: Boolean) = with(scope) {
        val body = c(0x3E8E7A); val belly = c(0xCFE7D6); val throat = c(0xD9526B)
        val cx = 8f * k; val cy = 7f * k
        drawLine(c(0x3A2E26), Offset(cx + 4f * k, cy - 1.4f * k), Offset(cx + 8.5f * k, cy - 2.2f * k), strokeWidth = 0.6f * k, cap = StrokeCap.Round)
        drawOval(Brush.verticalGradient(listOf(body, lerp(body, belly, 0.6f)), cy - 2.5f * k, cy + 2.5f * k), Offset(cx - 4f * k, cy - 2.4f * k), Size(8f * k, 4.8f * k))
        drawCircle(body, 2.2f * k, Offset(cx + 3f * k, cy - 1.6f * k))
        drawCircle(throat, 0.9f * k, Offset(cx + 3.6f * k, cy - 0.2f * k))
        drawCircle(Color.White, 0.55f * k, Offset(cx + 3.6f * k, cy - 2.1f * k))
        drawCircle(c(0x1E1A16), 0.3f * k, Offset(cx + 3.7f * k, cy - 2.1f * k))
        val tail = Path().apply { moveTo(cx - 3.5f * k, cy); lineTo(cx - 8f * k, cy + 1.6f * k); lineTo(cx - 7.4f * k, cy - 0.8f * k); close() }
        drawPath(tail, lerp(body, Color.Black, 0.2f))
        rotate(if (flapUp) -35f else 25f, Offset(cx - 0.5f * k, cy - 1.5f * k)) {
            drawOval(Color.White.copy(alpha = 0.75f), Offset(cx - 1.5f * k, cy - 7.5f * k), Size(3f * k, 6.5f * k))
        }
    }

    fun ghost(scope: DrawScope, k: Float) = with(scope) {
        val p = Path().apply {
            moveTo(3f * k, 26f * k)
            lineTo(3f * k, 12f * k)
            cubicTo(3f * k, 3f * k, 25f * k, 3f * k, 25f * k, 12f * k)
            lineTo(25f * k, 26f * k)
            quadraticTo(22.5f * k, 23f * k, 20f * k, 26f * k); quadraticTo(17.5f * k, 29f * k, 15f * k, 26f * k)
            quadraticTo(12.5f * k, 23f * k, 10f * k, 26f * k); quadraticTo(7.5f * k, 29f * k, 5f * k, 26f * k)
            close()
        }
        drawPath(p, Brush.verticalGradient(listOf(Color.White, c(0xE6E8EE)), 4f * k, 28f * k))
        drawPath(p, c(0xB9BCC8), style = Stroke(0.6f * k))
        drawOval(c(0x3A3A48), Offset(9f * k, 11f * k), Size(2.6f * k, 3.4f * k))
        drawOval(c(0x3A3A48), Offset(16f * k, 11f * k), Size(2.6f * k, 3.4f * k))
        drawOval(c(0x3A3A48), Offset(12.2f * k, 17f * k), Size(3.4f * k, 2.4f * k))
        drawCircle(c(0xF2B6C6).copy(alpha = 0.6f), 1.3f * k, Offset(7.6f * k, 16f * k))
        drawCircle(c(0xF2B6C6).copy(alpha = 0.6f), 1.3f * k, Offset(20.4f * k, 16f * k))
    }

    /** Plaquinha de madeira clara, com cantos macios (o texto vai por cima). */
    fun sign(scope: DrawScope, k: Float, widthUnits: Int) = with(scope) {
        val w = widthUnits * k
        drawLine(c(0x9A7650), Offset(w / 2, 10f * k), Offset(w / 2, 18f * k), strokeWidth = 1.4f * k)
        drawRoundRect(Brush.verticalGradient(listOf(c(0xF3E3C6), c(0xE2C9A0)), 0f, 11f * k), Offset(0f, 0f), Size(w, 11f * k), CornerRadius(3f * k))
        drawRoundRect(c(0xB89466), Offset(0f, 0f), Size(w, 11f * k), CornerRadius(3f * k), style = Stroke(0.6f * k))
    }

    fun petal(scope: DrawScope, k: Float) = with(scope) {
        val ctr = Offset(3.5f * k, 3.5f * k)
        for (i in 0 until 5) {
            val a = i * 2 * PI / 5
            drawCircle(c(0xF7D774), 1.4f * k, Offset(ctr.x + cos(a).toFloat() * 1.5f * k, ctr.y + sin(a).toFloat() * 1.5f * k))
        }
        drawCircle(c(0xE9A23B), 0.9f * k, ctr)
    }

    fun bell(scope: DrawScope) = with(scope) {
        val k = minOf(size.width / 18f, size.height / 20f)
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            val body = Path().apply {
                moveTo(3f, 15f); quadraticTo(4.5f, 13f, 4.5f, 9f); cubicTo(4.5f, 3.5f, 13.5f, 3.5f, 13.5f, 9f)
                quadraticTo(13.5f, 13f, 15f, 15f); close()
            }
            drawPath(body, Brush.horizontalGradient(listOf(c(0xF2D27A), c(0xD8A63A), c(0xA87A22)), 3f, 15f))
            drawRoundRect(c(0xB88A2C), Offset(2.5f, 14.6f), Size(13f, 1.8f), CornerRadius(0.9f))
            drawCircle(c(0x8A6420), 1.4f, Offset(9f, 17.6f))
            drawCircle(c(0xB88A2C), 1f, Offset(9f, 3.2f))
            drawOval(Color.White.copy(alpha = 0.5f), Offset(6f, 6.5f), Size(1.6f, 4f))
        }
    }
}
