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
     * O jardim das áreas. [k] é o tamanho de uma unidade da cena (em px); [left] o recuo horizontal.
     * As plantas vão em [slots], com as mesmas medidas da cena de pixels.
     */
    fun garden(scope: DrawScope, widthUnits: Int, heightUnits: Int, k: Float, left: Float, spec: GardenSpec, slots: List<SceneSlot>) = with(scope) {
        val r = Random(spec.seed)
        val w = size.width
        val h = heightUnits * k
        val horizon = GardenScene.LAWN_TOP * k - 10 * k
        val sk = sky(spec.night, 12, spec.care == 0)
        landscape(w, horizon, k, sk, spec.night, 12, spec.care, r)
        drawRect(Brush.verticalGradient(listOf(sk.lawnTop, sk.lawnBottom), horizon, h), Offset(0f, horizon), Size(w, h - horizon))
        // faixas de grama, suaves, para dar profundidade
        repeat(4) { i ->
            val y = horizon + (h - horizon) * (0.15f + i * 0.22f)
            drawOval(sk.lawnBottom.copy(alpha = 0.25f), Offset(-w * 0.1f + (i % 2) * w * 0.3f, y), Size(w * 0.9f, 6 * k))
        }
        // capim
        val blade = lerp(sk.lawnBottom, Color.Black, 0.12f)
        repeat((widthUnits * heightUnits / 260).coerceAtMost(90)) {
            val x = r.nextFloat() * w; val y = horizon + 6 * k + r.nextFloat() * (h - horizon - 8 * k)
            val a = 0.18f + r.nextFloat() * 0.14f
            drawLine(blade.copy(alpha = a), Offset(x, y), Offset(x - 0.5f * k, y - 1.8f * k), strokeWidth = 0.4f * k, cap = StrokeCap.Round)
            drawLine(blade.copy(alpha = a), Offset(x + 0.5f * k, y), Offset(x + 0.6f * k, y - 2.2f * k), strokeWidth = 0.4f * k, cap = StrokeCap.Round)
            drawLine(blade.copy(alpha = a), Offset(x + 1f * k, y), Offset(x + 1.6f * k, y - 1.6f * k), strokeWidth = 0.4f * k, cap = StrokeCap.Round)
        }
        // flores silvestres: uma por atividade concluída na semana
        var placed = 0; var tries = 0
        while (placed < spec.wildflowers * 2 && tries < 600) {
            tries++
            val ux = 2 + r.nextInt(maxOf(1, widthUnits - 4)); val uy = GardenScene.LAWN_TOP + 3 + r.nextInt(maxOf(1, heightUnits - GardenScene.LAWN_TOP - 5))
            if (slots.any { ux >= it.x - 2 && ux <= it.x + it.w + 1 && uy >= it.y + it.h - 12 && uy <= it.y + it.h + 1 }) continue
            wildflower(left + ux * k, uy * k, 1.6f * k, if (spec.night) wild[r.nextInt(wild.size)].copy(alpha = 0.7f) else wild[r.nextInt(wild.size)])
            placed++
        }
        // plantas
        slots.forEach { s ->
            val item = s.item
            if (item is SceneItem.Tree) PlantPainter.draw(this, item.look, Offset(left + s.x * k, s.y * k), Size(s.w * k, s.h * k))
        }
        // borboletas de dia, vaga-lumes à noite
        val critters = when (spec.care) { 3 -> 3; 2 -> 1; else -> 0 }
        repeat(critters) {
            val x = left + (6 + r.nextInt(maxOf(1, widthUnits - 12))) * k
            val y = (GardenScene.LAWN_TOP - 6 + r.nextInt(maxOf(1, heightUnits - GardenScene.LAWN_TOP - 10))) * k
            if (spec.night) {
                drawCircle(Brush.radialGradient(listOf(c(0xF6E58A), Color.Transparent), Offset(x, y), 3 * k), 3 * k, Offset(x, y))
            } else butterfly(x, y, k, wild[1 + r.nextInt(wild.size - 1)])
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
