package app.meraki.ui.focus.care

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import app.meraki.core.model.CareAct
import app.meraki.core.model.CareStep
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cenas de cuidado vetoriais (D-046). Duas linguagens sobre a mesma grade: **Orgânico** (traço fino,
 * névoa e creme, tudo macio) e **Jardim ilustrado** (guache tropical: tinta de ameixa nos contornos,
 * laranja e esmeralda). O que passa por cima da planta são só objetos e partículas simbólicos.
 */
internal class VPal(
    val skyTop: Color, val skyBottom: Color, val hillFar: Color, val hillNear: Color, val lawn: Color, val lawnDark: Color, val blade: Color,
    val sun: Color, val sunCore: Color, val glow: Color,
    val can: Color, val canDark: Color, val canLight: Color, val metal: Color, val metalDark: Color, val wood: Color, val handle: Color,
    val water: Color, val waterLight: Color, val soil: Color, val soilDark: Color, val soilLight: Color,
    val petal: Color, val petalDark: Color, val leafDry: Color, val sparkle: Color, val wind: Color,
    val ink: Color?, val inkWidth: Float, val moon: Color,
)

internal object VPals {
    private fun c(hex: Long) = Color(0xFF000000 or hex)

    val organicDay = VPal(
        skyTop = c(0xFBF3DC), skyBottom = c(0xDDEBD8), hillFar = c(0xC5DBB4), hillNear = c(0xA9CB93), lawn = c(0x8FBB78), lawnDark = c(0x74A262), blade = c(0xA6CF8A),
        sun = c(0xF7D96A), sunCore = c(0xFFEFA8), glow = c(0xFFF2B8),
        can = c(0x86BBA8), canDark = c(0x568F7C), canLight = c(0xCBE7DC), metal = c(0xCFC8B8), metalDark = c(0x8F887A), wood = c(0xB48B63), handle = c(0xE08A4F),
        water = c(0x7DBFE0), waterLight = c(0xE2F5FC), soil = c(0x7C5A3A), soilDark = c(0x5B3F29), soilLight = c(0x9C7650),
        petal = c(0xF8D9DD), petalDark = c(0xE9A9B4), leafDry = c(0xD0B452), sparkle = c(0xFFFFFF), wind = c(0xFFFFFF),
        ink = null, inkWidth = 0f, moon = c(0xF3F0DC),
    )
    val organicNight = VPal(
        skyTop = c(0x1D2A33), skyBottom = c(0x2F4A47), hillFar = c(0x2C4A44), hillNear = c(0x264038), lawn = c(0x2F5240), lawnDark = c(0x224031), blade = c(0x3D6A52),
        sun = c(0xEDE8CF), sunCore = c(0xFFFCEB), glow = c(0xCFE0F0),
        can = c(0x6FA391), canDark = c(0x45786A), canLight = c(0xB4D8CB), metal = c(0xB8B2A4), metalDark = c(0x7C766A), wood = c(0x9C7752), handle = c(0xD9854C),
        water = c(0x7DBFE0), waterLight = c(0xD2ECF8), soil = c(0x5F4630), soilDark = c(0x44301F), soilLight = c(0x7C5C3E),
        petal = c(0xDCC6CE), petalDark = c(0xB88C9C), leafDry = c(0xB9A04C), sparkle = c(0xFFF6D0), wind = c(0xCFE0EA),
        ink = null, inkWidth = 0f, moon = c(0xF3F0DC),
    )
    val tropicalDay = VPal(
        skyTop = c(0xFFE3A6), skyBottom = c(0xFFB873), hillFar = c(0x4FB88A), hillNear = c(0x1F9E6B), lawn = c(0x2FB26F), lawnDark = c(0x178255), blade = c(0x6FE09A),
        sun = c(0xFF9F1C), sunCore = c(0xFFD35C), glow = c(0xFFD98A),
        can = c(0xE2603A), canDark = c(0xA83A22), canLight = c(0xFF9F73), metal = c(0xF5C04B), metalDark = c(0xC98A22), wood = c(0xC4703A), handle = c(0xFF3D7F),
        water = c(0x3FC1E8), waterLight = c(0xC4F2FF), soil = c(0x7A4A2C), soilDark = c(0x4F2D1A), soilLight = c(0xA66A3E),
        petal = c(0xFF4F8B), petalDark = c(0xC21E62), leafDry = c(0xE8A91B), sparkle = c(0xFFFBD6), wind = c(0xFFF2D2),
        ink = c(0x4A1F3D), inkWidth = 1.35f, moon = c(0xFFF3C9),
    )
    val tropicalNight = VPal(
        skyTop = c(0x2B1744), skyBottom = c(0x7A3F5A), hillFar = c(0x2C5B5A), hillNear = c(0x1E4A46), lawn = c(0x1F6B50), lawnDark = c(0x14503D), blade = c(0x3FA878),
        sun = c(0xFFE8A8), sunCore = c(0xFFF8E0), glow = c(0xFFC9A0),
        can = c(0xD2563A), canDark = c(0x973220), canLight = c(0xF28A68), metal = c(0xE8B445), metalDark = c(0xB77E1E), wood = c(0xAE623A), handle = c(0xFF3D7F),
        water = c(0x3FC1E8), waterLight = c(0xB4EAFA), soil = c(0x5E3A24), soilDark = c(0x3E2416), soilLight = c(0x84552F),
        petal = c(0xFF5C94), petalDark = c(0xB82260), leafDry = c(0xD89A1A), sparkle = c(0xFFF6D0), wind = c(0xFFE7C4),
        ink = c(0x1E0F2C), inkWidth = 1.35f, moon = c(0xFFF3C9),
    )
}

internal object CareVector {
    private const val TAU = (2 * PI).toFloat()

    // ---------- cenário (estático) ----------

    fun backdrop(d: DrawScope, p: VPal, night: Boolean, tropical: Boolean) = with(d) {
        val k = size.width / CareGrid.W
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            drawRect(Brush.verticalGradient(listOf(p.skyTop, p.skyBottom), 0f, 118f), size = Size(CareGrid.W, CareGrid.H))
            if (night) {
                for (i in 0 until 16) {
                    val x = (i * 47 + 13) % 150 + 5f; val y = (i * 29 + 7) % 70 + 6f
                    drawCircle(p.sparkle.copy(alpha = 0.35f + (i % 4) * 0.1f), 0.5f + (i % 3) * 0.35f, Offset(x, y))
                }
            }
            // morros ao fundo
            val far = Path().apply {
                moveTo(0f, 96f); cubicTo(26f, 70f, 52f, 76f, 78f, 90f); cubicTo(104f, 104f, 130f, 76f, 160f, 84f); lineTo(160f, 150f); lineTo(0f, 150f); close()
            }
            drawPath(far, p.hillFar)
            val near = Path().apply {
                moveTo(0f, 112f); cubicTo(30f, 98f, 62f, 104f, 90f, 112f); cubicTo(120f, 120f, 142f, 102f, 160f, 106f); lineTo(160f, 150f); lineTo(0f, 150f); close()
            }
            drawPath(near, p.hillNear)
            if (tropical) {
                // palmeiras ao longe
                for ((x, h) in listOf(18f to 28f, 142f to 34f)) {
                    val trunk = Path().apply { moveTo(x, 112f); quadraticTo(x + 3f, 112f - h * 0.6f, x + 1f, 112f - h); lineTo(x + 2.6f, 112f - h); quadraticTo(x + 5.6f, 112f - h * 0.6f, x + 3.6f, 112f); close() }
                    drawPath(trunk, p.ink?.copy(alpha = 0.8f) ?: p.hillNear)
                    for (a in listOf(-150f, -110f, -70f, -30f)) {
                        rotate(a, Offset(x + 1.8f, 112f - h)) {
                            val leaf = Path().apply { moveTo(x + 1.8f, 112f - h); quadraticTo(x + 8f, 112f - h - 5f, x + 15f, 112f - h + 3f); quadraticTo(x + 8f, 112f - h - 1f, x + 1.8f, 112f - h); close() }
                            drawPath(leaf, p.ink?.copy(alpha = 0.8f) ?: p.hillNear)
                        }
                    }
                }
            }
            // gramado e terra
            val lawn = Path().apply { moveTo(0f, 126f); cubicTo(40f, 118f, 120f, 118f, 160f, 126f); lineTo(160f, 150f); lineTo(0f, 150f); close() }
            drawPath(lawn, p.lawn)
            if (p.ink != null) drawPath(lawn, p.ink.copy(alpha = 0.55f), style = Stroke(p.inkWidth * 0.8f))
            drawPath(Path().apply { moveTo(0f, 140f); cubicTo(50f, 134f, 110f, 134f, 160f, 140f); lineTo(160f, 150f); lineTo(0f, 150f); close() }, p.lawnDark.copy(alpha = 0.6f))
            for (i in 0 until 26) {
                val x = (i * 61 + 11) % 156 + 2f; val y = 130f + (i * 17) % 18
                if (abs(x - CareGrid.CX) < 38f && y < 140f) continue
                val lean = ((i % 3) - 1) * 1.6f
                drawLine(p.blade, Offset(x, y), Offset(x + lean, y - 4.2f - (i % 3)), strokeWidth = 0.9f, cap = StrokeCap.Round)
            }
            // montinho de terra onde a planta está
            drawOval(p.soil, Offset(CareGrid.CX - 30f, CareGrid.GROUND - 2.5f), Size(60f, 12f))
            drawOval(p.soilLight.copy(alpha = 0.55f), Offset(CareGrid.CX - 22f, CareGrid.GROUND - 1.5f), Size(30f, 4f))
            if (p.ink != null) drawOval(p.ink.copy(alpha = 0.6f), Offset(CareGrid.CX - 30f, CareGrid.GROUND - 2.5f), Size(60f, 12f), style = Stroke(p.inkWidth * 0.8f))
        }
    }

    /** Terra de uma atividade sem planta: um canteiro vazio com uma estaca. */
    fun emptyBed(d: DrawScope, p: VPal) = with(d) {
        val k = size.width / CareGrid.W
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            drawOval(p.soilDark.copy(alpha = 0.6f), Offset(CareGrid.CX - 22f, CareGrid.GROUND - 1f), Size(44f, 9f))
            drawLine(p.wood, Offset(CareGrid.CX + 16f, CareGrid.GROUND + 1f), Offset(CareGrid.CX + 16f, CareGrid.GROUND - 22f), 2.2f, StrokeCap.Round)
            val tag = Path().apply { moveTo(CareGrid.CX + 12f, CareGrid.GROUND - 22f); lineTo(CareGrid.CX + 28f, CareGrid.GROUND - 22f); lineTo(CareGrid.CX + 28f, CareGrid.GROUND - 14f); lineTo(CareGrid.CX + 12f, CareGrid.GROUND - 14f); close() }
            drawPath(tag, p.canLight); if (p.ink != null) drawPath(tag, p.ink, style = Stroke(p.inkWidth))
            drawLine(p.canDark, Offset(CareGrid.CX + 15f, CareGrid.GROUND - 18f), Offset(CareGrid.CX + 25f, CareGrid.GROUND - 18f), 1f, StrokeCap.Round)
        }
    }

    // ---------- primeiro plano (animado) ----------

    /** [timeMs] gira os movimentos contínuos; [step] diz o ato e o ponto dele; [moving] false = quadro parado. */
    fun overlay(d: DrawScope, p: VPal, step: CareStep, crown: Crown, timeMs: Long, night: Boolean, tropical: Boolean, hasPlant: Boolean, moving: Boolean) = with(d) {
        val k = size.width / CareGrid.W
        val time = if (moving) timeMs.toFloat() else 0f
        val env = if (moving) envelope(step.fraction) else 1f
        val t = if (moving) step.fraction else 0.55f
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            when (step.act) {
                CareAct.Light -> light(p, crown, time, env, night, strong = true)
                CareAct.Rest -> light(p, crown, time, 1f, night, strong = false)
                CareAct.Water -> water(p, crown, time, t, env, tropical)
                CareAct.Soil -> soil(p, crown, time, t, env)
                CareAct.Leaves -> leaves(p, crown, time, t, env)
                CareAct.Breeze -> breeze(p, crown, time, t, env, tropical)
            }
            if (!hasPlant) Unit
        }
    }

    // luz ---------------------------------------------------------------------------------------
    private fun DrawScope.light(p: VPal, crown: Crown, time: Float, env: Float, night: Boolean, strong: Boolean) {
        val sx = 28f; val sy = 30f
        val pulse = 0.85f + 0.15f * sin(time * 0.0017f)
        val a = (if (strong) env else 1f) * (if (strong) 1f else 0.6f)
        // halo
        drawCircle(Brush.radialGradient(listOf(p.glow.copy(alpha = 0.75f * a * pulse), p.glow.copy(alpha = 0f)), Offset(sx, sy), 34f), 34f, Offset(sx, sy))
        // raios
        if (strong && !night) {
            val rot = time * 0.00035f * 57.3f
            for (i in 0 until 12) {
                rotate(rot + i * 30f, Offset(sx, sy)) {
                    val len = if (i % 2 == 0) 9f else 6.2f
                    if (p.ink != null) drawLine(p.ink, Offset(sx, sy - 14f), Offset(sx, sy - 14f - len), 3.4f * 1f, StrokeCap.Round, alpha = a)
                    drawLine(p.sun, Offset(sx, sy - 14f), Offset(sx, sy - 14f - len), if (p.ink != null) 2.1f else 1.5f, StrokeCap.Round, alpha = a * 0.95f)
                }
            }
        }
        // disco (sol ou lua)
        val disc = if (night) p.moon else p.sun
        drawCircle(disc.copy(alpha = a), 11f, Offset(sx, sy))
        drawCircle(p.sunCore.copy(alpha = a * 0.9f), 7f, Offset(sx - 1.2f, sy - 1.2f))
        if (night) drawCircle(p.skyBottom.copy(alpha = 0.55f * a), 8.5f, Offset(sx + 5.5f, sy - 3f))
        if (p.ink != null) drawCircle(p.ink.copy(alpha = a), 11f, Offset(sx, sy), style = Stroke(p.inkWidth))
        // feixe de luz até a copa
        if (strong) {
            val tx = CareGrid.CX; val ty = crown.mid
            val beam = Path().apply {
                moveTo(sx + 6f, sy + 6f); lineTo(sx + 16f, sy - 2f)
                lineTo(tx + crown.half * 0.8f + 6f, ty - 4f); lineTo(tx - crown.half * 0.5f - 4f, ty + 10f + crown.height * 0.25f); close()
            }
            drawPath(beam, Brush.linearGradient(listOf(p.glow.copy(alpha = 0.85f * env * pulse), p.glow.copy(alpha = 0.12f)), Offset(sx, sy), Offset(tx, ty)))
            // poeira dourada dentro do feixe
            for (i in 0 until 9) {
                val u = frac(time * 0.00006f * (0.7f + (i % 3) * 0.25f) + i / 9f)
                val bx = sx + 10f + (tx - sx - 10f) * u + sin(time * 0.0011f + i * 2.3f) * 4f
                val by = sy + 4f + (ty - sy - 4f) * u + cos(time * 0.0009f + i * 1.7f) * 3f
                sparkle(bx, by, 1.4f + (i % 3) * 0.5f, p.sparkle.copy(alpha = sin(u * PI.toFloat()) * 0.9f * env))
            }
        } else {
            for (i in 0 until 5) {
                val u = frac(time * 0.00004f + i * 0.2f)
                sparkle(40f + i * 20f + sin(time * 0.0008f + i) * 5f, 112f - u * 60f, 1.2f, p.sparkle.copy(alpha = sin(u * PI.toFloat()) * 0.7f))
            }
        }
    }

    // água --------------------------------------------------------------------------------------
    private fun DrawScope.water(p: VPal, crown: Crown, time: Float, t: Float, env: Float, tropical: Boolean) {
        val tilt = smooth((t - 0.1f) / 0.15f) * (1f - smooth((t - 0.82f) / 0.12f))
        val targetX = CareGrid.CX + 10f + crown.half * 0.5f + 12f
        val targetY = (crown.top - 14f).coerceIn(30f, 100f)
        val enter = smooth(t / 0.14f) * (1f - smooth((t - 0.88f) / 0.12f))
        val cx = targetX + (1f - enter) * 70f
        val cy = targetY - (1f - enter) * 18f
        val angle = -28f * tilt
        // ponta do bico, no mundo
        val ang = angle * PI.toFloat() / 180f
        val lx = -23f; val ly = -9f
        val tipX = cx + lx * cos(ang) - ly * sin(ang); val tipY = cy + lx * sin(ang) + ly * cos(ang)
        // chão molhado
        val wet = smooth((t - 0.2f) / 0.5f) * (1f - smooth((t - 0.9f) / 0.1f)) * 0.55f
        drawOval(p.soilDark.copy(alpha = wet), Offset(CareGrid.CX - 28f, CareGrid.GROUND - 1.5f), Size(56f, 9f))
        // gotas
        if (tilt > 0.5f) {
            for (i in 0 until 7) {
                val u = frac(time * 0.0011f + i / 7f)
                val fall = CareGrid.GROUND - 2f - tipY
                val y = tipY + fall * u * u * 0.6f + fall * u * 0.4f
                val x = tipX - 2f * u + (((i * 37) % 7) - 3f) * 0.9f * u
                val alpha = tilt * (if (u > 0.9f) (1f - u) * 10f else 1f)
                drop(x, y, 1.5f, p, alpha)
                if (u > 0.93f) ripple(x, CareGrid.GROUND - 1f, (u - 0.93f) * 90f, p.waterLight.copy(alpha = 0.7f))
            }
        }
        // regador
        withTransform({ translate(cx, cy); rotate(angle, Offset.Zero) }) {
            can(p, tropical)
        }
    }

    private fun DrawScope.can(p: VPal, tropical: Boolean) {
        val ink = p.ink; val w = p.inkWidth
        // alça
        if (ink != null) drawArc(ink, -90f, 180f, false, Offset(5f, -13f), Size(14f, 17f), style = Stroke(3.6f + w, cap = StrokeCap.Round))
        drawArc(p.canDark, -90f, 180f, false, Offset(5f, -13f), Size(14f, 17f), style = Stroke(2.6f, cap = StrokeCap.Round))
        // bico
        if (ink != null) drawLine(ink, Offset(-9f, 3f), Offset(-20f, -8f), 5f + w, StrokeCap.Round)
        drawLine(p.canDark, Offset(-9f, 3f), Offset(-20f, -8f), 4f, StrokeCap.Round)
        drawLine(p.can, Offset(-9.6f, 2.4f), Offset(-19.6f, -7.6f), 2f, StrokeCap.Round)
        // chuveiro do bico
        val rose = Path().apply { moveTo(-24.5f, -9.5f); lineTo(-19f, -14.5f); lineTo(-16.2f, -6.4f); close() }
        drawPath(rose, p.metal); if (ink != null) drawPath(rose, ink, style = Stroke(w))
        // corpo
        val body = Path().apply {
            moveTo(-10f, -6f); lineTo(10f, -6f); quadraticTo(12f, 2f, 11f, 8f); quadraticTo(0f, 10.4f, -11f, 8f); quadraticTo(-12f, 2f, -10f, -6f); close()
        }
        drawPath(body, Brush.horizontalGradient(listOf(p.canLight, p.can, p.canDark), -11f, 11f))
        if (ink != null) drawPath(body, ink, style = Stroke(w))
        drawLine(Color.White.copy(alpha = 0.4f), Offset(-6.5f, -3f), Offset(-6.8f, 5f), 1.5f, StrokeCap.Round)
        // faixa e abertura
        drawLine(p.metal, Offset(-10.6f, -1f), Offset(10.8f, -1f), 1.5f)
        drawOval(p.canDark, Offset(-9f, -8.4f), Size(18f, 4.8f)); if (ink != null) drawOval(ink, Offset(-9f, -8.4f), Size(18f, 4.8f), style = Stroke(w))
        if (tropical) {
            // flor de hibisco estampada no corpo
            for (i in 0 until 5) rotate(i * 72f, Offset(0f, 3.4f)) { drawOval(p.petal, Offset(-1.6f, 0.2f), Size(3.2f, 3.4f)) }
            drawCircle(p.metal, 0.9f, Offset(0f, 3.4f))
        }
    }

    private fun DrawScope.drop(x: Float, y: Float, r: Float, p: VPal, alpha: Float) {
        val path = Path().apply { moveTo(x, y - r * 1.9f); quadraticTo(x + r * 1.5f, y, x, y + r); quadraticTo(x - r * 1.5f, y, x, y - r * 1.9f); close() }
        drawPath(path, p.water.copy(alpha = alpha.coerceIn(0f, 1f)))
        drawCircle(p.waterLight.copy(alpha = 0.8f * alpha.coerceIn(0f, 1f)), r * 0.35f, Offset(x - r * 0.4f, y - r * 0.1f))
    }

    private fun DrawScope.ripple(x: Float, y: Float, spread: Float, color: Color) {
        val s = 1.5f + spread * 0.12f
        drawOval(color.copy(alpha = (color.alpha * (1f - spread / 6.5f)).coerceIn(0f, 1f)), Offset(x - s * 1.8f, y - s * 0.5f), Size(s * 3.6f, s), style = Stroke(0.6f))
    }

    // terra -------------------------------------------------------------------------------------
    private fun DrawScope.soil(p: VPal, crown: Crown, time: Float, t: Float, env: Float) {
        val baseX = CareGrid.CX - 15f - crown.half.coerceAtMost(14f) * 0.5f
        val dig = (sin(time * 0.0055f) * 0.5f + 0.5f)
        val enter = smooth(t / 0.14f) * (1f - smooth((t - 0.88f) / 0.12f))
        val handX = baseX - 18f - (1f - enter) * 40f
        val handY = CareGrid.GROUND - 28f - (1f - enter) * 14f + dig * 7f
        // terra revolvida
        drawOval(p.soilLight.copy(alpha = 0.5f * enter), Offset(CareGrid.CX - 25f, CareGrid.GROUND - 2f), Size(50f, 8f))
        for (i in 0 until 9) {
            val gx = CareGrid.CX - 21f + (i * 53 % 42); val gy = CareGrid.GROUND + 0.5f + (i * 29 % 4)
            drawOval(if (i % 2 == 0) p.soilDark else p.soilLight, Offset(gx, gy), Size(3.2f, 2f), alpha = enter)
        }
        // torrões que saltam
        for (i in 0 until 8) {
            val u = frac(time * 0.0016f + i * 0.127f)
            val x = baseX + 4f + ((i % 4) - 1.5f) * 6f * u
            val y = CareGrid.GROUND - 1f - sin(u * PI.toFloat()) * (9f + (i % 3) * 3f)
            drawCircle((if (i % 2 == 0) p.soil else p.soilDark).copy(alpha = enter * (1f - u * 0.6f)), 1.1f + (i % 3) * 0.35f, Offset(x, y))
        }
        // pazinha
        withTransform({ translate(handX + 12f, handY); rotate(32f, Offset.Zero) }) { trowel(p, enter) }
    }

    private fun DrawScope.trowel(p: VPal, alpha: Float) {
        val ink = p.ink; val w = p.inkWidth
        val grip = androidx.compose.ui.geometry.RoundRect(-2.4f, -2f, 2.4f, 12f, androidx.compose.ui.geometry.CornerRadius(2.4f, 2.4f))
        val gp = Path().apply { addRoundRect(grip) }
        drawPath(gp, p.handle.copy(alpha = alpha)); if (ink != null) drawPath(gp, ink.copy(alpha = alpha), style = Stroke(w))
        drawRect(p.metalDark.copy(alpha = alpha), Offset(-1.4f, 12f), Size(2.8f, 5f))
        val blade = Path().apply { moveTo(-5f, 17f); quadraticTo(-6f, 25f, 0f, 35f); quadraticTo(6f, 25f, 5f, 17f); quadraticTo(0f, 15.2f, -5f, 17f); close() }
        drawPath(blade, Brush.horizontalGradient(listOf(p.metal, p.metalDark), -5f, 5f), alpha = alpha)
        if (ink != null) drawPath(blade, ink.copy(alpha = alpha), style = Stroke(w))
        drawLine(Color.White.copy(alpha = 0.45f * alpha), Offset(-2.2f, 19f), Offset(-1.6f, 28f), 1f, StrokeCap.Round)
    }

    // folhas ------------------------------------------------------------------------------------
    private fun DrawScope.leaves(p: VPal, crown: Crown, time: Float, t: Float, env: Float) {
        val px = (CareGrid.CX - crown.half - 8f).coerceAtLeast(26f)
        val py = (crown.top + crown.height * 0.38f).coerceAtLeast(44f)
        val enter = smooth(t / 0.14f) * (1f - smooth((t - 0.88f) / 0.12f))
        val snip = abs(sin(time * 0.0065f))
        withTransform({ translate(px - (1f - enter) * 40f, py - (1f - enter) * 10f); rotate(52f, Offset.Zero) }) { shears(p, snip, enter) }
        // folhinha seca que cai
        val u = frac(time * 0.00032f)
        val lx = px + 12f + sin(u * 9f) * 6f; val ly = py + 6f + u * (CareGrid.GROUND - py - 8f)
        withTransform({ translate(lx, ly); rotate(u * 280f, Offset.Zero) }) {
            val leaf = Path().apply { moveTo(0f, -3.2f); quadraticTo(2.6f, 0f, 0f, 3.2f); quadraticTo(-2.6f, 0f, 0f, -3.2f); close() }
            drawPath(leaf, p.leafDry.copy(alpha = enter * (1f - smooth((u - 0.8f) / 0.2f)))); if (p.ink != null) drawPath(leaf, p.ink.copy(alpha = enter * 0.8f * (1f - smooth((u - 0.8f) / 0.2f))), style = Stroke(p.inkWidth * 0.6f))
        }
        // brilho de folhas limpas
        for (i in 0 until 5) {
            val ph = frac(time * 0.00045f + i * 0.2f)
            val a = sin(ph * PI.toFloat()) * enter
            sparkle(CareGrid.CX + (((i * 41) % 9) - 4f) * (crown.half / 5f + 0.5f), crown.top + 4f + ((i * 23) % 10) * crown.height / 14f, 2.2f + (i % 2), p.sparkle.copy(alpha = a))
        }
    }

    private fun DrawScope.shears(p: VPal, open: Float, alpha: Float) {
        val ink = p.ink; val w = p.inkWidth
        for (side in listOf(-1f, 1f)) {
            rotate(side * (4f + open * 15f), Offset.Zero) {
                val blade = Path().apply { moveTo(0f, 0f); lineTo(side * -1.2f, -15f); lineTo(side * 0.4f, -25f); lineTo(side * 2.6f, -14f); close() }
                drawPath(blade, Brush.verticalGradient(listOf(p.metal, p.metalDark), -25f, 0f), alpha = alpha)
                if (ink != null) drawPath(blade, ink.copy(alpha = alpha), style = Stroke(w))
                drawLine(p.metalDark.copy(alpha = alpha), Offset(0f, 0f), Offset(side * -4f, 13f), 2.2f, StrokeCap.Round)
                drawCircle(p.handle.copy(alpha = alpha), 4.2f, Offset(side * -6.5f, 16.5f), style = Stroke(2.4f))
                if (ink != null) drawCircle(ink.copy(alpha = alpha), 5.5f, Offset(side * -6.5f, 16.5f), style = Stroke(w * 0.7f))
            }
        }
        drawCircle(p.metalDark.copy(alpha = alpha), 1.5f, Offset.Zero)
    }

    // brisa -------------------------------------------------------------------------------------
    private fun DrawScope.breeze(p: VPal, crown: Crown, time: Float, t: Float, env: Float, tropical: Boolean) {
        for (i in 0 until 4) {
            val u = frac(time * 0.00018f + i * 0.26f)
            val x = -40f + 240f * u
            val y = 30f + i * 18f + sin(u * 6f + i) * 4f
            val path = Path().apply { moveTo(x, y); cubicTo(x + 10f, y - 4f, x + 20f, y + 4f, x + 30f, y); cubicTo(x + 34f, y - 2f, x + 38f, y - 3f, x + 40f, y - 1f) }
            drawPath(path, p.wind.copy(alpha = 0.5f * env * sin(u * PI.toFloat())), style = Stroke(1.1f, cap = StrokeCap.Round))
        }
        // pétalas/folhas levadas pelo vento
        for (i in 0 until 6) {
            val u = frac(time * 0.00014f + i * 0.17f)
            val x = -10f + 190f * u; val y = 36f + (i * 19) % 70 + sin(u * 8f + i * 1.3f) * 9f
            petal(x, y, 90f * u * (i % 2 * 2 - 1) + i * 40f, p, env * sin(u * PI.toFloat()))
        }
        if (tropical) hummingbird(p, time, env) else butterfly(p, time, env)
    }

    private fun DrawScope.petal(x: Float, y: Float, rot: Float, p: VPal, alpha: Float) {
        withTransform({ translate(x, y); rotate(rot, Offset.Zero) }) {
            val path = Path().apply { moveTo(0f, -3.4f); cubicTo(3.6f, -2f, 3.2f, 2.6f, 0f, 3.4f); cubicTo(-3.2f, 2.6f, -3.6f, -2f, 0f, -3.4f); close() }
            drawPath(path, Brush.verticalGradient(listOf(p.petal, p.petalDark), -3.4f, 3.4f), alpha = alpha.coerceIn(0f, 1f))
            if (p.ink != null) drawPath(path, p.ink.copy(alpha = alpha.coerceIn(0f, 1f)), style = Stroke(p.inkWidth * 0.6f))
        }
    }

    private fun DrawScope.butterfly(p: VPal, time: Float, env: Float) {
        val u = frac(time * 0.00011f)
        val x = -14f + 188f * u; val y = 56f + sin(u * 11f) * 12f + sin(time * 0.003f) * 2f
        val flap = abs(cos(time * 0.016f)) * 0.8f + 0.2f
        withTransform({ translate(x, y); rotate(-8f + sin(u * 11f) * 14f, Offset.Zero) }) {
            val a = env * sin(u * PI.toFloat()).coerceAtLeast(0f)
            for (side in listOf(-1f, 1f)) {
                withTransform({ scale(flap, 1f, Offset.Zero) }) {
                    val upper = Path().apply { moveTo(0f, 0f); cubicTo(side * 3f, -7f, side * 9f, -8f, side * 8f, -2f); cubicTo(side * 7f, 1f, side * 3f, 1f, 0f, 0f); close() }
                    val lower = Path().apply { moveTo(0f, 0.5f); cubicTo(side * 5f, 1f, side * 7f, 5.5f, side * 4f, 6f); cubicTo(side * 1.5f, 6f, 0f, 3f, 0f, 0.5f); close() }
                    drawPath(upper, p.sun.copy(alpha = a)); drawPath(lower, p.petal.copy(alpha = a))
                    drawPath(upper, p.canDark.copy(alpha = a * 0.7f), style = Stroke(0.5f))
                }
            }
            drawLine(p.soilDark.copy(alpha = a), Offset(0f, -3f), Offset(0f, 5f), 1.2f, StrokeCap.Round)
        }
    }

    private fun DrawScope.hummingbird(p: VPal, time: Float, env: Float) {
        val u = frac(time * 0.00009f)
        val x = -16f + 190f * u + sin(time * 0.004f) * 2f; val y = 52f + sin(u * 9f) * 14f + sin(time * 0.012f) * 1.2f
        val a = env * sin(u * PI.toFloat()).coerceAtLeast(0f)
        if (a <= 0.01f) return
        val ink = p.ink
        withTransform({ translate(x, y); rotate(-10f, Offset.Zero) }) {
            val teal = Color(0xFF1FB59A); val dark = Color(0xFF0E7C73)
            // cauda
            val tail = Path().apply { moveTo(-5f, 1f); lineTo(-14f, 6f); lineTo(-12f, 1f); lineTo(-14f, -3f); close() }
            drawPath(tail, dark.copy(alpha = a)); ink?.let { drawPath(tail, it.copy(alpha = a), style = Stroke(p.inkWidth * 0.8f)) }
            // asas (batem)
            val flap = sin(time * 0.045f)
            for (s in listOf(-1f, 1f)) rotate(-40f + s * 38f * flap, Offset(-1f, -2f)) {
                val wing = Path().apply { moveTo(-1f, -2f); cubicTo(-3f, -12f, 5f, -15f, 7f, -10f); cubicTo(5f, -6f, 2f, -3f, -1f, -2f); close() }
                drawPath(wing, p.petal.copy(alpha = a * 0.85f)); ink?.let { drawPath(wing, it.copy(alpha = a * 0.8f), style = Stroke(p.inkWidth * 0.7f)) }
            }
            // corpo e cabeça
            val body = Path().apply { moveTo(-6f, 1f); cubicTo(-6f, -5f, 3f, -6f, 6f, -3f); cubicTo(8f, 0f, 2f, 5f, -6f, 1f); close() }
            drawPath(body, teal.copy(alpha = a)); ink?.let { drawPath(body, it.copy(alpha = a), style = Stroke(p.inkWidth * 0.9f)) }
            drawOval(Color(0xFFFFE9B0).copy(alpha = a), Offset(-2f, -0.5f), Size(7f, 3.4f))
            drawCircle(dark.copy(alpha = a), 3.3f, Offset(7.4f, -3.4f)); ink?.let { drawCircle(it.copy(alpha = a), 3.3f, Offset(7.4f, -3.4f), style = Stroke(p.inkWidth * 0.8f)) }
            drawCircle(Color.White.copy(alpha = a), 0.8f, Offset(8.4f, -4.2f)); drawCircle((ink ?: Color.Black).copy(alpha = a), 0.45f, Offset(8.6f, -4.2f))
            drawLine((ink ?: p.soilDark).copy(alpha = a), Offset(10.4f, -3.2f), Offset(19f, -1.2f), 0.9f, StrokeCap.Round)
        }
    }

    // brilho ------------------------------------------------------------------------------------
    internal fun DrawScope.sparkle(x: Float, y: Float, r: Float, color: Color) {
        if (color.alpha <= 0.01f) return
        val path = Path().apply {
            moveTo(x, y - r); quadraticTo(x + r * 0.18f, y - r * 0.18f, x + r, y); quadraticTo(x + r * 0.18f, y + r * 0.18f, x, y + r)
            quadraticTo(x - r * 0.18f, y + r * 0.18f, x - r, y); quadraticTo(x - r * 0.18f, y - r * 0.18f, x, y - r); close()
        }
        drawPath(path, color)
    }
}
