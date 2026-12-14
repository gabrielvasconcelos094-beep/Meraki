package app.meraki.ui.focus.care

import app.meraki.core.model.CareAct
import app.meraki.core.model.CareStep
import app.meraki.designsystem.PixelCanvas
import app.meraki.designsystem.Sprites
import app.meraki.designsystem.darker
import app.meraki.designsystem.lighter
import app.meraki.designsystem.px
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Cenas de cuidado em pixel art (D-046): 80 × 72 pixels, ampliados sem suavização. Quadros em passos
 * (a cada ~140 ms), como num jogo antigo; nada de interpolação. Camadas: cenário, luz (atrás da
 * planta), a planta e o primeiro plano com os cuidados.
 */
internal object CarePixel {
    const val W = 80
    const val H = 72
    /** Linha do chão (a base da planta de 48 × 56 pixels) e o centro. */
    const val GROUND = 68
    const val CX = 40
    const val PLANT_W = 48
    const val PLANT_H = 56
    const val PLANT_TOP = GROUND - PLANT_H

    private val ink = px(0x2E2A1E)

    /** Copa em pixels (escala 0,48 da grade vetorial). */
    class Crown(val top: Int, val half: Int, val height: Int) {
        val mid get() = top + (height * 0.4f).toInt()
    }
    fun crown(c: app.meraki.ui.focus.care.Crown) = Crown(
        GROUND - (c.height * 0.48f).roundToInt(), (c.half * 0.48f).roundToInt().coerceAtLeast(2), (c.height * 0.48f).roundToInt(),
    )

    // ---------- cenário ----------

    fun backdrop(night: Boolean): PixelCanvas = PixelCanvas(W, H).apply {
        val sky = if (night) listOf(0x18223F, 0x1E2B4C, 0x25355A, 0x2D4066, 0x364B72, 0x3F5779, 0x496580)
        else listOf(0x7CC3E8, 0x8CCBEC, 0x9DD4EF, 0xAEDCF1, 0xC0E4F2, 0xD2ECF2, 0xE3F2EE)
        for (y in 0 until 62) rect(0, y, W, 1, px(sky[(y * sky.size / 62).coerceAtMost(sky.size - 1)].toLong()))
        if (night) {
            for (i in 0 until 22) { val x = (i * 37 + 9) % 78 + 1; val y = (i * 23 + 4) % 40 + 2; this[x, y] = px(if (i % 4 == 0) 0xFFF6D0 else 0x9FB0D8) }
        } else {
            cloud(54, 9, 7); cloud(18, 24, 5); cloud(66, 30, 4)
        }
        val far = px(if (night) 0x2A4A52 else 0x93CC84); val near = px(if (night) 0x234038 else 0x73B858)
        for (x in 0 until W) {
            val fy = (50 + 4 * sin(x * 0.11 + 0.5) + 2 * sin(x * 0.29)).toInt()
            rect(x, fy, 1, 22, far)
            val ny = (56 + 3 * sin(x * 0.085 + 2.0) + sin(x * 0.31)).toInt()
            rect(x, ny, 1, 16, near)
        }
        // gramado
        val lawn = px(if (night) 0x2B5A3C else 0x5FAA48); val lawnDark = px(if (night) 0x214530 else 0x4A9238); val lawnLight = px(if (night) 0x366B47 else 0x7CC25C)
        rect(0, 62, W, 10, lawn)
        rect(0, 69, W, 3, lawnDark)
        for (i in 0 until 34) {
            val x = (i * 53 + 7) % 78 + 1; val y = 63 + (i * 17) % 7
            if (abs(x - CX) < 22 && y > 63) continue
            this[x, y] = lawnLight; this[x, y - 1] = lawnLight
        }
        // flores miúdas
        for ((x, y, c) in listOf(Triple(8, 66, 0xF4E36A), Triple(14, 64, 0xFFFFFF), Triple(66, 65, 0xF59AB0), Triple(72, 67, 0xF4E36A), Triple(5, 69, 0xF59AB0))) {
            this[x, y] = px(c.toLong()); this[x, y + 1] = px(0x3F7A38)
        }
        // monte de terra
        val soil = px(0x6B4A2E); val soilLight = px(0x8A6440); val soilDark = px(0x4E321D)
        ellipse(CX.toFloat(), (GROUND - 0.5f), 17f, 2.6f, soilDark)
        ellipse(CX.toFloat(), (GROUND - 1.2f), 16f, 2.2f, soil)
        for (i in 0 until 8) this[CX - 12 + i * 3, GROUND - 2 + (i % 2)] = soilLight
    }

    private fun PixelCanvas.cloud(cx: Int, cy: Int, r: Int) {
        val c = px(0xFFFFFF); val s = px(0xDCEBF2)
        ellipse(cx.toFloat(), cy + 1f, r + 3f, 2f, s)
        ellipse(cx.toFloat(), cy.toFloat(), r + 2f, 2f, c)
        ellipse(cx - r * 0.35f, cy - 1.5f, r * 0.55f, 2f, c)
        ellipse(cx + r * 0.3f, cy - 2f, r * 0.45f, 2.2f, c)
    }

    /** Terra de uma atividade sem planta: canteiro vazio com plaquinha. */
    fun emptyBed(): PixelCanvas = PixelCanvas(W, H).apply {
        val soilDark = px(0x4E321D); val soil = px(0x6B4A2E); val wood = px(0x8A5A34); val tag = px(0xF4E2B8)
        ellipse(CX.toFloat(), GROUND - 1f, 11f, 2.6f, soilDark)
        ellipse(CX.toFloat(), GROUND - 1.6f, 10f, 2f, soil)
        rect(CX + 8, GROUND - 14, 1, 14, wood)
        val tg = PixelCanvas(11, 7).apply { rect(0, 0, 11, 7, tag); rect(2, 3, 7, 1, px(0xC9A878)) }
        draw(tg, outline = ink, dx = CX + 4, dy = GROUND - 22)
    }

    // ---------- luz (atrás da planta) ----------

    fun behind(step: CareStep, frame: Int, crown: Crown, night: Boolean): PixelCanvas = PixelCanvas(W, H).apply {
        if (step.act != CareAct.Light) return@apply
        val a = px(if (night) 0xCBD8F0 else 0xFFF3B0)
        val sx = 14; val sy = 14
        val tx = CX; val ty = crown.mid
        val pulse = frame % 6 < 3
        for (y in sy until minOf(GROUND - 12, ty + 2)) {
            val u = (y - sy).toFloat() / (ty - sy).coerceAtLeast(1)
            val centerX = sx + (tx - sx) * u
            val halfW = 3 + u * (crown.half + 2) * 0.7f
            for (x in (centerX - halfW).toInt()..(centerX + halfW).toInt()) {
                if ((x + y + (if (pulse) 0 else 1)) % 2 == 0 && y > sy + 7) this[x, y] = a
            }
        }
    }

    // ---------- primeiro plano ----------

    fun front(step: CareStep, frame: Int, crown: Crown, night: Boolean, moving: Boolean): PixelCanvas = PixelCanvas(W, H).apply {
        val f = if (moving) frame else 2
        val t = if (moving) step.fraction else 0.55f
        val enter = if (moving) smooth(minOf(t / 0.14f, (1f - t) / 0.14f)) else 1f
        when (step.act) {
            CareAct.Light -> sun(f, night)
            CareAct.Rest -> { sun(f, night, small = true); motes(f, crown, 4) }
            CareAct.Water -> water(f, t, crown, enter)
            CareAct.Soil -> soil(f, crown, enter)
            CareAct.Leaves -> leaves(f, crown, enter)
            CareAct.Breeze -> breeze(f, enter, night)
        }
        if (step.act == CareAct.Light) motes(f, crown, 7)
    }

    private fun PixelCanvas.sun(frame: Int, night: Boolean, small: Boolean = false) {
        val cx = 14f; val cy = 14f
        val r = if (small) 3f else 5f
        if (night) {
            ellipse(cx, cy, r, r, px(0xF3F0DC)); ellipse(cx + 1.5f, cy - 1f, r * 0.75f, r * 0.75f, px(0x25355A)); ellipse(cx - 0.5f, cy, r * 0.7f, r * 0.7f, px(0xFFFCEB))
            ellipse(cx + 2.5f, cy - 1.5f, r * 0.7f, r * 0.7f, px(0x25355A))
            return
        }
        if (!small) {
            val long = if (frame % 4 < 2) 5 else 3; val short = if (frame % 4 < 2) 3 else 5
            val dirs = listOf(0 to -1, 1 to -1, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1)
            dirs.forEachIndexed { i, (dx, dy) ->
                val len = if (i % 2 == 0) long else short
                for (s in 0 until len) { this[(cx + dx * (r + 2 + s)).toInt(), (cy + dy * (r + 2 + s)).toInt()] = px(0xF6A91E) }
            }
        }
        val disc = PixelCanvas(W, H).apply { ellipse(cx, cy, r, r, px(0xF8C732)); ellipse(cx - 0.8f, cy - 0.8f, r * 0.62f, r * 0.62f, px(0xFFE680)) }
        draw(disc, outline = px(0xB86A12))
    }

    private fun PixelCanvas.motes(frame: Int, crown: Crown, n: Int) {
        for (i in 0 until n) {
            val u = ((frame * 0.07f + i * 0.143f) % 1f)
            val x = (22 + (CX - 22) * u + sin(u * 9f + i) * 3f).toInt() + (i % 3) * 3
            val y = (26 + (crown.mid - 22) * u + cos(u * 7f + i) * 2f).toInt()
            if (u in 0.12f..0.88f) this[x, y] = px(if (i % 2 == 0) 0xFFF3B0 else 0xFFFFFF)
        }
    }

    // água ----------------------------------------------------------------------------------------
    private fun PixelCanvas.water(frame: Int, t: Float, crown: Crown, enter: Float) {
        val tilt = smooth((t - 0.1f) / 0.15f) * (1f - smooth((t - 0.82f) / 0.12f))
        val tx = (CX + 14 + crown.half / 3).coerceAtMost(62); val ty = (crown.top - 6).coerceIn(14, 46)
        val cx = tx + ((1f - enter) * 34).toInt(); val cy = ty - ((1f - enter) * 8).toInt()
        val angle = -30f * (tilt * 3).roundToInt() / 3f
        // terra molhada
        val wet = smooth((t - 0.2f) / 0.5f) * (1f - smooth((t - 0.9f) / 0.1f))
        if (wet > 0.2f) for (i in -13..13 step 2) { this[CX + i, GROUND - 2 + (i and 1)] = px(0x3A2415) }
        val can = rotate(canSprite(), angle)
        val ox = cx - can.width / 2; val oy = cy - can.height / 2
        // bico no mundo (a ponta do chuveiro)
        val a = angle * PI.toFloat() / 180f
        val lx = -8f; val ly = -4f
        val tipX = cx + (lx * cos(a) - ly * sin(a)).roundToInt(); val tipY = cy + (lx * sin(a) + ly * cos(a)).roundToInt()
        if (tilt > 0.5f) {
            for (i in 0 until 6) {
                val u = ((frame + i * 2) % 12) / 12f
                val x = tipX - (u * 2f).toInt() + (i % 2); val y = tipY + 2 + (u * (GROUND - 3 - tipY)).toInt()
                this[x, y] = px(0x3FA9E0); this[x, y + 1] = px(0xBFE8FA)
                if (u > 0.9f) { this[x - 2, GROUND - 2] = px(0xBFE8FA); this[x + 2, GROUND - 2] = px(0xBFE8FA) }
            }
        }
        draw(can, outline = ink, dx = ox, dy = oy)
    }

    private fun canSprite(): PixelCanvas = PixelCanvas(22, 16).apply {
        val b = px(0x6FAE8E); val l = px(0xB7DEC9); val d = px(0x3F7F66); val m = px(0xE8C45A)
        rect(8, 5, 10, 9, b); rect(8, 5, 2, 9, l); rect(16, 5, 2, 9, d); rect(8, 4, 10, 1, d); rect(8, 9, 10, 1, d)
        line(8, 12, 2, 6, b); line(8, 13, 3, 7, d); line(8, 11, 2, 5, b)
        rect(0, 3, 3, 2, m); rect(1, 2, 2, 1, m)
        line(18, 6, 20, 6, d); line(20, 6, 20, 12, d); line(20, 12, 18, 12, d)
    }

    // terra ---------------------------------------------------------------------------------------
    private fun PixelCanvas.soil(frame: Int, crown: Crown, enter: Float) {
        val bob = if (frame % 4 < 2) 0 else 2
        val bx = CX - 24 - crown.half.coerceAtMost(8) / 2 - ((1f - enter) * 20).toInt()
        val by = GROUND - 25 + bob - ((1f - enter) * 8).toInt()
        val t = trowelSprite()
        draw(t, outline = ink, dx = bx, dy = by)
        // torrões
        for (i in 0 until 5) {
            val u = ((frame + i * 2) % 8) / 8f
            val x = bx + 12 + (i - 2) * 2 + (u * 6).toInt(); val y = GROUND - 1 - (sin(u * PI.toFloat()) * (5 + i % 3)).toInt()
            if (enter > 0.5f) this[x, y] = px(if (i % 2 == 0) 0x6B4A2E else 0x8A6440)
        }
        if (enter > 0.5f) for (i in -9..9 step 3) this[CX + i, GROUND - 2 + (i and 1)] = px(0x8A6440)
    }

    /** Pazinha já inclinada (ponta para baixo e à esquerda): lâmina em gota, virola e cabo laranja. 24×24. */
    private fun trowelSprite(): PixelCanvas = PixelCanvas(24, 24).apply {
        val wood = px(0xC9702F); val woodHi = px(0xE59A55); val steel = px(0xCFCFC4); val steelHi = px(0xFFFFFF); val steelLo = px(0x8E8E82)
        val tx = 4f; val ty = 21f; val ux = 0.565f; val uy = -0.825f; val nx = 0.825f; val ny = 0.565f
        fun plot(t: Float, w: Float, c: Int) { this[(tx + ux * t + nx * w).roundToInt(), (ty + uy * t + ny * w).roundToInt()] = c }
        var t = 0f
        while (t <= 10.5f) {
            val hw = if (t < 8f) 0.7f + 2.6f * kotlin.math.sqrt(t / 8f) else 3.3f - (t - 8f) * 0.9f
            var w = -hw
            while (w <= hw) { plot(t, w, if (w < -hw * 0.35f) steelHi else if (w > hw * 0.45f) steelLo else steel); w += 0.5f }
            t += 0.5f
        }
        t = 10.5f
        while (t <= 12.5f) { var w = -1f; while (w <= 1f) { plot(t, w, steelLo); w += 0.5f }; t += 0.5f }
        t = 12.5f
        while (t <= 20f) { var w = -1.6f; while (w <= 1.6f) { plot(t, w, if (w < -0.5f) woodHi else wood); w += 0.5f }; t += 0.5f }
    }

    // folhas --------------------------------------------------------------------------------------
    private fun PixelCanvas.leaves(frame: Int, crown: Crown, enter: Float) {
        val open = frame % 4 < 2
        val px0 = (CX - crown.half - 16).coerceAtLeast(6) - ((1f - enter) * 14).toInt()
        val py0 = (crown.top + crown.height / 3).coerceIn(22, GROUND - 28)
        draw(shearsSprite(open), outline = ink, dx = px0, dy = py0)
        // folhinha seca
        val u = (frame % 14) / 14f
        val lx = px0 + 12 + (sin(u * 6f) * 3f).toInt(); val ly = py0 + 6 + (u * (GROUND - py0 - 10)).toInt()
        if (enter > 0.4f && u < 0.9f) { this[lx, ly] = px(0xE0A82A); this[lx + 1, ly] = px(0xB77E1E); this[lx, ly + 1] = px(0xB77E1E) }
        // brilho nas folhas
        for (i in 0 until 4) {
            val x = CX + (((i * 37) % 9) - 4) * (crown.half / 5 + 1); val y = crown.top + 3 + ((i * 23) % 10) * crown.height / 14
            val ph = (frame + i * 3) % 8
            if (enter > 0.4f) when (ph) {
                1, 5 -> this[x, y] = px(0xFFFFFF)
                2, 4 -> { this[x, y] = px(0xFFFFFF); this[x - 1, y] = px(0xFFF3B0); this[x + 1, y] = px(0xFFF3B0); this[x, y - 1] = px(0xFFF3B0); this[x, y + 1] = px(0xFFF3B0) }
                3 -> { this[x, y] = px(0xFFFFFF); this[x - 1, y] = px(0xFFFFFF); this[x + 1, y] = px(0xFFFFFF); this[x, y - 1] = px(0xFFFFFF); this[x, y + 1] = px(0xFFFFFF); this[x - 2, y] = px(0xFFF3B0); this[x + 2, y] = px(0xFFF3B0) }
            }
        }
    }

    /** Tesoura de poda já inclinada (pontas para cima e à direita, em direção à copa): lâminas cruzadas e argolas vermelhas. 32×32. */
    private fun shearsSprite(open: Boolean): PixelCanvas = PixelCanvas(32, 32).apply {
        val steel = px(0xCFCFC4); val steelLo = px(0x8E8E82); val red = px(0xE0405A); val redHi = px(0xF58A9A)
        val cs = cos(Math.toRadians(50.0)).toFloat(); val sn = sin(Math.toRadians(50.0)).toFloat()
        val pxc = 16f; val pyc = 17f
        fun rx(x: Float, y: Float) = pxc + x * cs - y * sn
        fun ry(x: Float, y: Float) = pyc + x * sn + y * cs
        fun seg(x0: Float, y0: Float, x1: Float, y1: Float, c: Int, w: Int) {
            val ax = rx(x0, y0); val ay = ry(x0, y0); val bx = rx(x1, y1); val by = ry(x1, y1)
            for (o in 0 until w) line(ax.roundToInt() + o, ay.roundToInt(), bx.roundToInt() + o, by.roundToInt(), c)
        }
        val a = if (open) 4.2f else 0.9f
        // lâminas (o fio de dentro mais escuro) e cabos que se cruzam no parafuso
        seg(-0.3f, 0f, -a, -13f, steel, 2); seg(0.7f, 0f, -a + 1f, -13f, steelLo, 1)
        seg(0.3f, 0f, a, -13f, steel, 2); seg(1.3f, 0f, a + 1f, -13f, steelLo, 1)
        seg(0f, 1f, 3.6f, 8f, steelLo, 2); seg(0f, 1f, -3.6f, 8f, steelLo, 2)
        for ((hx, hy) in listOf(4.6f to 11.6f, -4.6f to 11.6f)) {
            ellipse(rx(hx, hy), ry(hx, hy), 3.2f, 3.2f, red)
            ellipse(rx(hx, hy), ry(hx, hy), 1.3f, 1.3f, 0)
            this[(rx(hx, hy) - 2).roundToInt(), (ry(hx, hy) - 2).roundToInt()] = redHi
        }
        this[pxc.roundToInt(), pyc.roundToInt()] = steelLo; this[pxc.roundToInt() + 1, pyc.roundToInt()] = steelLo
    }

    // brisa ---------------------------------------------------------------------------------------
    private fun PixelCanvas.breeze(frame: Int, enter: Float, night: Boolean) {
        for (i in 0 until 3) {
            val u = ((frame * 0.045f + i * 0.33f) % 1f)
            val x = (-14 + 110 * u).toInt(); val y = 18 + i * 14
            for (s in 0 until 10) this[x + s, y + (if (s > 6) -1 else 0)] = px(if (night) 0xCFE0EA else 0xFFFFFF)
        }
        for (i in 0 until 5) {
            val u = ((frame * 0.03f + i * 0.2f) % 1f)
            val x = (-4 + 88 * u).toInt(); val y = 22 + (i * 11) % 36 + (sin(u * 8f + i) * 5f).toInt()
            this[x, y] = px(0xF59AB0); this[x + 1, y + (if (frame % 2 == 0) 0 else 1)] = px(0xE06A8C)
        }
        val u = ((frame * 0.022f) % 1f)
        val hb = Sprites.hummingbird(frame)
        draw(hb, outline = null, dx = (-16 + 110 * u).toInt(), dy = 20 + (sin(u * 7f) * 9f).toInt())
    }

    // ---------- utilidades ----------

    private fun smooth(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

    /** Gira um sprite por amostragem do vizinho mais próximo (o resultado continua em pixels). */
    fun rotate(src: PixelCanvas, degrees: Float): PixelCanvas {
        if (abs(degrees) < 0.5f) return src
        val a = degrees * PI.toFloat() / 180f
        val ca = cos(a); val sa = sin(a)
        val size = (kotlin.math.hypot(src.width.toFloat(), src.height.toFloat())).toInt() + 2
        val out = PixelCanvas(size, size)
        val sx = src.width / 2f; val sy = src.height / 2f; val ox = size / 2f; val oy = size / 2f
        for (j in 0 until size) for (i in 0 until size) {
            val dx = i + 0.5f - ox; val dy = j + 0.5f - oy
            val x = (dx * ca + dy * sa + sx).toInt(); val y = (-dx * sa + dy * ca + sy).toInt()
            if (x in 0 until src.width && y in 0 until src.height) out[i, j] = src[x, y]
        }
        return out
    }
}
