package app.meraki.designsystem

import java.util.Random
import kotlin.math.roundToInt
import kotlin.math.sin

/** Canteiro de madeira de um projeto: uma flor abre para cada atividade concluída. */
data class PlanterLook(val seed: Long, val flower: Int, val done: Int, val total: Int, val finished: Boolean, val moss: Int, val planned: Boolean = false)

sealed interface SceneItem {
    val id: String
    data class Potted(override val id: String, val look: PlantLook) : SceneItem
    data class Bed(override val id: String, val look: PlanterLook) : SceneItem
    data class Tree(override val id: String, val look: SpeciesLook) : SceneItem
}

/** Posição de um item na cena, em pixels da cena (para rótulos e toques por cima). */
data class SceneSlot(val item: SceneItem, val x: Int, val y: Int, val w: Int, val h: Int)

/** 0 = descansando, 1 = brotando, 2 = crescendo, 3 = florido. */
data class GardenSpec(val items: List<SceneItem>, val wildflowers: Int, val care: Int, val night: Boolean, val seed: Long = 7L, val illustrated: Boolean = false)

private object Pal {
    val skyTop = px(0x9ED3EA); val skyBottom = px(0xDDF1F0)
    val greyTop = px(0xB9C6CC); val greyBottom = px(0xE4E9E6)
    val nightTop = px(0x1A2840); val nightBottom = px(0x34496B)
    val cloud = px(0xFFFFFF); val cloudShade = px(0xE1EEF2)
    val sun = px(0xFFE38A); val sunCore = px(0xFFD15C)
    val moon = px(0xF6EDC6); val star = px(0xFFF7D0)
    val hill = px(0x9CCB7E); val hillNight = px(0x2F4A3A)
    val treeDark = px(0x2F6B33); val treeMid = px(0x4E8F3E); val treeLight = px(0x78B954)
    val fence = px(0xC48E5C); val fenceShade = px(0x9A6A43); val fenceLight = px(0xE0B07C); val fenceLine = px(0x6E4A2E)
    val grass = px(0x7DBD58); val grassDark = px(0x63A548); val grassLight = px(0x9CD06C)
    val grassN = px(0x3D6A3D); val grassDarkN = px(0x325A35); val grassLightN = px(0x4F7F48)
    val stone = px(0xE6CFA2); val stoneShade = px(0xC9AC7A); val stoneLine = px(0x9E825A); val pathGap = px(0xB79A6C)
    val stoneN = px(0x8C7D64); val stoneShadeN = px(0x6E6150); val pathGapN = px(0x544A3C)
    val wood = px(0xA8703F); val woodLight = px(0xC98D55); val woodDark = px(0x7A4E2B); val woodLine = px(0x4E321D)
    val soil = px(0x5A3B26)
    val leaf = px(0x6CB24A); val leafDark = px(0x3F8A3A); val leafLight = px(0xA6D872)
    val rose = px(0xE8607E); val roseLight = px(0xF4A0B4)
    val wild = intArrayOf(px(0xFFFFFF), px(0xF6D55C), px(0xF29BB5), px(0xA9C2F5), px(0xFFB070))
    val butterfly = intArrayOf(px(0xF0A04B), px(0xFFFFFF), px(0x9BB8F2))
    val firefly = px(0xF6E58A)
}

object GardenScene {
    const val SKY = 22
    const val FENCE_TOP = 18
    const val LAWN_TOP = 34
    private const val ROW_H = 54
    const val SLOT_W = 36

    fun pathCenter(width: Int, y: Int): Int = width / 2 + (sin(y / 23.0) * 4).roundToInt()

    /** Calcula a altura da cena e onde fica cada item. */
    /** Plantas das áreas: até três por fileira, espalhadas pelo gramado. */
    fun layoutTrees(width: Int, items: List<SceneItem>): Pair<Int, List<SceneSlot>> {
        val cols = if (width >= 150) 3 else 2
        val slotW = width / cols
        val rowH = SpeciesArt.H + 14
        val slots = items.mapIndexed { index, item ->
            val row = index / cols
            val col = index % cols
            val inRow = minOf(cols, items.size - row * cols)
            val offset = (cols - inRow) * slotW / 2
            val x = offset + col * slotW + (slotW - SpeciesArt.W) / 2
            val y = LAWN_TOP - 16 + row * rowH + (if (col % 2 == 1) 6 else 0)
            SceneSlot(item, x, y, SpeciesArt.W, SpeciesArt.H)
        }
        val rows = (items.size + cols - 1) / cols
        return (LAWN_TOP - 16 + maxOf(rows, 1) * rowH + 12) to slots
    }

    fun layout(width: Int, items: List<SceneItem>): Pair<Int, List<SceneSlot>> {
        if (items.any { it is SceneItem.Tree }) return layoutTrees(width, items)
        val side = (width - 22) / 2
        val perSide = maxOf(1, side / SLOT_W)
        val perRow = perSide * 2
        val slots = mutableListOf<SceneSlot>()
        items.forEachIndexed { index, item ->
            val row = index / perRow
            val col = index % perRow
            val left = col < perSide
            val k = if (left) col else col - perSide
            val sideStart = if (left) (side - perSide * SLOT_W) / 2 else width - side + (side - perSide * SLOT_W) / 2
            val iw = if (item is SceneItem.Bed) 30 else PlantArt.W
            val x = sideStart + k * SLOT_W + (SLOT_W - iw) / 2
            val y = LAWN_TOP + 6 + row * ROW_H + (if ((col + row) % 2 == 0) 0 else 3)
            slots += SceneSlot(item, x, y, iw, PlantArt.H)
        }
        val rows = (items.size + perRow - 1) / perRow
        val height = LAWN_TOP + 6 + maxOf(rows, 1) * ROW_H + 10
        return height to slots
    }

    fun draw(c: PixelCanvas, spec: GardenSpec, slots: List<SceneSlot>) {
        val r = Random(spec.seed)
        val w = c.width; val h = c.height
        val night = spec.night
        // céu
        val top = when { night -> Pal.nightTop; spec.care == 0 -> Pal.greyTop; else -> Pal.skyTop }
        val bottom = when { night -> Pal.nightBottom; spec.care == 0 -> Pal.greyBottom; else -> Pal.skyBottom }
        for (y in 0 until LAWN_TOP) {
            val t = (y / 4) * 4f / LAWN_TOP // degraus de 4 px, como pixel art
            c.hline(0, w - 1, y, mix(top, bottom, t))
        }
        if (night) {
            repeat(w / 6) { c[r.nextInt(w), r.nextInt(SKY - 4)] = Pal.star }
            c.ellipse(w - 22f, 9f, 5f, 5f, Pal.moon)
            c.ellipse(w - 20f, 7.5f, 4f, 4f, mix(Pal.nightTop, Pal.nightBottom, 0.2f))
        } else if (spec.care > 0) {
            c.ellipse(w - 20f, 9f, 6f, 6f, Pal.sun)
            c.ellipse(w - 20f, 9f, 4f, 4f, Pal.sunCore)
            if (spec.care >= 3) for (k in 0 until 8) {
                val a = k * Math.PI / 4
                c[(w - 20 + kotlin.math.cos(a) * 9).roundToInt(), (9 + sin(a) * 9).roundToInt()] = Pal.sun
            }
        }
        // nuvens
        val clouds = if (spec.care == 0 && !night) 4 else 2
        repeat(clouds) { i ->
            val cx = (w * (0.25f + 0.22f * i) + r.nextInt(10)).toFloat(); val cy = 5f + r.nextInt(8)
            val col = if (night) mix(Pal.nightBottom, Pal.cloud, 0.18f) else Pal.cloud
            val sh = if (night) mix(Pal.nightBottom, Pal.cloud, 0.1f) else Pal.cloudShade
            c.ellipse(cx, cy + 1, 7f, 2.5f, sh); c.ellipse(cx - 3, cy, 4f, 3f, col); c.ellipse(cx + 3, cy - 1, 4.5f, 3.2f, col)
        }
        // colinas
        for (x in 0 until w) {
            val hy = (SKY - 3 + sin(x / 9.0) * 2 + sin(x / 4.3) * 1).roundToInt()
            c.vline(x, hy, LAWN_TOP, if (night) Pal.hillNight else Pal.hill)
        }
        // gramado
        val g = if (night) Pal.grassN else Pal.grass
        val gd = if (night) Pal.grassDarkN else Pal.grassDark
        val gl = if (night) Pal.grassLightN else Pal.grassLight
        c.rect(0, LAWN_TOP, w, h - LAWN_TOP, g)
        for (y in LAWN_TOP until h) for (x in 0 until w) {
            val n = r.nextInt(100)
            if (n < 6) c[x, y] = gd else if (n < 9) c[x, y] = gl
        }
        // tufos de grama
        repeat(w * h / 140) {
            val x = r.nextInt(w); val y = LAWN_TOP + 2 + r.nextInt(h - LAWN_TOP - 2)
            c[x, y] = gd; c[x - 1, y - 1] = gd; c[x + 1, y - 1] = gd; c[x, y - 1] = gl
        }
        // árvore à esquerda e arbusto florido à direita
        tree(c, r, 6, 14, night)
        bush(c, r, w - 10, LAWN_TOP - 3, night, spec.care >= 2)
        // cerca
        fence(c, r, w, spec.care, night)
        // caminho de pedras até o portão (só no jardim de vasos; as árvores ocupam o gramado)
        val trees = slots.any { it.item is SceneItem.Tree }
        if (!trees) path(c, r, w, h, night)
        // flores silvestres: uma por atividade concluída na semana
        var placed = 0; var tries = 0
        while (placed < spec.wildflowers * 2 && tries < 600) {
            tries++
            val x = 2 + r.nextInt(w - 4); val y = LAWN_TOP + 3 + r.nextInt(h - LAWN_TOP - 5)
            if (slots.any { x >= it.x - 2 && x <= it.x + it.w + 1 && y >= it.y - 2 && y <= it.y + it.h + 1 }) continue
            val pc = pathCenter(w, y); if (!trees && x in pc - 12..pc + 12) continue
            val col = Pal.wild[r.nextInt(Pal.wild.size)]
            c[x, y] = col; c[x - 1, y] = col; c[x + 1, y] = col; c[x, y - 1] = col; c[x, y + 1] = gd; c[x, y] = Pal.wild[1].takeIf { col != Pal.wild[1] } ?: Pal.wild[4]
            placed++
        }
        // itens
        slots.forEach { s ->
            when (val item = s.item) {
                is SceneItem.Potted -> PlantArt.draw(c, s.x, s.y + s.h, item.look)
                is SceneItem.Bed -> planter(c, s.x, s.y + s.h, item.look)
                is SceneItem.Tree -> SpeciesArt.draw(c, s.x, s.y + s.h, item.look)
            }
        }
        // borboletas de dia, vaga-lumes à noite
        val critters = when (spec.care) { 3 -> 3; 2 -> 1; else -> 0 }
        repeat(critters) {
            val x = 6 + r.nextInt(w - 12); val y = LAWN_TOP - 6 + r.nextInt(h - LAWN_TOP - 10)
            if (night) {
                c[x, y] = Pal.firefly; c[x + 1, y] = 0x66F6E58A; c[x - 1, y] = 0x66F6E58A; c[x, y - 1] = 0x66F6E58A; c[x, y + 1] = 0x66F6E58A
            } else {
                val col = Pal.butterfly[r.nextInt(Pal.butterfly.size)]
                c[x - 1, y] = col; c[x - 2, y - 1] = col; c[x - 1, y - 1] = col; c[x + 1, y] = col; c[x + 2, y - 1] = col; c[x + 1, y - 1] = col
                c[x, y] = Pal.woodLine; c[x, y - 1] = Pal.woodLine
            }
        }
    }

    private fun tree(c: PixelCanvas, r: Random, x: Int, y: Int, night: Boolean) {
        val layer = PixelCanvas(c.width, c.height)
        val d = if (night) darker(Pal.treeDark, 0.3f) else Pal.treeDark
        val m = if (night) darker(Pal.treeMid, 0.35f) else Pal.treeMid
        val l = if (night) darker(Pal.treeLight, 0.4f) else Pal.treeLight
        layer.rect(x + 3, y + 6, 4, LAWN_TOP - y - 4, Pal.woodDark)
        layer.ellipse(x + 4f, y.toFloat(), 14f, 11f, m)
        layer.ellipse(x - 4f, y + 6f, 9f, 7f, m)
        layer.ellipse(x + 14f, y + 5f, 8f, 6f, m)
        for (j in 0 until layer.height) for (i in 0 until layer.width) {
            if (layer[i, j] != m) continue
            if (layer[i, j - 2] == 0) layer[i, j] = l
            else if (layer[i, j + 2] == 0 || r.nextInt(100) < 12) layer[i, j] = d
            else if (r.nextInt(100) < 8) layer[i, j] = l
        }
        c.draw(layer, darker(d, 0.4f))
    }

    private fun bush(c: PixelCanvas, r: Random, x: Int, y: Int, night: Boolean, flowers: Boolean) {
        val layer = PixelCanvas(c.width, c.height)
        val m = if (night) darker(Pal.leaf, 0.35f) else Pal.leaf
        layer.ellipse(x.toFloat(), y.toFloat(), 11f, 7f, m)
        layer.ellipse(x - 8f, y + 2f, 6f, 5f, m)
        for (j in 0 until layer.height) for (i in 0 until layer.width) {
            if (layer[i, j] != m) continue
            if (layer[i, j - 1] == 0) layer[i, j] = if (night) darker(Pal.leafLight, 0.35f) else Pal.leafLight
            else if (r.nextInt(100) < 14) layer[i, j] = if (night) darker(Pal.leafDark, 0.35f) else Pal.leafDark
        }
        if (flowers) repeat(9) {
            val fx = x - 14 + r.nextInt(24); val fy = y - 5 + r.nextInt(9)
            if (layer[fx, fy] != 0) { layer[fx, fy] = px(0xFFFFFF); layer[fx + 1, fy] = px(0xF6D55C) }
        }
        c.draw(layer, darker(Pal.leafDark, 0.45f))
    }

    private fun fence(c: PixelCanvas, r: Random, w: Int, care: Int, night: Boolean) {
        val layer = PixelCanvas(c.width, c.height)
        val f = if (night) darker(Pal.fence, 0.45f) else Pal.fence
        val fs = if (night) darker(Pal.fenceShade, 0.45f) else Pal.fenceShade
        val fl = if (night) darker(Pal.fenceLight, 0.45f) else Pal.fenceLight
        val gateL = pathCenter(w, LAWN_TOP) - 8; val gateR = pathCenter(w, LAWN_TOP) + 8
        var x = 1
        while (x < w) {
            if (x + 4 > gateL && x < gateR) { x += 5; continue }
            layer.rect(x, FENCE_TOP + 2, 4, LAWN_TOP - FENCE_TOP - 1, f)
            layer[x + 1, FENCE_TOP + 1] = f; layer[x + 2, FENCE_TOP + 1] = f; layer[x + 1, FENCE_TOP] = f; layer[x + 2, FENCE_TOP] = fl
            layer.vline(x, FENCE_TOP + 2, LAWN_TOP, fl)
            layer.vline(x + 3, FENCE_TOP + 2, LAWN_TOP, fs)
            x += 5
        }
        for (rail in listOf(FENCE_TOP + 5, FENCE_TOP + 11)) for (xx in 0 until w) {
            if (xx in gateL..gateR) continue
            layer[xx, rail] = fs; layer[xx, rail + 1] = fs
        }
        c.draw(layer, if (night) darker(Pal.fenceLine, 0.4f) else Pal.fenceLine)
        // trepadeiras: o cuidado geral cobre a cerca de folhas e rosas
        val vines = care * 3
        repeat(vines) {
            var vx = 3 + r.nextInt(w - 6); if (vx in gateL - 2..gateR + 2) vx = gateL - 6
            var vy = LAWN_TOP
            val len = 6 + r.nextInt(10)
            for (k in 0 until len) {
                vy -= 1; vx += r.nextInt(3) - 1
                c[vx, vy] = if (night) darker(Pal.leafDark, 0.3f) else Pal.leafDark
                if (k % 2 == 0) c[vx + 1, vy] = if (night) darker(Pal.leaf, 0.3f) else Pal.leaf
                if (k % 3 == 1) c[vx - 1, vy] = if (night) darker(Pal.leafLight, 0.3f) else Pal.leafLight
            }
            if (care >= 2) {
                c[vx, vy - 1] = Pal.rose; c[vx + 1, vy - 1] = Pal.rose; c[vx, vy - 2] = Pal.roseLight; c[vx + 1, vy] = darker(Pal.rose, 0.2f)
            }
        }
    }

    private fun path(c: PixelCanvas, r: Random, w: Int, h: Int, night: Boolean) {
        val st = if (night) Pal.stoneN else Pal.stone
        val ss = if (night) Pal.stoneShadeN else Pal.stoneShade
        val gap = if (night) Pal.pathGapN else Pal.pathGap
        var y = LAWN_TOP
        while (y < h) {
            val half = 5 + (y - LAWN_TOP) * 4 / maxOf(1, h - LAWN_TOP)
            val cx = pathCenter(w, y)
            for (yy in y until minOf(y + 5, h)) c.hline(cx - half, cx + half, yy, gap)
            // duas ou três pedras por fileira
            var x = cx - half
            while (x < cx + half) {
                val sw = 3 + r.nextInt(4)
                val ex = minOf(x + sw, cx + half)
                c.rect(x + 1, y + 1, ex - x - 1, 3, st)
                c.hline(x + 1, ex - 1, y + 3, ss)
                c[x + 1, y + 1] = lighter(st, 0.3f)
                x = ex + 1
            }
            y += 5
        }
    }

    fun planter(c: PixelCanvas, x: Int, baseY: Int, look: PlanterLook) {
        val r = Random(look.seed)
        val bw = 30; val boxH = 9
        val top = baseY - boxH
        val layer = PixelCanvas(c.width, c.height)
        // flores e folhas atrás da borda
        val slots = 6
        val total = look.total.coerceAtLeast(0)
        val shown = if (total == 0) 0 else minOf(slots, total)
        val opened = when {
            look.finished -> slots
            total == 0 -> 0
            else -> ((look.done.toFloat() / total) * shown).roundToInt()
        }
        val plants = if (look.finished) slots else maxOf(shown, 3)
        for (i in 0 until plants) {
            val px0 = x + 3 + i * (bw - 6) / maxOf(1, plants - 1).coerceAtLeast(1)
            val ph = 4 + r.nextInt(4)
            layer.vline(px0, top - ph, top, Pal.leafDark)
            layer[px0 - 1, top - ph / 2] = Pal.leaf; layer[px0 - 2, top - ph / 2] = Pal.leaf
            layer[px0 + 1, top - ph / 2 - 1] = Pal.leaf; layer[px0 + 2, top - ph / 2 - 1] = Pal.leafLight
            val fy = top - ph - 1
            if (i < opened && !look.planned) {
                val f = look.flower; val hi = lighter(f, 0.35f); val sh = darker(f, 0.2f)
                layer[px0, fy - 1] = hi; layer[px0 - 1, fy] = f; layer[px0 + 1, fy] = f; layer[px0, fy + 1] = sh
                layer[px0 - 1, fy - 1] = f; layer[px0 + 1, fy - 1] = f; layer[px0 - 1, fy + 1] = sh; layer[px0 + 1, fy + 1] = sh
                layer[px0, fy] = px(0xF6D55C)
            } else if (i < shown) {
                layer[px0, fy] = Pal.leafLight; layer[px0, fy + 1] = Pal.leaf
            }
        }
        c.draw(layer, darker(Pal.leafDark, 0.45f))
        // caixa de madeira
        val box = PixelCanvas(c.width, c.height)
        box.rect(x, top, bw, boxH, Pal.wood)
        box.hline(x, x + bw - 1, top, Pal.woodLight)
        box.hline(x + 1, x + bw - 2, top + 1, Pal.soil)
        box.hline(x, x + bw - 1, top + 5, Pal.woodDark)
        for (k in listOf(x + 9, x + 19)) { box.vline(k, top + 2, top + 4, Pal.woodDark); box.vline(k, top + 6, baseY - 1, Pal.woodDark) }
        box.hline(x, x + bw - 1, baseY - 1, Pal.woodDark)
        // musgo dos registros recentes
        for (i in 0 until look.moss.coerceAtMost(8)) {
            val mx = x + 2 + (i * 7 + 3) % (bw - 4)
            box[mx, top + 2 + (i % 2) * 4] = Pal.leaf; box[mx + 1, top + 2 + (i % 2) * 4] = Pal.leafLight
        }
        // plaquinha colorida com a cor do projeto
        box.rect(x + bw / 2 - 3, top + 2, 6, 3, look.flower)
        box.hline(x + bw / 2 - 3, x + bw / 2 + 2, top + 2, lighter(look.flower, 0.4f))
        c.ellipse(x + bw / 2f, baseY - 0.5f, bw / 2f + 1, 1.6f, 0x33000000)
        c.draw(box, Pal.woodLine)
    }
}

/** Faixa ilustrada do topo da tela Hoje: céu conforme a hora, cerca e as plantas do usuário. */
object TodayBanner {
    const val H = 68

    fun draw(c: PixelCanvas, hour: Int, night: Boolean, plants: List<SpeciesLook>) {
        val w = c.width
        val r = Random(11)
        val (top, bottom) = when {
            night || hour < 5 || hour >= 20 -> px(0x1A2840) to px(0x3A4F75)
            hour < 8 -> px(0xF6B38A) to px(0xFDE2C4)
            hour >= 17 -> px(0xE58B78) to px(0xF8C79A)
            else -> px(0x9ED3EA) to px(0xDDF1F0)
        }
        val isNight = night || hour < 5 || hour >= 20
        for (y in 0 until 50) c.hline(0, w - 1, y, mix(top, bottom, (y / 4) * 4f / 50))
        if (isNight) {
            repeat(w / 5) { c[r.nextInt(w), r.nextInt(34)] = px(0xFFF7D0) }
            c.ellipse(w - 18f, 10f, 5f, 5f, px(0xF6EDC6)); c.ellipse(w - 16f, 8.5f, 4f, 4f, mix(top, bottom, 0.25f))
        } else {
            val sy = if (hour < 8 || hour >= 17) 18f else 10f
            c.ellipse(w - 18f, sy, 6f, 6f, px(0xFFE38A)); c.ellipse(w - 18f, sy, 4f, 4f, px(0xFFD15C))
            repeat(2) { i ->
                val cx = w * (0.2f + 0.3f * i) + r.nextInt(8); val cy = 7f + r.nextInt(6)
                c.ellipse(cx, cy + 1, 7f, 2.5f, px(0xE1EEF2)); c.ellipse(cx - 3, cy, 4f, 3f, px(0xFFFFFF)); c.ellipse(cx + 3, cy - 1, 4.5f, 3.2f, px(0xFFFFFF))
            }
        }
        for (x in 0 until w) {
            val hy = (38 + sin(x / 10.0) * 2 + sin(x / 5.1)).roundToInt()
            c.vline(x, hy, 56, if (isNight) px(0x2F4A3A) else px(0x9CCB7E))
        }
        // cerca baixa
        val fence = PixelCanvas(w, c.height)
        val f = if (isNight) px(0x6E5038) else px(0xC48E5C)
        var x = 1
        while (x < w) {
            fence.rect(x, 44, 3, 12, f); fence[x + 1, 43] = f
            x += 5
        }
        fence.hline(0, w - 1, 47, darker(f, 0.2f)); fence.hline(0, w - 1, 52, darker(f, 0.2f))
        c.draw(fence, darker(f, 0.5f))
        // grama
        val g = if (isNight) px(0x3D6A3D) else px(0x7DBD58)
        c.rect(0, 56, w, H - 56, g)
        for (y in 56 until H) for (xx in 0 until w) if (r.nextInt(100) < 7) c[xx, y] = if (isNight) px(0x325A35) else px(0x63A548)
        // as plantas das áreas, lado a lado
        val step = 40
        val max = maxOf(1, (w - 8) / step)
        val shown = plants.take(max)
        val totalW = (shown.size - 1) * step + SpeciesArt.W
        var x0 = (w - totalW) / 2
        shown.forEach { look ->
            SpeciesArt.draw(c, x0, H - 3, look)
            x0 += step
        }
    }
}
