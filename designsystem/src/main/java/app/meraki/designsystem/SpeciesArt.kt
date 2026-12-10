package app.meraki.designsystem

import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Aparência da planta de uma área.
 * [species]: chave da espécie (mesmas chaves de `Species` no domínio).
 * [stage]: 0 semente, 1 muda, 2 jovem, 3 adulta, 4 auge (flores lindas ou frutos grandes).
 * [health]: 0 saudável, 1 doente, 2 muito doente, 3 morta.
 */
data class SpeciesLook(
    val species: String,
    val stage: Int,
    val health: Int,
    val seed: Long,
    /** Com sede: folhas um pouco caídas e desbotadas (só no estilo orgânico). */
    val thirsty: Boolean = false,
)

/** Desenho procedural das 15 espécies do jardim, em pixel art. */
object SpeciesArt {
    const val W = 48
    const val H = 56

    val keys = listOf(
        "cacto", "goiabeira", "mangueira", "roseira", "begonia", "girassol", "margarida", "lirio",
        "cajueiro", "ipe_amarelo", "ipe_rosa", "flamboyant", "alecrim_dourado", "jaqueira", "laranjeira",
    )

    private val outline = px(0x2E2A1E)
    private val soil = px(0x6B4A2E); private val soilLight = px(0x8A6440); private val soilDark = px(0x4E321D)
    private val bark = px(0x8A5A34); private val barkLight = px(0xAD7A4C); private val barkDark = px(0x5E3B20)
    private val deadWood = px(0x8C8274); private val deadLight = px(0xACA393); private val deadDark = px(0x5F574C)
    private val sickTint = px(0xD7C14A); private val verySickTint = px(0xA9773E)
    private val sparkle = px(0xFFF3B0)

    private class Leaf(val mid: Int, val light: Int, val dark: Int)

    private val greens = mapOf(
        "cacto" to Leaf(px(0x5DA548), px(0x8CCB63), px(0x3B7A34)),
        "goiabeira" to Leaf(px(0x6DB04C), px(0x9DD06E), px(0x4A8A3B)),
        "mangueira" to Leaf(px(0x3E8A3C), px(0x62AE4E), px(0x2A6430)),
        "roseira" to Leaf(px(0x4F9A44), px(0x7DC05C), px(0x33723A)),
        "begonia" to Leaf(px(0x58A04A), px(0x8ECB68), px(0x3B7838)),
        "girassol" to Leaf(px(0x5FA845), px(0x8FD064), px(0x3E7F35)),
        "margarida" to Leaf(px(0x5CA64A), px(0x8ACB66), px(0x3C7C38)),
        "lirio" to Leaf(px(0x4E9E4E), px(0x7EC46C), px(0x33743A)),
        "cajueiro" to Leaf(px(0x5A9E42), px(0x88C460), px(0x3C7634)),
        "ipe_amarelo" to Leaf(px(0x6AAA48), px(0x98CC68), px(0x4A853A)),
        "ipe_rosa" to Leaf(px(0x6AAA48), px(0x98CC68), px(0x4A853A)),
        "flamboyant" to Leaf(px(0x5EA846), px(0x8FD06A), px(0x3F8238)),
        "alecrim_dourado" to Leaf(px(0xB8C24A), px(0xE2E27A), px(0x8C9A36)),
        "jaqueira" to Leaf(px(0x37803A), px(0x58A44A), px(0x245C2C)),
        "laranjeira" to Leaf(px(0x4C9A40), px(0x78C05A), px(0x33733A)),
    )

    /** Desenha a planta com a base no chão em (x + W/2, baseY). */
    fun draw(canvas: PixelCanvas, x: Int, baseY: Int, look: SpeciesLook) {
        val r = Random(look.seed)
        val layer = PixelCanvas(W, H)
        val wood = PixelCanvas(W, H)
        val deco = PixelCanvas(W, H)
        val ground = H - 3
        val cx = W / 2
        val g0 = greens[look.species] ?: greens.getValue("goiabeira")
        val g = when (look.health) {
            1 -> Leaf(mix(g0.mid, sickTint, 0.45f), mix(g0.light, sickTint, 0.45f), mix(g0.dark, verySickTint, 0.35f))
            2 -> Leaf(mix(g0.mid, verySickTint, 0.62f), mix(g0.light, sickTint, 0.6f), mix(g0.dark, verySickTint, 0.6f))
            else -> g0
        }
        val dead = look.health >= 3
        val stage = look.stage.coerceIn(0, 4)

        // terra
        canvas.ellipse(x + cx.toFloat(), baseY - 1.5f, 9f, 2.5f, soilDark)
        canvas.ellipse(x + cx.toFloat(), baseY - 2f, 8f, 2f, soil)
        canvas.hline(x + cx - 5, x + cx + 3, baseY - 3, soilLight)

        if (stage == 0) {
            // semente: um montinho e o primeiro par de folhas
            if (!dead) {
                layer.vline(cx, ground - 3, ground - 1, g.mid)
                layer.rect(cx - 3, ground - 4, 3, 2, g.mid); layer.rect(cx + 1, ground - 5, 3, 2, g.mid)
                shade(layer, g); canvas.draw(layer, outline, x, baseY - H)
            } else {
                wood.vline(cx, ground - 3, ground - 1, deadWood); wood[cx - 1, ground - 3] = deadWood
                canvas.draw(wood, outline, x, baseY - H)
            }
            return
        }

        val s = when (stage) { 1 -> 0.36f; 2 -> 0.6f; 3 -> 0.84f; else -> 1f }
        val peak = stage == 4 && look.health == 0
        val blooming = look.health == 0 && stage >= 3
        val trunk = if (dead) deadWood else bark

        if (stage == 1) {
            sapling(layer, wood, r, cx, ground, g, dead, look.species)
        } else when (look.species) {
            "cacto" -> cactus(layer, deco, r, cx, ground, s, g, dead, peak, blooming)
            "roseira" -> rose(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "begonia" -> begonia(layer, deco, r, cx, ground, s, g, dead, peak, blooming)
            "girassol" -> sunflower(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "margarida" -> daisies(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "lirio" -> lilies(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "alecrim_dourado" -> rosemary(layer, deco, r, cx, ground, s, g, dead, peak, blooming)
            else -> tree(layer, wood, deco, r, cx, ground, s, g, trunk, dead, peak, blooming, look.species)
        }

        if (look.health == 2 && !dead) holes(layer, r, 0.28f)
        if (!dead) {
            shade(layer, g)
            texture(layer, r, g)
        }
        shadeWood(wood, if (dead) deadWood else bark, if (dead) deadLight else barkLight, if (dead) deadDark else barkDark)

        // folhas caídas no chão quando doente
        if (look.health in 1..2) repeat(2 + look.health * 3) {
            val fx = x + cx - 10 + r.nextInt(20); val fy = baseY - 1 - r.nextInt(2)
            canvas[fx, fy] = if (r.nextBoolean()) verySickTint else sickTint
        }
        // sombra
        canvas.ellipse(x + cx.toFloat(), baseY - 1f, 6f + 6f * s, 1.6f, 0x33000000)
        canvas.draw(wood, outline, x, baseY - H)
        canvas.draw(layer, darker(g.dark, 0.45f), x, baseY - H)
        canvas.draw(deco, null, x, baseY - H)
        if (peak) repeat(4) {
            val sx = x + 6 + r.nextInt(W - 12); val sy = baseY - H + 4 + r.nextInt(H / 2)
            canvas[sx, sy] = sparkle; canvas[sx - 1, sy] = 0x88FFF3B0.toInt(); canvas[sx + 1, sy] = 0x88FFF3B0.toInt()
            canvas[sx, sy - 1] = 0x88FFF3B0.toInt(); canvas[sx, sy + 1] = 0x88FFF3B0.toInt()
        }
    }

    // --- formas ---

    private fun sapling(l: PixelCanvas, w: PixelCanvas, r: Random, cx: Int, ground: Int, g: Leaf, dead: Boolean, sp: String) {
        val h = 9
        if (dead) {
            w.vline(cx, ground - h, ground - 1, deadWood); w.line(cx, ground - 6, cx - 3, ground - 8, deadWood); return
        }
        if (sp == "cacto") { l.rect(cx - 2, ground - 7, 4, 7, g.mid); return }
        w.vline(cx, ground - h + 2, ground - 1, if (sp in listOf("roseira", "girassol", "margarida", "lirio", "begonia")) g.dark else bark)
        l.ellipse(cx - 3f, ground - h + 2f, 3f, 1.6f, g.mid); l.ellipse(cx + 3f, ground - h + 1f, 3f, 1.6f, g.mid)
        l.ellipse(cx.toFloat(), ground - h - 0.5f, 2f, 2f, g.mid)
        l.ellipse(cx - 2f, ground - 4f, 2.2f, 1.2f, g.mid)
    }

    private fun tree(
        l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf,
        trunkColor: Int, dead: Boolean, peak: Boolean, blooming: Boolean, sp: String,
    ) {
        // proporções por espécie
        val (crownW, crownH, trunkH) = when (sp) {
            "flamboyant" -> Triple(22f, 8f, 26f)
            "mangueira" -> Triple(19f, 15f, 18f)
            "jaqueira" -> Triple(16f, 17f, 22f)
            "cajueiro" -> Triple(20f, 10f, 15f)
            "laranjeira" -> Triple(15f, 13f, 15f)
            "goiabeira" -> Triple(17f, 12f, 17f)
            else -> Triple(17f, 14f, 22f) // ipês
        }
        val th = (trunkH * s).roundToInt().coerceAtLeast(5)
        val tw = if (s >= 0.8f) 3 else 2
        val top = ground - th
        val lean = if (sp == "cajueiro") 3 else 0
        // tronco e galhos
        for (k in 0 until tw) w.line(cx - tw / 2 + k, ground - 1, cx - tw / 2 + k + lean, top, trunkColor)
        w[cx - 2, ground - 1] = trunkColor; w[cx + 2, ground - 1] = trunkColor
        val ccx = cx + lean
        val ccy = top - (crownH * s * 0.45f)
        val branches = if (sp == "flamboyant") 4 else 3
        for (b in 0 until branches) {
            val ang = PI * (0.15 + 0.7 * b / (branches - 1).coerceAtLeast(1))
            val len = crownW * s * 0.75f
            val bx = (ccx - cos(ang) * len).roundToInt(); val by = (top - sin(ang) * len * (crownH / crownW) - 1).roundToInt()
            w.line(ccx, top + 1, bx, by, trunkColor)
            if (dead) {
                w.line(bx, by, bx + (if (bx < ccx) -2 else 2), by - 2, trunkColor)
                w.line(bx, by, bx + (if (bx < ccx) 1 else -1), by - 3, trunkColor)
            }
        }
        if (dead) return

        // copa: um aglomerado de bolas
        val rw = crownW * s; val rh = crownH * s
        l.ellipse(ccx.toFloat(), ccy, rw, rh, g.mid)
        val lumps = 7
        for (k in 0 until lumps) {
            val a = 2 * PI * k / lumps + r.nextDouble() * 0.4
            val lx = ccx + cos(a) * rw * 0.72; val ly = ccy + sin(a) * rh * 0.7 - (if (sin(a) < 0) 1 else 0)
            l.ellipse(lx.toFloat(), ly.toFloat(), rw * 0.42f, rh * 0.48f, g.mid)
        }
        if (sp == "flamboyant") {
            // copa em guarda-chuva, bem achatada embaixo
            for (y in (ccy + rh * 0.55f).roundToInt() until H) for (x in 0 until W) if (l[x, y] == g.mid) l[x, y] = 0
        }

        // flores e frutos
        val flowerColor = when (sp) {
            "ipe_amarelo" -> px(0xF6CF2F)
            "ipe_rosa" -> px(0xEE8CC0)
            "flamboyant" -> px(0xE8452C)
            else -> 0
        }
        if (flowerColor != 0 && blooming) {
            val light = lighter(flowerColor, 0.35f); val dark = darker(flowerColor, 0.22f)
            val density = if (peak) 0.86f else 0.16f
            for (y in 0 until H) for (x in 0 until W) {
                if (l[x, y] == 0 || r.nextFloat() > density) continue
                if (peak && (x + y) % 2 == 0) d[x, y] = light else d[x, y] = if (r.nextInt(5) == 0) dark else flowerColor
            }
            if (peak) repeat(10) { // flores caídas
                val fx = cx - 12 + r.nextInt(24); d[fx, ground - r.nextInt(2)] = flowerColor
            }
        }
        val fruit = when (sp) {
            "goiabeira" -> Triple(px(0xE8E25A), px(0xFFF6A8), px(0x6E7F22))
            "mangueira" -> Triple(px(0xF29A35), px(0xF8C25A), px(0xD9503A))
            "cajueiro" -> Triple(px(0xE24A3A), px(0xF5A04A), px(0xA9302A))
            "laranjeira" -> Triple(px(0xF28C28), px(0xF8B860), px(0xC9661E))
            "jaqueira" -> Triple(px(0xC8C24A), px(0xE8E07A), px(0x7A7424))
            else -> null
        }
        if (fruit != null && blooming) {
            val (fc, fl, fd) = fruit
            val n = if (peak) (if (sp == "jaqueira") 4 else 7) else (if (sp == "jaqueira") 1 else 3)
            val size = if (peak) 1 else 0
            repeat(n) { i ->
                val (fx, fy) = if (sp == "jaqueira") {
                    // a jaca nasce no tronco e nos galhos grossos
                    val ty = top + 3 + (i * (th - 6)) / n.coerceAtLeast(1)
                    (cx + (if (i % 2 == 0) -3 else 3)) to ty
                } else {
                    val a = r.nextDouble() * PI * 2
                    (ccx + cos(a) * rw * 0.65).roundToInt() to (ccy + rh * 0.15 + sin(a) * rh * 0.55).roundToInt()
                }
                when (sp) {
                    "jaqueira" -> {
                        val rx = if (peak) 3.6f else 2.2f; val ry = if (peak) 5f else 3f
                        d.ellipse(fx.toFloat(), fy.toFloat(), rx + 1f, ry + 1f, px(0x3E3A16))
                        d.ellipse(fx.toFloat(), fy.toFloat(), rx, ry, fc)
                        for (yy in -4..4) for (xx in -3..3) if (d[fx + xx, fy + yy] == fc && (xx + yy) % 2 == 0) d[fx + xx, fy + yy] = fd
                        d[fx - 1, fy - 2] = fl
                    }
                    "mangueira" -> {
                        d.vline(fx, fy - 2, fy - 1, g.dark)
                        d.ellipse(fx.toFloat(), fy + 1f, 1.6f + size, 2.2f + size, fc)
                        d[fx + 1, fy + 2 + size] = fd; d[fx + 1, fy + 1 + size] = fd; d[fx - 1, fy] = fl
                    }
                    "cajueiro" -> {
                        d.ellipse(fx.toFloat(), fy.toFloat(), 1.4f + size * 0.8f, 2f + size, if (i % 2 == 0) fc else px(0xF2C230))
                        d[fx, fy + 3 + size] = px(0x8C7A5A); d[fx + 1, fy + 3 + size] = px(0x8C7A5A)
                        d[fx - 1, fy - 1] = fl
                    }
                    else -> {
                        if (sp == "goiabeira") d.ellipse(fx.toFloat(), fy.toFloat(), 2.3f + size, 2.3f + size, fd)
                        d.ellipse(fx.toFloat(), fy.toFloat(), 1.3f + size, 1.3f + size, fc)
                        d[fx - 1, fy - 1] = fl; d[fx + 1, fy + 1 + size] = fd
                    }
                }
            }
        }
    }

    private fun cactus(l: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val col = if (dead) deadWood else g.mid
        val h = (30 * s).roundToInt(); val bw = (7 * s).roundToInt().coerceAtLeast(4)
        l.rect(cx - bw / 2, ground - h, bw, h, col)
        l.ellipse(cx - 0.5f, ground - h.toFloat(), bw / 2f, 2f, col)
        if (s > 0.55f) {
            val ah = (h * 0.45f).roundToInt()
            l.rect(cx - bw / 2 - 5, ground - ah - 4, 3, 5, col); l.rect(cx - bw / 2 - 5, ground - ah, bw / 2 + 5, 3, col)
            l.ellipse(cx - bw / 2 - 3.5f, ground - ah - 4f, 1.5f, 1.5f, col)
            l.rect(cx + bw / 2 + 2, ground - ah - 9, 3, 7, col); l.rect(cx, ground - ah - 4, bw / 2 + 5, 3, col)
            l.ellipse(cx + bw / 2 + 3.5f, ground - ah - 9f, 1.5f, 1.5f, col)
        }
        if (dead) return
        // nervuras e espinhos
        for (y in ground - h + 2 until ground) if (y % 3 == 0) {
            d[cx - 1, y] = g.dark; d[cx + bw / 2 - 1, y + 1] = 0x99FFFFFF.toInt(); d[cx - bw / 2 + 1, y + 1] = 0x99FFFFFF.toInt()
        }
        if (blooming) {
            val pink = px(0xF0609A); val pl = px(0xF9A6C8)
            val tops = mutableListOf(cx to ground - h - 2)
            if (peak && s > 0.55f) { tops += (cx - bw / 2 - 4) to (ground - (h * 0.45f).roundToInt() - 6); tops += (cx + bw / 2 + 3) to (ground - (h * 0.45f).roundToInt() - 11) }
            tops.take(if (peak) 3 else 1).forEach { (fx, fy) ->
                if (peak) { d.ellipse(fx.toFloat(), fy.toFloat(), 2.6f, 1.8f, pink); d[fx, fy - 1] = pl; d[fx, fy] = px(0xF6D55C) }
                else { d.rect(fx - 1, fy, 2, 2, pink) }
            }
        }
    }

    private fun rose(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val rw = 12 * s; val rh = 11 * s
        val cy = ground - rh - 2
        if (dead) {
            repeat(6) { k -> w.line(cx + k - 3, ground - 1, cx - 9 + k * 4, (cy - rh * 0.6f).roundToInt() + r.nextInt(3), deadWood) }; return
        }
        repeat(3) { k -> w.line(cx - 1 + k, ground - 1, cx - 3 + k * 3, cy.roundToInt(), g.dark) }
        l.ellipse(cx.toFloat(), cy, rw, rh, g.mid)
        l.ellipse(cx - rw * 0.55f, cy + rh * 0.2f, rw * 0.55f, rh * 0.6f, g.mid)
        l.ellipse(cx + rw * 0.55f, cy + rh * 0.1f, rw * 0.55f, rh * 0.6f, g.mid)
        if (!blooming) return
        val red = px(0xD8344A); val rl = px(0xF26A7C); val rd = px(0x9E1E34)
        val n = if (peak) 9 else 3
        repeat(n) {
            val a = r.nextDouble() * 2 * PI
            val fx = (cx + cos(a) * rw * 0.7).roundToInt(); val fy = (cy + sin(a) * rh * 0.6).roundToInt()
            if (peak) {
                d.rect(fx - 1, fy - 1, 3, 3, red); d[fx, fy] = rd; d[fx - 1, fy - 1] = rl; d[fx + 1, fy - 2] = red; d[fx - 2, fy] = red
            } else { d.rect(fx, fy, 2, 2, red); d[fx, fy] = rl }
        }
    }

    private fun begonia(l: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val rw = 13 * s; val rh = 7 * s
        val cy = ground - rh
        if (dead) { l.ellipse(cx.toFloat(), ground - 2f, rw * 0.8f, 2.5f, deadWood); return }
        repeat(9) { k ->
            val lx = cx - rw + k * rw / 4; val ly = cy + (if (k % 2 == 0) 1 else -1) * rh * 0.25f
            l.ellipse(lx, ly, rw * 0.32f, rh * 0.6f, g.mid)
        }
        for (x in 0 until W) for (y in 0 until H) if (l[x, y] == g.mid && l[x, y + 1] == 0 && r.nextInt(3) == 0) d[x, y] = px(0xB2384A)
        if (!blooming) return
        val coral = px(0xF4728A); val cl = px(0xFBB0BD)
        val n = if (peak) 12 else 4
        repeat(n) {
            val fx = (cx - rw * 0.9f + r.nextFloat() * rw * 1.8f).roundToInt(); val fy = (cy - rh * 0.9f + r.nextFloat() * rh * 0.7f).roundToInt()
            d[fx, fy] = coral; d[fx + 1, fy] = coral; d[fx, fy - 1] = cl
            if (peak) { d[fx - 1, fy] = coral; d[fx, fy + 1] = coral; d[fx, fy] = px(0xF6D55C) }
        }
    }

    private fun sunflower(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val stems = if (s >= 0.84f) 3 else if (s >= 0.6f) 2 else 1
        val positions = listOf(cx, cx - 9, cx + 9).take(stems)
        val heights = listOf(40f, 30f, 34f)
        positions.forEachIndexed { i, sx ->
            val h = (heights[i] * s).roundToInt()
            val top = ground - h
            val stem = if (dead) deadWood else g.dark
            w.vline(sx, top, ground - 1, stem); w.vline(sx + 1, top + 2, ground - 1, stem)
            if (dead) {
                w.line(sx, top, sx + 3, top + 3, deadWood); d.ellipse(sx + 3f, top + 4f, 1.6f, 1.6f, px(0x5E4632)); return@forEachIndexed
            }
            for (k in 1..3) {
                // folha em coração, apontada para cima e para o lado, com nervura central mais escura
                val ly = top + k * h / 4
                val dir = if (k % 2 == 0) -1 else 1
                val len = (4.5f * s + 2.5f).roundToInt()
                for (t in 0..len) {
                    val lx = sx + dir * (1 + t); val lyy = ly - (t * 0.55f).roundToInt()
                    val half = if (t < len * 0.55f) 1 + (t / 2) else maxOf(0, len - t) / 2
                    l.vline(lx, lyy - half, lyy + half, g.mid)
                    d[lx, lyy] = g.dark
                }
            }
            if (blooming || s >= 0.6f) {
                val big = peak; val rr = if (big) 5.5f else if (blooming) 3.5f else 2f
                val yellow = px(0xF6C51E); val yl = px(0xFFE36A); val brown = px(0x6B4220)
                if (blooming) {
                    for (k in 0 until 12) {
                        val a = 2 * PI * k / 12
                        d.ellipse((sx + cos(a) * rr).toFloat(), (top + sin(a) * rr).toFloat(), 1.4f, 1.4f, if (k % 2 == 0) yellow else yl)
                    }
                    d.ellipse(sx.toFloat(), top.toFloat(), rr * 0.55f, rr * 0.55f, brown)
                    d[sx - 1, top - 1] = px(0x8C5A2E)
                } else {
                    d.ellipse(sx.toFloat(), top.toFloat(), 1.6f, 2f, g.light)
                }
            }
        }
    }

    private fun daisies(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val n = if (peak) 9 else if (s >= 0.84f) 6 else 4
        // touceira de folhas
        if (!dead) l.ellipse(cx.toFloat(), ground - 3f, 11f * s + 2, 3.5f * s + 1, g.mid)
        repeat(n) { i ->
            val fx = cx - (12 * s).roundToInt() + (i * 24 * s / (n - 1).coerceAtLeast(1)).roundToInt()
            val fy = ground - (10 + r.nextInt(12)) * s - 3
            val stem = if (dead) deadWood else g.dark
            w.line(cx + (fx - cx) / 3, ground - 2, fx, fy.roundToInt(), stem)
            if (dead) return@repeat
            if (blooming) {
                val white = PlantArt.WHITE; val y = fy.roundToInt()
                if (peak) {
                    d[fx - 2, y] = white; d[fx + 2, y] = white; d[fx, y - 2] = white; d[fx, y + 2] = white
                    d[fx - 1, y - 1] = white; d[fx + 1, y - 1] = white; d[fx - 1, y + 1] = white; d[fx + 1, y + 1] = white
                    d[fx - 1, y] = white; d[fx + 1, y] = white; d[fx, y - 1] = white; d[fx, y + 1] = white
                } else {
                    d[fx - 1, y] = white; d[fx + 1, y] = white; d[fx, y - 1] = white; d[fx, y + 1] = white
                }
                d[fx, y] = px(0xF6C51E)
            } else d[fx, fy.roundToInt()] = g.light
        }
    }

    private fun lilies(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        // folhas em fita
        val leafCol = if (dead) deadWood else g.mid
        for (k in -3..3) {
            val tipX = cx + k * 3; val tipY = ground - (8 + (3 - kotlin.math.abs(k)) * 3) * s
            l.line(cx + k, ground - 1, tipX, tipY.roundToInt(), leafCol); l.line(cx + k + 1, ground - 1, tipX + 1, tipY.roundToInt() + 1, leafCol)
        }
        if (dead) return
        val stems = if (peak) 4 else if (s >= 0.84f) 3 else 2
        repeat(stems) { i ->
            val sx = cx - 6 + i * 4 + r.nextInt(2)
            val top = ground - (26 + r.nextInt(10)) * s
            w.line(cx - 1 + i, ground - 4, sx, top.roundToInt(), g.dark)
            val y = top.roundToInt()
            if (blooming) {
                val white = PlantArt.WHITE; val cream = px(0xF2E8D0); val orange = px(0xF29A35)
                val big = if (peak) 1 else 0
                // trombeta virada para o lado
                d.rect(sx - 1, y - 2 - big, 3 + big, 4 + big, white)
                d[sx - 2 - big, y - 3 - big] = white; d[sx + 2 + big, y - 3 - big] = white; d[sx - 2 - big, y + 1] = cream; d[sx + 2 + big, y + 1] = cream
                d[sx, y - 1] = orange; d[sx, y] = orange
                if (peak) { d[sx - 3, y - 4] = white; d[sx + 3, y - 4] = white }
            } else {
                d.rect(sx, y - 3, 2, 4, g.light)
            }
        }
    }

    private fun rosemary(l: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val h = (36 * s).roundToInt(); val rw = 10 * s
        val col = if (dead) deadWood else g.mid
        // arbusto cônico, bem fechado
        for (y in 0 until h) {
            val t = y / h.toFloat()
            val half = (rw * (0.25f + 0.75f * t)).roundToInt()
            for (x in -half..half) if (dead && r.nextInt(3) != 0) continue else l[cx + x, ground - h + y] = col
        }
        if (dead) return
        // agulhas douradas
        for (y in ground - h until ground) for (x in cx - rw.roundToInt() until cx + rw.roundToInt() + 1) {
            if (l[x, y] == g.mid && r.nextInt(6) == 0) d[x, y] = px(0xF2E27A)
        }
        if (blooming) {
            val n = if (peak) 14 else 4
            repeat(n) {
                val fx = cx - rw.roundToInt() + r.nextInt((rw * 2).roundToInt().coerceAtLeast(1)); val fy = ground - h + r.nextInt(h)
                if (l[fx, fy] != 0) { d[fx, fy] = if (peak) PlantArt.WHITE else px(0xF6EBC0); if (peak) d[fx, fy - 1] = px(0xE7D3F5) }
            }
            if (peak) repeat(6) { // brilho dourado
                val fx = cx - 12 + r.nextInt(24); val fy = ground - h - 2 + r.nextInt(h)
                if (l[fx, fy] == 0) d[fx, fy] = 0x99FFE680.toInt()
            }
        }
    }

    // --- acabamento ---

    private fun holes(l: PixelCanvas, r: Random, fraction: Float) {
        for (i in l.pixels.indices) if (l.pixels[i] != 0 && r.nextFloat() < fraction * (if ((i / l.width) % 3 == 0) 1.6f else 0.8f)) l.pixels[i] = 0
    }

    private fun shade(c: PixelCanvas, g: Leaf) {
        val copy = c.pixels.copyOf()
        for (j in 0 until c.height) for (i in 0 until c.width) {
            if (copy[j * c.width + i] != g.mid) continue
            val above = if (j > 0) copy[(j - 1) * c.width + i] else 0
            val below = if (j < c.height - 1) copy[(j + 1) * c.width + i] else 0
            val left = if (i > 0) copy[j * c.width + i - 1] else 0
            val right = if (i < c.width - 1) copy[j * c.width + i + 1] else 0
            when {
                above == 0 && (left == 0 || (i + j) % 2 == 0) -> c[i, j] = g.light
                below == 0 || (right == 0 && j % 2 == 0) -> c[i, j] = g.dark
            }
        }
    }

    /**
     * Folhagem em tufos: em vez de pontos soltos ao acaso (que viram ruído quando ampliados), cada
     * tufo é um pequeno carimbo de claro em cima e escuro embaixo, numa grade deslocada e com um
     * leve desvio. Lê-se como um monte de folhas, sem perder o ar de pixel art.
     */
    private fun texture(c: PixelCanvas, r: Random, g: Leaf) {
        var row = 0
        var y = 2
        while (y < c.height - 3) {
            var x = 2 + (if (row % 2 == 1) 2 else 0)
            while (x < c.width - 4) {
                val tx = x + r.nextInt(2); val ty = y + r.nextInt(2)
                val inside = (0..3).all { dx -> c[tx + dx, ty] == g.mid || c[tx + dx, ty] == g.light } && c[tx, ty + 1] != 0 && c[tx + 2, ty + 1] != 0 && c[tx + 1, ty - 1] != 0
                if (inside && c[tx, ty] == g.mid) {
                    c[tx + 1, ty - 1] = g.light; c[tx + 2, ty - 1] = g.light
                    c[tx, ty] = g.light; c[tx + 1, ty] = g.light
                    c[tx + 1, ty + 1] = g.dark; c[tx + 2, ty + 1] = g.dark; c[tx + 3, ty] = g.dark
                }
                x += 4
            }
            y += 3; row++
        }
    }

    private fun shadeWood(c: PixelCanvas, mid: Int, light: Int, dark: Int) {
        val copy = c.pixels.copyOf()
        for (j in 0 until c.height) for (i in 0 until c.width) {
            if (copy[j * c.width + i] != mid) continue
            val left = if (i > 0) copy[j * c.width + i - 1] else 0
            val right = if (i < c.width - 1) copy[j * c.width + i + 1] else 0
            if (left == 0) c[i, j] = light else if (right == 0) c[i, j] = dark
        }
    }
}
