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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.sin

/**
 * As 25 espécies do jardim em ilustração vetorial estilizada (estilo orgânico): copas com volume
 * em camadas, luz vinda do alto à esquerda, flores e frutos com brilho. Mesma lógica do pixel:
 * [SpeciesLook] traz espécie, estágio (0–4) e saúde (0–3); a semente fixa os detalhes.
 *
 * Desenha numa grade de 100 × 116 unidades, com o chão em y = 108, centrada no espaço dado.
 */
object PlantPainter {
    const val W = 100f
    const val H = 116f
    const val GROUND = 108f

    /** Desenha a planta no retângulo [topLeft]–[size], com a base encostada embaixo. */
    fun draw(
        scope: DrawScope, look: SpeciesLook, topLeft: Offset = Offset.Zero, size: Size = scope.size, soil: Boolean = true,
        tropical: Boolean = ProjectPalette.style == UiStyle.Illustrated,
    ) {
        val k = minOf(size.width / W, size.height / H)
        val ox = topLeft.x + (size.width - W * k) / 2
        val oy = topLeft.y + size.height - H * k
        scope.withTransform({ translate(ox, oy); scale(k, k, pivot = Offset.Zero) }) {
            Painter(this, look, soil, tropical).paint()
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
        "salgueiro" to Leaf(c(0xC2E08C), c(0x8CBC5C), c(0x527F40)),
        "carvalho" to Leaf(c(0x84B068), c(0x4E8444), c(0x2A5632)),
        "cerejeira" to Leaf(c(0xA8D07E), c(0x6FA352), c(0x3F7040)),
        "coqueiro" to Leaf(c(0xA4D470), c(0x5FA544), c(0x2C6E34)),
        "palmeira_real" to Leaf(c(0x94CE7A), c(0x58A050), c(0x2A6A3E)),
        "tulipa" to Leaf(c(0xA8D890), c(0x6AAE62), c(0x3A7A48)),
        "lavanda" to Leaf(c(0xC4D4A0), c(0x93AA78), c(0x5E7650)),
        "hortensia" to Leaf(c(0x9CCB78), c(0x5C9650), c(0x2F6034)),
        "papoula" to Leaf(c(0xB0CE8A), c(0x7CA45E), c(0x4A7442)),
        "orquidea" to Leaf(c(0x86C078), c(0x4C9250), c(0x27603A)),
    )

    private val bark = Leaf(c(0xB08660), c(0x86603F), c(0x5A3E28))
    private val paleBark = Leaf(c(0xCDB89A), c(0xA68D6E), c(0x76604A))
    /** Casca da cerejeira: cinza-avermelhada e lisa, com lenticelas. */
    private val cherryBark = Leaf(c(0xB69488), c(0x8C6A5E), c(0x5C4038))
    private val deadWood = Leaf(c(0xB9B1A4), c(0x91897C), c(0x655E54))
    private val sick = c(0xD3BE5C)
    private val verySick = c(0xA97D48)
    private val gold = c(0xE0B65A)
    private val thirst = c(0xC9C27A)
    private val thirstDark = c(0x6E6A3A)

    /** Cascas do estilo tropical (Jardim ilustrado): madeira avermelhada, quente. */
    private val tropicalBark = Leaf(c(0xD08A56), c(0xA85A34), c(0x6E3320))
    private val tropicalPaleBark = Leaf(c(0xE6C79A), c(0xC49A68), c(0x8A6038))

    /** Verdes do Jardim ilustrado: mais vivos, puxados para o esmeralda e o limão. */
    private fun tropicalLeaf(b: Leaf, golden: Boolean) =
        if (golden) Leaf(c(0xFFF28A), c(0xE9C62E), c(0xA8741A))
        else Leaf(lerp(b.light, c(0xC4F27A), 0.55f), lerp(b.mid, c(0x1FB05C), 0.5f), lerp(b.dark, c(0x07654A), 0.55f))

    private class Painter(val d: DrawScope, val look: SpeciesLook, val soil: Boolean, val tropical: Boolean = false) {
        val bark = if (tropical) tropicalBark else PlantPainter.bark
        val paleBark = if (tropical) tropicalPaleBark else PlantPainter.paleBark
        val r = Random(look.seed)
        val stage = look.stage.coerceIn(0, 4)
        val health = look.health.coerceIn(0, 3)
        val dead = health >= 3
        val peak = stage == 4 && health == 0
        val blooming = health == 0 && stage >= 3
        val s = when (stage) { 0 -> 0.2f; 1 -> 0.36f; 2 -> 0.62f; 3 -> 0.84f; else -> 1f }
        val thirsty = look.thirsty && health == 0
        val g: Leaf = run {
            val g0 = (greens[look.species] ?: greens.getValue("goiabeira")).let { b0 -> val b = if (tropical) tropicalLeaf(b0, look.species == "alecrim_dourado") else b0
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
            if (tropical) litter(front = false)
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
                    "tulipa" -> tulips()
                    "lavanda" -> lavender()
                    "hortensia" -> hydrangea()
                    "papoula" -> poppies()
                    "orquidea" -> orchid()
                    "coqueiro", "palmeira_real" -> palm(look.species == "coqueiro")
                    else -> tree()
                }
            }
            if (health in 1..2 && !tropical) fallenLeaves()
            if (tropical) litter(front = true)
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

        /** Folhas largas de bananeira e uma helicônia nos pés da planta: a marca do Jardim ilustrado. */
        // --- cobertura do chão do Jardim ilustrado ---

        /** Uma folha caída, no chão: deitada (achatada no plano do chão), sem contorno, com sombra de contato. */
        class Fallen(val x: Float, val y: Float, val len: Float, val wid: Float, val angle: Float, val tone: Color, val lit: Color, val petal: Boolean)

        /** Folhas, pétalas e florzinhas do pé da planta; sorteadas à parte para não mexer nas copas. */
        val groundCover: List<Fallen> by lazy {
            val gr = Random(look.seed * 31 + 7)
            val src = if (dead) deadWood else g
            val lawn = c(0x6FA84C)
            val out = ArrayList<Fallen>()
            if (stage < 1) return@lazy out
            val reach = 11f + 10f * s           // meia-largura da faixa, em torno do canteiro (passa um pouco da borda de terra)
            val n = (12 + 14 * s).toInt() + health * 3
            for (i in 0 until n) {
                val a = gr.nextFloat() * 2f * PI.toFloat()
                val rad = (0.35f + 0.65f * sqrt(gr.nextFloat())) * reach
                val x = 50f + cos(a) * rad * (if (i % 3 == 0) 1.15f else 1f)
                val y = GROUND - 0.4f + sin(a) * rad * 0.26f
                // alguns de tamanho miúdo, poucos maiores; a escala acompanha o canteiro, não a planta
                val big = gr.nextFloat()
                val len = (if (big < 0.2f) 6.2f else if (big < 0.6f) 4.6f else 3.3f) * (0.8f + 0.25f * s) * (0.85f + gr.nextFloat() * 0.3f)
                val roll = gr.nextFloat()
                // da própria planta, puxado para o gramado; alguns amarelados e uns poucos secos
                var base = lerp(lerp(src.mid, lawn, 0.4f), c(0x8C8660), 0.12f)
                base = when {
                    roll < 0.14f + 0.12f * health -> lerp(base, c(0xC8A64A), 0.55f)
                    roll < 0.22f + 0.12f * health -> lerp(base, c(0x8A6A3E), 0.6f)
                    roll > 0.8f -> lerp(base, src.dark, 0.35f)
                    else -> base
                }
                if (health in 1..2) base = lerp(base, sick, 0.25f * health)
                out += Fallen(x, y, len, len * (0.34f + gr.nextFloat() * 0.12f), gr.nextFloat() * 360f, base, lerp(base, Color.White, 0.2f), false)
            }
            // pétalas caídas das árvores floridas
            val bloomTone = when (look.species) {
                "ipe_amarelo" -> c(0xFFC93A); "ipe_rosa" -> c(0xF272AE); "cerejeira" -> c(0xFFB3CF); "flamboyant" -> c(0xF0381C)
                else -> null
            }
            if (bloomTone != null && blooming && !dead) repeat(if (peak) 9 else 5) {
                val x = 50f + (gr.nextFloat() - 0.5f) * 2f * (reach + 3f); val y = GROUND - 0.8f + (gr.nextFloat() - 0.4f) * 2.4f
                out += Fallen(x, y, 1.5f + gr.nextFloat() * 0.6f, 0.9f, gr.nextFloat() * 360f, bloomTone, lerp(bloomTone, Color.White, 0.35f), true)
            }
            out
        }

        fun fallenLeaf(f: Fallen) {
            d.withTransform({ translate(f.x, f.y); scale(1f, 0.4f, Offset.Zero); rotate(f.angle, Offset.Zero) }) {
                val len = f.len; val w = f.wid
                val body = Path().apply {
                    moveTo(0f, 0f)
                    cubicTo(-w * 1.1f, -len * 0.25f, -w * 0.8f, -len * 0.8f, 0f, -len)
                    cubicTo(w * 0.85f, -len * 0.75f, w * 1.1f, -len * 0.25f, 0f, 0f)
                    close()
                }
                // sombra de contato (deslocada para baixo e para a direita, luz da esquerda)
                translate(0.35f, 0.9f) { drawPath(body, Color.Black.copy(alpha = 0.16f)) }
                drawPath(body, f.tone)
                if (!f.petal) {
                    val half = Path().apply {
                        moveTo(0f, 0f)
                        cubicTo(-w * 1.1f, -len * 0.25f, -w * 0.8f, -len * 0.8f, 0f, -len)
                        close()
                    }
                    drawPath(half, f.lit.copy(alpha = 0.7f))
                    drawLine(lerp(f.tone, Color.Black, 0.35f).copy(alpha = 0.3f), Offset(0f, -0.2f), Offset(0f, -len * 0.9f), strokeWidth = 0.18f)
                }
            }
        }

        /** [front] = as que ficam depois da planta (cobrem o pé do tronco); as outras vão por trás. */
        fun litter(front: Boolean) {
            val shadowW = 10f + 9f * s
            if (!front && stage >= 1) d.drawOval(Color.Black.copy(alpha = 0.07f), Offset(50f - shadowW, GROUND - 2.6f), Size(shadowW * 2f, 5.2f))
            groundCover.filter { (it.y >= GROUND - 0.6f) == front }.sortedBy { it.y }.forEach { fallenLeaf(it) }
            // florzinhas miúdas e raras no meio do mato (por semente), em vez do hibisco e da helicônia
            if (front && health == 0 && stage >= 3 && !dead) {
                val gr = Random(look.seed * 17 + 3)
                if (gr.nextInt(3) != 0) repeat(2 + gr.nextInt(3)) {
                    val x = 50f + (gr.nextFloat() - 0.5f) * 2f * (9f + 8f * s); val y = GROUND + 0.2f + gr.nextFloat() * 1.2f
                    val col = listOf(c(0xFFFFFF), c(0xFFE066), c(0xFF8FB8), c(0xB9A6F2))[gr.nextInt(4)]
                    d.drawLine(g.dark.copy(alpha = 0.6f), Offset(x, y), Offset(x, y - 1.6f), strokeWidth = 0.2f)
                    flower(x, y - 1.8f, 0.75f, col, c(0xF6C945), petals = 5, turn = gr.nextFloat() * 70f)
                }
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
                if (tropical && len > 3.5f) drawPath(whole, lerp(pal.dark, Color.Black, 0.45f).copy(alpha = 0.5f), style = Stroke(maxOf(0.25f, wid * 0.07f)))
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
            if (tropical && w0 > 3.5f) d.drawPath(p, lerp(pal.dark, Color.Black, 0.5f).copy(alpha = 0.5f), style = Stroke(0.4f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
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
            if (tropical && rad > 2.2f) {
                // coluna de estames de hibisco, com antera dourada e ponta vermelha
                val ex = x + rad * 0.55f; val ey = y - rad * 0.5f
                d.drawLine(lerp(petal, Color.White, 0.55f), Offset(x, y), Offset(ex, ey), strokeWidth = rad * 0.07f, cap = StrokeCap.Round)
                repeat(4) { i -> d.drawCircle(c(0xFFD23C), rad * 0.07f, Offset(ex - rad * 0.05f * i, ey + rad * 0.06f * i)) }
                d.drawCircle(c(0xC4161F), rad * 0.09f, Offset(ex + rad * 0.05f, ey - rad * 0.04f))
            }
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
                cactusBody(50f, GROUND - 1f, 8f, 16f, if (dead) deadWood else g)
                return
            }
            val woody = look.species !in setOf("girassol", "margarida", "lirio", "begonia", "roseira", "alecrim_dourado", "tulipa", "lavanda", "hortensia", "papoula", "orquidea")
            val stem = if (dead) deadWood else if (woody) bark else g
            limb(50f, GROUND - 1f, 50.5f, top + 4f, 1.9f, 0.9f, stem, bend = 0.8f)
            if (dead) {
                leaf(50.5f, top + 6f, 6f, 2f, 140f, deadWood, vein = false)
                leaf(50.5f, top + 14f, 5f, 2f, -150f, deadWood, vein = false)
                return
            }
            if (look.species == "coqueiro" || look.species == "palmeira_real") {
                val tones = Foliage.tones(g.light, g.mid, g.dark)
                listOf(-150f, -118f, -90f, -62f, -30f, 12f, 168f).forEachIndexed { i, a -> frond(50.5f, top + 6f, a, 14f + (i % 2) * 2f, tones, 0f, 3.8f, 0.9f, 1.3f) }
                return
            }
            if (woody) {
                val t = Foliage.tones(g.light, g.mid, g.dark)
                shrub(50.5f, top + 2f, 11f, 9f, 5.2f, t, droopy(Foliage.Shape(2.8f, 1.3f)))
                return
            }
            leaf(50.5f, top + 5f, 9f, 3.8f, -10f)
            leaf(50.3f, top + 9f, 9f, 3.8f, -60f)
            leaf(50.3f, top + 11f, 9.5f, 3.8f, 58f)
            leaf(50f, top + 18f, 8f, 3.4f, -75f)
            leaf(50f, top + 20f, 8f, 3.4f, 72f)
        }

        // --- árvores ---

        /** Medidas de cada árvore: copa (raios), tronco, folha, cachos e silhueta. */
        inner class Tree(
            val rx: Float, val ry: Float, val trunkH: Float, val leaf: Foliage.Shape, val clusterR: Float,
            val clusters: Int, val limbs: Int, val umbrella: Boolean = false, val lean: Float = 0f, val thick: Float = 1f,
        )

        fun treeSpec(sp: String): Tree = when (sp) {
            "mangueira" -> Tree(33f, 27f, 30f, Foliage.Shape(5.2f, 1.5f, droop = 0.35f), 9.5f, 17, 4)
            "jaqueira" -> Tree(27f, 31f, 42f, Foliage.Shape(4.6f, 2.3f, droop = 0.3f), 8.5f, 16, 3)
            "laranjeira" -> Tree(27f, 24f, 24f, Foliage.Shape(3.4f, 1.7f), 8f, 17, 4)
            "goiabeira" -> Tree(31f, 21f, 34f, Foliage.Shape(3.8f, 2f), 7.8f, 13, 4)
            "cajueiro" -> Tree(40f, 18f, 24f, Foliage.Shape(4.2f, 2.4f), 8.5f, 15, 4, lean = 7f)
            "carvalho" -> Tree(45f, 25f, 17f, Foliage.Shape(3.8f, 2.4f, droop = 0.2f), 10.5f, 16, 5, thick = 2.1f)
            "cerejeira" -> Tree(42f, 19f, 24f, Foliage.Shape(3.2f, 1.6f), 7.4f, 14, 5, thick = 0.8f, lean = 3f)
            "salgueiro" -> Tree(24f, 12f, 27f, Foliage.Shape(3.0f, 1.0f, outward = 0.4f, droop = 0.9f), 7f, 10, 4, thick = 1.2f, lean = 2f)
            "flamboyant" -> Tree(46f, 17f, 36f, Foliage.Shape(2f, 0.8f, outward = 0.5f, droop = 0.2f), 8.5f, 17, 5, umbrella = true)
            else -> Tree(23f, 30f, 36f, Foliage.Shape(3.4f, 1.6f), 7.2f, 13, 4) // ipês: copa alta e estreita, bem diferente da cerejeira larga
        }

        /**
         * Árvore: tronco com raízes, galhos que se abrem até cachos de folhagem; os cachos de trás
         * são mais escuros e os da frente cobrem parte dos galhos, que aparecem nos vãos da copa.
         */
        fun tree() {
            val sp = look.species
            if (sp == "salgueiro" && !dead) { willowTree(); return }
            val t = treeSpec(sp)
            val wood = when { dead -> deadWood; sp == "cerejeira" -> cherryBark; sp == "goiabeira" || sp == "ipe_amarelo" || sp == "ipe_rosa" -> paleBark; else -> bark }
            val th = t.trunkH * s
            val lean = t.lean * s
            val forkY = GROUND - th
            val forkX = 50f + lean
            val rx = t.rx * s; val ry = t.ry * s
            val cx = forkX - lean * 0.2f
            val cy = forkY - ry * (if (t.umbrella) 0.35f else 0.55f)

            val rad = t.clusterR * s
            val centers = when (sp) {
                "carvalho" -> lobedCrown(cx, cy, rx, ry, rad)
                "cerejeira" -> tieredCrown(cx, cy, rx, ry, rad)
                else -> crownCenters(cx, cy, rx, ry, rad, t.umbrella)
            }
            // galhos: do garfo até alguns cachos, com galhos secundários
            val limbEnds = if (sp == "cerejeira") {
                // a cerejeira estende ramos quase horizontais até a ponta de cada andar
                (0..2).flatMap { tier -> centers.filter { it.y in tierBand(cy, ry, tier) }.let { row -> listOfNotNull(row.minByOrNull { it.x }, row.maxByOrNull { it.x }) } }
                    .ifEmpty { listOf(centers.first()) }
            } else centers.sortedBy { atan2(it.y - forkY, it.x - forkX) }.let { all ->
                List(t.limbs) { i -> all[(i * all.size / t.limbs + all.size / (2 * t.limbs)).coerceIn(0, all.size - 1)] }
            }
            val bloom = when (sp) {
                "ipe_amarelo" -> if (tropical) Foliage.tones(c(0xFFE27A), c(0xFFA41C), c(0xC4570A)) else Foliage.tones(c(0xFFEE9A), c(0xF5C531), c(0xB9801A))
                "ipe_rosa" -> if (tropical) Foliage.tones(c(0xFFB3DA), c(0xF0348C), c(0x9C0F58)) else Foliage.tones(c(0xFDD8E7), c(0xE88DB8), c(0xA44E7C))
                "cerejeira" -> if (tropical) Foliage.tones(c(0xFFD0E6), c(0xFF73AE), c(0xC2327A)) else Foliage.tones(c(0xFFF0F4), c(0xF7B6CC), c(0xCB7C9A))
                else -> null
            }
            val flowering = bloom != null && blooming
            val leafTones = Foliage.tones(g.light, g.mid, g.dark)
            val main = if (flowering) bloom!! else leafTones
            val shape = if (flowering) Foliage.Shape(2.4f, 1.9f, outward = 0.4f, droop = 0f) else droopy(t.leaf)
            val density = when (health) { 1 -> 0.75f; 2 -> 0.42f; else -> 1f }
            val keep = when (health) { 1 -> 0.85f; 2 -> 0.6f; else -> 1f }
            // vãos: alguns cachos de baixo e de dentro somem (mais quando a planta adoece)
            val gap = 0.18f + (1f - keep) * 0.9f
            val shown = if (dead) emptyList() else centers.filter { p ->
                val inner = ((p.x - cx) / rx).let { it * it } + ((p.y - cy) / ry).let { it * it } < 0.35f
                !(p.y > cy - ry * 0.1f && (inner || health > 0) && r.nextFloat() < gap)
            }.ifEmpty { centers.take(1) }
            val back = shown.filter { p -> p.y < cy - ry * 0.3f || r.nextFloat() < 0.3f }
            val front = (shown - back.toSet()).sortedBy { it.y }

            fun bias(p: Offset) = -((p.y - cy) / maxOf(ry, 1f)) * 0.5f - ((p.x - cx) / maxOf(rx, 1f)) * 0.28f

            // sombra da copa no chão, um pouco para a direita (luz da esquerda)
            if (!dead) d.drawOval(Color.Black.copy(alpha = 0.10f), Offset(50f - rx * 0.6f + 6f * s, GROUND - 3f), Size(rx * 1.5f, 6f))
            // cachos de trás, mais escuros e frios
            back.sortedBy { it.y }.forEach { p ->
                Foliage.cluster(d, r, p.x, p.y, rad * 1.05f, main.darker(0.55f), shape, density, bias(p) - 0.35f)
            }
            if (sp == "salgueiro" && !dead) willowCurtain(cx, cy, rx * 0.95f, ry, leafTones, density, back = true)
            // tronco e galhos
            trunk(50f, GROUND - 1f, forkX, forkY, (6.5f * s + 2.4f) * t.thick, (3.6f * s + 1.1f) * (0.6f + 0.4f * t.thick), wood, bend = if (sp == "cajueiro") -4f * s else 1.2f * s)
            if (sp == "cerejeira") for (k in 1..5) {
                // lenticelas: os risquinhos horizontais da casca da cerejeira
                val f = k / 6f; val y = GROUND - 3f - th * f; val x = 50f + lean * f * f
                d.drawLine(wood.dark, Offset(x - 1.3f + (k % 2) * 0.6f, y), Offset(x + 0.9f + (k % 2) * 0.6f, y), strokeWidth = 0.4f, cap = StrokeCap.Round)
            }
            if (sp == "carvalho") {
                // raízes aparentes: o carvalho se agarra ao chão
                val w = (6.5f * s + 2.4f) * t.thick
                limb(50f - w * 0.42f, GROUND - 5f, 50f - w * 0.95f, GROUND, 2.2f * s + 0.8f, 0.7f, wood, bend = -1f)
                limb(50f + w * 0.42f, GROUND - 5f, 50f + w * 0.95f, GROUND, 2.2f * s + 0.8f, 0.7f, wood, bend = 1f)
            }
            limbEnds.forEachIndexed { i, e ->
                val w0 = (2.6f * s + 0.8f) * (if (i % 2 == 0) 1f else 0.8f)
                limb(forkX, forkY + 2f, e.x, e.y, w0, w0 * 0.35f, wood, bend = (e.x - forkX) * 0.18f)
                // galhos secundários até os cachos vizinhos
                centers.filter { it != e }.minByOrNull { (it - e).getDistance() }?.let { n ->
                    val mid = Offset((forkX + e.x * 2) / 3, (forkY + e.y * 2) / 3)
                    limb(mid.x, mid.y, n.x, n.y, w0 * 0.5f, w0 * 0.2f, wood, bend = 1.5f)
                }
            }
            if (dead) {
                // galhos secos ramificando em pontas finas
                limbEnds.forEach { e ->
                    twig(e.x, e.y, -2.1f + (e.x - forkX) * 0.01f, 9f * s, 1.1f * s + 0.4f, 3, wood)
                }
                return
            }
            // cachos da frente
            front.forEach { p -> Foliage.cluster(d, r, p.x, p.y, rad * (0.9f + r.nextFloat() * 0.25f), main, shape, density, bias(p)) }
            if (sp == "salgueiro") willowCurtain(cx, cy, rx, ry, leafTones, density, back = false)

            if (flowering) {
                // algumas folhas verdes entre as flores e florzinhas abertas na luz
                front.take(3).forEach { p -> Foliage.cluster(d, r, p.x + 3f, p.y + rad * 0.5f, rad * 0.4f, leafTones, Foliage.Shape(3f, 1.4f), 0.6f, -0.2f, core = false) }
                repeat(if (peak) 22 else 12) {
                    val p = front[it % front.size]
                    val a = r.nextFloat() * 2 * PI.toFloat()
                    flower(p.x + cos(a) * rad * 0.6f - rad * 0.2f, p.y + sin(a) * rad * 0.5f - rad * 0.25f, 1.4f + r.nextFloat() * 0.5f, bloom!!.c[3], bloom.c[1], turn = r.nextFloat() * 72f)
                }
                if (sp == "cerejeira") repeat(if (peak) 16 else 7) {
                    // pétalas soltas no ar, descendo da copa
                    val px = cx + (r.nextFloat() - 0.5f) * rx * 2.1f; val py = cy + ry * 0.6f + r.nextFloat() * (GROUND - cy - ry * 0.8f)
                    d.drawOval(bloom!!.c[2].copy(alpha = 0.85f), Offset(px, py), Size(1.6f, 0.9f))
                }
                if (sp == "ipe_amarelo" || sp == "ipe_rosa") repeat(if (peak) 26 else 12) {
                    // flores em trompeta, em cachos grandes nas pontas
                    val p = shown[(it * 7) % shown.size]
                    flower(p.x + (r.nextFloat() - 0.5f) * rad * 1.1f, p.y + (r.nextFloat() - 0.5f) * rad, 2.2f + r.nextFloat() * 0.7f, bloom!!.c[3], bloom.c[0], turn = r.nextFloat() * 72f)
                }
                if (peak) repeat(8) {
                    val x = 26f + r.nextFloat() * 48f
                    d.drawOval(bloom!!.c[2], Offset(x, GROUND - 1.5f + r.nextFloat() * 2f), Size(2f, 1.2f))
                }
            }
            if (!blooming) return
            val many = if (peak) 1f else 0.55f
            when (sp) {
                "flamboyant" -> {
                    val red = if (tropical) Foliage.tones(c(0xFF8A3D), c(0xF2271C), c(0x9A0E16)) else Foliage.tones(c(0xFF9A5C), c(0xE8452A), c(0x9E2418))
                    // no auge a copa inteira vira fogo; o verde só aparece por baixo e nas pontas
                    val lit = shown.filter { it.y < cy + ry * 0.45f }.sortedBy { it.y }
                    lit.filterIndexed { i, _ -> peak || i % 2 == 0 }.forEach { p ->
                        Foliage.cluster(d, r, p.x - 0.5f, p.y - rad * 0.28f, rad * (if (peak) 0.86f else 0.6f), red, Foliage.Shape(2.1f, 1.7f, outward = 0.3f, droop = 0f), 1f, bias(p) + 0.12f, squash = 0.7f, core = peak)
                    }
                    repeat(if (peak) 16 else 6) {
                        val p = lit[it % lit.size]
                        flower(p.x + (r.nextFloat() - 0.6f) * rad * 1.2f, p.y - rad * 0.3f + (r.nextFloat() - 0.6f) * rad * 0.7f, 1.5f + r.nextFloat() * 0.4f, red.c[3], c(0xFFE08A), turn = r.nextFloat() * 72f)
                    }
                }
                "laranjeira" -> repeat((10 * many).toInt()) {
                    val p = front[it % front.size]
                    val x = p.x + (r.nextFloat() - 0.5f) * rad; val y = p.y + r.nextFloat() * rad * 0.6f
                    if (peak) fruit(x, y, 2.7f, 2.6f, c(0xFFC266), c(0xD9661A), stem = false)
                    else flower(x, y, 1.5f, Color.White, c(0xF2D46B))
                }
                "mangueira" -> repeat((8 * many).toInt()) {
                    val p = front[it % front.size]
                    val x = p.x + (r.nextFloat() - 0.5f) * rad; val y = p.y + rad * 0.7f
                    d.drawLine(wood.dark, Offset(x, y - 5f), Offset(x + 0.3f, y - 2.4f), strokeWidth = 0.4f)
                    fruit(x, y, 1.9f, 2.8f, c(0xF6C95A), c(0xC9482A), stem = false)
                }
                "goiabeira" -> repeat((9 * many).toInt()) {
                    val p = front[it % front.size]
                    fruit(p.x + (r.nextFloat() - 0.5f) * rad, p.y + r.nextFloat() * rad * 0.6f, 2.2f, 2.5f, c(0xE9EDA2), c(0x8DA83F))
                }
                "cajueiro" -> repeat((8 * many).toInt()) {
                    val p = front[it % front.size]
                    val x = p.x + (r.nextFloat() - 0.5f) * rad; val y = p.y + rad * 0.55f
                    fruit(x, y, 1.9f, 2.6f, c(0xFFD66B), c(0xD8402B))
                    d.drawOval(c(0x8A7360), Offset(x - 1.3f, y + 2.1f), Size(2.6f, 2f))
                }
                "carvalho" -> repeat((10 * many).toInt()) {
                    val p = front[it % front.size]
                    acorn(p.x + (r.nextFloat() - 0.5f) * rad, p.y + rad * (0.2f + r.nextFloat() * 0.5f))
                }
                "jaqueira" -> repeat((5 * many).toInt().coerceAtLeast(2)) { i ->
                    val y = forkY + 4f + i * 5f
                    jackfruit(forkX + if (i % 2 == 0) -3.2f else 3.2f, minOf(y, GROUND - 10f))
                }
            }
        }

        private fun tierBand(cy: Float, ry: Float, tier: Int): ClosedFloatingPointRange<Float> {
            val c = cy + ry * (0.38f - 0.42f * tier)
            return (c - ry * 0.21f)..(c + ry * 0.21f)
        }

        /**
         * Copa do carvalho: de seis a oito grandes lóbulos em arco, mais largos que altos, com entalhes entre eles e um
         * miolo; a silhueta fica em nuvem, majestosa, em vez de uma bola.
         */
        fun lobedCrown(cx: Float, cy: Float, rx: Float, ry: Float, rad: Float): List<Offset> = buildList {
            val n = 7
            for (i in 0 until n) {
                val th = PI.toFloat() * (1.04f + 0.92f * i / (n - 1))                  // de um lado, por cima, ao outro
                val lift = 0.82f + (r.nextFloat() - 0.5f) * 0.3f
                val lx = cx + cos(th) * rx * 0.7f; val ly = cy + sin(th) * ry * lift * 0.78f + ry * 0.1f
                add(Offset(lx, ly))
                // cada lóbulo é um monte de cachos
                for (k in 0 until 4) {
                    val a = r.nextFloat() * 2 * PI.toFloat(); val rr = rad * (0.55f + r.nextFloat() * 0.5f)
                    add(Offset(lx + cos(a) * rr * 1.2f, ly + sin(a) * rr * 0.8f + rad * 0.2f))
                }
            }
            for (side in listOf(-1f, 1f)) add(Offset(cx + side * rx * 0.62f, cy + ry * 0.42f))
            for (k in 0 until 5) add(Offset(cx + (k - 2) * rad * 1.2f, cy + ry * 0.1f + (k % 2) * rad * 0.5f))
        }

        /**
         * Copa da cerejeira: três andares achatados e arejados, cada um mais estreito que o de baixo, com vãos entre eles
         * por onde se veem os ramos escuros.
         */
        fun tieredCrown(cx: Float, cy: Float, rx: Float, ry: Float, rad: Float): List<Offset> = buildList {
            val widths = floatArrayOf(1f, 0.76f, 0.46f)
            for (tier in 0..2) {
                val yy = cy + ry * (0.38f - 0.42f * tier)
                val w = rx * widths[tier] - rad * 0.5f
                var x = cx - w
                val step = rad * 1.25f
                while (x <= cx + w + 0.01f) {
                    add(Offset(x + (r.nextFloat() - 0.5f) * rad * 0.5f, yy + (r.nextFloat() - 0.5f) * rad * 0.5f - kotlin.math.abs(x - cx) / rx * rad * 0.35f))
                    x += step
                }
            }
        }

        /**
         * Centros dos cachos numa grade alternada dentro da silhueta, com leve desvio: a borda
         * fica ondulada como uma copa de verdade e o miolo fica cheio.
         */
        fun crownCenters(cx: Float, cy: Float, rx: Float, ry: Float, rad: Float, umbrella: Boolean = false): List<Offset> {
            val ex = (rx - rad * 0.7f).coerceAtLeast(rad * 0.3f); val ey = (ry - rad * 0.6f).coerceAtLeast(rad * 0.3f)
            val step = rad * 1.12f
            return buildList {
                var row = 0
                var y = cy - ey
                while (y <= cy + ey + 0.01f) {
                    var x = cx - ex + (if (row % 2 == 1) step / 2 else 0f)
                    while (x <= cx + ex + 0.01f) {
                        val px = x + (r.nextFloat() - 0.5f) * rad * 0.5f; val py = y + (r.nextFloat() - 0.5f) * rad * 0.4f
                        val q = ((px - cx) / ex).let { it * it } + ((py - cy) / ey).let { it * it }
                        if (q <= 1.08f && (!umbrella || py <= cy + ey * 0.35f)) add(Offset(px, py))
                        x += step
                    }
                    y += step * 0.82f; row++
                }
                if (isEmpty()) add(Offset(cx, cy))
            }
        }

        /** Arbusto de cachos (roseira, mudas): os de trás mais escuros, os da frente por cima. */
        fun shrub(cx: Float, cy: Float, rx: Float, ry: Float, rad: Float, tones: Foliage.Tones, shape: Foliage.Shape, density: Float = 1f): List<Offset> {
            val centers = crownCenters(cx, cy, rx, ry, rad)
            fun bias(p: Offset) = -((p.y - cy) / maxOf(ry, 1f)) * 0.5f - ((p.x - cx) / maxOf(rx, 1f)) * 0.28f
            val back = centers.filter { it.y < cy - ry * 0.25f || r.nextFloat() < 0.3f }
            back.sortedBy { it.y }.forEach { Foliage.cluster(d, r, it.x, it.y, rad * 1.05f, tones.darker(0.55f), shape, density, bias(it) - 0.35f) }
            val front = (centers - back.toSet()).sortedBy { it.y }
            front.forEach { Foliage.cluster(d, r, it.x, it.y, rad * (0.9f + r.nextFloat() * 0.25f), tones, shape, density, bias(it)) }
            return front.ifEmpty { centers }
        }

        /** Com sede, as folhas pendem mais. */
        fun droopy(sh: Foliage.Shape) = if (thirsty) Foliage.Shape(sh.len, sh.wid * 0.85f, sh.outward * 0.6f, sh.droop + 0.9f) else sh

        /** Galho afunilado em curva. */
        fun limb(x0: Float, y0: Float, x1: Float, y1: Float, w0: Float, w1: Float, pal: Leaf, bend: Float = 0f) {
            val dx = x1 - x0; val dy = y1 - y0
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.01f)
            val nx = -dy / len; val ny = dx / len
            val mx = (x0 + x1) / 2 + nx * bend; val my = (y0 + y1) / 2 + ny * bend
            val p = Path().apply {
                moveTo(x0 + nx * w0 / 2, y0 + ny * w0 / 2)
                quadraticTo(mx + nx * (w0 + w1) / 4, my + ny * (w0 + w1) / 4, x1 + nx * w1 / 2, y1 + ny * w1 / 2)
                lineTo(x1 - nx * w1 / 2, y1 - ny * w1 / 2)
                quadraticTo(mx - nx * (w0 + w1) / 4, my - ny * (w0 + w1) / 4, x0 - nx * w0 / 2, y0 - ny * w0 / 2)
                close()
            }
            d.drawPath(p, pal.mid)
            // lado da sombra
            val shade = Path().apply {
                moveTo(x0 - nx * w0 / 2, y0 - ny * w0 / 2)
                quadraticTo(mx - nx * (w0 + w1) / 4, my - ny * (w0 + w1) / 4, x1 - nx * w1 / 2, y1 - ny * w1 / 2)
                lineTo(x1, y1)
                quadraticTo(mx, my, x0, y0)
                close()
            }
            d.drawPath(shade, pal.dark.copy(alpha = 0.7f))
        }

        /** Galho seco que se divide em pontas cada vez mais finas. */
        fun twig(x: Float, y: Float, ang: Float, len: Float, w: Float, depth: Int, pal: Leaf) {
            val ex = x + cos(ang) * len; val ey = y + sin(ang) * len
            limb(x, y, ex, ey, w, w * 0.55f, pal, bend = 0.8f)
            if (depth > 0) {
                twig(ex, ey, ang - 0.45f - r.nextFloat() * 0.2f, len * 0.68f, w * 0.6f, depth - 1, pal)
                twig(ex, ey, ang + 0.4f + r.nextFloat() * 0.2f, len * 0.62f, w * 0.55f, depth - 1, pal)
            }
        }

        fun jackfruit(x: Float, y: Float) {
            fruit(x, y, 3.4f, 5f, c(0xC4D07A), c(0x6F8A3A), stem = false)
            repeat(8) { d.drawCircle(c(0x5E7A32).copy(alpha = 0.6f), 0.35f, Offset(x - 2f + r.nextFloat() * 4f, y - 3.5f + r.nextFloat() * 7f)) }
        }

        // --- plantas de chão ---

        /** Coluna de cacto: sombreado cilíndrico, gomos e aréolas com espinhos. */
        fun cactusBody(x: Float, base: Float, w: Float, h: Float, pal: Leaf) {
            val left = x - w / 2
            d.drawRoundRect(
                Brush.horizontalGradient(
                    listOf(lerp(pal.dark, Color.Black, 0.1f), pal.mid, pal.light, pal.mid, pal.dark, lerp(pal.dark, Color.Black, 0.25f)),
                    left, left + w,
                ),
                Offset(left, base - h), Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2, w / 2),
            )
            if (tropical) d.drawRoundRect(lerp(pal.dark, Color.Black, 0.5f).copy(alpha = 0.55f), Offset(left, base - h), Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2, w / 2), style = Stroke(0.4f))
            val ribs = 4
            for (i in 1 until ribs) {
                val f = i / ribs.toFloat()
                val rx = left + w * (0.5f - 0.5f * cos(f * PI.toFloat()))
                d.drawLine(pal.dark.copy(alpha = 0.45f), Offset(rx, base - h + w * 0.35f), Offset(rx, base - 1f), strokeWidth = maxOf(0.3f, w * 0.04f))
                // aréolas ao longo do gomo
                var y = base - h + w * 0.4f
                while (y < base - 2f) {
                    d.drawCircle(c(0xF4EED8), 0.28f, Offset(rx, y))
                    d.drawLine(c(0xF8F4E4).copy(alpha = 0.9f), Offset(rx, y), Offset(rx - 0.9f, y - 0.6f), strokeWidth = 0.15f)
                    d.drawLine(c(0xF8F4E4).copy(alpha = 0.9f), Offset(rx, y), Offset(rx + 0.9f, y - 0.5f), strokeWidth = 0.15f)
                    y += w * 0.32f + 0.6f
                }
            }
        }

        fun cactus() {
            val pal = g
            val h = 60f * s; val w = 14f * s + 3f
            d.rotate(if (dead) 8f else 0f, Offset(50f, GROUND)) {
                if (s >= 0.8f) {
                    // braços que saem de lado e sobem
                    val armW = w * 0.62f
                    val lx = 50f - w * 0.95f
                    d.drawRoundRect(Brush.verticalGradient(listOf(pal.mid, pal.dark), GROUND - h * 0.42f, GROUND - h * 0.42f + armW), Offset(lx, GROUND - h * 0.42f), Size(w * 0.9f, armW), androidx.compose.ui.geometry.CornerRadius(armW / 2))
                    cactusBody(lx + armW / 2, GROUND - h * 0.36f, armW, h * 0.36f, pal)
                    val rx2 = 50f + w * 0.95f
                    d.drawRoundRect(Brush.verticalGradient(listOf(pal.mid, pal.dark), GROUND - h * 0.58f, GROUND - h * 0.58f + armW), Offset(50f, GROUND - h * 0.58f), Size(w * 0.95f, armW), androidx.compose.ui.geometry.CornerRadius(armW / 2))
                    cactusBody(rx2, GROUND - h * 0.52f, armW * 0.95f, h * 0.3f, pal)
                }
                cactusBody(50f, GROUND - 1f, w, h, pal)
                if (blooming) flower(50f - 1f, GROUND - h + 0.5f, if (peak) 4.2f else 3f, if (tropical) c(0xFF2E83) else c(0xF07AA0), c(0xF6D55C), petals = 9)
                if (peak) flower(50f - w * 0.95f, GROUND - h * 0.72f, 2.8f, c(0xF6A2BE), c(0xF6D55C), petals = 8)
            }
        }

        fun roses() {
            val stemPal = if (dead) deadWood else bark
            // hastes lenhosas na base
            repeat(5) { i ->
                val f = i / 4f - 0.5f
                limb(50f + f * 4f, GROUND - 1f, 50f + f * 26f * s, GROUND - 22f * s, 1.3f, 0.6f, stemPal, bend = f * 3f)
            }
            if (dead) {
                repeat(4) { i -> twig(50f + (i - 1.5f) * 6f * s, GROUND - 20f * s, -1.57f + (i - 1.5f) * 0.4f, 8f * s, 0.8f, 2, deadWood) }
                return
            }
            val tones = Foliage.tones(g.light, g.mid, g.dark)
            val dens = when (health) { 1 -> 0.75f; 2 -> 0.45f; else -> 1f }
            val front = shrub(50f, GROUND - 22f * s, 25f * s, 19f * s, 7f * s, tones, droopy(Foliage.Shape(2.6f, 1.6f, droop = 0.1f)), dens)
            if (!blooming) return
            val spots = front.sortedBy { it.y }.take(if (peak) 9 else 5)
            spots.forEachIndexed { i, p ->
                val x = p.x + (r.nextFloat() - 0.5f) * 3f; val y = p.y - 2.5f * s + r.nextFloat() * 2f
                if (i % 4 == 3) rosebud(x, y) else rose(x, y, (if (peak) 3.4f else 2.9f) + r.nextFloat() * 0.5f)
            }
        }

        /** Rosa aberta: pétalas de fora em concha, miolo enrolado em espiral. */
        fun rose(x: Float, y: Float, rad: Float) {
            val base = if (tropical) c(0xFF4F6D) else c(0xD43A55); val dark = if (tropical) c(0xB0123F) else c(0x8E1E36); val light = if (tropical) c(0xFFB199) else c(0xF7A1AF)
            for (i in 0 until 6) {
                val a = i * 60.0 * PI / 180 + 0.4
                val px = x + cos(a).toFloat() * rad * 0.52f; val py = y + sin(a).toFloat() * rad * 0.42f
                d.drawOval(
                    Brush.radialGradient(listOf(light, base, dark), Offset(px - rad * 0.25f, py - rad * 0.3f), rad * 0.95f),
                    Offset(px - rad * 0.5f, py - rad * 0.42f), Size(rad, rad * 0.84f),
                )
            }
            d.drawCircle(Brush.radialGradient(listOf(base, dark), Offset(x, y), rad * 0.62f), rad * 0.56f, Offset(x, y))
            // espiral do miolo
            var rr = rad * 0.5f
            var start = 200f
            repeat(4) { k ->
                d.drawArc(if (k % 2 == 0) light else lerp(base, light, 0.3f), start, 150f, false, Offset(x - rr, y - rr * 0.85f), Size(rr * 2, rr * 1.7f), style = Stroke(rad * 0.1f, cap = StrokeCap.Round))
                rr *= 0.68f; start += 110f
            }
            d.drawCircle(dark, rad * 0.09f, Offset(x + rad * 0.04f, y))
        }

        fun rosebud(x: Float, y: Float) {
            leaf(x, y + 1.4f, 2.6f, 0.8f, -25f, g, vein = false)
            leaf(x, y + 1.4f, 2.6f, 0.8f, 25f, g, vein = false)
            d.drawOval(Brush.verticalGradient(listOf(c(0xF28A9C), c(0xA92640)), y - 2.4f, y + 1f), Offset(x - 1.3f, y - 2.4f), Size(2.6f, 3.4f))
        }

        fun begonia() {
            if (dead) {
                repeat(7) { i -> leaf(50f + (i - 3f) * 3f, GROUND - 1f, 10f * s + 4f, 4f * s + 1f, 100f * (if (i % 2 == 0) 1 else -1), deadWood, vein = false) }
                return
            }
            // folhas grandes em asa, uma a uma, num monte arredondado: as de trás escuras, as da frente na luz
            val keep = when (health) { 1 -> 0.8f; 2 -> 0.5f; else -> 1f }
            val back = Leaf(lerp(g.mid, g.dark, 0.35f), g.dark, lerp(g.dark, Color.Black, 0.25f))
            val stem = if (tropical) c(0xC2415E) else c(0xB4505E)
            val rows = listOf(Triple(5, 21f, 0.95f), Triple(6, 15f, 1f), Triple(5, 8.5f, 0.95f), Triple(4, 3.5f, 0.8f))
            rows.forEachIndexed { row, (n, h, sz) ->
                for (i in 0 until n) {
                    if (r.nextFloat() > keep) continue
                    val u = if (n == 1) 0f else -1f + 2f * i / (n - 1)
                    val half = when (row) { 0 -> 14f; 1 -> 21f; 2 -> 21f; else -> 14f }
                    val x = 50f + (u * half + (r.nextFloat() - 0.5f) * 3f) * s
                    val y = GROUND - (h + (1f - u * u) * 5f + r.nextFloat() * 1.5f) * s
                    d.drawLine(stem.copy(alpha = 0.8f), Offset(50f + u * 3f, GROUND - 1f), Offset(x, y), strokeWidth = 0.7f, cap = StrokeCap.Round)
                    val len = (15.5f + r.nextFloat() * 2.5f) * sz * s + 1.5f; val wid = len * 0.46f
                    val pal = if (row == 0) back else if (row == 1) Leaf(lerp(g.light, g.mid, 0.4f), lerp(g.mid, g.dark, 0.3f), g.dark) else g
                    leaf(x, y, len, wid, u * 72f + (r.nextFloat() - 0.5f) * 22f + (if (row == 3) (if (u < 0) -28f else 28f) else 0f), pal)
                    // pintinhas prateadas da begônia, só nas folhas da luz
                    if (row >= 2 && health == 0) repeat(4) { k ->
                        d.drawCircle(Color.White.copy(alpha = 0.7f), 0.38f, Offset(x + (u * 0.8f) * len * (0.3f + k * 0.12f) + (r.nextFloat() - 0.5f) * wid, y - len * (0.25f + k * 0.12f) * (1f - 0.6f * kotlin.math.abs(u))))
                    }
                }
            }
            if (blooming) {
                // cachos pendentes, em hastes vermelhas que se arqueiam sobre as folhas
                val light = if (tropical) c(0xFFA9B8) else c(0xFFD0D4); val deep = if (tropical) c(0xF23D67) else c(0xE8707E)
                val stalks = if (peak) listOf(-0.95f, -0.45f, 0.05f, 0.5f, 1f) else listOf(-0.5f, 0.45f)
                stalks.forEachIndexed { i, u ->
                    val tx = 50f + u * 22f * s; val ty = GROUND - (34f - u * u * 9f + (i % 2) * 2.5f) * s
                    val ex = tx + (if (u < 0) -4f else 4f) * s; val ey = ty + 3f * s
                    d.drawPath(Path().apply { moveTo(50f + u * 9f * s, GROUND - 16f * s); quadraticTo(50f + u * 14f * s, ty - 2f * s, tx, ty); quadraticTo(tx + (ex - tx) * 0.7f, ty - 0.5f, ex, ey) }, stem, style = Stroke(0.75f, cap = StrokeCap.Round))
                    val spots = listOf(-2.6f to -1.2f, 0.4f to -2.4f, 2.9f to -0.8f, -1.2f to 1.6f, 1.7f to 2f, 0.2f to 0f)
                    spots.forEachIndexed { k, (dx, dy) -> flower(tx + (ex - tx) * 0.6f + dx * s, ty + 1.5f * s + dy * s, 2.1f * s, if (k == 5) light else lerp(light, deep, 0.35f + 0.15f * (k % 3)), c(0xF7D36A), petals = 4, turn = 45f + k * 17f) }
                }
            }
        }

        /** Girassol: folhas largas em coração, pétalas em duas camadas e miolo em espiral de sementes. */
        fun sunflower() {
            val heads = if (stage == 4) listOf(Triple(48f, 70f, -8f), Triple(63f, 50f, 10f)) else listOf(Triple(50f, 62f, 0f))
            heads.forEachIndexed { i, (x, hgt, tilt) ->
                val h = hgt * s; val top = GROUND - h
                val pal = if (dead) deadWood else g
                limb(x, GROUND - 1f, x + tilt * 0.15f, top + 2f, 2.6f * s + 0.6f, 1.5f * s + 0.4f, Leaf(pal.light, pal.mid, pal.dark), bend = 1f)
                if (dead) {
                    d.drawCircle(c(0x7A6A55), 5f * s, Offset(x + 4f * s, top + 5f * s))
                    leaf(x, top + h * 0.5f, 10f * s, 5f * s, 150f, deadWood, vein = false)
                    return@forEachIndexed
                }
                listOf(0.28f to -68f, 0.45f to 64f, 0.62f to -56f, 0.78f to 50f).forEach { (t, a) ->
                    leaf(x, GROUND - h * t, (13f + 3f * (1 - t)) * s, 8f * s, a + (if (thirsty) 0f else 0f))
                }
                val hx = x + tilt * 0.15f; val hy = top
                if (blooming || i == 0 && stage >= 2) {
                    val rad = (if (blooming) 10f else 5.5f) * s
                    if (blooming) {
                        val back = Path(); val front = Path(); val lit = Path()
                        with(Foliage) {
                            repeat(21) { k ->
                                val a = k * (2 * PI.toFloat() / 21)
                                back.leaf(hx + cos(a + 0.15f) * rad * 1.15f, hy + sin(a + 0.15f) * rad * 1.05f, a + 0.15f, rad * 1.05f, rad * 0.34f)
                                val target = if (cos(a) * -0.5f + sin(a) * -0.86f > 0.35f) lit else front
                                target.leaf(hx + cos(a) * rad * 1.05f, hy + sin(a) * rad * 0.97f, a, rad * 0.95f, rad * 0.32f)
                            }
                        }
                        if (tropical) { d.drawPath(back, c(0xE0561A)); d.drawPath(front, c(0xFF8F1F)); d.drawPath(lit, c(0xFFC93C)) } else { d.drawPath(back, c(0xD9921A)); d.drawPath(front, c(0xF6BE2C)); d.drawPath(lit, c(0xFFDC5E)) }
                    } else {
                        // botão: sépalas verdes fechadas
                        repeat(10) { k -> d.rotate(k * 36f, Offset(hx, hy)) { drawOval(g.mid, Offset(hx - rad * 0.25f, hy - rad * 1.25f), Size(rad * 0.5f, rad * 0.9f)) } }
                    }
                    d.drawCircle(Brush.radialGradient(listOf(c(0x6B4424), c(0x3E2614), c(0x5A4A1E)), Offset(hx - rad * 0.1f, hy - rad * 0.1f), rad * 0.85f), rad * 0.72f, Offset(hx, hy))
                    if (blooming) {
                        val n = 70
                        for (k in 0 until n) {
                            val rr = rad * 0.66f * sqrt(k / n.toFloat())
                            val a = k * 2.39996f
                            d.drawCircle(if (k % 3 == 0) c(0x9A6A32) else c(0x2C1A0D), rad * 0.035f + 0.12f, Offset(hx + cos(a) * rr, hy + sin(a) * rr))
                        }
                        d.drawCircle(Color.White.copy(alpha = 0.1f), rad * 0.3f, Offset(hx - rad * 0.25f, hy - rad * 0.28f))
                    }
                }
            }
        }

        /** Margaridas: touceira de folhas finas, hastes de alturas diferentes, flores de frente e de lado. */
        fun daisies() {
            val pal = if (dead) deadWood else g
            val tones = Foliage.tones(pal.light, pal.mid, pal.dark)
            Foliage.cluster(d, r, 50f, GROUND - 7f * s - 2f, 20f * s + 3f, tones, droopy(Foliage.Shape(5f * s + 1.5f, 1.1f, outward = 0.95f, droop = -0.6f)), if (dead) 0.5f else 1f, 0.1f, squash = 0.55f)
            if (dead) return
            val n = (5 + 9 * s).toInt()
            val heads = List(n) { i ->
                val f = i / (n - 1f) - 0.5f
                Offset(50f + f * 40f * s + (r.nextFloat() - 0.5f) * 4f, GROUND - (24f + r.nextFloat() * 20f) * s - 6f)
            }.sortedBy { it.y }
            heads.forEach { e ->
                val p = Path().apply { moveTo(50f + (e.x - 50f) * 0.25f, GROUND - 3f); quadraticTo(e.x - (e.x - 50f) * 0.1f, (GROUND + e.y) / 2 + 3f, e.x, e.y) }
                d.drawPath(p, g.dark, style = Stroke(0.8f, cap = StrokeCap.Round))
                leaf(e.x - (e.x - 50f) * 0.3f, (GROUND + e.y) / 2 + 6f, 3.5f, 1.2f, if (e.x < 50f) -40f else 40f, g, vein = false)
            }
            heads.forEachIndexed { i, e ->
                if (blooming && (peak || i % 2 == 0)) daisy(e.x, e.y, if (peak) 4.8f else 4f, 0.55f + r.nextFloat() * 0.45f)
                else d.drawOval(Brush.verticalGradient(listOf(g.light, g.dark), e.y - 2f, e.y + 1f), Offset(e.x - 1.3f, e.y - 2f), Size(2.6f, 3f))
            }
        }

        /** Margarida: duas camadas de pétalas finas e miolo em domo; [tilt] < 1 mostra a flor de lado. */
        fun daisy(x: Float, y: Float, rad: Float, tilt: Float) {
            val back = Path(); val front = Path()
            with(Foliage) {
                repeat(14) { k ->
                    val a = k * (2 * PI.toFloat() / 14)
                    back.leaf(x + cos(a + 0.22f) * rad * 0.62f, y + sin(a + 0.22f) * rad * 0.62f * tilt, atan2(sin(a + 0.22f) * tilt, cos(a + 0.22f)), rad * 0.95f, rad * 0.24f)
                    front.leaf(x + cos(a) * rad * 0.58f, y + sin(a) * rad * 0.58f * tilt, atan2(sin(a) * tilt, cos(a)), rad * 0.9f, rad * 0.26f)
                }
            }
            if (tropical) { d.drawPath(back, c(0xF0588A)); d.drawPath(front, c(0xFF8FB0)) } else { d.drawPath(back, c(0xDCD8CC)); d.drawPath(front, c(0xFFFDF6)) }
            d.drawOval(Brush.radialGradient(listOf(c(0xFFE27A), c(0xF2B21E), c(0xC98612)), Offset(x - rad * 0.1f, y - rad * 0.12f * tilt), rad * 0.4f), Offset(x - rad * 0.3f, y - rad * 0.3f * tilt), Size(rad * 0.6f, rad * 0.6f * tilt))
        }

        fun lilies() {
            val pal = if (dead) deadWood else g
            val n = (6 + 6 * s).toInt()
            // folhas em fita que se arqueiam para fora
            repeat(n) { i ->
                val f = i / (n - 1f) - 0.5f
                val len = (26f + r.nextFloat() * 12f) * s
                val wid = 2.6f * s + 0.8f
                val bend = f * 30f * s + (if (dead || thirsty) kotlin.math.sign(f + 0.01f) * 10f else 0f)
                val bx = 50f + f * 5f
                val tipX = bx + f * 18f * s + bend * 0.6f; val tipY = GROUND - len + kotlin.math.abs(bend) * 0.5f
                val cxp = bx + f * 4f; val cyp = GROUND - len * 0.8f
                val p = Path().apply {
                    moveTo(bx - wid / 2, GROUND - 1f)
                    quadraticTo(cxp - wid, cyp, tipX, tipY)
                    quadraticTo(cxp + wid, cyp, bx + wid / 2, GROUND - 1f)
                    close()
                }
                d.drawPath(p, Brush.horizontalGradient(listOf(if (f < 0) pal.light else pal.mid, pal.dark), bx - wid, bx + wid))
                d.drawPath(Path().apply { moveTo(bx, GROUND - 2f); quadraticTo(cxp, cyp, tipX, tipY) }, pal.light.copy(alpha = 0.5f), style = Stroke(0.3f))
            }
            if (dead || stage < 2) return
            val stems = if (stage == 4) 3 else if (stage == 3) 2 else 1
            repeat(stems) { i ->
                val x = 43f + i * 8f + r.nextFloat() * 3f; val top = GROUND - (46f + (i % 2) * 8f) * s
                limb(50f, GROUND - 1f, x, top, 1.4f, 0.8f, Leaf(g.mid, g.dark, g.dark), bend = (x - 50f) * 0.3f)
                if (blooming) lily(x, top, if (peak) 8f else 6.5f) else d.drawOval(Brush.verticalGradient(listOf(g.light, g.mid), top - 5f, top), Offset(x - 1.4f, top - 5f), Size(2.8f, 5.5f))
            }
        }

        /** Lírio: seis pétalas longas que se curvam para fora, faixa rosada e pintas, estames. */
        fun lily(x: Float, y: Float, rad: Float) {
            val petalBack = Path(); val petal = Path(); val stripe = Path()
            with(Foliage) {
                repeat(3) { k ->
                    val a = -PI.toFloat() / 2 + (k - 1) * 1.15f + 0.6f
                    petalBack.leaf(x + cos(a) * rad * 0.5f, y + sin(a) * rad * 0.5f, a, rad * 1.2f, rad * 0.42f)
                }
                repeat(3) { k ->
                    val a = -PI.toFloat() / 2 + (k - 1) * 1.15f
                    petal.leaf(x + cos(a) * rad * 0.55f, y + sin(a) * rad * 0.55f, a, rad * 1.25f, rad * 0.46f)
                    stripe.leaf(x + cos(a) * rad * 0.42f, y + sin(a) * rad * 0.42f, a, rad * 0.85f, rad * 0.12f)
                }
            }
            d.drawPath(petalBack, if (tropical) c(0xF59A3C) else c(0xF1C9D0))
            d.drawPath(petal, if (tropical) c(0xFFC46B) else c(0xFFF6F3))
            d.drawPath(stripe, if (tropical) c(0xE0391E) else c(0xEE8FA0))
            repeat(6) { d.drawCircle(c(0xB0405A), 0.25f, Offset(x + (r.nextFloat() - 0.5f) * rad * 0.7f, y - r.nextFloat() * rad * 0.7f)) }
            repeat(5) { k ->
                val a = -PI / 2 + (k - 2) * 0.35
                val ex = x + cos(a).toFloat() * rad * 0.9f; val ey = y + sin(a).toFloat() * rad * 0.9f
                d.drawLine(c(0xC9D49A), Offset(x, y), Offset(ex, ey), strokeWidth = 0.25f)
                d.drawOval(c(0x9A4A22), Offset(ex - 0.45f, ey - 0.25f), Size(0.9f, 0.5f))
            }
        }


        /**
         * Salgueiro-chorão: tronco inclinado que se abre em poucos galhos finos, e uma copa feita de
         * cortinas verticais de topo arredondado (mechas de fios caindo até perto do chão, com a barra
         * irregular). Camada de trás mais escura; as da frente, mais claras, e a do meio mais curta
         * para o tronco aparecer. Usa o próprio sorteio, para não mexer nas demais árvores.
         */
        fun willowTree() {
            val wr = Random(look.seed * 13 + 5)
            val lean = 6f * s
            val forkY = GROUND - 27f * s; val forkX = 50f + lean
            val rx = 36f * s; val topY = GROUND - 66f * s; val drop = 17f * s
            val dens = when (health) { 1 -> 0.8f; 2 -> 0.55f; else -> 1f }
            val yellow = c(0xEAF29A)
            val light = lerp(g.light, yellow, 0.4f); val mid = lerp(g.mid, yellow, 0.1f); val dark = g.dark
            val deep = lerp(g.dark, c(0x0F3322), 0.4f)
            val cx0 = 50f + lean * 1.1f
            fun anchorY(u: Float) = topY + drop * (1f - sqrt(maxOf(0f, 1f - u * u)))

            fun curtain(ax: Float, ay: Float, hw: Float, yb0: Float, back: Boolean) {
                val yb = if (thirsty) ay + (yb0 - ay) * 0.88f else yb0
                val len = yb - ay
                val tilt = (wr.nextFloat() - 0.5f) * hw * 0.9f          // a cortina escorre um pouco para um lado
                val taper = 0.7f + wr.nextFloat() * 0.2f                // e afina para baixo
                val apex = (wr.nextFloat() - 0.5f) * hw * 0.5f          // o topo não é simétrico
                val ph = wr.nextFloat() * 6f
                // lateral ondulada: pontos em quedas sucessivas, ligados por curvas
                fun sideX(f: Float, sign: Float) = ax + sign * hw * (1f - (1f - taper) * f) * (1f + 0.07f * sin(f * 9f + ph + sign)) + tilt * f
                val body = Path().apply {
                    moveTo(ax - hw, ay + hw * 0.5f)
                    cubicTo(ax - hw * 1.05f + apex * 0.3f, ay - hw * 0.95f, ax + hw * 1.05f + apex, ay - hw * 0.95f, ax + hw, ay + hw * 0.5f)
                    val rows = 6
                    var prevX = ax + hw; var prevY = ay + hw * 0.5f
                    for (k in 1..rows) {
                        val f = k / rows.toFloat(); val y = ay + hw * 0.5f + (yb - ay - hw * 0.5f) * f; val x = sideX(f, 1f)
                        quadraticTo(prevX + (x - prevX) * 0.2f + hw * 0.06f * sin(k + ph), (prevY + y) / 2f, x, y); prevX = x; prevY = y
                    }
                    // barra em pontas finas e compridas, de profundidade irregular
                    val tips = (hw / 1.6f).toInt().coerceIn(3, 7)
                    for (k in 1..tips) {
                        val f = k / (tips + 1f)
                        val xv = sideX(1f, 1f) + (sideX(1f, -1f) - sideX(1f, 1f)) * (f - 0.5f / (tips + 1f))
                        val xt = sideX(1f, 1f) + (sideX(1f, -1f) - sideX(1f, 1f)) * f
                        lineTo(xv, yb - (1.5f + wr.nextFloat() * 3f) * (0.5f + s * 0.5f))
                        lineTo(xt, yb + wr.nextFloat() * 7f * (0.4f + s * 0.6f))
                    }
                    lineTo(sideX(1f, -1f), yb - 1f)
                    prevX = sideX(1f, -1f); prevY = yb
                    for (k in rows - 1 downTo 0) {
                        val f = k / rows.toFloat(); val y = ay + hw * 0.5f + (yb - ay - hw * 0.5f) * f; val x = sideX(f, -1f)
                        quadraticTo(prevX + (x - prevX) * 0.8f - hw * 0.06f * sin(k + ph), (prevY + y) / 2f, x, y); prevX = x; prevY = y
                    }
                    close()
                }
                val top = if (back) lerp(light, deep, 0.5f) else light
                val low = if (back) deep else lerp(mid, dark, 0.45f)
                // a cortina da frente projeta uma sombra suave na de trás
                if (!back) d.withTransform({ translate(hw * 0.4f, 1.2f) }) { drawPath(body, Color.Black.copy(alpha = 0.16f)) }
                d.drawPath(body, Brush.verticalGradient(listOf(top, if (back) lerp(top, low, 0.5f) else mid, low), ay - hw * 0.8f, yb), alpha = 0.95f)
                // luz da esquerda: lado esquerdo mais claro, o direito, em sombra
                d.drawPath(body, Brush.horizontalGradient(listOf(Color.White.copy(alpha = if (back) 0.06f else 0.2f), Color.Transparent, Color(0xFF0B2A1C).copy(alpha = if (back) 0.3f else 0.28f)), ax - hw, ax + hw))
                if (tropical) d.drawPath(body, lerp(dark, Color.Black, 0.5f).copy(alpha = 0.3f), style = Stroke(0.35f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                // fios ondulados, que descem da curva do topo e passam da barra, e folhinhas finas nos fios
                val m = (hw * 2f * 2.8f * dens).toInt().coerceAtLeast(6)
                val strands = listOf(Path(), Path(), Path())
                val leaves = listOf(Path(), Path(), Path())
                for (j in 0 until m) {
                    val fx = -1f + 2f * (j + wr.nextFloat()) / m
                    val x0 = ax + fx * hw * 0.95f
                    val y0 = ay + hw * 0.5f - hw * 0.78f * (1f - fx * fx)
                    val over = if (wr.nextFloat() < 0.5f) wr.nextFloat() * 10f * s else -wr.nextFloat() * len * 0.15f
                    val yEnd = yb + over
                    val sway = tilt * (0.5f + fx * 0.3f) + (wr.nextFloat() - 0.5f) * 2.4f + fx * 0.8f
                    val wave = (wr.nextFloat() - 0.5f) * 1.6f
                    val tone = when { fx < -0.3f && wr.nextFloat() < 0.8f -> 2; fx > 0.3f && wr.nextFloat() < 0.7f -> 0; else -> 1 }
                    val x1 = x0 + sway * 0.3f + wave; val y1 = y0 + (yEnd - y0) * 0.35f
                    val x2 = x0 + sway * 1.1f - wave; val y2 = y0 + (yEnd - y0) * 0.7f
                    val x3 = x0 + sway * 0.8f; val y3 = yEnd
                    strands[tone].apply { moveTo(x0, y0); cubicTo(x1, y1, x2, y2, x3, y3) }
                    if (wr.nextFloat() < 0.55f) with(Foliage) {
                        repeat(3) { k ->
                            val f = 0.55f + 0.14f * k + wr.nextFloat() * 0.06f
                            val pt = cubicAt(f, x0, y0, x1, y1, x2, y2, x3, y3)
                            val side = if ((j + k) % 2 == 0) 1f else -1f
                            leaves[tone].leaf(pt.x, pt.y, (PI / 2).toFloat() + side * (0.5f + wr.nextFloat() * 0.4f), (2.2f + wr.nextFloat() * 1.2f) * (0.7f + 0.3f * s), 0.5f)
                        }
                    }
                }
                val a = if (back) 0.55f else 0.85f
                val cDark = lerp(dark, deep, 0.4f); val cMid = lerp(mid, dark, 0.2f); val cLight = lerp(light, Color.White, 0.3f)
                d.drawPath(strands[0], cDark.copy(alpha = a), style = Stroke(0.34f, cap = StrokeCap.Round))
                d.drawPath(strands[1], cMid.copy(alpha = a), style = Stroke(0.3f, cap = StrokeCap.Round))
                d.drawPath(strands[2], cLight.copy(alpha = a), style = Stroke(0.34f, cap = StrokeCap.Round))
                d.drawPath(leaves[0], cDark.copy(alpha = if (back) 0.6f else 0.9f))
                d.drawPath(leaves[1], mid.copy(alpha = if (back) 0.6f else 0.9f))
                d.drawPath(leaves[2], cLight.copy(alpha = if (back) 0.6f else 0.9f))
                // brilho no arco do topo
                if (!back) d.drawPath(Path().apply { moveTo(ax - hw * 0.85f, ay + hw * 0.1f); cubicTo(ax - hw * 0.8f, ay - hw * 0.7f, ax + hw * 0.3f + apex, ay - hw * 0.8f, ax + hw * 0.6f, ay - hw * 0.35f) }, Color.White.copy(alpha = 0.4f), style = Stroke(0.5f, cap = StrokeCap.Round))
            }

            val nBack = (4 + 3 * s).toInt().coerceAtLeast(4)
            // camada de trás: a barra sobe e desce (a esquerda fica mais curta, a direita chega ao chão)
            for (i in 0 until nBack) {
                val u = (if (nBack == 1) 0f else -1f + 2f * i / (nBack - 1)) + (wr.nextFloat() - 0.5f) * 0.1f
                val hw = rx / nBack * 1.0f * (0.85f + wr.nextFloat() * 0.35f)
                val wave = 0.5f + 0.5f * sin(i * 1.9f + look.seed % 7)
                curtain(cx0 + u * rx, anchorY(u) - 2f * s, hw, GROUND - 3f - wave * 14f * s - (if (u < -0.3f) 5f * s else 0f), back = true)
            }
            // tronco inclinado e galhos finos que aparecem entre as cortinas
            val wood = bark
            // a copa guarda uma sombra por dentro, onde o tronco se abre
            d.drawOval(Brush.radialGradient(listOf(deep.copy(alpha = 0.6f), Color.Transparent), Offset(forkX, forkY - 3f * s), rx * 0.7f), Offset(forkX - rx * 0.7f, forkY - 24f * s), Size(rx * 1.4f, 42f * s))
            trunk(50f, GROUND - 1f, forkX, forkY, 5.2f * s + 2f, 3f * s + 1f, wood, bend = 2.2f * s)
            listOf(-0.45f, 0.4f).forEach { u ->
                val tx = cx0 + u * rx; val ty = anchorY(u) + 12f * s
                limb(forkX, forkY + 1.5f, tx, ty, 2.2f * s + 0.5f, 0.7f, wood, bend = (tx - forkX) * 0.2f)
            }
            // camada da frente: mais clara, mais estreita e desencontrada; no meio, mais curta (o tronco aparece)
            val nFront = (nBack - 1).coerceAtLeast(3)
            for (i in 0 until nFront) {
                if (health > 0 && wr.nextFloat() < 0.15f * health) continue
                val u = (if (nFront == 1) 0f else -0.9f + 1.8f * i / (nFront - 1)) + (wr.nextFloat() - 0.5f) * 0.1f
                val hw = rx / nFront * 0.78f * (0.85f + wr.nextFloat() * 0.35f)
                val center = kotlin.math.abs(u - 0.05f) < 0.2f
                val wave = 0.5f + 0.5f * sin(i * 2.3f + 1f + look.seed % 5)
                val yb = if (center) forkY - 6f * s + wr.nextFloat() * 6f * s else GROUND - 2f - wave * 12f * s - (if (u < -0.3f) 4f * s else 0f)
                curtain(cx0 + u * rx, anchorY(u) + 3f * s, hw, yb, back = false)
            }
        }

        // --- salgueiro, carvalho e palmeiras ---

        /** Ponto de uma curva cúbica. */
        fun cubicAt(f: Float, x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float): Offset {
            val u = 1 - f
            return Offset(
                u * u * u * x0 + 3 * u * u * f * x1 + 3 * u * f * f * x2 + f * f * f * x3,
                u * u * u * y0 + 3 * u * u * f * y1 + 3 * u * f * f * y2 + f * f * f * y3,
            )
        }

        /** Bolota: noz de casca clara com chapéu escuro e um pedúnculo. */
        fun acorn(x: Float, y: Float) {
            d.drawLine(bark.dark, Offset(x, y - 2.4f), Offset(x + 0.3f, y - 3.6f), strokeWidth = 0.4f, cap = StrokeCap.Round)
            d.drawOval(Brush.radialGradient(listOf(c(0xE6BE7A), c(0xA8702F)), Offset(x - 0.5f, y - 0.3f), 2.6f), Offset(x - 1.15f, y - 1.2f), Size(2.3f, 3.1f))
            d.drawOval(Brush.verticalGradient(listOf(c(0x9A7248), c(0x5E4126)), y - 2.5f, y - 0.4f), Offset(x - 1.45f, y - 2.5f), Size(2.9f, 1.9f))
        }

        /**
         * Cortina do salgueiro: fios finos que nascem da borda da copa (laterais e baixo), saem um
         * pouco para fora e descem quase até o chão, com folhinhas estreitas dos dois lados.
         * [back] desenha uma camada mais escura e rala, por trás do tronco.
         */
        fun willowCurtain(cx: Float, cy: Float, rx: Float, ry: Float, t0: Foliage.Tones, density: Float, back: Boolean) {
            val t = if (back) t0.darker(0.6f) else t0
            val n = ((if (back) 34 else 64) * density * (0.4f + 0.6f * s)).toInt().coerceAtLeast(8)
            val floor = GROUND - 4f
            val rib = Path()
            val leaves = List(5) { Path() }
            with(Foliage) {
                for (i in 0 until n) {
                    val u = (i + 0.5f + (r.nextFloat() - 0.5f) * 0.8f) / n   // 0..1 da direita para a esquerda
                    val ang = PI.toFloat() * (0.02f + 0.96f * u)
                    val ca = cos(ang)
                    // na frente, o miolo fica ralo: o tronco aparece entre as cortinas dos dois lados
                    if (!back && kotlin.math.abs(ca) < 0.2f && r.nextFloat() < 0.6f) continue
                    // vãos entre cortinas: a luz passa e o galho aparece (o salgueiro é leve, não um bloco)
                    val gap = sin(u * 31f + 1.7f)
                    if (gap > 0.78f && r.nextFloat() < 0.8f) continue
                    // as pontas nascem na própria superfície da copa (de cima, em toda a largura), não debaixo dela
                    val x0 = cx + ca * rx * 0.98f
                    val y0 = cy - sin(ang) * ry * 0.85f + ry * 0.2f
                    val out = if (ca >= 0f) 1f else -1f
                    val reach = (floor - y0).coerceAtLeast(6f)
                    val group = 0.5f + 0.5f * sin(u * 17f + 0.6f)   // mechas: grupos de fios longos e curtos
                    val len = reach * (0.5f + 0.32f * group + r.nextFloat() * 0.2f) * (if (thirsty) 0.85f else 1f) * (if (health > 0) 0.8f else 1f)
                    // sobe um pouco para fora e cai em arco: quanto mais perto da borda, mais aberto
                    val spread = kotlin.math.abs(ca)
                    val sway = out * (1.2f + 4.2f * spread * spread + r.nextFloat() * 1.6f)
                    val wob = (r.nextFloat() - 0.5f) * 2.2f
                    val x1 = x0 + sway * 0.9f; val y1 = y0 + len * 0.1f
                    val x2 = x0 + sway * 0.8f + wob; val y2 = y0 + len * 0.5f
                    val x3 = x0 + sway * 0.35f - wob * 0.5f; val y3 = y0 + len
                    rib.moveTo(x0, y0); rib.cubicTo(x1, y1, x2, y2, x3, y3)
                    val m = (len / 1.7f).toInt().coerceAtLeast(3)
                    for (k in 1..m) {
                        val f = k / (m + 1f)
                        val p = cubicAt(f, x0, y0, x1, y1, x2, y2, x3, y3)
                        val tone = when {
                            u > 0.62f && f < 0.75f -> 4
                            u > 0.5f || f < 0.25f -> 3
                            f > 0.8f || u < 0.15f -> 1
                            else -> 2
                        }
                        listOf(-1f, 1f).forEach { side ->
                            leaves[tone].leaf(p.x + side * 0.45f, p.y + 0.6f, (PI / 2).toFloat() + side * (0.55f + r.nextFloat() * 0.3f), 3.5f - 0.8f * f, 0.55f)
                        }
                    }
                }
            }
            d.drawPath(rib, t.c[1].copy(alpha = 0.8f), style = Stroke(0.3f, cap = StrokeCap.Round))
            for (i in 1..4) d.drawPath(leaves[i], t.c[i])
        }

        /**
         * Fronda de palmeira: o ráquis arqueia pela gravidade (cada passo gira um pouco mais, e o
         * fim pende) e leva folíolos dos dois lados, longos no meio e curtos na ponta, como uma
         * pena. [deg] é a direção inicial (-90 = para cima), [bend] quanto ela se curva (radianos).
         */
        fun frond(x: Float, y: Float, deg: Float, len: Float, t: Foliage.Tones, lit: Float, leaf: Float, wid: Float, bend: Float = 1.6f, dry: Boolean = false) {
            val th0 = Math.toRadians(deg.toDouble()).toFloat()
            val sign = if (cos(th0) >= 0f) 1f else -1f
            val steps = 22
            val total = bend * 1.3f * (0.45f + 0.55f * kotlin.math.abs(cos(th0))) + (if (thirsty) 0.35f else 0f)
            val dt = len / steps
            val xs = FloatArray(steps + 1); val ys = FloatArray(steps + 1); val an = FloatArray(steps + 1)
            var th = th0; var px = x; var py = y
            xs[0] = px; ys[0] = py; an[0] = th
            for (i in 1..steps) {
                th += sign * total * (0.4f + 1.2f * i / steps) / steps
                px += cos(th) * dt; py += sin(th) * dt
                xs[i] = px; ys[i] = py; an[i] = th
            }
            val ribCol = if (dry) deadWood.dark else t.c[1]
            for (i in 0 until steps) {
                val f = i / steps.toFloat()
                d.drawLine(ribCol, Offset(xs[i], ys[i]), Offset(xs[i + 1], ys[i + 1]), strokeWidth = (0.35f + 0.9f * (1f - f)) * (0.6f + len / 60f), cap = StrokeCap.Round)
            }
            val paths = List(5) { Path() }
            with(Foliage) {
                for (i in 2..steps) {
                    if (dry && i % 2 == 1) continue
                    val f = i / steps.toFloat()
                    val ll = leaf * (0.3f + 0.95f * sin(PI.toFloat() * f.coerceIn(0.08f, 0.96f))) * (1f - 0.15f * f)
                    for (side in listOf(-1f, 1f)) {
                        val vx = cos(an[i] + side * 1.15f); val vy = sin(an[i] + side * 1.15f) + 0.5f
                        val ang = atan2(vy, vx)
                        val up = vy < 0.1f
                        val base = if (lit > 0.3f) 3 else if (lit > -0.3f) 2 else 1
                        val tone = (base + (if (up) 1 else 0)).coerceIn(1, 4)
                        paths[tone].leaf(xs[i] + cos(ang) * ll * 0.45f, ys[i] + sin(ang) * ll * 0.45f, ang, ll, wid)
                    }
                }
            }
            for (i in 1..4) d.drawPath(paths[i], t.c[i])
        }

        /** Tronco de palmeira: afunila, alarga na base, anéis em arco e um fio de luz acompanhando a curva. */
        fun palmTrunk(x0: Float, y0: Float, x1: Float, y1: Float, w0: Float, w1: Float, swell: Float, bend: Float, pal: Leaf, rings: Float) {
            val cxm = (x0 + x1) / 2 + bend; val cym = (y0 + y1) / 2
            fun pt(t: Float): Offset { val u = 1 - t; return Offset(u * u * x0 + 2 * u * t * cxm + t * t * x1, u * u * y0 + 2 * u * t * cym + t * t * y1) }
            fun wd(t: Float): Float { val b = 1 - t; return (w0 + (w1 - w0) * t) * (1f + swell * sin(PI.toFloat() * t)) * (1f + 0.4f * b * b * b * b * b * b) }
            val n = 24
            val left = ArrayList<Offset>(); val right = ArrayList<Offset>(); val mid = ArrayList<Offset>()
            for (i in 0..n) {
                val t = i / n.toFloat()
                val p = pt(t); val q = pt(minOf(t + 0.02f, 1f)); val o = pt(maxOf(t - 0.02f, 0f))
                val dx = q.x - o.x; val dy = q.y - o.y; val l = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
                val nx = dy / l; val ny = -dx / l
                val w = wd(t) / 2
                left += Offset(p.x + nx * w, p.y + ny * w); right += Offset(p.x - nx * w, p.y - ny * w)
                mid += Offset(p.x + nx * w * 0.35f, p.y + ny * w * 0.35f)
            }
            val body = Path().apply {
                moveTo(left[0].x, left[0].y)
                left.drop(1).forEach { lineTo(it.x, it.y) }
                right.reversed().forEach { lineTo(it.x, it.y) }
                close()
            }
            val minX = (left + right).minOf { it.x }; val maxX = (left + right).maxOf { it.x }
            d.drawPath(body, Brush.horizontalGradient(listOf(pal.light, pal.mid, pal.dark), minX, maxX))
            if (tropical) d.drawPath(body, lerp(pal.dark, Color.Black, 0.5f).copy(alpha = 0.5f), style = Stroke(0.4f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            // anéis: arcos que passam de um lado ao outro, curvados para baixo
            var tt = 0.06f
            while (tt < 0.97f) {
                val i = (tt * n).toInt().coerceIn(1, n - 1)
                val a = left[i]; val b = right[i]
                val mx = (a.x + b.x) / 2; val my = (a.y + b.y) / 2 + 0.9f
                d.drawPath(Path().apply { moveTo(a.x, a.y); quadraticTo(mx, my, b.x, b.y) }, pal.dark.copy(alpha = 0.45f), style = Stroke(0.42f, cap = StrokeCap.Round))
                tt += rings
            }
            d.drawPath(Path().apply { mid.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }, pal.light.copy(alpha = 0.5f), style = Stroke(0.55f, cap = StrokeCap.Round))
        }

        /** Coqueiro (frutos) e palmeira-real (flores): tronco nu, coroa de frondas em arco e cachos embaixo. */
        fun palm(coco: Boolean) {
            val th = (if (coco) 56f else 64f) * s
            val topX = 50f + (if (coco) 5f else 0f) * s; val topY = GROUND - th
            val wood = if (dead) deadWood else if (coco) bark else paleBark
            val w0 = (if (coco) 4.6f else 4.4f) * s + 1.8f; val w1 = w0 * (if (coco) 0.66f else 0.8f)
            palmTrunk(50f, GROUND - 1f, topX, topY, w0, w1, if (coco) 0f else 0.1f, (if (coco) 8f else 0.5f) * s, wood, if (coco) 0.065f else 0.09f)
            val tones = if (dead) Foliage.tones(deadWood.light, deadWood.mid, deadWood.dark) else Foliage.tones(g.light, g.mid, g.dark)
            val base = (if (coco) 28f else 30f) * s + 3f
            fun rad(a: Float) = Math.toRadians(a.toDouble())
            fun litOf(a: Float) = (-cos(rad(a)) * 0.6 - sin(rad(a)) * 0.5).toFloat()
            // direção, comprimento relativo, curvatura
            class F(val deg: Float, val len: Float, val bend: Float)
            val back = if (dead) emptyList() else if (coco) listOf(F(-98f, 0.8f, 0.3f), F(-124f, 0.95f, 1.1f), F(-58f, 0.95f, 1.1f))
            else listOf(F(-99f, 0.95f, 0.3f), F(-122f, 1.0f, 0.8f), F(-58f, 1.0f, 0.8f), F(-142f, 1.05f, 1.2f), F(-38f, 1.05f, 1.2f))
            val front = when {
                dead -> listOf(F(-120f, 0.7f, 3.0f), F(-60f, 0.7f, 3.0f), F(-165f, 0.65f, 3.0f), F(-15f, 0.65f, 3.0f), F(-90f, 0.55f, 3.0f))
                coco -> listOf(F(-158f, 1.0f, 1.9f), F(-22f, 1.0f, 1.9f), F(-180f, 0.85f, 1.6f), F(0f, 0.85f, 1.6f), F(150f, 0.6f, 0.9f), F(30f, 0.6f, 0.9f))
                else -> listOf(F(-166f, 1.0f, 1.7f), F(-14f, 1.0f, 1.7f), F(-180f, 0.8f, 1.2f), F(0f, 0.8f, 1.2f), F(145f, 0.55f, 0.8f), F(35f, 0.55f, 0.8f))
            }
            val keepBack = when { stage >= 4 -> back.size; stage == 3 -> (back.size - 1).coerceAtLeast(2); else -> 2 }
            val keepFront = when { stage >= 4 -> front.size; stage == 3 -> front.size - 2; else -> 2 }.let { if (health == 1) it - 1 else if (health == 2) it - 2 else it }.coerceAtLeast(2)
            val leaflet = (if (coco) 7.2f else 6.4f) * (0.6f + 0.4f * s)
            fun draw(list: List<F>) = list.forEach { f ->
                val a = f.deg + (r.nextFloat() - 0.5f) * 8f
                frond(topX, topY, a, base * f.len * (0.94f + r.nextFloat() * 0.12f), tones, litOf(a), leaflet, if (coco) 1.15f else 1.0f, f.bend, dry = dead)
            }
            draw(back.take(keepBack))
            // coração da coroa, folha nova em pé e restos de frondas velhas
            if (!dead) {
                leaf(topX, topY + 1.5f, 11f * s + 3f, 1.7f, 3f, Leaf(g.light, g.light, g.mid), vein = false)
                d.drawOval(g.dark, Offset(topX - 2.6f, topY - 1.4f), Size(5.2f, 4f))
                if (coco) listOf(-1f, 1f).forEach { sd -> limb(topX + sd * 0.8f, topY + 1f, topX + sd * 4.2f, topY + 6f * s + 2f, 1.5f, 0.7f, bark, bend = sd * 0.8f) }
            }
            if (!coco && !dead) {
                // coroa verde lisa sob as frondas, com um anel claro na base
                val cw = w1 + 1.8f; val chh = 11f * s + 4f
                d.drawRoundRect(
                    Brush.horizontalGradient(listOf(g.light, g.mid, g.dark), topX - cw / 2, topX + cw / 2),
                    Offset(topX - cw / 2, topY + 0.5f), Size(cw, chh), androidx.compose.ui.geometry.CornerRadius(cw / 2.3f),
                )
                d.drawLine(g.light.copy(alpha = 0.8f), Offset(topX - cw / 2 + 0.3f, topY + chh + 0.3f), Offset(topX + cw / 2 - 0.3f, topY + chh + 0.3f), strokeWidth = 0.6f, cap = StrokeCap.Round)
            }
            if (blooming) {
                if (coco) {
                    val n = if (peak) 5 else 2
                    repeat(n) { i ->
                        val fx = topX + (i - (n - 1) / 2f) * 2.7f; val fy = topY + 4.5f + (i % 2) * 1.5f
                        if (tropical) fruit(fx, fy, 2.2f, 2.5f, c(0xFFE27A), c(0xE0801C), stem = false)
                        else fruit(fx, fy, 2.2f, 2.5f, c(0xD4DC86), c(0x6E8A2C), stem = false)
                    }
                } else {
                    val n = if (peak) 5 else 2
                    val cream = if (tropical) c(0xFFE38A) else c(0xF2E8C4)
                    val sy = topY + 11f * s + 4f
                    repeat(n) { i ->
                        val f = if (n == 1) 0f else i / (n - 1f) - 0.5f
                        val sx = topX + f * 4f
                        val ex = sx + f * 9f; val ey = sy + 12f * s + 3f
                        val hang = Path().apply { moveTo(sx, sy); cubicTo(sx + f * 3f, sy + 3f, ex - f * 2f, ey - 4f, ex, ey) }
                        d.drawPath(hang, lerp(cream, Color(0xFF8A7A50), 0.4f), style = Stroke(0.7f, cap = StrokeCap.Round))
                        repeat(7) { k ->
                            val q = cubicAt(k / 6f, sx, sy, sx + f * 3f, sy + 3f, ex - f * 2f, ey - 4f, ex, ey)
                            val sdx = if (k % 2 == 0) -1f else 1f
                            d.drawLine(cream, Offset(q.x, q.y), Offset(q.x + sdx * (1.7f - k * 0.1f), q.y + 1.1f), strokeWidth = 0.55f, cap = StrokeCap.Round)
                            d.drawCircle(lerp(cream, Color.White, 0.6f), 0.4f, Offset(q.x + sdx * (1.7f - k * 0.1f), q.y + 1.1f))
                        }
                    }
                }
            }
            draw(front.take(keepFront))
        }

        // --- flores novas: tulipas, lavanda, hortênsias, papoulas e orquídeas ---

        /** Caules secos de uma planta morta: hastes tortas e uma folha caída. */
        fun withered(n: Int, h: Float) {
            repeat(n) { i ->
                val f = i / (n - 1f).coerceAtLeast(1f) - 0.5f
                limb(50f + f * 5f, GROUND - 1f, 50f + f * 26f * s, GROUND - h * s, 1.1f, 0.5f, deadWood, bend = f * 4f)
                leaf(50f + f * 8f, GROUND - 3f, 9f * s + 3f, 2.6f, f * 120f + (if (f < 0) -40f else 40f), deadWood, vein = false)
            }
        }

        fun tulips() {
            if (dead) { withered(4, 28f); return }
            val n = (3 + 4 * s).toInt()
            repeat(5) { i ->
                val f = i / 4f - 0.5f
                leaf(50f + f * 5f, GROUND - 1f, (28f + r.nextFloat() * 6f) * s + 3f, 4.6f * s + 1.2f, f * 78f)
            }
            val colors = if (tropical) listOf(c(0xE8132C), c(0xFF4F9A), c(0xFFD21E), c(0xFF7A1A), c(0xC23CFF))
            else listOf(c(0xC9363F), c(0xE88BA8), c(0xEFC541), c(0xEE7D55), c(0xB58AC9))
            val heads = List(n) { i ->
                val f = i / (n - 1f) - 0.5f
                Offset(50f + f * 34f * s + (r.nextFloat() - 0.5f) * 3f, GROUND - (31f + r.nextFloat() * 14f) * s - 4f)
            }.sortedBy { it.y }
            heads.forEach { e ->
                val p = Path().apply { moveTo(50f + (e.x - 50f) * 0.2f, GROUND - 2f); quadraticTo(e.x - (e.x - 50f) * 0.15f, (GROUND + e.y) / 2f, e.x, e.y + 2f) }
                d.drawPath(p, g.mid, style = Stroke(1.3f, cap = StrokeCap.Round))
                d.drawPath(p, g.light.copy(alpha = 0.6f), style = Stroke(0.4f, cap = StrokeCap.Round))
            }
            heads.forEachIndexed { i, e ->
                if (blooming && (peak || i % 2 == 0)) tulip(e.x, e.y, if (peak) 4.6f else 4f, colors[i % colors.size])
                else d.drawOval(Brush.verticalGradient(listOf(g.light, colors[i % colors.size].copy(alpha = 0.55f), g.mid), e.y - 3f, e.y + 3f), Offset(e.x - 1.7f, e.y - 3f), Size(3.4f, 5.6f))
            }
        }

        /** Tulipa: cálice de três pétalas, a do meio por cima, com luz do alto à esquerda. */
        fun tulip(x: Float, y: Float, sz: Float, color: Color) {
            val light = lerp(color, Color.White, 0.45f); val deep = lerp(color, Color.Black, 0.28f)
            val back = Path().apply {
                moveTo(x - sz * 0.95f, y - sz * 0.85f)
                cubicTo(x - sz * 1.2f, y + sz * 0.3f, x - sz * 0.45f, y + sz * 1.15f, x, y + sz * 1.15f)
                cubicTo(x + sz * 0.45f, y + sz * 1.15f, x + sz * 1.2f, y + sz * 0.3f, x + sz * 0.95f, y - sz * 0.85f)
                lineTo(x + sz * 0.4f, y - sz * 0.25f); lineTo(x, y - sz * 1.2f); lineTo(x - sz * 0.4f, y - sz * 0.25f)
                close()
            }
            d.drawPath(back, Brush.linearGradient(listOf(light, color, deep), Offset(x - sz, y - sz), Offset(x + sz, y + sz)))
            val mid = Path().apply {
                moveTo(x - sz * 0.5f, y - sz * 0.35f)
                cubicTo(x - sz * 0.75f, y + sz * 0.45f, x - sz * 0.3f, y + sz * 1.1f, x, y + sz * 1.15f)
                cubicTo(x + sz * 0.3f, y + sz * 1.1f, x + sz * 0.75f, y + sz * 0.45f, x + sz * 0.5f, y - sz * 0.35f)
                lineTo(x, y - sz * 1.0f)
                close()
            }
            d.drawPath(mid, Brush.verticalGradient(listOf(lerp(color, Color.White, 0.25f), color, deep), y - sz, y + sz * 1.15f))
            d.drawLine(deep.copy(alpha = 0.35f), Offset(x - sz * 0.5f, y - sz * 0.3f), Offset(x - sz * 0.3f, y + sz * 0.9f), strokeWidth = 0.3f)
            d.drawLine(deep.copy(alpha = 0.35f), Offset(x + sz * 0.5f, y - sz * 0.3f), Offset(x + sz * 0.3f, y + sz * 0.9f), strokeWidth = 0.3f)
            d.drawOval(Color.White.copy(alpha = 0.5f), Offset(x - sz * 0.6f, y - sz * 0.2f), Size(sz * 0.3f, sz * 0.7f))
        }

        fun lavender() {
            val pal = if (dead) deadWood else g
            Foliage.cluster(d, r, 50f, GROUND - 5f * s - 1f, 17f * s + 4f, Foliage.tones(pal.light, pal.mid, pal.dark), droopy(Foliage.Shape(5f * s + 1.5f, 0.75f, outward = 0.95f, droop = -0.3f)), if (dead) 0.5f else 1f, 0.05f, squash = 0.6f)
            val n = (9 + 10 * s).toInt()
            val purple = if (tropical) Foliage.tones(c(0xE6B5FF), c(0xB452F0), c(0x5C1AA6)) else Foliage.tones(c(0xDCCBF2), c(0xA487D4), c(0x6A4C9C))
            val bud = Foliage.tones(g.light, g.mid, g.dark)
            repeat(n) { i ->
                val f = i / (n - 1f) - 0.5f
                val bx = 50f + f * 8f
                val tx = 50f + f * 46f * s + (r.nextFloat() - 0.5f) * 4f
                val ty = GROUND - (38f + r.nextFloat() * 18f) * s - 3f
                val stem = Path().apply { moveTo(bx, GROUND - 3f); quadraticTo(bx + (tx - bx) * 0.15f, (GROUND + ty) / 2f, tx, ty + 10f * s) }
                d.drawPath(stem, if (dead) deadWood.dark else g.dark, style = Stroke(0.55f, cap = StrokeCap.Round))
                if (dead) { d.drawLine(deadWood.mid, Offset(tx, ty + 10f * s), Offset(tx + 1f, ty + 3f), strokeWidth = 0.7f); return@repeat }
                val m = 9
                val tones = if (blooming) purple else bud
                for (k in 0 until m) {
                    val t = k / (m - 1f)
                    val y = ty + t * (11f * s + 3f)
                    val rad = (0.55f + 0.42f * sin(PI.toFloat() * (0.2f + 0.8f * t)).coerceAtLeast(0f)) * (if (stage <= 2) 0.8f else 1f)
                    d.drawCircle(tones.c[1], rad, Offset(tx + 0.6f, y + 0.4f))
                    d.drawCircle(tones.c[if (k % 2 == 0) 3 else 2], rad, Offset(tx - 0.5f, y))
                    d.drawCircle(tones.c[if (k % 2 == 0) 2 else 3], rad * 0.9f, Offset(tx + 0.9f, y - 0.5f))
                }
                if (blooming) d.drawCircle(purple.c[4].copy(alpha = 0.8f), 0.45f, Offset(tx - 0.6f, ty - 0.2f))
            }
        }

        fun hydrangea() {
            if (dead) {
                repeat(4) { i -> twig(50f + (i - 1.5f) * 6f * s, GROUND - 18f * s, -1.57f + (i - 1.5f) * 0.4f, 8f * s, 0.9f, 2, deadWood) }
                return
            }
            val tones = Foliage.tones(g.light, g.mid, g.dark)
            val dens = when (health) { 1 -> 0.75f; 2 -> 0.45f; else -> 1f }
            val front = shrub(50f, GROUND - 17f * s, 29f * s, 17f * s, 7.5f * s, tones, droopy(Foliage.Shape(5.4f * s + 1f, 3.1f * s + 0.6f, outward = 0.8f, droop = 0.2f)), dens)
            if (!blooming) return
            val blue = if (tropical) Foliage.tones(c(0xCFE0FF), c(0x4F86FF), c(0x2336B8)) else Foliage.tones(c(0xD6E2FA), c(0x86A4E4), c(0x4A62A8))
            val pink = if (tropical) Foliage.tones(c(0xFFD2EC), c(0xFF5FB0), c(0xA81E78)) else Foliage.tones(c(0xFBDDE8), c(0xEC9CB8), c(0xA85476))
            val n = if (peak) 6 else 3
            front.sortedBy { it.y }.take(n).forEachIndexed { i, p ->
                val t = if (i % 3 == 2) pink else blue
                val x = p.x + (r.nextFloat() - 0.5f) * 3f; val y = p.y - 2.5f * s
                val rad = (if (peak) 7.2f else 6f) + r.nextFloat() * 0.8f
                Foliage.cluster(d, r, x, y, rad, t, Foliage.Shape(2.3f, 1.9f, outward = 0.3f, droop = 0f), 1f, 0.15f, squash = 0.95f)
                repeat(if (peak) 14 else 8) {
                    val a = r.nextFloat() * 2 * PI.toFloat(); val m = sqrt(r.nextFloat()) * rad * 0.78f
                    flower(x + cos(a) * m, y + sin(a) * m * 0.9f, 1.25f, t.c[if (r.nextBoolean()) 3 else 4], t.c[0].copy(alpha = 0.9f), petals = 4, turn = 45f)
                }
            }
        }

        fun poppies() {
            val pal = if (dead) deadWood else g
            Foliage.cluster(d, r, 50f, GROUND - 5f * s - 1f, 15f * s + 3f, Foliage.tones(pal.light, pal.mid, pal.dark), droopy(Foliage.Shape(5f * s + 1.2f, 1f, outward = 0.9f, droop = 0.1f)), if (dead) 0.5f else 1f, 0.05f, squash = 0.6f)
            val n = (4 + 5 * s).toInt()
            val heads = List(n) { i ->
                val f = i / (n - 1f) - 0.5f
                Offset(50f + f * 40f * s + (r.nextFloat() - 0.5f) * 4f, GROUND - (26f + r.nextFloat() * 24f) * s - 4f)
            }.sortedBy { it.y }
            heads.forEach { e ->
                val p = Path().apply { moveTo(50f + (e.x - 50f) * 0.2f, GROUND - 3f); quadraticTo(e.x - (e.x - 50f) * 0.2f, (GROUND + e.y) / 2f + 2f, e.x, e.y) }
                d.drawPath(p, if (dead) deadWood.dark else g.dark, style = Stroke(0.65f, cap = StrokeCap.Round))
            }
            heads.forEachIndexed { i, e ->
                when {
                    dead -> d.drawOval(c(0x7A6A55), Offset(e.x - 1.2f, e.y - 1.6f), Size(2.4f, 3f))
                    blooming && (peak || i % 3 != 2) -> poppy(e.x, e.y, if (peak) 4.6f else 4f, if (tropical && i % 2 == 1) c(0xFF7A12) else if (tropical) c(0xFF2A1C) else c(0xE23B2E))
                    else -> {
                        // botão caído, peludo, ainda fechado
                        d.drawOval(Brush.verticalGradient(listOf(g.light, g.mid, c(0xC24A3A).copy(alpha = 0.9f)), e.y - 1.8f, e.y + 2.4f), Offset(e.x - 1.3f, e.y - 1.8f), Size(2.6f, 4.2f))
                    }
                }
            }
            if (peak) repeat(5) { // pétalas caídas
                d.drawOval(c(0xE23B2E).copy(alpha = 0.8f), Offset(30f + r.nextFloat() * 40f, GROUND - 1.5f + r.nextFloat() * 2f), Size(2.2f, 1.3f))
            }
        }

        /** Papoula: quatro pétalas de seda amassadas, miolo escuro e coroa de estames. */
        fun poppy(x: Float, y: Float, rad: Float, base: Color) {
            val light = lerp(base, Color.White, 0.4f); val dark = lerp(base, Color.Black, 0.35f)
            for (i in 0 until 4) {
                val a = (i * 90.0 + 25.0) * PI / 180
                val px = x + cos(a).toFloat() * rad * 0.5f; val py = y + sin(a).toFloat() * rad * 0.45f
                d.drawOval(
                    Brush.radialGradient(listOf(light, base, dark), Offset(px - rad * 0.25f, py - rad * 0.3f), rad * 0.95f),
                    Offset(px - rad * 0.62f, py - rad * 0.56f), Size(rad * 1.24f, rad * 1.12f),
                )
            }
            d.drawCircle(Color(0xFF2A1A1A).copy(alpha = 0.55f), rad * 0.36f, Offset(x, y))
            repeat(9) { k ->
                val a = k * 2 * PI / 9
                d.drawCircle(Color(0xFF2A1A1A), rad * 0.06f + 0.1f, Offset(x + cos(a).toFloat() * rad * 0.3f, y + sin(a).toFloat() * rad * 0.28f))
            }
            d.drawCircle(c(0x5E6B3A), rad * 0.13f, Offset(x, y))
        }

        fun orchid() {
            val pal = if (dead) deadWood else g
            // folhas largas e grossas, em leque
            listOf(-64f, -24f, 20f, 60f).forEachIndexed { i, a ->
                leaf(50f + (i - 1.5f) * 2.4f, GROUND - 1f, (21f + (i % 2) * 4f) * s + 3f, 8.4f * s + 1.6f, a, pal, vein = true)
            }
            val ex = 72f; val ey = GROUND - 52f * s
            val x1 = 47f; val y1 = GROUND - 60f * s
            val x2 = 60f; val y2 = GROUND - 80f * s
            val stalk = Path().apply { moveTo(50f, GROUND - 8f); cubicTo(x1, y1, x2, y2, ex, ey) }
            d.drawPath(stalk, if (dead) deadWood.dark else lerp(g.dark, c(0x6B4A3A), 0.35f), style = Stroke(1.1f, cap = StrokeCap.Round))
            if (dead || stage < 2) return
            val (c0, c1, c2, lip) = if (tropical) listOf(c(0xF2D8FF), c(0xB45CF2), c(0x6A1FB8), c(0xFFC93C))
            else listOf(c(0xFFFBFC), c(0xF1C7DA), c(0xB86A92), c(0xC4407E))
            val total = if (peak) 7 else if (blooming) 4 else 0
            for (i in 0 until total) {
                val f = 0.28f + 0.62f * i / (total - 1f).coerceAtLeast(1f)
                val p = cubicAt(f, 50f, GROUND - 8f, x1, y1, x2, y2, ex, ey)
                orchidFlower(p.x + (if (i % 2 == 0) -1.4f else 1.4f), p.y + 2f, 5.4f - 2.2f * f, c0, c1, c2, lip)
            }
            // botões no fim da haste
            repeat(if (blooming) 3 else 4) { k ->
                val f = 0.9f + 0.1f * k / 3f
                val p = cubicAt(f.coerceAtMost(1f), 50f, GROUND - 8f, x1, y1, x2, y2, ex, ey)
                d.drawOval(Brush.verticalGradient(listOf(g.light, c1), p.y - 2f, p.y + 2f), Offset(p.x - 1.1f + k * 0.2f, p.y - 1.8f + k * 1.1f), Size(2.2f, 3.2f - k * 0.3f))
            }
        }

        /** Orquídea-borboleta: duas pétalas largas, sépala de cima, duas de baixo e o labelo. */
        fun orchidFlower(x: Float, y: Float, rad: Float, c0: Color, c1: Color, c2: Color, lip: Color) {
            fun petal(px: Float, py: Float, w: Float, h: Float, rot: Float) = d.rotate(rot, Offset(px, py)) {
                drawOval(Brush.radialGradient(listOf(c0, c1, c2), Offset(px, py), maxOf(w, h) * 0.75f), Offset(px - w / 2, py - h / 2), Size(w, h))
            }
            petal(x - rad * 0.45f, y + rad * 0.5f, rad * 0.8f, rad * 1.2f, 25f)
            petal(x + rad * 0.45f, y + rad * 0.5f, rad * 0.8f, rad * 1.2f, -25f)
            petal(x, y - rad * 0.7f, rad * 0.95f, rad * 1.25f, 0f)
            petal(x - rad * 0.85f, y - rad * 0.1f, rad * 1.45f, rad * 1.15f, -12f)
            petal(x + rad * 0.85f, y - rad * 0.1f, rad * 1.45f, rad * 1.15f, 12f)
            d.drawOval(Brush.verticalGradient(listOf(lip, lerp(lip, Color.Black, 0.3f)), y, y + rad * 0.9f), Offset(x - rad * 0.28f, y + rad * 0.05f), Size(rad * 0.56f, rad * 0.85f))
            d.drawCircle(c(0xF6D55C), rad * 0.16f, Offset(x, y - rad * 0.05f))
        }

        /** Alecrim-dourado (cipreste 'Goldcrest'): cone de ramos de agulhas douradas, em camadas. */
        fun goldcrest() {
            val pal = g
            val h = 72f * s; val w = 30f * s + 4f
            limb(50f, GROUND - 1f, 50f, GROUND - 7f, 2.4f, 1.8f, if (dead) deadWood else bark)
            if (dead) {
                repeat(6) { i ->
                    val y = GROUND - 6f - i * h / 7f
                    limb(50f, y, 50f - (6 - i) * 2.4f * s, y - 3f, 0.8f, 0.3f, deadWood)
                    limb(50f, y, 50f + (6 - i) * 2.4f * s, y - 3f, 0.8f, 0.3f, deadWood)
                }
                limb(50f, GROUND - 6f, 50f, GROUND - h, 1.4f, 0.4f, deadWood)
                return
            }
            val tones = Foliage.tones(pal.light, pal.mid, pal.dark)
            val needles = droopy(Foliage.Shape(2.8f, 0.55f, outward = 0.9f, droop = -0.5f))
            val tiers = 9
            for (i in 0 until tiers) {
                val t = i / (tiers - 1f)
                val y = GROUND - 9f - t * (h - 12f)
                val tw = w * 0.5f * (1f - t * 0.88f)
                val n = maxOf(1, (tw / 4.5f).toInt() * 2 + 1)
                for (j in 0 until n) {
                    val f = if (n == 1) 0f else j / (n - 1f) - 0.5f
                    val x = 50f + f * tw * 1.7f
                    val rad = (4.2f * (1f - t * 0.5f) + 1.2f) * (0.9f + r.nextFloat() * 0.2f)
                    Foliage.cluster(d, r, x, y + kotlin.math.abs(f) * 3f, rad, tones, needles, 1f, -f * 0.9f + 0.1f - (1 - t) * 0.15f, squash = 1f)
                }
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
        // o estilo vem da composição (e não do campo global): trocar de aparência redesenha a planta na hora
        val tropical = Meraki.isIllustrated
        androidx.compose.foundation.Canvas(modifier) { PlantPainter.draw(this, look, tropical = tropical) }
    }
}
