package app.meraki.designsystem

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
 * As 15 espécies do jardim em ilustração vetorial estilizada (estilo orgânico): copas com volume
 * em camadas, luz vinda do alto à esquerda, flores e frutos com brilho. Mesma lógica do pixel:
 * [SpeciesLook] traz espécie, estágio (0–4) e saúde (0–3); a semente fixa os detalhes.
 *
 * Desenha numa grade de 100 × 116 unidades, com o chão em y = 108, centrada no espaço dado.
 */
object PlantPainter {
    const val W = 100f
    const val H = 116f
    private const val GROUND = 108f

    /** Desenha a planta no retângulo [topLeft]–[size], com a base encostada embaixo. */
    fun draw(scope: DrawScope, look: SpeciesLook, topLeft: Offset = Offset.Zero, size: Size = scope.size, soil: Boolean = true) {
        val k = minOf(size.width / W, size.height / H)
        val ox = topLeft.x + (size.width - W * k) / 2
        val oy = topLeft.y + size.height - H * k
        scope.withTransform({ translate(ox, oy); scale(k, k, pivot = Offset.Zero) }) {
            Painter(this, look, soil).paint()
        }
    }

    internal class Leaf(val light: Color, val mid: Color, val dark: Color)

    private fun c(hex: Long) = Color(0xFF000000 or hex)

    private val greens = mapOf(
        "cacto" to Leaf(c(0x9CCB7A), c(0x6FA65A), c(0x3F7244)),
        "goiabeira" to Leaf(c(0xB5D67F), c(0x7FAE55), c(0x4C7C3C)),
        "mangueira" to Leaf(c(0x86B86A), c(0x4F8C48), c(0x2B5A35)),
        "roseira" to Leaf(c(0x9CC77A), c(0x5E9650), c(0x346138)),
        "begonia" to Leaf(c(0x8FBE72), c(0x5B8E4E), c(0x2F5A36)),
        "girassol" to Leaf(c(0xAAD27C), c(0x76AA52), c(0x46783A)),
        "margarida" to Leaf(c(0xA4CE80), c(0x6FA35A), c(0x427540)),
        "lirio" to Leaf(c(0x9DCB86), c(0x62A061), c(0x36703F)),
        "cajueiro" to Leaf(c(0xAACF7A), c(0x6E9E4E), c(0x40703A)),
        "ipe_amarelo" to Leaf(c(0xB8D88A), c(0x80AE5C), c(0x4E7D40)),
        "ipe_rosa" to Leaf(c(0xB8D88A), c(0x80AE5C), c(0x4E7D40)),
        "flamboyant" to Leaf(c(0xB4DA8C), c(0x78AE5A), c(0x467C3E)),
        "alecrim_dourado" to Leaf(c(0xEDE69A), c(0xC4C25A), c(0x8A8E36)),
        "jaqueira" to Leaf(c(0x7DAE62), c(0x46803F), c(0x24502E)),
        "laranjeira" to Leaf(c(0x98C774), c(0x5B954C), c(0x30623A)),
    )

    private val bark = Leaf(c(0xB08660), c(0x86603F), c(0x5A3E28))
    private val paleBark = Leaf(c(0xCDB89A), c(0xA68D6E), c(0x76604A))
    private val deadWood = Leaf(c(0xB9B1A4), c(0x91897C), c(0x655E54))
    private val sick = c(0xD3BE5C)
    private val verySick = c(0xA97D48)
    private val gold = c(0xE0B65A)
    private val thirst = c(0xC9C27A)
    private val thirstDark = c(0x6E6A3A)

    private class Painter(val d: DrawScope, val look: SpeciesLook, val soil: Boolean) {
        val r = Random(look.seed)
        val stage = look.stage.coerceIn(0, 4)
        val health = look.health.coerceIn(0, 3)
        val dead = health >= 3
        val peak = stage == 4 && health == 0
        val blooming = health == 0 && stage >= 3
        val s = when (stage) { 0 -> 0.2f; 1 -> 0.36f; 2 -> 0.62f; 3 -> 0.84f; else -> 1f }
        val thirsty = look.thirsty && health == 0
        val g: Leaf = run {
            val g0 = (greens[look.species] ?: greens.getValue("goiabeira")).let { b ->
                if (!thirsty) b else Leaf(lerp(b.light, thirst, 0.35f), lerp(b.mid, thirst, 0.3f), lerp(b.dark, thirstDark, 0.25f))
            }
            when (health) {
                1 -> Leaf(lerp(g0.light, sick, 0.45f), lerp(g0.mid, sick, 0.45f), lerp(g0.dark, verySick, 0.3f))
                2 -> Leaf(lerp(g0.light, sick, 0.6f), lerp(g0.mid, verySick, 0.6f), lerp(g0.dark, verySick, 0.55f))
                3 -> deadWood
                else -> g0
            }
        }

        fun paint() {
            ground()
            when {
                stage == 0 -> seedling()
                stage == 1 -> sapling()
                else -> when (look.species) {
                    "cacto" -> cactus()
                    "roseira" -> roses()
                    "begonia" -> begonia()
                    "girassol" -> sunflower()
                    "margarida" -> daisies()
                    "lirio" -> lilies()
                    "alecrim_dourado" -> goldcrest()
                    else -> tree()
                }
            }
            if (health in 1..2) fallenLeaves()
            if (peak) sparkles()
        }

        // --- chão ---

        fun ground() {
            val rx = 14f + 18f * s
            d.drawOval(Color.Black.copy(alpha = 0.10f), Offset(50f - rx, GROUND - 3.5f), Size(rx * 2, 7f))
            if (!soil) return
            d.drawOval(
                Brush.verticalGradient(listOf(c(0x9A7452), c(0x6E4E34)), GROUND - 4f, GROUND + 3f),
                Offset(50f - 13f, GROUND - 4f), Size(26f, 7.5f),
            )
            d.drawOval(c(0xB18A63).copy(alpha = 0.7f), Offset(50f - 8f, GROUND - 3.6f), Size(11f, 2.2f))
            // tufos de capim nas bordas
            val grass = if (dead) deadWood.mid else c(0x86A866)
            listOf(36f, 62f, 40f).forEachIndexed { i, x ->
                blade(x, GROUND + 0.5f, -12f + i * 9f, 5f + i, grass)
                blade(x + 1.5f, GROUND + 0.5f, 10f - i * 4f, 4f + i, grass)
            }
        }

        fun blade(x: Float, y: Float, angle: Float, len: Float, color: Color) {
            d.rotate(angle, Offset(x, y)) {
                val p = Path().apply { moveTo(x - 0.8f, y); quadraticTo(x, y - len * 0.6f, x + 0.3f, y - len); quadraticTo(x + 0.6f, y - len * 0.5f, x + 0.9f, y); close() }
                drawPath(p, color)
            }
        }

        // --- primitivas ---

        /**
         * Folha com volume: a metade voltada para a luz (alto à esquerda) é mais clara, a outra
         * mais escura; nervura central e nervuras laterais finas; a ponta curva de leve. Com sede,
         * as folhas pendem um pouco para baixo.
         */
        fun leaf(x: Float, y: Float, len: Float, wid: Float, angle: Float, pal: Leaf = g, vein: Boolean = true) {
            val a = if (thirsty) angle + (if (angle >= 0) 1 else -1) * (8f + kotlin.math.abs(angle) * 0.3f).coerceAtMost(32f) else angle
            d.rotate(a, Offset(x, y)) {
                val tipX = x + wid * 0.18f; val tipY = y - len
                val whole = Path().apply {
                    moveTo(x, y)
                    cubicTo(x - wid * 1.05f, y - len * 0.22f, x - wid * 0.85f, y - len * 0.78f, tipX, tipY)
                    cubicTo(x + wid * 0.95f, y - len * 0.7f, x + wid * 1.0f, y - len * 0.22f, x, y)
                    close()
                }
                drawPath(whole, Brush.linearGradient(listOf(pal.mid, pal.dark), Offset(x, y - len), Offset(x + wid, y)))
                val lit = Path().apply {
                    moveTo(x, y)
                    cubicTo(x - wid * 1.05f, y - len * 0.22f, x - wid * 0.85f, y - len * 0.78f, tipX, tipY)
                    quadraticTo(x + wid * 0.05f, y - len * 0.5f, x, y)
                    close()
                }
                drawPath(lit, Brush.linearGradient(listOf(pal.light, pal.mid), Offset(x - wid, y - len * 0.8f), Offset(x, y)))
                if (vein && len > 5f) {
                    val vw = maxOf(0.3f, wid * 0.1f)
                    val rib = Path().apply { moveTo(x, y - len * 0.04f); quadraticTo(x + wid * 0.06f, y - len * 0.5f, tipX - wid * 0.05f, tipY + len * 0.12f) }
                    drawPath(rib, pal.dark.copy(alpha = 0.5f), style = Stroke(vw, cap = StrokeCap.Round))
                    if (len > 9f) for (i in 1..3) {
                        val t = 0.22f + i * 0.17f
                        val vx = x + wid * 0.05f * t * 2; val vy = y - len * t
                        drawLine(pal.dark.copy(alpha = 0.28f), Offset(vx, vy), Offset(vx - wid * 0.55f, vy - len * 0.1f), strokeWidth = vw * 0.7f, cap = StrokeCap.Round)
                        drawLine(pal.dark.copy(alpha = 0.22f), Offset(vx, vy), Offset(vx + wid * 0.55f, vy - len * 0.1f), strokeWidth = vw * 0.7f, cap = StrokeCap.Round)
                    }
                }
            }
        }

        /** Tufo de folhagem: volume em degradê, sombra embaixo e folhinhas claras na borda de cima. */
        fun puff(x: Float, y: Float, rad: Float, pal: Leaf) {
            // sombra que o tufo projeta sobre os de trás
            d.drawCircle(lerp(pal.dark, Color.Black, 0.12f), rad * 0.96f, Offset(x + rad * 0.08f, y + rad * 0.16f))
            d.drawCircle(
                Brush.radialGradient(listOf(pal.light, pal.mid, pal.dark), Offset(x - rad * 0.35f, y - rad * 0.45f), rad * 1.45f),
                rad, Offset(x, y),
            )
            // folhinhas recortando a borda iluminada
            val m = (5 + rad / 2f).toInt().coerceAtMost(9)
            for (i in 0 until m) {
                val ang = -170f + i * (160f / (m - 1))
                val rr = Math.toRadians(ang.toDouble())
                val ex = x + cos(rr).toFloat() * rad * 0.86f; val ey = y + sin(rr).toFloat() * rad * 0.86f
                leaf(ex, ey, rad * 0.55f, rad * 0.22f, ang + 90f + (r.nextFloat() - 0.5f) * 20f, Leaf(pal.light, lerp(pal.light, pal.mid, 0.5f), pal.mid), vein = false)
            }
            d.drawOval(Color.White.copy(alpha = 0.07f), Offset(x - rad * 0.55f, y - rad * 0.7f), Size(rad * 0.5f, rad * 0.26f))
        }

        /**
         * Copa: uma silhueta escura que une tudo, tufos de folhagem de trás para a frente (os de
         * baixo mais escuros, os do alto pegando luz) e folhas soltas na borda.
         */
        fun canopy(cx: Float, cy: Float, rx: Float, ry: Float, pal: Leaf, n: Int, density: Float = 1f): List<Offset> {
            val count = (n * density).toInt().coerceAtLeast(3)
            val pts = List(count) {
                val a = r.nextFloat() * 2 * PI.toFloat(); val m = kotlin.math.sqrt(r.nextFloat()) * 0.7f
                Offset(cx + cos(a) * rx * m, cy + sin(a) * ry * m)
            }.sortedByDescending { it.y }
            val base = minOf(rx, ry) * 0.5f
            // sombra da copa no tronco e silhueta
            d.drawOval(pal.dark, Offset(cx - rx * 0.78f, cy - ry * 0.7f), Size(rx * 1.56f, ry * 1.45f))
            d.drawOval(Color.Black.copy(alpha = 0.12f), Offset(cx - rx * 0.7f, cy + ry * 0.35f), Size(rx * 1.4f, ry * 0.55f))
            // folhas na borda, por trás dos tufos
            repeat((count * 1.6f).toInt()) {
                val a = r.nextFloat() * 2 * PI.toFloat()
                val ex = cx + cos(a) * rx * 0.88f; val ey = cy + sin(a) * ry * 0.85f
                if (ey < cy + ry * 0.55f) leaf(ex, ey, 5.5f + r.nextFloat() * 2.5f, 2.2f, Math.toDegrees(a.toDouble()).toFloat() + 90f, pal, vein = false)
            }
            pts.forEach { p ->
                val shade = ((p.y - (cy - ry)) / (2 * ry)).coerceIn(0f, 1f)
                val tuft = Leaf(lerp(pal.light, pal.mid, shade * 0.5f), lerp(pal.mid, pal.dark, shade * 0.4f), pal.dark)
                puff(p.x, p.y, base * (0.7f + r.nextFloat() * 0.4f), tuft)
            }
            // luz de borda no alto à esquerda
            d.drawArc(pal.light.copy(alpha = 0.35f), 195f, 70f, false, Offset(cx - rx * 0.9f, cy - ry * 0.85f), Size(rx * 1.8f, ry * 1.7f), style = Stroke(1.1f, cap = StrokeCap.Round))
            return pts
        }

        /** Tronco afunilado com degradê lateral e um fio de luz. */
        fun trunk(x0: Float, y0: Float, x1: Float, y1: Float, w0: Float, w1: Float, pal: Leaf, bend: Float = 0f) {
            val mx = (x0 + x1) / 2 + bend; val my = (y0 + y1) / 2
            val p = Path().apply {
                moveTo(x0 - w0 / 2, y0)
                quadraticTo(mx - (w0 + w1) / 4, my, x1 - w1 / 2, y1)
                lineTo(x1 + w1 / 2, y1)
                quadraticTo(mx + (w0 + w1) / 4, my, x0 + w0 / 2, y0)
                close()
            }
            d.drawPath(p, Brush.horizontalGradient(listOf(pal.light, pal.mid, pal.dark), minOf(x0, x1) - w0 / 2, maxOf(x0, x1) + w0 / 2))
            // raízes que se abrem no chão e sulcos da casca
            if (w0 > 3.5f) {
                val root = Path().apply { moveTo(x0 - w0 / 2, y0); quadraticTo(x0 - w0 * 0.55f, y0 - 1.2f, x0 - w0 * 1.05f, y0 + 0.4f); lineTo(x0 - w0 * 0.2f, y0 + 0.4f); close() }
                d.drawPath(root, pal.mid)
                val root2 = Path().apply { moveTo(x0 + w0 / 2, y0); quadraticTo(x0 + w0 * 0.55f, y0 - 1.2f, x0 + w0 * 1.0f, y0 + 0.4f); lineTo(x0 + w0 * 0.2f, y0 + 0.4f); close() }
                d.drawPath(root2, pal.dark)
                for (i in 0..2) {
                    val f = -0.22f + i * 0.2f
                    val gp = Path().apply {
                        moveTo(x0 + f * w0, y0 - 1f)
                        quadraticTo(mx + f * (w0 + w1) / 2 + 0.6f, my, x1 + f * w1, y1 + 1.5f)
                    }
                    d.drawPath(gp, pal.dark.copy(alpha = 0.32f), style = Stroke(0.35f, cap = StrokeCap.Round))
                }
                d.drawLine(pal.light.copy(alpha = 0.55f), Offset(x0 - w0 * 0.3f, y0 - 2f), Offset(x1 - w1 * 0.3f, y1 + 2f), strokeWidth = 0.5f, cap = StrokeCap.Round)
            }
        }

        fun branch(x0: Float, y0: Float, x1: Float, y1: Float, w: Float, pal: Leaf) {
            d.drawLine(pal.dark, Offset(x0, y0), Offset(x1, y1), strokeWidth = w, cap = StrokeCap.Round)
            d.drawLine(pal.mid, Offset(x0 - w * 0.15f, y0), Offset(x1 - w * 0.15f, y1), strokeWidth = w * 0.6f, cap = StrokeCap.Round)
        }

        /** Flor: pétalas em gota com base mais escura, brilho na ponta, miolo com estames. */
        fun flower(x: Float, y: Float, rad: Float, petal: Color, center: Color, petals: Int = 5, turn: Float = 0f) {
            val light = lerp(petal, Color.White, 0.5f)
            val deep = lerp(petal, Color.Black, 0.22f)
            for (i in 0 until petals) {
                val a = turn + i * 360f / petals
                d.rotate(a, Offset(x, y)) {
                    val w = rad * (if (petals > 8) 0.34f else 0.5f)
                    val pp = Path().apply {
                        moveTo(x, y)
                        cubicTo(x - w * 1.1f, y - rad * 0.35f, x - w, y - rad * 0.95f, x, y - rad * 1.05f)
                        cubicTo(x + w, y - rad * 0.95f, x + w * 1.1f, y - rad * 0.35f, x, y)
                        close()
                    }
                    drawPath(pp, Brush.verticalGradient(listOf(light, petal, deep), y - rad * 1.05f, y))
                    if (rad > 2.2f) drawLine(deep.copy(alpha = 0.3f), Offset(x, y - rad * 0.2f), Offset(x, y - rad * 0.75f), strokeWidth = rad * 0.05f)
                }
            }
            d.drawCircle(Brush.radialGradient(listOf(lerp(center, Color.White, 0.4f), center, lerp(center, Color.Black, 0.3f)), Offset(x - rad * 0.1f, y - rad * 0.12f), rad * 0.42f), rad * 0.3f, Offset(x, y))
            if (rad > 2.5f) for (i in 0 until 6) {
                val aa = i * PI / 3 + turn
                d.drawCircle(lerp(center, Color.Black, 0.35f), rad * 0.045f, Offset(x + cos(aa).toFloat() * rad * 0.17f, y + sin(aa).toFloat() * rad * 0.17f))
            }
        }

        /** Fruto redondo ou oval com brilho especular. */
        fun fruit(x: Float, y: Float, rx: Float, ry: Float, light: Color, dark: Color, stem: Boolean = true) {
            if (stem) d.drawLine(bark.dark, Offset(x, y - ry), Offset(x + 0.4f, y - ry - 1.6f), strokeWidth = 0.6f, cap = StrokeCap.Round)
            d.drawOval(Brush.radialGradient(listOf(light, dark), Offset(x - rx * 0.35f, y - ry * 0.35f), maxOf(rx, ry) * 1.4f), Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
            d.drawOval(Color.White.copy(alpha = 0.6f), Offset(x - rx * 0.6f, y - ry * 0.65f), Size(rx * 0.5f, ry * 0.35f))
        }

        fun sparkles() {
            repeat(3) {
                val x = 16f + r.nextFloat() * 68f; val y = 14f + r.nextFloat() * 50f
                d.drawSparkle(Offset(x, y), 2.4f + r.nextFloat() * 1.6f, gold)
            }
        }

        fun fallenLeaves() {
            repeat(2 + health * 2) {
                val x = 28f + r.nextFloat() * 44f
                leaf(x, GROUND + 1f - r.nextFloat() * 2f, 3.5f, 1.4f, 70f + r.nextFloat() * 40f, Leaf(sick, lerp(sick, verySick, 0.5f), verySick), vein = false)
            }
        }

        // --- estágios iniciais ---

        fun seedling() {
            if (dead) {
                d.drawLine(deadWood.mid, Offset(50f, GROUND - 2f), Offset(52f, GROUND - 9f), strokeWidth = 1.1f, cap = StrokeCap.Round)
                leaf(52f, GROUND - 9f, 4f, 1.6f, 120f, deadWood, vein = false)
                return
            }
            d.drawLine(g.mid, Offset(50f, GROUND - 2f), Offset(50f, GROUND - 10f), strokeWidth = 1.2f, cap = StrokeCap.Round)
            leaf(50f, GROUND - 9.5f, 6.5f, 3f, -55f)
            leaf(50f, GROUND - 10f, 7f, 3.2f, 50f)
        }

        fun sapling() {
            val top = GROUND - 30f
            if (look.species == "cacto") {
                capsule(50f, GROUND - 2f, 8f, 16f, if (dead) deadWood else g)
                return
            }
            val woody = look.species !in setOf("girassol", "margarida", "lirio", "begonia", "roseira")
            val stem = if (dead) deadWood else if (woody) bark else g
            d.drawLine(stem.dark, Offset(50f, GROUND - 2f), Offset(50.5f, top), strokeWidth = 1.8f, cap = StrokeCap.Round)
            d.drawLine(stem.mid, Offset(49.7f, GROUND - 2f), Offset(50.2f, top), strokeWidth = 0.9f, cap = StrokeCap.Round)
            if (dead) {
                leaf(50.5f, top + 2f, 6f, 2f, 140f, deadWood, vein = false)
                leaf(50.5f, top + 10f, 5f, 2f, -150f, deadWood, vein = false)
                return
            }
            leaf(50.5f, top + 1f, 9f, 3.8f, -10f)
            leaf(50.3f, top + 6f, 9f, 3.8f, -60f)
            leaf(50.3f, top + 8f, 9.5f, 3.8f, 58f)
            leaf(50f, top + 16f, 8f, 3.4f, -75f)
            leaf(50f, top + 18f, 8f, 3.4f, 72f)
        }

        // --- árvores ---

        fun tree() {
            val sp = look.species
            val wood = when { dead -> deadWood; sp == "goiabeira" || sp == "ipe_amarelo" || sp == "ipe_rosa" -> paleBark; else -> bark }
            val (crownRx, crownRy, trunkH) = when (sp) {
                "cajueiro" -> Triple(40f, 19f, 30f)
                "flamboyant" -> Triple(44f, 15f, 40f)
                "jaqueira" -> Triple(27f, 32f, 44f)
                "mangueira" -> Triple(33f, 28f, 34f)
                "laranjeira" -> Triple(29f, 26f, 32f)
                "goiabeira" -> Triple(31f, 22f, 36f)
                else -> Triple(31f, 24f, 40f) // ipês
            }
            val th = trunkH * s
            val topY = GROUND - th
            val lean = if (sp == "cajueiro") 7f * s else 0f
            val tx = 50f + lean
            val crownY = topY - crownRy * s * 0.35f
            trunk(50f, GROUND - 1f, tx, topY, 7f * s + 2.5f, 3.4f * s + 1.2f, wood, bend = if (sp == "cajueiro") -4f * s else 1.5f * s)
            // galhos que sobem para a copa
            val forks = if (sp == "flamboyant") 4 else 3
            val ends = List(forks) { i ->
                val f = if (forks == 1) 0f else i / (forks - 1f) - 0.5f
                Offset(tx + f * crownRx * s * 1.1f, crownY - crownRy * s * (0.2f + 0.25f * (1 - kotlin.math.abs(f) * 2)))
            }
            ends.forEach { e -> branch(tx, topY + 2f, e.x, e.y, 2.2f * s + 0.6f, wood) }

            if (dead) {
                // galhos secos: ramificam em pontas finas, sem folha
                ends.forEach { e ->
                    branch(e.x, e.y, e.x - 6f * s, e.y - 8f * s, 1.1f * s + 0.4f, wood)
                    branch(e.x, e.y, e.x + 7f * s, e.y - 6f * s, 1f * s + 0.4f, wood)
                }
                return
            }
            val bloomColors = when (sp) {
                "ipe_amarelo" -> Leaf(c(0xFFE98A), c(0xF2C232), c(0xC9921C))
                "ipe_rosa" -> Leaf(c(0xFBD3E3), c(0xE68DB6), c(0xB45A87))
                else -> null
            }
            val density = when (health) { 1 -> 0.85f; 2 -> 0.5f; else -> 1f }
            val pal = if (bloomColors != null && blooming) bloomColors else g
            val n = if (sp == "flamboyant") 11 else 9
            val pts = canopy(tx, crownY, crownRx * s, crownRy * s, pal, n, density)
            if (bloomColors != null && blooming) {
                // algumas folhas verdes ainda aparecem entre as flores
                pts.take(2).forEach { p -> leaf(p.x, p.y + 2f, 4f, 1.8f, r.nextFloat() * 60f - 30f, g, vein = false) }
                // florzinhas soltas sobre a copa: lê como cacho de flores, não como bola
                repeat(if (peak) 26 else 14) {
                    val a = r.nextFloat() * 2 * PI.toFloat(); val m = kotlin.math.sqrt(r.nextFloat()) * 0.85f
                    flower(tx + cos(a) * crownRx * s * m, crownY + sin(a) * crownRy * s * m, 1.5f + r.nextFloat() * 0.6f, bloomColors.light, bloomColors.dark, turn = r.nextFloat() * 72f)
                }
                if (peak) repeat(6) {
                    val x = 28f + r.nextFloat() * 44f
                    d.drawOval(bloomColors.mid, Offset(x, GROUND - 1.5f + r.nextFloat() * 2f), Size(2.2f, 1.3f))
                }
            }
            if (!blooming) return
            val many = if (peak) 1f else 0.5f
            when (sp) {
                "flamboyant" -> repeat((30 * many).toInt()) {
                    val a = r.nextFloat() * 2 * PI.toFloat(); val m = kotlin.math.sqrt(r.nextFloat()) * 0.9f
                    val x = tx + cos(a) * crownRx * s * m; val y = crownY + sin(a) * crownRy * s * m - 2f
                    flower(x, y, 2.3f + r.nextFloat() * 0.8f, if (r.nextInt(3) == 0) c(0xF58A4A) else c(0xE5482E), c(0xF7C948), turn = r.nextFloat() * 72f)
                }
                "laranjeira" -> repeat((9 * many).toInt()) {
                    val p = pts[it % pts.size]
                    if (peak) fruit(p.x + r.nextFloat() * 6f - 3f, p.y + r.nextFloat() * 6f, 3.2f, 3.2f, c(0xFFC266), c(0xE57B1E))
                    else flower(p.x, p.y, 1.8f, Color.White, c(0xF2D46B))
                }
                "mangueira" -> repeat((7 * many).toInt()) {
                    val p = pts[it % pts.size]
                    fruit(p.x + r.nextFloat() * 6f - 3f, p.y + crownRy * s * 0.3f, 2.4f, 3.4f, c(0xF6C95A), c(0xD9592E))
                }
                "goiabeira" -> repeat((8 * many).toInt()) {
                    val p = pts[it % pts.size]
                    fruit(p.x + r.nextFloat() * 6f - 3f, p.y + r.nextFloat() * 6f, 2.8f, 3.2f, c(0xE7EA9A), c(0x9DB64A))
                }
                "cajueiro" -> repeat((7 * many).toInt()) {
                    val p = pts[it % pts.size]
                    val x = p.x + r.nextFloat() * 6f - 3f; val y = p.y + crownRy * s * 0.35f
                    fruit(x, y, 2.4f, 3.3f, c(0xFFD66B), c(0xE2462F))
                    d.drawOval(c(0x8A7360), Offset(x - 1.6f, y + 2.6f), Size(3.2f, 2.4f))
                }
                "jaqueira" -> repeat((5 * many).toInt().coerceAtLeast(2)) { i ->
                    val y = topY + 6f + i * 5f
                    jackfruit(tx + if (i % 2 == 0) -3.5f else 3.5f, minOf(y, GROUND - 10f))
                }
            }
        }

        fun jackfruit(x: Float, y: Float) {
            fruit(x, y, 3.4f, 5f, c(0xC4D07A), c(0x6F8A3A), stem = false)
            repeat(8) { d.drawCircle(c(0x5E7A32).copy(alpha = 0.6f), 0.35f, Offset(x - 2f + r.nextFloat() * 4f, y - 3.5f + r.nextFloat() * 7f)) }
        }

        // --- plantas de chão ---

        fun capsule(x: Float, base: Float, w: Float, h: Float, pal: Leaf) {
            d.drawRoundRect(
                Brush.horizontalGradient(listOf(pal.light, pal.mid, pal.dark), x - w / 2, x + w / 2),
                Offset(x - w / 2, base - h), Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2),
            )
        }

        fun cactus() {
            val pal = g
            val h = 62f * s; val w = 15f * s + 3f
            val lean = if (dead) 8f else 0f
            d.rotate(lean, Offset(50f, GROUND)) {
                if (s >= 0.8f) {
                    // braços em L
                    capsule(50f - w * 0.95f, GROUND - h * 0.42f, w * 0.62f, h * 0.38f, pal)
                    d.drawRoundRect(pal.mid, Offset(50f - w * 0.95f, GROUND - h * 0.5f), Size(w * 0.8f, w * 0.5f), androidx.compose.ui.geometry.CornerRadius(w * 0.25f))
                    capsule(50f + w * 0.95f, GROUND - h * 0.55f, w * 0.6f, h * 0.32f, pal)
                    d.drawRoundRect(pal.mid, Offset(50f + w * 0.2f, GROUND - h * 0.62f), Size(w * 0.8f, w * 0.5f), androidx.compose.ui.geometry.CornerRadius(w * 0.25f))
                }
                capsule(50f, GROUND - 1f, w, h, pal)
                // nervuras e espinhos
                listOf(-0.25f, 0f, 0.25f).forEach { f ->
                    d.drawLine(pal.dark.copy(alpha = 0.35f), Offset(50f + f * w, GROUND - h + w * 0.4f), Offset(50f + f * w, GROUND - 3f), strokeWidth = 0.5f)
                }
                repeat((14 * s).toInt() + 4) {
                    val x = 50f + (r.nextFloat() - 0.5f) * w * 0.9f; val y = GROUND - 4f - r.nextFloat() * (h - 6f)
                    d.drawLine(c(0xF3EDD0), Offset(x, y), Offset(x + 1.1f, y - 0.8f), strokeWidth = 0.35f, cap = StrokeCap.Round)
                }
                if (blooming) flower(50f, GROUND - h - 1f, if (peak) 4.5f else 3f, c(0xF07AA0), c(0xF6D55C), petals = 7)
                if (peak) flower(50f - w * 0.95f, GROUND - h * 0.82f, 3f, c(0xF6A2BE), c(0xF6D55C), petals = 6)
            }
        }

        fun roses() {
            val n = (3 + 5 * s).toInt()
            val stems = List(n) { i ->
                val f = i / (n - 1f) - 0.5f
                Offset(50f + f * 48f * s, GROUND - (34f + r.nextFloat() * 16f) * s - 6f)
            }
            val stemPal = if (dead) deadWood else Leaf(g.mid, g.dark, g.dark)
            stems.forEach { e ->
                val p = Path().apply { moveTo(50f, GROUND - 1f); quadraticTo((50f + e.x) / 2 + (e.x - 50f) * 0.2f, (GROUND + e.y) / 2, e.x, e.y) }
                d.drawPath(p, stemPal.mid, style = Stroke(1.3f, cap = StrokeCap.Round))
            }
            if (dead) return
            stems.forEach { e ->
                leaf(e.x, e.y + 8f, 6f, 2.8f, -60f); leaf(e.x, e.y + 12f, 6f, 2.8f, 55f); leaf(e.x, e.y + 4f, 5f, 2.4f, 20f)
            }
            canopy(50f, GROUND - 22f * s, 22f * s, 14f * s, g, 6, if (health == 2) 0.5f else 0.9f)
            if (blooming) stems.forEachIndexed { i, e -> if (peak || i % 2 == 0) rose(e.x, e.y, if (peak) 4.2f else 3.2f) }
        }

        /** Rosa vista de lado e de cima: sépalas, pétalas externas abertas e o botão central em camadas. */
        fun rose(x: Float, y: Float, rad: Float) {
            val base = c(0xD9485F); val dark = c(0x9E2840); val light = c(0xF6A3B0)
            leaf(x, y + rad * 0.6f, rad * 0.9f, rad * 0.3f, 150f, g, vein = false)
            leaf(x, y + rad * 0.6f, rad * 0.9f, rad * 0.3f, -150f, g, vein = false)
            for (i in 0 until 5) {
                val a = i * 72.0 * PI / 180 + 0.3
                val px = x + cos(a).toFloat() * rad * 0.5f; val py = y + sin(a).toFloat() * rad * 0.42f
                d.drawCircle(Brush.radialGradient(listOf(light, base, dark), Offset(px - rad * 0.2f, py - rad * 0.25f), rad * 0.8f), rad * 0.55f, Offset(px, py))
            }
            d.drawCircle(Brush.radialGradient(listOf(base, dark), Offset(x, y - rad * 0.1f), rad * 0.6f), rad * 0.5f, Offset(x, y - rad * 0.05f))
            d.drawArc(light, 190f, 160f, false, Offset(x - rad * 0.38f, y - rad * 0.4f), Size(rad * 0.76f, rad * 0.6f), style = Stroke(rad * 0.12f, cap = StrokeCap.Round))
            d.drawArc(dark, 20f, 150f, false, Offset(x - rad * 0.22f, y - rad * 0.22f), Size(rad * 0.44f, rad * 0.36f), style = Stroke(rad * 0.08f, cap = StrokeCap.Round))
            d.drawCircle(light.copy(alpha = 0.6f), rad * 0.1f, Offset(x - rad * 0.25f, y - rad * 0.35f))
        }

        fun begonia() {
            val n = (4 + 6 * s).toInt()
            val pal = g
            if (dead) {
                repeat(n) { i -> leaf(50f + (i - n / 2f) * 3f, GROUND - 1f, 10f * s + 4f, 4f * s + 1f, 100f * (if (i % 2 == 0) 1 else -1), deadWood, vein = false) }
                return
            }
            // folhas grandes em asa de anjo, com pintinhas prateadas
            repeat(n) { i ->
                val f = i / (n - 1f) - 0.5f
                val ang = f * 120f + r.nextFloat() * 10f
                val len = (22f + r.nextFloat() * 8f) * s
                leaf(50f + f * 6f, GROUND - 1f, len, len * 0.42f, ang, pal)
                val rad = Math.toRadians(ang.toDouble() - 90)
                repeat(3) { k ->
                    val t = 0.35f + k * 0.2f
                    d.drawCircle(Color.White.copy(alpha = 0.55f), 0.55f, Offset(50f + f * 6f + cos(rad).toFloat() * len * t + 1f, GROUND - 1f + sin(rad).toFloat() * len * t))
                }
            }
            if (blooming) repeat(if (peak) 5 else 3) {
                val x = 38f + r.nextFloat() * 24f; val y = GROUND - (20f + r.nextFloat() * 10f) * s - 4f
                d.drawLine(c(0xC0606E), Offset(x, y + 6f), Offset(x, y), strokeWidth = 0.6f)
                flower(x, y, 2.4f, c(0xF08A8A), c(0xF7D36A), petals = 4, turn = 45f)
                flower(x + 2.6f, y + 2f, 1.8f, c(0xF4A0A0), c(0xF7D36A), petals = 4)
            }
        }

        fun sunflower() {
            val heads = if (stage == 4) listOf(50f to 68f, 64f to 48f) else listOf(50f to 62f)
            heads.forEachIndexed { i, (x, hgt) ->
                val h = hgt * s; val top = GROUND - h
                val pal = if (dead) deadWood else g
                d.drawLine(pal.dark, Offset(x, GROUND - 1f), Offset(x + 1f, top), strokeWidth = 2.2f * s + 0.6f, cap = StrokeCap.Round)
                d.drawLine(pal.light, Offset(x - 0.4f, GROUND - 1f), Offset(x + 0.6f, top), strokeWidth = 0.8f * s, cap = StrokeCap.Round)
                if (dead) {
                    d.drawCircle(c(0x7A6A55), 5f * s, Offset(x + 4f * s, top + 4f * s))
                    leaf(x, top + h * 0.5f, 10f * s, 5f * s, 150f, deadWood, vein = false)
                    return@forEachIndexed
                }
                listOf(0.35f to -65f, 0.55f to 62f, 0.72f to -58f).forEach { (t, a) -> leaf(x, GROUND - h * t, 14f * s, 7f * s, a) }
                if (blooming || i == 0 && stage >= 2) {
                    val rad = (if (blooming) 11f else 6f) * s
                    if (blooming) {
                        repeat(16) { k ->
                            val a = k * 22.5f
                            d.rotate(a, Offset(x + 1f, top)) {
                                drawOval(Brush.verticalGradient(listOf(c(0xFFE680), c(0xF2B526)), top - rad * 1.7f, top), Offset(x + 1f - rad * 0.22f, top - rad * 1.7f), Size(rad * 0.44f, rad * 1.1f))
                            }
                        }
                    } else {
                        repeat(8) { k -> d.rotate(k * 45f, Offset(x + 1f, top)) { drawOval(g.mid, Offset(x + 1f - rad * 0.25f, top - rad * 1.3f), Size(rad * 0.5f, rad * 0.9f)) } }
                    }
                    d.drawCircle(Brush.radialGradient(listOf(c(0x8A5A2E), c(0x4E3018)), Offset(x, top - rad * 0.2f), rad), rad * 0.75f, Offset(x + 1f, top))
                    if (blooming) repeat(10) {
                        val a = r.nextFloat() * 2 * PI; val m = r.nextFloat() * rad * 0.6f
                        d.drawCircle(c(0xB07A3E), 0.45f, Offset(x + 1f + cos(a).toFloat() * m, top + sin(a).toFloat() * m))
                    }
                }
            }
        }

        fun daisies() {
            val n = (4 + 6 * s).toInt()
            val pal = if (dead) deadWood else g
            repeat(n) { i -> leaf(50f + (i - n / 2f) * 2f, GROUND - 1f, 12f * s + 3f, 2.6f, (i - n / 2f) * 18f, pal, vein = false) }
            if (dead) return
            val heads = List(n) { i ->
                val f = i / (n - 1f) - 0.5f
                Offset(50f + f * 40f * s + r.nextFloat() * 4f, GROUND - (26f + r.nextFloat() * 18f) * s - 4f)
            }
            heads.forEach { e ->
                val p = Path().apply { moveTo(50f + (e.x - 50f) * 0.2f, GROUND - 1f); quadraticTo(e.x, (GROUND + e.y) / 2 + 4f, e.x, e.y) }
                d.drawPath(p, g.dark, style = Stroke(0.9f, cap = StrokeCap.Round))
            }
            heads.forEachIndexed { i, e ->
                if (blooming && (peak || i % 2 == 0)) flower(e.x, e.y, if (peak) 4.2f else 3.4f, c(0xFBF8EE), c(0xF2C232), petals = 11, turn = r.nextFloat() * 30f)
                else d.drawCircle(g.light, 1.6f, e)
            }
        }

        fun lilies() {
            val pal = if (dead) deadWood else g
            val n = (5 + 5 * s).toInt()
            repeat(n) { i ->
                val f = i / (n - 1f) - 0.5f
                leaf(50f + f * 6f, GROUND - 1f, (26f + r.nextFloat() * 10f) * s, 3.2f * s + 1f, f * 70f + (if (dead) 50f * kotlin.math.sign(f + 0.01f) else 0f), pal, vein = !dead)
            }
            if (dead || stage < 2) return
            val stems = if (stage == 4) 3 else if (stage == 3) 2 else 1
            repeat(stems) { i ->
                val x = 44f + i * 7f + r.nextFloat() * 3f; val top = GROUND - (44f + i * 6f) * s
                d.drawLine(g.dark, Offset(50f, GROUND - 1f), Offset(x, top), strokeWidth = 1.1f, cap = StrokeCap.Round)
                if (blooming) lily(x, top, if (peak) 6f else 4.8f) else fruit(x, top, 1.6f, 3f, g.light, g.mid, stem = false)
            }
        }

        fun lily(x: Float, y: Float, rad: Float) {
            val petal = c(0xFFF3EE); val blush = c(0xEE8FA0)
            repeat(6) { k ->
                d.rotate(k * 60f + 30f, Offset(x, y)) {
                    val p = Path().apply {
                        moveTo(x, y)
                        quadraticTo(x - rad * 0.45f, y - rad * 0.6f, x, y - rad * 1.25f)
                        quadraticTo(x + rad * 0.45f, y - rad * 0.6f, x, y)
                        close()
                    }
                    drawPath(p, Brush.verticalGradient(listOf(petal, lerp(petal, blush, 0.6f), blush), y - rad * 1.25f, y))
                }
            }
            repeat(5) { k ->
                val a = k * 72.0 * PI / 180
                d.drawLine(c(0xB06A3A), Offset(x, y), Offset(x + cos(a).toFloat() * rad * 0.5f, y + sin(a).toFloat() * rad * 0.5f), strokeWidth = 0.35f)
            }
        }

        /** Alecrim-dourado (cipreste 'Goldcrest'): um cone de agulhas douradas em camadas. */
        fun goldcrest() {
            val pal = g
            val h = 70f * s; val w = 30f * s + 4f
            d.drawLine(if (dead) deadWood.dark else bark.dark, Offset(50f, GROUND - 1f), Offset(50f, GROUND - 6f), strokeWidth = 2.4f)
            if (dead) {
                repeat(6) { i ->
                    val y = GROUND - 6f - i * h / 7f
                    branch(50f, y, 50f - (6 - i) * 2.4f * s, y - 3f, 0.8f, deadWood)
                    branch(50f, y, 50f + (6 - i) * 2.4f * s, y - 3f, 0.8f, deadWood)
                }
                d.drawLine(deadWood.mid, Offset(50f, GROUND - 6f), Offset(50f, GROUND - h), strokeWidth = 1.2f)
                return
            }
            val tiers = 5
            repeat(tiers) { i ->
                val t = i / (tiers - 1f)
                val y = GROUND - 6f - t * (h - 8f)
                val tw = w * (1f - t * 0.75f)
                val p = Path().apply {
                    moveTo(50f - tw / 2, y)
                    quadraticTo(50f - tw * 0.3f, y - h * 0.22f, 50f, y - h * 0.3f)
                    quadraticTo(50f + tw * 0.3f, y - h * 0.22f, 50f + tw / 2, y)
                    quadraticTo(50f, y + 3f, 50f - tw / 2, y)
                    close()
                }
                d.drawPath(p, Brush.linearGradient(listOf(pal.light, pal.mid, pal.dark), Offset(50f - tw / 2, y - h * 0.3f), Offset(50f + tw / 2, y)))
            }
            // agulhas
            repeat((40 * s).toInt() + 6) {
                val y = GROUND - 8f - r.nextFloat() * (h - 10f)
                val tt = (GROUND - 6f - y) / h
                val x = 50f + (r.nextFloat() - 0.5f) * w * (1f - tt * 0.8f) * 0.8f
                d.drawLine(if (r.nextBoolean()) pal.light else pal.dark.copy(alpha = 0.5f), Offset(x, y), Offset(x + (r.nextFloat() - 0.5f) * 2.5f, y + 1.6f), strokeWidth = 0.4f, cap = StrokeCap.Round)
            }
        }
    }
}

/** A planta de uma área no estilo em uso: ilustrada (orgânico) ou em pixels. Base embaixo. */
@androidx.compose.runtime.Composable
fun SpeciesPlant(look: SpeciesLook, modifier: androidx.compose.ui.Modifier) {
    if (Meraki.isPixel) {
        PixelArt(look, SpeciesArt.W, SpeciesArt.H, modifier, alignBottom = true) { SpeciesArt.draw(this, 0, SpeciesArt.H, look) }
    } else {
        androidx.compose.foundation.Canvas(modifier) { PlantPainter.draw(this, look) }
    }
}
