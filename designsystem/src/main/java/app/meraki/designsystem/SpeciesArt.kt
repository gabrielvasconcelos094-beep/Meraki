package app.meraki.designsystem

import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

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

/** Desenho procedural das 25 espécies do jardim, em pixel art. */
object SpeciesArt {
    const val W = 48
    const val H = 56

    val keys = listOf(
        "cacto", "goiabeira", "mangueira", "roseira", "begonia", "girassol", "margarida", "lirio",
        "cajueiro", "ipe_amarelo", "ipe_rosa", "flamboyant", "alecrim_dourado", "jaqueira", "laranjeira",
        "salgueiro", "carvalho", "cerejeira", "coqueiro", "palmeira_real",
        "tulipa", "lavanda", "hortensia", "papoula", "orquidea",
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
        "salgueiro" to Leaf(px(0x7CB452), px(0xA8D878), px(0x4E8A3E)),
        "carvalho" to Leaf(px(0x3F8038), px(0x68A850), px(0x2A5E2E)),
        "cerejeira" to Leaf(px(0x5FA648), px(0x8ECB68), px(0x3F7C3A)),
        "coqueiro" to Leaf(px(0x4EA83E), px(0x84D060), px(0x32782E)),
        "palmeira_real" to Leaf(px(0x58AA48), px(0x8CD06C), px(0x367C36)),
        "tulipa" to Leaf(px(0x5CAA56), px(0x8ED078), px(0x3A7A3E)),
        "lavanda" to Leaf(px(0x8CA874), px(0xB4C896), px(0x62784E)),
        "hortensia" to Leaf(px(0x4E9A48), px(0x7CC062), px(0x33703A)),
        "papoula" to Leaf(px(0x6CA85A), px(0x9ACC78), px(0x45783E)),
        "orquidea" to Leaf(px(0x3F9446), px(0x6CC068), px(0x276A34)),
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
            "tulipa" -> tulips(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "lavanda" -> lavender(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "hortensia" -> hydrangea(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "papoula" -> poppies(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "orquidea" -> orchid(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming)
            "coqueiro", "palmeira_real" -> palm(layer, wood, deco, r, cx, ground, s, g, dead, peak, blooming, look.species == "coqueiro")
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
        if (sp == "coqueiro" || sp == "palmeira_real") {
            w.vline(cx, ground - 7, ground - 1, bark)
            for ((dx, dy) in listOf(-5 to 2, -3 to -1, 0 to -3, 3 to -1, 5 to 2)) l.line(cx, ground - 8, cx + dx, ground - 8 + dy, g.mid)
            for ((dx, dy) in listOf(-4 to 3, 4 to 3)) l.line(cx, ground - 8, cx + dx, ground - 8 + dy, g.mid)
            return
        }
        w.vline(cx, ground - h + 2, ground - 1, if (sp in listOf("roseira", "girassol", "margarida", "lirio", "begonia", "tulipa", "lavanda", "hortensia", "papoula", "orquidea")) g.dark else bark)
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
            "carvalho" -> Triple(24f, 13f, 15f)
            "cerejeira" -> Triple(22f, 12f, 17f)
            "salgueiro" -> Triple(14f, 8f, 23f)
            "goiabeira" -> Triple(17f, 12f, 17f)
            else -> Triple(12f, 17f, 24f) // ipês: copa alta e estreita, bem diferente da cerejeira larga
        }
        val th = (trunkH * s).roundToInt().coerceAtLeast(5)
        val tw = if (sp == "carvalho") (if (s >= 0.8f) 6 else 3) else if (s >= 0.8f) 3 else 2
        val top = ground - th
        val lean = if (sp == "cajueiro") 3 else if (sp == "salgueiro") 2 else 0
        // tronco e galhos
        for (k in 0 until tw) w.line(cx - tw / 2 + k, ground - 1, cx - tw / 2 + k + lean, top, trunkColor)
        w[cx - 2, ground - 1] = trunkColor; w[cx + 2, ground - 1] = trunkColor
        if (sp == "carvalho" && s >= 0.8f) { // raízes aparentes
            for (k in 1..3) { w[cx - tw / 2 - k, ground - 1] = trunkColor; w[cx + tw / 2 + k, ground - 1] = trunkColor }
            w[cx - tw / 2 - 1, ground - 2] = trunkColor; w[cx + tw / 2, ground - 2] = trunkColor
        }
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
        if (sp == "salgueiro") willowCurtains(l, r, ccx, top, ground, s, g)
        else if (sp == "cerejeira") {
            // três andares achatados, o de baixo o mais largo, com vão entre eles por onde se vê o galho
            val tiers = floatArrayOf(1f, 0.74f, 0.46f)
            for (t in 0..2) {
                val ty = ccy + rh * (0.5f - 0.5f * t)
                l.ellipse(ccx.toFloat(), ty, rw * tiers[t], rh * 0.4f, g.mid)
                for (k in -1..1 step 2) l.ellipse(ccx + k * rw * tiers[t] * 0.62f, ty + 0.5f, rw * tiers[t] * 0.4f, rh * 0.34f, g.mid)
                if (t < 2) w.line(ccx, top + 1, (ccx + (if (t % 2 == 0) -1 else 1) * rw * tiers[t] * 0.9f).roundToInt(), ty.roundToInt(), trunkColor)
            }
        } else {
            val lumps = if (sp == "carvalho") 9 else 7
            if (sp != "carvalho") l.ellipse(ccx.toFloat(), ccy, rw, rh, g.mid)
            else l.ellipse(ccx.toFloat(), ccy + rh * 0.15f, rw * 0.8f, rh * 0.7f, g.mid)
            for (k in 0 until lumps) {
                val a = 2 * PI * k / lumps + r.nextDouble() * 0.4
                val big = sp == "carvalho"
                val lx = ccx + cos(a) * rw * (if (big) 0.78 else 0.72); val ly = ccy + sin(a) * rh * (if (big) 0.78 else 0.7) - (if (sin(a) < 0) 1 else 0)
                l.ellipse(lx.toFloat(), ly.toFloat(), rw * (if (big) 0.3f else 0.42f), rh * (if (big) 0.5f else 0.48f), g.mid)
            }
        }
        if (sp == "flamboyant") {
            // copa em guarda-chuva, bem achatada embaixo
            for (y in (ccy + rh * 0.55f).roundToInt() until H) for (x in 0 until W) if (l[x, y] == g.mid) l[x, y] = 0
        }


        // flores e frutos
        val flowerColor = when (sp) {
            "cerejeira" -> px(0xF6AAC6)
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
            "carvalho" -> Triple(px(0xC88A44), px(0xEBC27E), px(0x6B4524))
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
                    "carvalho" -> {
                        d.ellipse(fx.toFloat(), fy + 1f, 1.1f + size * 0.5f, 1.6f + size * 0.6f, fc)
                        d.hline(fx - 1 - size, fx + 1 + size, fy - 1 - size, fd)
                        d[fx - 1, fy] = fl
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


    // --- salgueiro e palmeiras ---

    /**
     * Copa do salgueiro: cortinas verticais de topo arredondado (de trás para a frente, as da frente mais
     * baixas no meio, onde o tronco aparece), com fios claros e escuros e franjas soltas na barra.
     */
    private fun willowCurtains(l: PixelCanvas, r: Random, ccx: Int, top: Int, ground: Int, s: Float, g: Leaf) {
        val n = if (s >= 0.8f) 5 else if (s >= 0.55f) 4 else 3
        val spacing = (7 * s).roundToInt().coerceAtLeast(5)
        val half = spacing * (n - 1) / 2
        val topY = ground - (37 * s).roundToInt()
        fun column(ax: Int, ytop: Int, cw: Int, yb: Int) {
            for (x in ax - cw..ax + cw) {
                val dx = (x - ax).toFloat() / cw
                val yt = ytop + (cw * 1.1f * (1f - sqrt(1f - dx * dx))).roundToInt()
                // a barra de cada fio é diferente: a cortina termina em franja
                val end = yb - (if ((x * 5 + ax) % 3 == 0) 2 + r.nextInt(4) else r.nextInt(2))
                for (y in yt..end) l[x, y] = g.mid
                // o fio do meio (escuro) com falhas, e um brilho claro por fora
                if (x == ax) for (y in yt + 3..end - 1) if (y % 5 != 0) l[x, y] = g.dark
            }
            for (y in ytop + 3..yb - 4) { l[ax - cw, y] = g.light }
            for (y in ytop + 4..yb - 5) { l[ax + cw, y] = g.dark }
        }
        // trás
        for (i in 0 until n) {
            val u = if (n == 1) 0f else -1f + 2f * i / (n - 1)
            val ax = ccx + (u * half).roundToInt()
            val hem = ground - 2 - ((0.5f + 0.5f * sin(i * 1.9f)) * 6 * s).roundToInt() - (if (kotlin.math.abs(u) > 0.7f) (5 * s).roundToInt() else 0)
            column(ax, topY + (u * u * 4 * s).roundToInt(), 3, hem)
        }
        // frente: desencontrada; no meio mais curta, para o tronco aparecer
        for (i in 0 until n - 1) {
            val u = -0.8f + 1.6f * i / (n - 2).coerceAtLeast(1)
            val ax = ccx + (u * half * 1.05f).roundToInt()
            val center = kotlin.math.abs(u) < 0.25f
            val hem = if (center) top + 5 else ground - 3 - ((0.5f + 0.5f * sin(i * 2.4f + 1f)) * 8 * s).roundToInt() - (if (kotlin.math.abs(u) > 0.7f) (3 * s).roundToInt() else 0)
            column(ax, topY + 3 + (u * u * 4 * s).roundToInt(), 2, hem)
        }
    }

    /** Uma fronda de palmeira: espinha escura em arco que pende e folíolos curtos para baixo, dos dois lados. */
    private fun pixelFrond(c: PixelCanvas, mid: Int, spine: Int, x0: Int, y0: Int, deg: Double, len: Float, bend: Float, dry: Boolean) {
        val sign = if (cos(Math.toRadians(deg)) >= 0) 1.0 else -1.0
        var th = Math.toRadians(deg)
        var px = x0.toDouble(); var py = y0.toDouble()
        val steps = (len * 1.4f).toInt().coerceAtLeast(4)
        val dt = len / steps.toDouble()
        val total = bend * 1.35 * (0.45 + 0.55 * kotlin.math.abs(cos(th)))
        val xs = IntArray(steps + 1); val ys = IntArray(steps + 1); val an = DoubleArray(steps + 1)
        for (i in 0..steps) {
            xs[i] = px.roundToInt(); ys[i] = py.roundToInt(); an[i] = th
            th += sign * total * (0.4 + 1.2 * i / steps) / steps
            px += cos(th) * dt; py += sin(th) * dt
        }
        for (i in 2..steps) {
            if (dry && i % 2 == 1) continue
            val ll = 1 + (1.5 * kotlin.math.sin(PI * i / steps)).roundToInt()
            for (side in intArrayOf(-1, 1)) {
                var vx = cos(an[i] + side * 1.2); var vy = kotlin.math.sin(an[i] + side * 1.2) + 0.55
                val n = kotlin.math.hypot(vx, vy); vx /= n; vy /= n
                for (k in 1..ll) c[xs[i] + (vx * k).roundToInt(), ys[i] + (vy * k).roundToInt()] = mid
            }
        }
        for (i in 0..steps) c[xs[i], ys[i]] = spine
    }

    /** Coqueiro (frutos) e palmeira-real (flores). */
    private fun palm(
        l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf,
        dead: Boolean, peak: Boolean, blooming: Boolean, coco: Boolean,
    ) {
        val h = ((if (coco) 31 else 34) * s).roundToInt().coerceAtLeast(8)
        val lean = if (coco) 5 else 0
        val top = ground - h
        val tx = cx + lean
        val pale = !coco && !dead
        val thick = if (s >= 0.84f) 3 else 2
        // tronco: inclina na base e sobe reto, com faixas escuras a cada três linhas
        for (k in 0..h) {
            val y = ground - 1 - k
            val t = k / h.toFloat()
            val x = cx + (lean * (1 - (1 - t) * (1 - t))).roundToInt()
            val wd = if (k < 2 && s >= 0.84f) thick + 1 else thick
            for (q in 0 until wd) {
                w[x + q, y] = bark
                if (pale) d[x + q, y] = if (q == 0) px(0xE6DCC2) else if (q == wd - 1) px(0xAB9E80) else px(0xCFC3A4)
            }
            if (k % 3 == 2 && k > 2) for (q in 0 until wd) d[x + q, y] = if (pale) px(0x9C8E70) else if (dead) deadDark else px(0x4E321D)
        }
        val len = ((if (coco) 15f else 16f) * s + 5f)
        val mid = if (dead) deadWood else g.mid
        val spine = if (dead) deadDark else g.dark
        val canvas = if (dead) w else l
        class F(val deg: Double, val len: Float, val bend: Float)
        val fronds = when {
            dead -> listOf(F(-120.0, 0.7f, 3f), F(-60.0, 0.7f, 3f), F(-165.0, 0.65f, 3f), F(-15.0, 0.65f, 3f))
            s >= 0.84f -> listOf(F(-90.0, 0.7f, 0.2f), F(-124.0, 0.95f, 1.1f), F(-56.0, 0.95f, 1.1f), F(-160.0, 1f, 1.8f), F(-20.0, 1f, 1.8f), F(172.0, 0.7f, 1f), F(8.0, 0.7f, 1f))
            else -> listOf(F(-90.0, 0.7f, 0.2f), F(-130.0, 0.95f, 1.3f), F(-50.0, 0.95f, 1.3f), F(-168.0, 0.9f, 1.8f), F(-12.0, 0.9f, 1.8f))
        }
        if (!coco && !dead) l.rect(tx, top + 1, thick, (3 * s + 3).roundToInt(), g.mid)
        for (f in fronds) pixelFrond(canvas, mid, spine, tx + thick / 2, top, f.deg, len * f.len, f.bend, dead)
        if (dead) return
        if (!blooming) return
        if (coco) {
            val n = if (peak) 4 else 2
            repeat(n) { i ->
                val fx = tx + i * 2 - n + 1; val fy = top + 3 + (i % 2)
                d.ellipse(fx.toFloat() + 0.5f, fy.toFloat(), 1.6f, 1.8f, px(0x6E8A2C))
                d[fx, fy - 1] = px(0xD4DC86)
            }
        } else {
            val n = if (peak) 4 else 1
            repeat(n) { i ->
                val sx = tx + i * 2 - n / 2 + 1
                for (k in 0 until (if (peak) 7 else 4)) {
                    d[sx - (k / 4), top + (3 * s + 4).roundToInt() + k] = if (k % 2 == 0) px(0xF2E8C4) else px(0xFFFAE0)
                }
            }
        }
    }

    // --- flores novas ---

    private fun tulips(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val n = if (peak) 5 else if (s >= 0.84f) 4 else 3
        val colors = listOf(px(0xD8344A), px(0xF2C230), px(0xF08CB8), px(0xF28C28), px(0xA060C8))
        if (!dead) for (k in -2..2) l.line(cx + k, ground - 1, cx + k * 3, ground - ((8 + (3 - kotlin.math.abs(k)) * 2) * s).roundToInt() - 2, g.mid)
        repeat(n) { i ->
            val fx = cx - (9 * s).roundToInt() + (i * 18 * s / (n - 1).coerceAtLeast(1)).roundToInt()
            val fy = ground - ((18 + r.nextInt(8)) * s).roundToInt() - 3
            w.line(cx + (fx - cx) / 3, ground - 2, fx, fy, if (dead) deadWood else g.dark)
            if (dead) { d[fx, fy] = deadLight; return@repeat }
            val col = colors[i % colors.size]; val hi = lighter(col, 0.4f); val sh = darker(col, 0.25f)
            if (blooming) {
                if (peak) {
                    d[fx - 2, fy - 3] = col; d[fx, fy - 3] = hi; d[fx + 2, fy - 3] = col
                    d.rect(fx - 2, fy - 2, 5, 2, col); d.rect(fx - 1, fy, 3, 1, sh); d[fx - 2, fy] = sh; d[fx + 2, fy] = sh; d[fx - 1, fy - 2] = hi
                } else {
                    d[fx - 1, fy - 2] = col; d[fx + 1, fy - 2] = col; d.rect(fx - 1, fy - 1, 3, 2, col); d[fx, fy + 1] = sh; d[fx - 1, fy - 1] = hi
                }
            } else { d.rect(fx, fy - 2, 2, 3, g.light); d[fx, fy - 2] = col }
        }
    }

    private fun lavender(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        if (!dead) l.ellipse(cx.toFloat(), ground - 3f, 9f * s + 2, 3f * s + 1, g.mid)
        val n = if (peak) 9 else if (s >= 0.84f) 7 else 5
        val violet = px(0x9C80D2); val vl = px(0xD2C0F0); val vd = px(0x6C4CA8)
        repeat(n) { i ->
            val f = i / (n - 1f).coerceAtLeast(1f) - 0.5f
            val tx = cx + (f * 22 * s).roundToInt(); val ty = ground - ((22 + r.nextInt(8)) * s).roundToInt() - 3
            w.line(cx + (f * 4).roundToInt(), ground - 2, tx, ty + 5, if (dead) deadWood else g.dark)
            if (dead) return@repeat
            for (k in 0 until 6) {
                val y = ty + k
                val col = if (!blooming) g.light else if (k % 2 == 0) violet else vd
                d[tx, y] = col; if (k in 1..4) d[tx + (if (k % 2 == 0) 1 else -1), y] = if (blooming) (if (k % 2 == 0) vl else violet) else g.mid
            }
            if (blooming) d[tx, ty - 1] = vl
        }
    }

    private fun hydrangea(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        val rw = 13 * s; val rh = 10 * s
        val cy = ground - rh - 2
        if (dead) { repeat(5) { k -> w.line(cx + k - 2, ground - 1, cx - 8 + k * 4, (cy - rh * 0.5f).roundToInt() + r.nextInt(3), deadWood) }; return }
        repeat(3) { k -> w.line(cx - 1 + k, ground - 1, cx - 3 + k * 3, cy.roundToInt(), g.dark) }
        l.ellipse(cx.toFloat(), cy, rw, rh, g.mid)
        l.ellipse(cx - rw * 0.6f, cy + rh * 0.25f, rw * 0.55f, rh * 0.6f, g.mid)
        l.ellipse(cx + rw * 0.6f, cy + rh * 0.2f, rw * 0.55f, rh * 0.6f, g.mid)
        if (!blooming) return
        val n = if (peak) 5 else 2
        repeat(n) { i ->
            val a = if (n == 1) 0.0 else PI * (1.1 + 0.8 * i / (n - 1))
            val bx = cx + (cos(a) * rw * 0.6).roundToInt(); val by = (cy + sin(a) * rh * 0.55).roundToInt() + 1
            val blue = i % 3 != 2
            val mid = if (blue) px(0x7C9CE8) else px(0xEC9CB8); val lo = if (blue) px(0xB8CCF6) else px(0xFAD6E4); val dk = if (blue) px(0x4A62A8) else px(0xA85476)
            val rr = if (peak) 3.6f else 3f
            d.ellipse(bx.toFloat(), by.toFloat(), rr, rr, mid)
            for (yy in -4..4) for (xx in -4..4) {
                if (d[bx + xx, by + yy] != mid) continue
                if (yy > rr / 2 && (xx + yy) % 2 == 0) d[bx + xx, by + yy] = dk
                else if (yy < 0 && xx < 1 && (xx + yy) % 2 == 0) d[bx + xx, by + yy] = lo
            }
        }
    }

    private fun poppies(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        if (!dead) l.ellipse(cx.toFloat(), ground - 2.5f, 8f * s + 2, 3f * s + 1, g.mid)
        val n = if (peak) 6 else if (s >= 0.84f) 5 else 3
        val red = px(0xE23B2E); val rl = px(0xFF8A70); val rd = px(0xA01E22); val black = px(0x2A1A1A)
        repeat(n) { i ->
            val fx = cx - (11 * s).roundToInt() + (i * 22 * s / (n - 1).coerceAtLeast(1)).roundToInt()
            val fy = ground - ((14 + r.nextInt(14)) * s).roundToInt() - 3
            w.line(cx + (fx - cx) / 4, ground - 2, fx, fy, if (dead) deadWood else g.dark)
            when {
                dead -> d[fx, fy] = px(0x5E4632)
                blooming && (peak || i % 3 != 2) -> if (peak) {
                    d.rect(fx - 2, fy - 2, 5, 4, red); d.rect(fx - 1, fy - 3, 3, 1, red); d[fx - 2, fy - 2] = rl; d[fx - 1, fy - 3] = rl
                    d[fx + 2, fy + 1] = rd; d[fx - 1, fy + 1] = rd; d[fx, fy] = black; d[fx - 1, fy] = black; d[fx + 1, fy] = black; d[fx, fy - 1] = black
                } else {
                    d.rect(fx - 1, fy - 1, 3, 3, red); d[fx - 1, fy - 1] = rl; d[fx, fy] = black; d[fx + 1, fy + 1] = rd
                }
                else -> { d[fx, fy] = g.light; d[fx, fy - 1] = g.mid; d[fx, fy + 1] = red }
            }
        }
    }

    private fun orchid(l: PixelCanvas, w: PixelCanvas, d: PixelCanvas, r: Random, cx: Int, ground: Int, s: Float, g: Leaf, dead: Boolean, peak: Boolean, blooming: Boolean) {
        if (dead) {
            l.ellipse(cx.toFloat(), ground - 2f, 9f * s, 2f, deadWood)
            w.line(cx, ground - 3, cx + 8, ground - (18 * s).roundToInt(), deadWood); return
        }
        for ((dx, w0) in listOf(-6 to 6f, 5 to 6f, 0 to 5f)) l.ellipse(cx + dx.toFloat(), ground - 3f - (if (dx == 0) 2f else 0f), w0 * s + 1.5f, 2.6f * s + 1f, g.mid)
        val h = (30 * s).roundToInt()
        var lastX = cx; var lastY = ground - 5
        val pts = mutableListOf<Pair<Int, Int>>()
        for (i in 0..h) {
            val f = i / h.toFloat()
            val x = cx + (13 * f * (0.4f + 0.6f * f)).roundToInt()
            val y = ground - 5 - (h * (1f - (1f - f) * (1f - f))).roundToInt()
            w.line(lastX, lastY, x, y, g.dark); lastX = x; lastY = y
            pts += x to y
        }
        if (s < 0.6f) return
        val white = px(0xFFF6FA); val pink = px(0xF3C2D8); val shade = px(0xD99AB8); val magenta = px(0xC4407E)
        val total = if (peak) 5 else if (blooming) 3 else 0
        for (i in 0 until total) {
            val (fx, fy) = pts[(pts.size * (0.35 + 0.6 * i / (total - 1).coerceAtLeast(1))).toInt().coerceAtMost(pts.size - 1)]
            d.rect(fx - 2, fy - 2, 5, 3, white); d[fx - 2, fy - 2] = pink; d[fx + 2, fy - 2] = pink; d[fx, fy - 3] = white
            d[fx - 3, fy - 1] = pink; d[fx + 3, fy - 1] = pink; d[fx - 1, fy + 1] = shade; d[fx + 1, fy + 1] = shade
            d[fx, fy] = magenta; d[fx, fy + 1] = magenta
        }
        repeat(3) { k -> val (bx, by) = pts[(pts.size - 1 - k * 2).coerceAtLeast(0)]; d[bx + 1, by - 1] = g.light; d[bx + 1, by] = pink }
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
