package app.meraki.designsystem

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
 * Cenas do estilo orgânico, em vetor: o jardim das áreas, a faixa do Hoje
 * e o vaso dos estados vazios. Usam as mesmas medidas (em unidades) das cenas de pixels,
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
            crescent(this, m, 5 * k, c(0xF6EDC6))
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

    /** Lua crescente recortada de verdade: o que está atrás (céu, halo, nuvem) aparece inteiro. */
    fun crescent(scope: DrawScope, at: Offset, rad: Float, color: Color) = with(scope) {
        val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, rad)) }
        val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(at.x + rad * 0.5f, at.y - rad * 0.3f), rad * 0.86f)) }
        drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, full, bite), color)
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
     * O enquadramento do mesmo jardim em cenas diferentes (Jardim, faixa do Hoje, Foco), em unidades.
     * [hour] tinge o céu; [sun] põe sol ou lua no céu alto; [critters] falso deixa os bichos para quem anima.
     */
    class Yard(
        val wallTop: Float = 12f, val wallBase: Float = GardenScene.LAWN_TOP - 6f, val path: Float? = null,
        val hour: Int? = null, val sun: Boolean = false, val corners: Float = 1f, val critters: Boolean = true,
    ) {
        val tall get() = wallTop > 16f
        val lawnTop get() = (wallBase + 6f).toInt()
    }

    /**
     * O jardim das áreas, como um jardim de verdade, cercado: muro de reboco com pilares e
     * buganvília, copas de árvores aparecendo por cima, canteiro de flores ao pé do muro,
     * gramado aparado, caminho de pedras e um canteiro de terra sob cada planta. A luz vem do alto
     * à esquerda. [k] é o tamanho de uma unidade da cena (em px); [left] o recuo horizontal.
     */
    fun garden(scope: DrawScope, widthUnits: Int, heightUnits: Int, k: Float, left: Float, spec: GardenSpec, slots: List<SceneSlot>, yard: Yard = Yard()) = with(scope) {
        val r = Random(spec.seed)
        val w = size.width
        val h = heightUnits * k
        val night = spec.night
        val grey = spec.care == 0 && !night
        val wallTop = yard.wallTop * k
        val wallBase = yard.wallBase * k
        val dawn = yard.hour in 5..7
        val dusk = yard.hour in 17..19

        // --- céu ---
        val gold = spec.illustrated && !night && !grey
        val skyTop = when { night -> c(0x1A2638); grey -> c(0xC6CBC7); dawn -> c(0xF3B7A8); dusk -> c(0xE98F84); gold -> if (yard.tall) c(0x86C5DA) else c(0x9CCBD2); else -> c(0xB9D9E4) }
        val skyBottom = when { night -> c(0x36485E); grey -> c(0xE2E0D8); dawn -> c(0xFFE6C2); dusk -> c(0xFFD08A); gold -> c(0xFBE3A8); else -> c(0xF4EEDA) }
        drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom), 0f, wallTop), Offset.Zero, Size(w, wallTop + 2 * k))
        if (night) {
            repeat((w / (8 * k)).toInt()) { drawCircle(c(0xFFF7D0).copy(alpha = 0.35f + r.nextFloat() * 0.6f), (0.2f + r.nextFloat() * 0.3f) * k, Offset(r.nextFloat() * w, r.nextFloat() * wallTop * 0.6f)) }
            val m = Offset(w - 18 * k, (if (yard.tall) 10f else 5.5f) * k)
            if (!yard.tall || yard.sun) {
            drawCircle(Brush.radialGradient(listOf(c(0xF6EDC6).copy(alpha = 0.35f), Color.Transparent), m, 14 * k), 14 * k, m)
            crescent(this, m, 3.4f * k, c(0xF6EDC6))
            }
        } else if (!grey) {
            val sun = Offset(w * 0.12f, -6 * k)
            drawCircle(Brush.radialGradient(listOf(c(0xFFF6D6).copy(alpha = 0.9f), Color.Transparent), sun, 40 * k), 40 * k, sun)
        }
        if (yard.tall) {
            if (yard.sun && !night && !grey) {
                val s = Offset(w - 22 * k, if (dawn || dusk) wallTop - 9 * k else 9.5f * k)
                drawCircle(Brush.radialGradient(listOf(c(0xFFF1C0).copy(alpha = 0.8f), Color.Transparent), s, 17 * k), 17 * k, s)
                drawCircle(Brush.radialGradient(listOf(c(0xFFF6D0), if (dusk) c(0xFFA85C) else c(0xFFD056)), Offset(s.x - 1.5f * k, s.y - 1.5f * k), 6.5f * k), 5f * k, s)
            }
            // nuvens de verão: um monte de bolhas com a barriga na sombra
            val cloud = if (night) c(0x8FA0BC).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.9f)
            val belly = if (night) c(0x6A7A98).copy(alpha = 0.18f) else lerp(skyBottom, c(0xE9B9A0), 0.35f).copy(alpha = 0.8f)
            listOf(Triple(if (yard.sun) 0.20f else 0.82f, 0.34f, 1f), Triple(0.55f, 0.18f, 0.7f)).forEach { (fx, fy, z) ->
                val cx = w * fx; val cy = wallTop * fy + 2 * k
                listOf(belly to 0.9f * k, cloud to 0f).forEach { (col, dy) ->
                    val p = Path()
                    listOf(Triple(-8f, 0.6f, 3f), Triple(-3.6f, -1.6f, 4.2f), Triple(2f, -2.4f, 5f), Triple(7f, -0.2f, 3.6f)).forEach { (dx, oy, rr) ->
                        p.addOval(androidx.compose.ui.geometry.Rect(Offset(cx + dx * k * z, cy + oy * k * z + dy), rr * k * z))
                    }
                    p.addRoundRect(androidx.compose.ui.geometry.RoundRect(cx - 11 * k * z, cy - 0.4f * k * z + dy, cx + 10.6f * k * z, cy + 3.6f * k * z + dy, CornerRadius(2f * k * z)))
                    drawPath(p, col)
                }
            }
        }

        // --- copas de árvores além do muro, apagadas pela distância ---
        val leafy = Foliage.tones(c(0xA9CC86), c(0x5F9152), c(0x2E5A39))
        val farTones = when { night -> leafy.toward(c(0x1E2C33), 0.6f); grey -> leafy.toward(skyBottom, 0.55f); else -> leafy.toward(skyBottom, 0.38f) }
        var tx = -5 * k
        while (tx < w + 6 * k) {
            val rad = (5.5f + r.nextFloat() * 3.5f) * k
            Foliage.cluster(this, r, tx, wallTop - rad * 0.25f + r.nextFloat() * 1.5f * k, rad, farTones, Foliage.Shape(1.5f * k, 0.75f * k, droop = 0.2f), 0.95f, 0f, squash = 0.8f)
            tx += rad * (1.15f + r.nextFloat() * 0.4f)
        }

        val centersX = slots.map { left + (it.x + it.w / 2f) * k }
        val pathX = yard.path?.let { left + it * k } ?: (0..20).map { w * (0.3f + it * 0.02f) }.maxByOrNull { x -> centersX.minOfOrNull { kotlin.math.abs(it - x) } ?: w }!!

        // --- muro de reboco ---
        val plaster = when { night -> c(0x6A6458); grey -> c(0xD9D4C9); gold -> c(0xFFD2A8); else -> c(0xEFE2CB) }
        val plasterShade = lerp(plaster, c(0x8A6E55), 0.32f)
        val cap = when { night -> c(0x5A4A40); else -> c(0xC58E6C) }
        drawRect(Brush.verticalGradient(listOf(plaster, lerp(plaster, plasterShade, 0.5f), plasterShade), wallTop, wallBase + 2 * k), Offset(0f, wallTop), Size(w, wallBase - wallTop + 2 * k))
        // manchas do reboco e tijolos aparecendo
        repeat(14) {
            val x = r.nextFloat() * w; val y = wallTop + r.nextFloat() * (wallBase - wallTop)
            val rr = (1.5f + r.nextFloat() * 2.5f) * k
            drawOval(Brush.radialGradient(listOf((if (r.nextBoolean()) Color.White else c(0x7A5A40)).copy(alpha = 0.07f), Color.Transparent), Offset(x, y), rr), Offset(x - rr, y - rr * 0.5f), Size(rr * 2, rr))
        }
        repeat(3) {
            val bx = r.nextFloat() * (w - 10 * k); val by = wallTop + (3f + r.nextFloat() * 6f) * k
            for (row in 0 until 3) for (col in 0 until 3 - row % 2) {
                if (r.nextFloat() < 0.25f) continue
                val x = bx + (col * 3.2f + (row % 2) * 1.6f) * k; val y = by + row * 1.5f * k
                drawRoundRect(c(0xB86E50).copy(alpha = if (night) 0.35f else 0.55f), Offset(x, y), Size(2.9f * k, 1.2f * k), CornerRadius(0.2f * k))
            }
        }
        // pilares
        val pillarXs = buildList { var x = w * 0.06f; while (x < w) { add(x); x += 46 * k } }
        pillarXs.forEach { px ->
            drawRect(Brush.horizontalGradient(listOf(lerp(plaster, Color.White, 0.15f), plaster, plasterShade), px - 2.6f * k, px + 2.6f * k), Offset(px - 2.6f * k, wallTop - 2.5f * k), Size(5.2f * k, wallBase - wallTop + 4.5f * k))
            drawRect(c(0x000000).copy(alpha = 0.10f), Offset(px + 2.6f * k, wallTop), Size(1.2f * k, wallBase - wallTop + 2 * k))
            drawRoundRect(cap, Offset(px - 3.3f * k, wallTop - 3.6f * k), Size(6.6f * k, 1.6f * k), CornerRadius(0.3f * k))
            drawRect(lerp(cap, Color.White, 0.25f), Offset(px - 3.3f * k, wallTop - 3.6f * k), Size(6.6f * k, 0.35f * k))
        }
        // capa do muro e a sombra que ela faz
        drawRect(cap, Offset(0f, wallTop - 1.2f * k), Size(w, 1.6f * k))
        drawRect(lerp(cap, Color.White, 0.25f), Offset(0f, wallTop - 1.2f * k), Size(w, 0.35f * k))
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), wallTop + 0.4f * k, wallTop + 2.4f * k), Offset(0f, wallTop + 0.4f * k), Size(w, 2f * k))

        // varal de luzinhas entre os pilares (acesas à noite)
        val bulbs = mutableListOf<Offset>()
        pillarXs.zipWithNext().forEach { (a, b) ->
            val y0 = wallTop - 3.4f * k
            val wire = Path().apply { moveTo(a, y0); quadraticTo((a + b) / 2, y0 + 6 * k, b, y0) }
            drawPath(wire, c(0x3A3430).copy(alpha = 0.6f), style = Stroke(0.22f * k))
            val n = ((b - a) / (5 * k)).toInt()
            for (i in 1 until n) {
                val t = i / n.toFloat()
                val x = (1 - t) * (1 - t) * a + 2 * (1 - t) * t * ((a + b) / 2) + t * t * b
                val y = (1 - t) * (1 - t) * y0 + 2 * (1 - t) * t * (y0 + 6 * k) + t * t * y0
                bulbs += Offset(x, y + 0.6f * k)
            }
        }
        bulbs.forEach { b ->
            if (night) drawCircle(Brush.radialGradient(listOf(c(0xFFE2A0).copy(alpha = 0.55f), Color.Transparent), b, 3.2f * k), 3.2f * k, b)
            drawCircle(if (night) c(0xFFF0C8) else c(0xF3E6C4), 0.45f * k, b)
        }

        // portão de madeira em arco, onde o caminho chega
        val gw = 8f * k; val gTop = wallTop + 1.5f * k; val gBottom = wallBase + 2.6f * k
        val gx0 = pathX - gw / 2
        val arch = Path().apply {
            moveTo(gx0 - 1.2f * k, gBottom); lineTo(gx0 - 1.2f * k, gTop + gw / 2)
            quadraticTo(pathX, gTop - 3.4f * k, gx0 + gw + 1.2f * k, gTop + gw / 2)
            lineTo(gx0 + gw + 1.2f * k, gBottom); close()
        }
        drawPath(arch, lerp(plaster, Color.White, 0.2f))
        val door = Path().apply {
            moveTo(gx0, gBottom); lineTo(gx0, gTop + gw / 2)
            quadraticTo(pathX, gTop - 1.8f * k, gx0 + gw, gTop + gw / 2)
            lineTo(gx0 + gw, gBottom); close()
        }
        val wood = if (night) c(0x4A3626) else c(0x9A6A44)
        drawPath(door, Brush.horizontalGradient(listOf(lerp(wood, Color.White, 0.15f), wood, lerp(wood, Color.Black, 0.25f)), gx0, gx0 + gw))
        for (i in 1 until 5) drawLine(lerp(wood, Color.Black, 0.35f), Offset(gx0 + i * gw / 5, gTop), Offset(gx0 + i * gw / 5, gBottom), strokeWidth = 0.18f * k)
        listOf(0.38f, 0.78f).forEach { f -> drawLine(lerp(wood, Color.Black, 0.3f), Offset(gx0 + 0.4f * k, gTop + (gBottom - gTop) * f), Offset(gx0 + gw - 0.4f * k, gTop + (gBottom - gTop) * f), strokeWidth = 0.55f * k) }
        drawCircle(c(0x3A2E26), 0.35f * k, Offset(gx0 + gw * 0.82f, gTop + (gBottom - gTop) * 0.58f))
        drawPath(door, Color.Black.copy(alpha = 0.18f), style = Stroke(0.3f * k))

        // buganvília subindo do canteiro e se espalhando pelo alto do muro
        val vineGreen = Foliage.tones(c(0x9CC77A), c(0x4F8A45), c(0x25502F)).let { if (night) it.toward(c(0x1B2A30), 0.5f) else if (grey) it.toward(c(0xA8A89A), 0.45f) else it }
        val bloomT = Foliage.tones(c(0xFFB3D9), c(0xE0408F), c(0x8E1F5A)).let { if (night) it.toward(c(0x2A2038), 0.5f) else if (grey) it.toward(c(0xB0A2A8), 0.6f) else it }
        listOf(0.14f, 0.86f).map { it + (r.nextFloat() - 0.5f) * 0.06f }.filter { kotlin.math.abs(w * it - pathX) > 14 * k }.forEach { f ->
            val vx = w * f
            val span = (22f + r.nextFloat() * 8f) * k
            // tronco retorcido subindo pela parede
            val stem = Path().apply { moveTo(vx, wallBase); cubicTo(vx - 2 * k, wallBase - 5 * k, vx + 2 * k, wallTop + 6 * k, vx - 0.5f * k, wallTop + 1 * k) }
            drawPath(stem, if (night) c(0x3A3028) else c(0x7A5A40), style = Stroke(0.7f * k, cap = StrokeCap.Round))
            // ramagem: sobe pelo tronco e se abre em leque ao longo da capa do muro, caindo em cachos
            val spots = buildList {
                var y = wallBase - 4 * k
                while (y > wallTop + 2 * k) { add(Offset(vx + (r.nextFloat() - 0.5f) * 3 * k, y)); y -= 3f * k }
                var x = vx - span / 2
                while (x < vx + span / 2) {
                    val d = kotlin.math.abs(x - vx) / (span / 2)
                    add(Offset(x, wallTop + (0.5f + r.nextFloat() * 1.5f) * k))
                    if (r.nextFloat() < 0.55f * (1 - d)) add(Offset(x + k, wallTop + (3f + r.nextFloat() * 4f * (1 - d)) * k))
                    x += 2.8f * k
                }
            }
            spots.forEach { p ->
                Foliage.cluster(this, r, p.x, p.y, (2.4f + r.nextFloat() * 1.2f) * k, vineGreen, Foliage.Shape(1.2f * k, 0.65f * k, droop = 0.3f), 0.95f, 0.1f, squash = 0.9f)
            }
            if (spec.care >= 1) spots.forEachIndexed { i, p ->
                if (i % 3 != 2) Foliage.cluster(this, r, p.x + 0.5f * k, p.y - 0.3f * k, (1.5f + r.nextFloat()) * k, bloomT, Foliage.Shape(0.85f * k, 0.72f * k, outward = 0.3f, droop = 0f), 0.85f, 0.15f, squash = 0.9f, core = false)
            }
        }

        // --- canteiro ao pé do muro ---
        val soilTop = when { night -> c(0x3A2E26); else -> c(0x7A5A40) }
        drawRect(Brush.verticalGradient(listOf(lerp(soilTop, Color.Black, 0.2f), soilTop), wallBase - 1f * k, wallBase + 3.2f * k), Offset(0f, wallBase - 1f * k), Size(w, 4.2f * k))
        val shrubTones = listOf(
            Foliage.tones(c(0xA8CF86), c(0x5E9A4E), c(0x2C5A34)),
            Foliage.tones(c(0xB9D39A), c(0x7AA164), c(0x3F6640)),
            Foliage.tones(c(0x94BE7E), c(0x4C8450), c(0x204A33)),
        ).map { if (night) it.toward(c(0x172630), 0.55f) else if (grey) it.toward(c(0xAAAA9C), 0.45f) else it }
        val hydrangea = listOf(Foliage.tones(c(0xD6E2FF), c(0x8EA6E8), c(0x4F5FA8)), Foliage.tones(c(0xFFE0EC), c(0xEE9EBE), c(0xA25478)), Foliage.tones(c(0xFFFFFF), c(0xEDE9DD), c(0xB9B2A0)))
            .map { if (night) it.toward(c(0x232A3C), 0.55f) else if (grey) it.toward(c(0xB4B0A8), 0.55f) else it }
        var sx = -2 * k
        while (sx < w + 4 * k) {
            val rad = (3.6f + r.nextFloat() * 2.4f) * k
            val y = wallBase - rad * 0.35f
            if (kotlin.math.abs(sx - pathX) < gw * 0.6f + rad * 0.6f) { sx += rad * 1.2f; continue }
            Foliage.cluster(this, r, sx, y, rad, shrubTones[r.nextInt(3)], Foliage.Shape(1.4f * k, 0.75f * k), 1f, 0.05f, squash = 0.8f)
            if (spec.care >= 1) when (r.nextInt(4)) {
                0 -> repeat(2 + r.nextInt(2)) { i ->
                    val hx = sx + (i - 1) * rad * 0.55f; val hy = y - rad * 0.35f + (i % 2) * k
                    Foliage.cluster(this, r, hx, hy, rad * 0.38f, hydrangea[(sx / k).toInt().mod(3)], Foliage.Shape(0.8f * k, 0.7f * k, outward = 0.2f, droop = 0f), 1f, 0.15f, squash = 0.9f, core = false)
                }
                1 -> repeat(7) { i ->
                    // lavanda: espigas roxas
                    val lx = sx + (i - 3) * rad * 0.22f; val ly = y - rad * 0.2f
                    val top = ly - (4f + r.nextFloat() * 2f) * k
                    drawLine(lerp(shrubTones[0].c[2], Color.Black, 0.1f), Offset(lx, ly), Offset(lx + (i - 3) * 0.2f * k, top), strokeWidth = 0.2f * k)
                    repeat(5) { j ->
                        val t = j / 5f
                        drawOval((if (night) c(0x5C5480) else c(0x8E7BC8)).let { lerp(it, Color.White, t * 0.25f) }, Offset(lx + (i - 3) * 0.2f * k * (1 - t * 0.0f) - 0.4f * k, top + t * 2.6f * k - 0.3f * k), Size(0.8f * k, 0.9f * k))
                    }
                }
                2 -> repeat(6) {
                    val fx = sx + (r.nextFloat() - 0.5f) * rad * 1.4f; val fy = y + (r.nextFloat() - 0.8f) * rad * 0.8f
                    wildflower(fx, fy, 0.9f * k, if (night) c(0xC9C4B8) else c(0xFFFDF5))
                }
                else -> {}
            }
            sx += rad * (1.3f + r.nextFloat() * 0.5f)
        }
        // meio-fio de tijolos do canteiro
        val edge = if (night) c(0x5A4438) else c(0xB97A58)
        var ex = 0f
        while (ex < w) {
            drawRoundRect(Brush.verticalGradient(listOf(lerp(edge, Color.White, 0.2f), edge), wallBase + 2.4f * k, wallBase + 3.6f * k), Offset(ex, wallBase + 2.4f * k), Size(2.8f * k, 1.2f * k), CornerRadius(0.25f * k))
            ex += 3f * k
        }

        // --- gramado ---
        val lawnTop = when { night -> c(0x2E4533); grey -> c(0xA9B392); spec.illustrated -> c(0x8FD16A); else -> c(0x9CC478) }
        val lawnBottom = when { night -> c(0x223628); grey -> c(0x8E9A78); spec.illustrated -> c(0x3E9E52); else -> c(0x6FA257) }
        val lawnY = wallBase + 3.6f * k
        val grass = OrganicLawn.base(this, w, h, k, lawnY, night, grey, skyBottom, r, spec.illustrated)

        // --- caminho de pedras, entre as plantas ---
        val stone = when { night -> c(0x6E6A62); grey -> c(0xC4C0B6); else -> c(0xD8D0C0) }
        var py = h + 2 * k
        while (py > lawnY + 2 * k) {
            val depth = ((py - lawnY) / (h - lawnY)).coerceIn(0f, 1f)
            val sw = (2.4f + 3.8f * depth) * k
            val sh = sw * (0.38f + depth * 0.12f)
            val x = pathX + sin(py / (13 * k)) * 4 * k * (0.4f + depth) + (r.nextFloat() - 0.5f) * k
            val poly = Path()
            val pts = 8
            for (i in 0 until pts) {
                val a = i * 2 * PI.toFloat() / pts
                val j = 0.82f + r.nextFloat() * 0.25f
                val ptx = x + cos(a) * sw * j; val pty = py + sin(a) * sh * j
                if (i == 0) poly.moveTo(ptx, pty) else poly.lineTo(ptx, pty)
            }
            poly.close()
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(x - sw, py - sh * 0.4f), Size(sw * 2.05f, sh * 1.6f))
            drawPath(poly, Brush.linearGradient(listOf(lerp(stone, Color.White, 0.35f), stone, lerp(stone, Color.Black, 0.18f)), Offset(x - sw, py - sh), Offset(x + sw, py + sh)))
            drawPath(poly, lerp(stone, Color.Black, 0.3f).copy(alpha = 0.35f), style = Stroke(0.15f * k))
            if (!night) drawOval(c(0x7FA35A).copy(alpha = 0.35f), Offset(x + sw * 0.2f, py + sh * 0.35f), Size(sw * 0.6f, sh * 0.35f))
            py -= sh * 2.7f + 0.8f * k
        }

        // flores miúdas no gramado: uma por atividade concluída na semana
        var placed = 0; var tries = 0
        while (placed < spec.wildflowers * 2 && tries < 600) {
            tries++
            val ux = 2 + r.nextInt(maxOf(1, widthUnits - 4)); val uy = yard.lawnTop + 3 + r.nextInt(maxOf(1, heightUnits - yard.lawnTop - 5))
            if (slots.any { ux >= it.x - 2 && ux <= it.x + it.w + 1 && uy >= it.y + it.h - 12 && uy <= it.y + it.h + 1 }) continue
            val x = left + ux * k; val y = uy * k
            if (kotlin.math.abs(x - pathX) < 6 * k) continue
            drawLine(lerp(lawnBottom, Color.Black, 0.2f), Offset(x, y + 1.8f * k), Offset(x, y), strokeWidth = 0.25f * k)
            wildflower(x, y, 1.2f * k, if (night) wild[r.nextInt(wild.size)].copy(alpha = 0.7f) else wild[r.nextInt(wild.size)])
            placed++
        }

        OrganicLawn.details(this, grass, w, h, k, lawnY, night, grey, { x, y -> kotlin.math.abs(x - pathX) > 7 * k && slots.none { sl -> x > left + (sl.x - 2) * k && x < left + (sl.x + sl.w + 2) * k && y > (sl.y + sl.h - 8) * k && y < (sl.y + sl.h + 3) * k } }, r)
        if (!night && !grey) OrganicLawn.dapple(this, slots.map { Offset(left + (it.x + it.w / 2f) * k, (it.y + it.h - 1.5f) * k) }, 30 * k, k, r)

        // --- canteiros e plantas, de trás para a frente ---
        val mulch = when { night -> c(0x2E241E); else -> c(0x6B4A32) }
        val pebble = when { night -> c(0x6A665E); else -> c(0xE2DACB) }
        slots.sortedBy { it.y + it.h }.forEach { s ->
            val item = s.item
            if (item is SceneItem.Tree) {
                val base = Offset(left + (s.x + s.w / 2f) * k, (s.y + s.h - 1.5f) * k)
                val brx = s.w * 0.24f * k; val bry = 2.4f * k
                OrganicLawn.castShadow(this, base, s.w * 1.0f * k, k, night, grey)
                drawOval(Brush.radialGradient(listOf(lerp(mulch, Color.Black, 0.15f), mulch), base, brx), Offset(base.x - brx, base.y - bry), Size(brx * 2, bry * 2))
                repeat(16) { i ->
                    val a = i * 2 * PI.toFloat() / 16
                    val sx2 = base.x + cos(a) * brx; val sy2 = base.y + sin(a) * bry
                    val sz = (0.9f + r.nextFloat() * 0.4f) * k * (0.8f + 0.25f * sin(a))
                    drawOval(Brush.verticalGradient(listOf(lerp(pebble, Color.White, 0.3f), lerp(pebble, Color.Black, 0.2f)), sy2 - sz * 0.5f, sy2 + sz * 0.4f), Offset(sx2 - sz, sy2 - sz * 0.5f), Size(sz * 2, sz))
                }
                // a planta um pouco maior que a vaga, crescendo para cima
                val pw = s.w * 1.3f * k; val ph = s.h * 1.3f * k
                val tl = Offset(base.x - pw / 2, base.y + 0.6f * k - ph * PlantPainter.GROUND / PlantPainter.H)
                if (night) {
                    // um clarão frio atrás da copa separa a planta do fundo escuro
                    val halo = Offset(base.x, base.y - ph * 0.42f)
                    drawCircle(Brush.radialGradient(listOf(c(0xBFD3F2).copy(alpha = 0.34f), c(0xBFD3F2).copy(alpha = 0.14f), Color.Transparent), halo, ph * 0.5f), ph * 0.5f, halo)
                    // à noite a planta recebe o luar: escurece e esfria como o resto da cena
                    drawIntoCanvas { cv ->
                        cv.saveLayer(androidx.compose.ui.geometry.Rect(tl, Size(pw, ph)), androidx.compose.ui.graphics.Paint().apply { colorFilter = ColorFilter.tint(c(0xCBD5EE), BlendMode.Modulate) })
                        PlantPainter.draw(this, item.look, tl, Size(pw, ph), soil = false, tropical = spec.illustrated)
                        cv.restore()
                    }
                } else PlantPainter.draw(this, item.look, tl, Size(pw, ph), soil = false, tropical = spec.illustrated)
            }
        }
        OrganicLawn.tufts(this, grass, w, h, k, lawnY, pathX, r, night)
        // à noite, tudo sob o mesmo luar azulado
        if (night) drawRect(c(0x1B2840).copy(alpha = 0.12f), Offset(0f, wallTop), Size(w, h - wallTop))

        // --- primeiro plano: uma faixa de flores e capim alto na borda de baixo (mais cheia quanto mais cuidado) ---
        run {
            val stems = when { night -> c(0x2C4A3A); grey -> c(0x7C8A68); else -> c(0x4F7F45) }
            val petals = if (night) listOf(c(0x8F86B8), c(0xB9B2C9), c(0xC9B27A)) else if (spec.illustrated) listOf(c(0xA797D6), c(0xF3F0E4), c(0xF2C94C), c(0xE9604A), c(0xE9604A)) else listOf(c(0xA797D6), c(0xF3F0E4), c(0xF2C94C), c(0xE7A0B0))
            val count = (w / k * (0.16f + 0.1f * spec.care) * (if (spec.illustrated) 1.6f else 1f)).toInt()
            repeat(count) {
                val x = r.nextFloat() * w
                if (kotlin.math.abs(x - pathX) < 7 * k || x < 16 * k || x > w - 16 * k) return@repeat
                val base = h + 0.5f * k
                val len = (4f + r.nextFloat() * 5f) * k
                val lean = (r.nextFloat() - 0.5f) * 1.6f * k
                drawLine(stems, Offset(x, base), Offset(x + lean, base - len), strokeWidth = 0.3f * k)
                if (spec.care >= 1 && r.nextFloat() < 0.55f) wildflower(x + lean, base - len, (0.9f + r.nextFloat() * 0.5f) * k, petals[r.nextInt(petals.size)])
            }
        }
        // raios de sol que atravessam a copa além do muro, bem leves
        if (!night && !grey) {
            val sunX = w * 0.12f
            (if (spec.illustrated) listOf(0.0f to 0.12f, 0.35f to 0.09f, 0.7f to 0.07f, 1.0f to 0.06f, 1.4f to 0.04f) else listOf(0.0f to 0.07f, 0.5f to 0.05f, 1.0f to 0.04f)).forEach { (t, a) ->
                val x0 = sunX + t * w * 0.22f
                val ray = Path().apply {
                    moveTo(x0, wallTop); lineTo(x0 + 7 * k, wallTop)
                    lineTo(x0 + 7 * k + h * 0.55f, h); lineTo(x0 + h * 0.4f, h); close()
                }
                drawPath(ray, Brush.verticalGradient(listOf(c(0xFFF4CC).copy(alpha = a * 1.6f), Color.Transparent), wallTop, h))
            }
        }

        // --- moldura em primeiro plano: arbustos floridos nos cantos ---
        val near = Foliage.tones(c(0x86B86A), c(0x3F7A44), c(0x173A28)).let { if (night) it.toward(c(0x0E1A20), 0.55f) else if (grey) it.toward(c(0x8E9282), 0.4f) else it }
        if (yard.corners > 0f) listOf(-3f * k to false, w + 3f * k to true).forEach { (bx, right) ->
            val dir = if (right) -1 else 1
            listOf(Triple(0f, -1f, 14f), Triple(9f, 4f, 10f), Triple(16f, 1f, 7f), Triple(4f, 13f, 7f)).forEach { (dx, dy, rr) ->
                Foliage.cluster(this, r, bx + dir * dx * k * yard.corners, h - dy * k * yard.corners, rr * k * yard.corners, near, Foliage.Shape(2.6f * k, 1.2f * k, droop = 0.2f), 1f, if (right) -0.25f else 0.05f, squash = 0.85f)
            }
            if (spec.care >= 2) repeat(4) {
                val fx = bx + dir * (4f + r.nextFloat() * 10f) * k * yard.corners; val fy = h - (6f + r.nextFloat() * 9f) * k * yard.corners
                hibiscus(fx, fy, (1.6f + r.nextFloat() * 0.5f) * k, if (night) c(0x8A3A44) else c(0xE5484D))
            }
        }

        // borboletas de dia, vaga-lumes à noite
        val critters = when (spec.care) { 3 -> 3; 2 -> 1; else -> 0 } + if (night) 4 else 0
        if (yard.critters) repeat(critters) {
            val x = left + (6 + r.nextInt(maxOf(1, widthUnits - 12))) * k
            val y = (yard.lawnTop - 6 + r.nextInt(maxOf(1, heightUnits - yard.lawnTop - 10))) * k
            if (night) {
                drawCircle(Brush.radialGradient(listOf(c(0xF6E58A).copy(alpha = 0.9f), Color.Transparent), Offset(x, y), 3.2f * k), 3.2f * k, Offset(x, y))
                drawCircle(c(0xFFF6C0), 0.45f * k, Offset(x, y))
            } else butterfly(x, y, k, wild[1 + r.nextInt(wild.size - 1)])
        }
        // luz quente do alto à esquerda e vinheta leve
        if (!night && !grey) drawRect(Brush.linearGradient(listOf(c(0xFFF2C8).copy(alpha = 0.18f), Color.Transparent), Offset.Zero, Offset(w * 0.7f, h * 0.8f)), Offset.Zero, Size(w, h))
        val center = Offset(w / 2, h * 0.55f)
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = if (night) 0.28f else 0.12f)), center, maxOf(w, h) * 0.75f), Offset.Zero, Size(w, h))
        if (grey) drawRect(c(0x8C8C80).copy(alpha = 0.12f), Offset.Zero, Size(w, h))
        // luz dourada do fim de tarde sobre a pintura
        if (gold) drawRect(Brush.verticalGradient(listOf(c(0xFFD98A).copy(alpha = 0.16f), Color.Transparent, c(0x1F5A4A).copy(alpha = 0.10f)), 0f, h), Offset.Zero, Size(w, h))
    }

    /** Hibisco de cinco pétalas largas, com a coluna de estames. */
    private fun DrawScope.hibiscus(x: Float, y: Float, rad: Float, color: Color) {
        for (i in 0 until 5) {
            val a = i * 2 * PI / 5 - PI / 2
            val px = x + cos(a).toFloat() * rad * 0.55f; val py = y + sin(a).toFloat() * rad * 0.5f
            drawCircle(Brush.radialGradient(listOf(lerp(color, Color.White, 0.25f), color, lerp(color, Color.Black, 0.3f)), Offset(px, py), rad * 0.7f), rad * 0.58f, Offset(px, py))
        }
        drawCircle(lerp(color, Color.Black, 0.45f), rad * 0.25f, Offset(x, y))
        drawLine(c(0xF6D55C), Offset(x, y), Offset(x + rad * 0.5f, y - rad * 0.6f), strokeWidth = rad * 0.08f, cap = StrokeCap.Round)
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

    private fun DrawScope.butterfly(x: Float, y: Float, k: Float, color: Color) {
        drawOval(color, Offset(x - 3f * k, y - 2.4f * k), Size(2.8f * k, 2.4f * k))
        drawOval(color, Offset(x + 0.2f * k, y - 2.4f * k), Size(2.8f * k, 2.4f * k))
        drawOval(lerp(color, Color.White, 0.3f), Offset(x - 2.2f * k, y - 0.2f * k), Size(2f * k, 1.6f * k))
        drawOval(lerp(color, Color.White, 0.3f), Offset(x + 0.2f * k, y - 0.2f * k), Size(2f * k, 1.6f * k))
        drawLine(c(0x4A3B2E), Offset(x, y - 2.2f * k), Offset(x, y + 1.2f * k), strokeWidth = 0.5f * k, cap = StrokeCap.Round)
    }

    /** Faixa do Hoje: céu conforme a hora, colinas e as plantas das áreas lado a lado. */
    fun banner(scope: DrawScope, hour: Int, night: Boolean, plants: List<SpeciesLook>, tropical: Boolean = ProjectPalette.style == UiStyle.Illustrated) = with(scope) {
        val h = size.height; val w = size.width
        val k = h / TodayBanner.H
        val isNight = night || hour < 5 || hour >= 20
        if (tropical) { todayYard(this, hour, isNight, plants, k); return@with }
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
            PlantPainter.draw(this, look, Offset(x0, h - ph - 2 * k), Size(pw, ph), tropical = tropical)
            x0 += step
        }
    }

    /** A faixa do Hoje no Jardim ilustrado: o mesmo quintal da tela Jardim, com mais céu. */
    private fun todayYard(scope: DrawScope, hour: Int, night: Boolean, plants: List<SpeciesLook>, k: Float) = with(scope) {
        val units = (size.width / k).toInt()
        val sw = 38; val sh = 44
        val step = 40
        val shown = plants.take(maxOf(1, (units - 8) / step))
        val x0 = (units - (shown.size - 1) * step - sw) / 2
        val slots = shown.mapIndexed { i, look -> SceneSlot(SceneItem.Tree("$i", look), x0 + i * step, TodayBanner.H - sh - 6 + (i % 2) * 4, sw, sh) }
        // o caminho passa entre duas plantas; com uma só, ao lado dela
        val path = if (shown.isEmpty()) units * 0.5f else x0 + sw + (step - sw) / 2f + (if (shown.size > 2) (shown.size / 2 - 1) * step else 0)
        garden(this, units, TodayBanner.H, k, 0f, GardenSpec(slots.map { it.item }, 3, 2, night, seed = 11L, illustrated = true), slots,
            Yard(wallTop = 25f, wallBase = 39f, path = path, hour = hour, sun = true, corners = 0.55f))
    }

    /** O fundo do Foco no Jardim ilustrado: o quintal visto de perto, com um canteiro para a planta em [center]. */
    fun focusYard(scope: DrawScope, night: Boolean, center: Offset, bedRadius: Float) = with(scope) {
        val k = size.width / 120f
        val hU = (size.height / k).toInt() + 1
        garden(this, 120, hU, k, 0f, GardenSpec(emptyList(), 5, 2, night, seed = 23L, illustrated = true), emptyList(),
            Yard(wallTop = hU * 0.42f, wallBase = hU * 0.42f + 15f, path = 101f, corners = 0.6f, critters = false))
        val mulch = if (night) c(0x3A2C22) else c(0x6B4A32)
        val pebble = if (night) c(0x7E7A72) else c(0xE2DACB)
        val ry = bedRadius * 0.24f
        OrganicLawn.castShadow(this, center, bedRadius * 2.6f, k, night, false)
        if (night) { val halo = Offset(center.x, center.y - size.height * 0.36f); drawCircle(Brush.radialGradient(listOf(c(0xBFD3F2).copy(alpha = 0.28f), Color.Transparent), halo, size.width * 0.42f), size.width * 0.42f, halo) }
        drawOval(Brush.radialGradient(listOf(lerp(mulch, Color.Black, 0.2f), mulch), center, bedRadius), Offset(center.x - bedRadius, center.y - ry), Size(bedRadius * 2, ry * 2))
        val r = Random(5)
        repeat(22) { i ->
            val a = i * 2 * PI.toFloat() / 22
            val x = center.x + cos(a) * bedRadius; val y = center.y + sin(a) * ry
            val sz = (1.1f + r.nextFloat() * 0.6f) * k * (0.85f + 0.2f * sin(a))
            drawOval(Brush.verticalGradient(listOf(lerp(pebble, Color.White, 0.3f), lerp(pebble, Color.Black, 0.2f)), y - sz * 0.5f, y + sz * 0.4f), Offset(x - sz, y - sz * 0.5f), Size(sz * 2, sz))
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

    /** Beija-flor voltado para a direita (16×12 unidades): corpo esguio, garganta de rubi e asas translúcidas. [flap] vai de -1 a 1. */
    fun hummingbird(scope: DrawScope, k: Float, flap: Float) = with(scope) {
        withTransform({ scale(k, k, Offset.Zero); rotate(-14f, Offset(8f, 7f)) }) {
            val dark = c(0x0F5B50); val teal = c(0x1F9A80); val lime = c(0x8FD07A)
            fun wing(angle: Float, alpha: Float) = rotate(angle, Offset(7.2f, 5.6f)) {
                val p = Path().apply { moveTo(7.8f, 5.8f); cubicTo(8.4f, 2.6f, 6.8f, -1.6f, 3.6f, -3.4f); cubicTo(3.2f, 0.2f, 4.4f, 3.8f, 6.4f, 6f); close() }
                drawPath(p, Brush.linearGradient(listOf(c(0xF4FFFA).copy(alpha = alpha), c(0x7CC8B8).copy(alpha = alpha * 0.8f)), Offset(3.6f, -3.4f), Offset(7.6f, 6f)))
                for (i in 1..3) drawLine(dark.copy(alpha = alpha * 0.35f), Offset(7f, 5.2f), Offset(3.4f + i * 0.9f, -2.2f + i * 1.1f), 0.12f, StrokeCap.Round)
            }
            wing(18f + 34f * flap, 0.55f)
            // cauda em leque
            for (i in 0..2) {
                val t = Path().apply { moveTo(3.6f, 7.4f); quadraticTo(1.4f, 8f + i * 0.4f, -1.4f + i * 0.5f, 8.6f + i * 0.9f); quadraticTo(1.8f, 9.2f + i * 0.2f, 4.4f, 8.3f); close() }
                drawPath(t, lerp(dark, teal, i * 0.3f))
            }
            val body = Path().apply { moveTo(3.2f, 7.8f); cubicTo(4.6f, 5.2f, 7.4f, 4.6f, 9.6f, 4.4f); cubicTo(10.8f, 5.6f, 10.4f, 7.4f, 8.6f, 8.4f); cubicTo(6.8f, 9.3f, 4.6f, 9f, 3.2f, 7.8f); close() }
            drawPath(body, Brush.linearGradient(listOf(lime, teal, dark), Offset(7f, 4.4f), Offset(6f, 9f)))
            val belly = Path().apply { moveTo(4.6f, 8.4f); cubicTo(6.4f, 7.4f, 8.6f, 7.4f, 10f, 6.6f); cubicTo(9.6f, 8.2f, 7.4f, 9.4f, 4.6f, 8.4f); close() }
            drawPath(belly, c(0xF3F1DC))
            drawCircle(Brush.radialGradient(listOf(lime, teal, dark), Offset(10f, 3f), 2.8f), 1.95f, Offset(10.4f, 4f))
            val throat = Path().apply { moveTo(9.4f, 5.2f); quadraticTo(10.8f, 5.4f, 12f, 4.6f); quadraticTo(11.6f, 6.6f, 9.8f, 6.9f); close() }
            drawPath(throat, Brush.linearGradient(listOf(c(0xFF6B7F), c(0xB81E48)), Offset(10f, 4.8f), Offset(10.6f, 7f)))
            drawPath(Path().apply { moveTo(12f, 3.5f); quadraticTo(14.4f, 3.6f, 16.6f, 4.5f); quadraticTo(14.2f, 4.2f, 12f, 4.4f); close() }, c(0x2B2326))
            drawCircle(Color.White, 0.5f, Offset(11f, 3.6f)); drawCircle(c(0x1E1A16), 0.36f, Offset(11.1f, 3.6f)); drawCircle(Color.White, 0.12f, Offset(11.2f, 3.45f))
            wing(-22f + 46f * flap, 0.9f)
        }
    }

    /** Vaga-lume: um ponto aceso com halo; [glow] de 0 a 1. */
    fun firefly(scope: DrawScope, at: Offset, k: Float, glow: Float) = with(scope) {
        drawCircle(Brush.radialGradient(listOf(c(0xF6E58A).copy(alpha = 0.85f * glow), Color.Transparent), at, 3.4f * k), 3.4f * k, at)
        drawCircle(c(0xFFF6C0).copy(alpha = 0.3f + 0.7f * glow), 0.45f * k, at)
    }

    private val flutterTones = listOf(0xF2994AL to 0xB4441FL, 0xF7D774L to 0xC98A22L, 0xA9B8F2L to 0x5560B0L)

    /** Borboleta em voo: [open] de 0 (asas fechadas) a 1 (abertas). */
    fun flutter(scope: DrawScope, at: Offset, k: Float, open: Float, tone: Int) = with(scope) {
        val (a, b) = flutterTones[tone.mod(flutterTones.size)]
        val spread = 0.25f + 0.75f * open
        withTransform({ translate(at.x, at.y); rotate(18f, Offset.Zero); scale(k * 0.8f, k * 0.8f, Offset.Zero) }) {
            for (side in listOf(-1f, 1f)) withTransform({ scale(side * spread, 1f, Offset.Zero) }) {
                val up = Path().apply { moveTo(0.1f, -0.4f); cubicTo(0.8f, -3.4f, 3.8f, -3.9f, 3.9f, -2.2f); cubicTo(4f, -0.6f, 1.8f, 0.3f, 0.1f, 0.2f); close() }
                val low = Path().apply { moveTo(0.1f, 0.1f); cubicTo(1.8f, 0.2f, 3.2f, 1f, 2.7f, 2.2f); cubicTo(2.2f, 3.2f, 0.6f, 2f, 0.1f, 0.8f); close() }
                drawPath(low, c(b)); drawPath(up, Brush.linearGradient(listOf(c(a), c(b)), Offset(0f, 0f), Offset(4.4f, -3.6f)))
                drawCircle(Color.White.copy(alpha = 0.8f), 0.32f, Offset(3f, -2.4f))
            }
            drawLine(c(0x2B1B27), Offset(0f, -1.2f), Offset(0f, 1.5f), 0.45f, StrokeCap.Round)
        }
    }

    /** Fantasma de braço estendido segurando a estaca da plaquinha (30×28 unidades); o rosto fica livre. */
    fun ghost(scope: DrawScope, k: Float) = with(scope) {
        // brilho suave em volta
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.40f), Color.Transparent), Offset(12f * k, 14f * k), 15f * k), 15f * k, Offset(12f * k, 14f * k))
        val body = Path().apply {
            moveTo(22f * k, 24f * k)
            lineTo(22f * k, 12f * k)
            cubicTo(22f * k, 1.5f * k, 2f * k, 1.5f * k, 2f * k, 12f * k)
            lineTo(2f * k, 24f * k)
            // barra do manto em ondas
            quadraticTo(4.5f * k, 28f * k, 7f * k, 24.6f * k)
            quadraticTo(9.5f * k, 21.4f * k, 12f * k, 24.6f * k)
            quadraticTo(14.5f * k, 28f * k, 17f * k, 24.6f * k)
            quadraticTo(19.5f * k, 21.4f * k, 22f * k, 24f * k)
            close()
        }
        val edge = c(0xB4BACB)
        // o braço sai da lateral e termina na mão que aperta a estaca
        drawLine(edge, Offset(20.5f * k, 16.8f * k), Offset(26.6f * k, 16.8f * k), strokeWidth = 4.2f * k, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(20.5f * k, 16.8f * k), Offset(26.6f * k, 16.8f * k), strokeWidth = 3.2f * k, cap = StrokeCap.Round)
        drawCircle(edge, 2.4f * k, Offset(27.0f * k, 16.8f * k))
        drawCircle(Color.White, 1.9f * k, Offset(27.0f * k, 16.8f * k))
        drawPath(body, Brush.linearGradient(listOf(Color.White, c(0xE4E9F2), c(0xCBD4E4)), Offset(4f * k, 2f * k), Offset(22f * k, 27f * k)))
        drawPath(body, edge, style = Stroke(0.55f * k, join = StrokeJoin.Round))
        // brilho no alto da cabeça
        drawOval(Color.White.copy(alpha = 0.8f), Offset(6f * k, 4.2f * k), Size(5f * k, 2.4f * k))
        // olhos grandes, olhando para a placa, e sobrancelhas de reprovação
        val ink = c(0x2F3345)
        drawOval(ink, Offset(7.2f * k, 8.6f * k), Size(3.2f * k, 4.2f * k))
        drawOval(ink, Offset(13.6f * k, 8.6f * k), Size(3.2f * k, 4.2f * k))
        drawCircle(Color.White, 0.75f * k, Offset(9.5f * k, 9.6f * k))
        drawCircle(Color.White, 0.75f * k, Offset(15.9f * k, 9.6f * k))
        drawLine(ink, Offset(6.8f * k, 7.4f * k), Offset(10.6f * k, 8.0f * k), strokeWidth = 0.7f * k, cap = StrokeCap.Round)
        drawLine(ink, Offset(17.2f * k, 7.4f * k), Offset(13.4f * k, 8.0f * k), strokeWidth = 0.7f * k, cap = StrokeCap.Round)
        // boquinha de "tsc tsc" e bochechas
        val mouth = Path().apply { moveTo(10f * k, 16.6f * k); quadraticTo(12f * k, 15.2f * k, 14f * k, 16.6f * k) }
        drawPath(mouth, ink, style = Stroke(0.7f * k, cap = StrokeCap.Round))
        drawCircle(c(0xF2A9BE).copy(alpha = 0.55f), 1.5f * k, Offset(5.6f * k, 14.4f * k))
        drawCircle(c(0xF2A9BE).copy(alpha = 0.55f), 1.5f * k, Offset(18.4f * k, 14.4f * k))
    }

    /** Plaquinha de madeira clara com estaca (a mão do fantasma fica em x ≈ 5); o texto vai por cima. */
    fun sign(scope: DrawScope, k: Float, widthUnits: Int) = with(scope) {
        val w = widthUnits * k
        drawLine(Brush.horizontalGradient(listOf(c(0xA98056), c(0x7C5B38)), 4f * k, 6.2f * k), Offset(5f * k, 10f * k), Offset(5f * k, 20f * k), strokeWidth = 2.2f * k)
        drawRoundRect(Color.Black.copy(alpha = 0.10f), Offset(0.4f * k, 1f * k), Size(w, 11.4f * k), CornerRadius(3f * k))
        drawRoundRect(Brush.verticalGradient(listOf(c(0xF6E8CC), c(0xE5CDA3)), 0f, 11.5f * k), Offset(0f, 0f), Size(w, 11.5f * k), CornerRadius(3f * k))
        drawRoundRect(c(0xB48C5C), Offset(0f, 0f), Size(w, 11.5f * k), CornerRadius(3f * k), style = Stroke(0.7f * k))
        // veios da madeira e pregos
        drawLine(c(0xC9A877).copy(alpha = 0.5f), Offset(3f * k, 2.2f * k), Offset(w - 3f * k, 2.2f * k), strokeWidth = 0.3f * k)
        drawLine(c(0xC9A877).copy(alpha = 0.5f), Offset(3f * k, 9.3f * k), Offset(w - 3f * k, 9.3f * k), strokeWidth = 0.3f * k)
        listOf(2.2f * k, w - 2.2f * k).forEach { x -> listOf(2.4f * k, 9.1f * k).forEach { y -> drawCircle(c(0x8C7A62), 0.45f * k, Offset(x, y)) } }
    }

    private val rainTones = listOf(0xFFE27AL to 0xE9A23BL, 0xFFFDF3L to 0xE8C9A0L, 0xFFB3C6L to 0xD8557AL)

    /** Florzinha da chuva (7×7 unidades), de cinco pétalas em coração; [tone] varia a cor. */
    fun petal(scope: DrawScope, k: Float, tone: Int = 0) = with(scope) {
        val (light, deep) = rainTones[if (tone % 4 == 3) 2 else if (tone % 4 == 2) 1 else 0].let { c(it.first) to c(it.second) }
        withTransform({ scale(k, k, Offset.Zero) }) {
            val o = Offset(3.5f, 3.5f)
            for (i in 0 until 5) rotate(i * 72f, o) {
                val p = Path().apply { moveTo(3.5f, 3.6f); cubicTo(1.6f, 2.4f, 2f, 0.4f, 3.1f, 0.5f); quadraticTo(3.4f, 0.6f, 3.5f, 0.9f); quadraticTo(3.6f, 0.6f, 3.9f, 0.5f); cubicTo(5f, 0.4f, 5.4f, 2.4f, 3.5f, 3.6f); close() }
                drawPath(p, Brush.verticalGradient(listOf(light, lerp(light, deep, 0.75f)), 0.5f, 3.6f))
            }
            drawCircle(lerp(deep, c(0x7A3A10), 0.25f), 0.62f, o); drawCircle(c(0xFFF1A8), 0.3f, Offset(3.4f, 3.35f))
        }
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
