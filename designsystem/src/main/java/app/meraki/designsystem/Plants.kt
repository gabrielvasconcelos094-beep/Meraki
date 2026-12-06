package app.meraki.designsystem

import java.util.Random
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Espécies das plantas do jardim. A espécie de cada prática é fixa (vem do id). */
enum class PlantKind { Bush, Tulip, Fern, Succulent, Lavender }

/**
 * Aparência de uma planta em vaso.
 * [stage]: 0 semente, 1 broto, 2 botão, 3 em flor, 4 florida.
 * [blossoms]: sessões esperadas na semana; [open]: sessões feitas (flores abertas).
 */
data class PlantLook(
    val seed: Long,
    val stage: Int,
    val blossoms: Int,
    val open: Int,
    val resting: Boolean,
    val flower: Int,
    val pot: Int,
    val kind: PlantKind = PlantKind.entries[(seed and 0x7FFFFFFF).toInt() % PlantKind.entries.size],
)

object PlantArt {
    const val W = 24
    const val H = 34
    private const val POT_H = 9

    private val leafLight = px(0xA6D872)
    private val leafMid = px(0x6CB24A)
    private val leafDark = px(0x3F8A3A)
    private val leafLine = px(0x2A5528)
    private val dryLight = px(0xD9CDA4)
    private val dryMid = px(0xB9AA80)
    private val dryDark = px(0x958763)
    private val dryLine = px(0x6B5E45)
    private val soil = px(0x5A3B26)
    private val center = px(0xF6D55C)
    private val sparkle = px(0xFFF3B0)

    /** Desenha uma planta em vaso com a base do vaso em (x + W/2, baseY). */
    fun draw(canvas: PixelCanvas, x: Int, baseY: Int, look: PlantLook) {
        val rnd = Random(look.seed)
        val top = baseY - H
        val leaves = PixelCanvas(W, H)
        val blooms = PixelCanvas(W, H)
        val cx = W / 2
        val potTop = H - POT_H
        val mid = if (look.resting) dryMid else leafMid

        val anchors = mutableListOf<Pair<Int, Int>>()
        when (look.stage) {
            0 -> {
                leaves[cx, potTop - 1] = mid
                leaves[cx - 1, potTop - 2] = mid
            }
            1 -> {
                leaves.vline(cx, potTop - 4, potTop - 1, mid)
                leaves.rect(cx - 3, potTop - 5, 3, 2, mid)
                leaves.rect(cx + 1, potTop - 6, 3, 2, mid)
            }
            else -> {
                val s = if (look.stage == 2) 0.62f else 1f
                val full = look.stage >= 4
                when (look.kind) {
                    PlantKind.Bush -> bush(leaves, rnd, cx, potTop, s, full, mid, anchors)
                    PlantKind.Tulip -> tulip(leaves, rnd, cx, potTop, s, full, mid, anchors, look.blossoms)
                    PlantKind.Fern -> fern(leaves, rnd, cx, potTop, s, full, mid, anchors)
                    PlantKind.Succulent -> succulent(leaves, rnd, cx, potTop, s, full, mid, anchors)
                    PlantKind.Lavender -> lavender(leaves, rnd, cx, potTop, s, full, mid, anchors, look.blossoms)
                }
            }
        }
        shade(leaves, mid, if (look.resting) dryLight else leafLight, if (look.resting) dryDark else leafDark)
        texture(leaves, rnd, mid, if (look.resting) dryLight else leafLight, if (look.resting) dryDark else leafDark)

        if (!look.resting && look.stage >= 2) {
            val n = look.blossoms.coerceIn(1, 7)
            val spots = anchors.distinct().take(n)
            spots.forEachIndexed { i, (bx, by) ->
                val isOpen = i < look.open
                if (isOpen && look.stage >= 3) blossom(blooms, look.kind, bx, by, look.flower, big = look.stage >= 4)
                else bud(blooms, bx, by, if (isOpen) look.flower else darker(look.flower, 0.15f), open = isOpen)
            }
        }

        val pot = PixelCanvas(W, H)
        drawPot(pot, rnd, cx, potTop, look.pot)

        // sombra sob o vaso
        canvas.ellipse(x + cx + 0.5f, top + H - 0.5f, 7.5f, 1.6f, 0x33000000)
        canvas.draw(leaves, if (look.resting) dryLine else leafLine, x, top)
        canvas.draw(pot, darker(look.pot, 0.55f), x, top)
        canvas.draw(blooms, darker(look.flower, 0.5f).let { if (look.flower == WHITE) px(0x8A96A0) else it }, x, top)
        if (look.stage >= 4 && !look.resting) {
            repeat(2) {
                val sx = x + 2 + rnd.nextInt(W - 4)
                val sy = top + 2 + rnd.nextInt(8)
                if (canvas[sx, sy] == 0) { canvas[sx, sy] = sparkle; canvas[sx - 1, sy] = 0x88FFF3B0.toInt(); canvas[sx + 1, sy] = 0x88FFF3B0.toInt() }
            }
        }
    }

    val WHITE = px(0xFFFFFF)

    /** Sombreamento automático: luz em cima, sombra embaixo. */
    private fun shade(c: PixelCanvas, mid: Int, light: Int, dark: Int) {
        val copy = c.pixels.copyOf()
        for (j in 0 until c.height) for (i in 0 until c.width) {
            val v = copy[j * c.width + i]
            if (v != mid) continue
            val above = if (j > 0) copy[(j - 1) * c.width + i] else 0
            val below = if (j < c.height - 1) copy[(j + 1) * c.width + i] else 0
            val left = if (i > 0) copy[j * c.width + i - 1] else 0
            when {
                above == 0 && (left == 0 || (i + j) % 2 == 0) -> c[i, j] = light
                below == 0 -> c[i, j] = dark
                above == 0 -> c[i, j] = light
            }
        }
    }

    /** Textura de folhagem: pequenas nervuras escuras com um brilho logo acima. */
    private fun texture(c: PixelCanvas, r: Random, mid: Int, light: Int, dark: Int) {
        for (j in 1 until c.height - 1) for (i in 1 until c.width - 1) {
            if (c[i, j] != mid || c[i, j - 1] == 0 || c[i, j + 1] == 0 || c[i - 1, j] == 0 || c[i + 1, j] == 0) continue
            val roll = r.nextInt(100)
            if (roll < 9) { c[i, j] = dark; if (c[i - 1, j - 1] == mid) c[i - 1, j - 1] = light }
            else if (roll < 13) c[i, j] = light
        }
    }

    private fun thick(c: PixelCanvas, x0: Int, y0: Int, x1: Int, y1: Int, col: Int) {
        c.line(x0, y0, x1, y1, col)
        c.line(x0 + 1, y0, x1 + 1, y1, col)
    }

    private fun bush(c: PixelCanvas, r: Random, cx: Int, potTop: Int, s: Float, full: Boolean, mid: Int, anchors: MutableList<Pair<Int, Int>>) {
        val cy = potTop - 6.5f * s
        c.ellipse(cx + 0.5f, cy, 8.5f * s, 6.5f * s, mid)
        c.ellipse(cx - 4f * s, cy + 3f * s, 5f * s, 4f * s, mid)
        c.ellipse(cx + 5f * s, cy + 3f * s, 4.5f * s, 3.5f * s, mid)
        if (full) c.ellipse(cx + 2f, cy - 5f, 5f, 3.5f, mid)
        // pequenos recortes para parecer folhagem
        repeat(6) {
            val a = Math.toRadians(180.0 + r.nextInt(180)).toFloat()
            val x = (cx + cos(a) * 8.5f * s).roundToInt(); val y = (cy + sin(a) * 6.5f * s).roundToInt()
            c[x, y] = 0
        }
        val order = listOf(250, 300, 200, 330, 230, 280, 210, 315, 265)
        order.forEach { deg ->
            val a = Math.toRadians(deg.toDouble()).toFloat()
            anchors += (cx + cos(a) * 6f * s).roundToInt() to (cy + sin(a) * 4.5f * s + (if (full) -1 else 0)).roundToInt()
        }
    }

    private fun tulip(c: PixelCanvas, r: Random, cx: Int, potTop: Int, s: Float, full: Boolean, mid: Int, anchors: MutableList<Pair<Int, Int>>, n: Int) {
        val stems = n.coerceIn(2, 5)
        for (i in 0 until stems) {
            val tx = cx + ((i - (stems - 1) / 2f) * 3.2f).roundToInt()
            val ty = potTop - ((12 + r.nextInt(5) + (if (i % 2 == 0) 2 else 0)) * s).roundToInt()
            c.line(cx + (tx - cx) / 3, potTop, tx, ty, mid)
            anchors += tx to ty - 1
        }
        // folhas longas na base
        thick(c, cx - 1, potTop, cx - 6, potTop - (9 * s).roundToInt(), mid)
        thick(c, cx, potTop, cx + 5, potTop - (8 * s).roundToInt(), mid)
        if (full) thick(c, cx, potTop, cx - 2, potTop - 11, mid)
        repeat(4) { anchors += (cx - 6 + r.nextInt(12)) to (potTop - (14 * s).roundToInt() - r.nextInt(3)) }
    }

    private fun fern(c: PixelCanvas, r: Random, cx: Int, potTop: Int, s: Float, full: Boolean, mid: Int, anchors: MutableList<Pair<Int, Int>>) {
        val blades = if (full) 9 else 7
        for (b in 0 until blades) {
            val t = b / (blades - 1f)
            val angle = Math.toRadians(-145.0 + 110.0 * t).toFloat()
            val len = (if (b == blades / 2) 14f else 9f + r.nextInt(4)) * s
            var px0 = cx.toFloat(); var py0 = potTop.toFloat()
            var a = angle
            val steps = len.toInt().coerceAtLeast(3)
            for (k in 0 until steps) {
                val nx = px0 + cos(a); val ny = py0 + sin(a)
                c[nx.roundToInt(), ny.roundToInt()] = mid
                if (k < steps - 3) c[nx.roundToInt(), ny.roundToInt() + 1] = mid
                // folíolos
                if (k % 2 == 1 && k < steps - 1) c[(nx - sin(a) * 1.5f).roundToInt(), (ny + cos(a) * 1.5f).roundToInt()] = mid
                px0 = nx; py0 = ny
                a += if (angle < -Math.PI / 2) -0.08f else 0.08f // arqueia para fora
            }
            anchors += px0.roundToInt() to py0.roundToInt()
        }
        anchors.shuffle(r)
    }

    private fun succulent(c: PixelCanvas, r: Random, cx: Int, potTop: Int, s: Float, full: Boolean, mid: Int, anchors: MutableList<Pair<Int, Int>>) {
        val leaves = if (full) 9 else 7
        for (i in 0 until leaves) {
            val t = i / (leaves - 1f)
            val a = Math.toRadians(-175.0 + 170.0 * t).toFloat()
            val len = (if (i == leaves / 2) 7f else 6f + (i % 2) * 2f) * s
            val bx = cx + 0.5f; val by = potTop - 1f
            for (k in 0..len.toInt()) {
                val w = ((1f - k / len) * 2.8f).coerceAtLeast(0.6f)
                c.ellipse(bx + cos(a) * k, by + sin(a) * k, w, w, mid)
            }
        }
        // haste da flor
        val h = (17 * s).roundToInt()
        c.line(cx, potTop - 4, cx + 1, potTop - h, mid)
        anchors += (cx + 1) to (potTop - h)
        anchors += (cx - 1) to (potTop - h + 3)
        anchors += (cx + 3) to (potTop - h + 4)
        anchors += (cx - 2) to (potTop - h + 6)
        anchors += (cx + 3) to (potTop - h + 1)
        anchors += (cx - 3) to (potTop - h + 1)
        anchors += (cx + 4) to (potTop - h + 7)
    }

    private fun lavender(c: PixelCanvas, r: Random, cx: Int, potTop: Int, s: Float, full: Boolean, mid: Int, anchors: MutableList<Pair<Int, Int>>, n: Int) {
        val stems = maxOf(n, 5).coerceAtMost(8)
        for (i in 0 until stems) {
            val t = i / (stems - 1f)
            val tx = cx + ((t - 0.5f) * 14f * s).roundToInt()
            val ty = potTop - ((13 + r.nextInt(5)) * s).roundToInt()
            c.line(cx, potTop, tx, ty, mid)
            anchors += tx to ty
        }
        // tufo de folhas finas na base
        for (k in -4..4) c.line(cx, potTop, cx + k, potTop - 3 - (4 - kotlin.math.abs(k)) / 2, mid)
    }

    private fun blossom(c: PixelCanvas, kind: PlantKind, x: Int, y: Int, color: Int, big: Boolean) {
        val shade = darker(color, 0.18f)
        val hi = lighter(color, 0.35f)
        when (kind) {
            PlantKind.Tulip -> {
                c[x - 1, y - 3] = color; c[x + 1, y - 3] = color; c[x, y - 3] = hi
                c.rect(x - 1, y - 2, 3, 2, color)
                c[x, y - 2] = hi
                c[x - 1, y] = shade; c[x, y] = shade; c[x + 1, y] = shade
                if (big) { c[x - 2, y - 3] = color; c[x + 2, y - 3] = color; c.rect(x - 2, y - 2, 5, 2, color); c[x - 1, y - 2] = hi; c[x - 2, y] = shade; c[x + 2, y] = shade }
            }
            PlantKind.Lavender -> {
                for (k in 0 until (if (big) 5 else 4)) {
                    c[x, y - k] = if (k % 2 == 0) color else shade
                    if (k in 1..3) { c[x - 1, y - k] = if (k % 2 == 1) color else shade; c[x + 1, y - k + 1] = color }
                }
                c[x, y - (if (big) 5 else 4)] = hi
            }
            else -> {
                // flor de cinco pétalas, 3×3 (5×5 quando florida)
                c[x, y - 1] = hi; c[x - 1, y] = color; c[x + 1, y] = color; c[x - 1, y + 1] = shade; c[x + 1, y + 1] = shade
                c[x - 1, y - 1] = color; c[x + 1, y - 1] = color; c[x, y + 1] = shade
                c[x, y] = center
                if (big) {
                    c[x, y - 2] = hi; c[x - 2, y - 1] = color; c[x + 2, y - 1] = color; c[x - 2, y] = color; c[x + 2, y] = color
                    c[x - 1, y + 2] = shade; c[x + 1, y + 2] = shade; c[x - 2, y + 1] = shade; c[x + 2, y + 1] = shade
                    c[x - 1, y - 2] = color; c[x + 1, y - 2] = color
                }
            }
        }
    }

    private fun bud(c: PixelCanvas, x: Int, y: Int, color: Int, open: Boolean) {
        c[x, y] = color
        c[x, y - 1] = if (open) lighter(color, 0.2f) else color
        c[x, y + 1] = leafDark
    }

    private fun drawPot(c: PixelCanvas, r: Random, cx: Int, potTop: Int, color: Int) {
        val hi = lighter(color, 0.28f)
        val sh = darker(color, 0.18f)
        val deep = darker(color, 0.4f)
        val left = cx - 7
        // borda
        c.rect(left, potTop, 15, 3, hi)
        c.hline(left, left + 14, potTop + 2, color)
        c.rect(left + 2, potTop, 11, 1, soil)
        // corpo afunilado
        for (j in 3 until POT_H) {
            val inset = 1 + (j - 3) / 3
            c.hline(left + inset, left + 14 - inset, potTop + j, color)
            c[left + inset, potTop + j] = hi
            c[left + 14 - inset, potTop + j] = sh
            c[left + 13 - inset, potTop + j] = sh
        }
        // padrão do vaso
        when (r.nextInt(4)) {
            0 -> for (i in 0..10) c[left + 2 + i, potTop + 5 + (i % 2)] = deep // zigue-zague
            1 -> for (i in 0..3) c[left + 3 + i * 3, potTop + 5] = hi // bolinhas
            2 -> c.hline(left + 2, left + 12, potTop + 4, deep) // faixa
            else -> {}
        }
    }
}
