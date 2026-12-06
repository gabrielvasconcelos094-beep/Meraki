package app.meraki.ui.garden

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.common.*
import java.time.LocalDate
import kotlin.math.abs

private data class GardenInk(
    val skyTop: Color, val skyBottom: Color, val soil: Color, val soilDark: Color,
    val leaf: Color, val leafDeep: Color, val moss: Color, val grass: Color, val rest: Color,
)

@Composable
private fun gardenInk(): GardenInk = if (Meraki.colors.isDark) {
    GardenInk(Color(0xFF1D231F), Color(0xFF212A23), Color(0xFF323B31), Color(0xFF3B4639), Color(0xFF7FA36F), Color(0xFF5E8250), Color(0xFF8DB07A), Color(0xFF6E9461), Color(0xFF6B7468))
} else {
    GardenInk(Color(0xFFFBFAF6), Color(0xFFEEF2E6), Color(0xFFE4DCCB), Color(0xFFD6CBB4), Color(0xFF86AC72), Color(0xFF5F8A4E), Color(0xFF9DBF85), Color(0xFF9CBD86), Color(0xFFB3B8AE))
}

@Composable
fun GardenScreen(data: MerakiData, today: LocalDate, onOpenPractice: (String) -> Unit, onOpenProject: (String) -> Unit, onNewPractice: () -> Unit) {
    val garden = remember(data, today) { GardenBuilder.build(data, today) }
    val ink = gardenInk()
    ScreenColumn {
        ScreenTitle(stringResource(R.string.garden_title))
        Text(
            stringResource(
                when (garden.care) {
                    Care.Flourishing -> R.string.garden_care_flourishing
                    Care.Growing -> R.string.garden_care_growing
                    Care.Sprouting -> R.string.garden_care_sprouting
                    Care.Resting -> R.string.garden_care_resting
                },
            ),
            style = Meraki.type.reading,
            color = Meraki.colors.ink2,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Column(
            Modifier
                .fillMaxWidth()
                .clip(MerakiShapes.card)
                .background(Brush.verticalGradient(listOf(ink.skyTop, ink.skyBottom)))
                .padding(vertical = 14.dp),
        ) {
            if (garden.plants.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(120.dp)) { drawPlant(null, ink, Color.Transparent, Color.Transparent, Color.Transparent) }
                    Text(stringResource(R.string.garden_empty_title), style = Meraki.type.reading, color = Meraki.colors.ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.garden_empty_body), style = Meraki.type.support, color = Meraki.colors.ink2, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    PillButton(stringResource(R.string.action_plant), onNewPractice, icon = MerakiIcons.Add)
                }
            } else {
                garden.plants.chunked(3).forEachIndexed { row, plants ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        plants.forEach { plant -> PlantCell(plant, ink, Modifier.weight(1f)) { onOpenPractice(plant.practiceId) } }
                        repeat(3 - plants.size) { Spacer(Modifier.weight(1f)) }
                    }
                    if (row < (garden.plants.size - 1) / 3) Spacer(Modifier.height(6.dp))
                }
            }
            Grass(garden.tufts, ink)
            if (garden.stones.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    garden.stones.forEach { stone -> StoneCell(stone, ink) { onOpenProject(stone.projectId) } }
                }
            }
        }

        Text(
            listOf(
                pluralStringResource(R.plurals.garden_plants, garden.plants.size, garden.plants.size),
                pluralStringResource(R.plurals.garden_stones, garden.stones.size, garden.stones.size),
                pluralStringResource(R.plurals.garden_tufts, garden.tufts, garden.tufts),
            ).joinToString(" · "),
            style = Meraki.type.caption,
            color = Meraki.colors.ink3,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        SectionLabel(stringResource(R.string.garden_how_title))
        SurfaceCard(padding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HowLine({ Flower(5, 3, ProjectPalette.byKey("rosa"), size = 26.dp) }, stringResource(R.string.garden_how_plants))
                HowLine({ Pebble("como", ProjectPalette.byKey("ceu"), size = 24.dp, state = PebbleState.Active) }, stringResource(R.string.garden_how_stones))
                HowLine({ Canvas(Modifier.size(26.dp)) { drawTuft(Offset(size.width / 2, size.height * 0.9f), size.height * 0.8f, ink.grass, 2.dp.toPx()) } }, stringResource(R.string.garden_how_tufts))
                HowLine({ Canvas(Modifier.size(26.dp)) { drawBud(Offset(size.width / 2, size.height * 0.45f), size.width * 0.28f, ink.rest, ink.rest) } }, stringResource(R.string.garden_how_rest))
            }
        }
    }
}

@Composable
private fun HowLine(icon: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        Text(text, style = Meraki.type.support, color = Meraki.colors.ink2)
    }
}

@Composable
private fun PlantCell(plant: Plant, ink: GardenInk, modifier: Modifier, onClick: () -> Unit) {
    val color = ProjectPalette.byKey(plant.colorKey)
    val dark = Meraki.colors.isDark
    val petal = if (dark) color.tint else color.accent
    val center = if (dark) color.darkSurface else color.deep
    val pale = if (dark) color.darkSurface else color.tint
    val stageText = stringResource(
        if (plant.resting) R.string.stage_resting else when (plant.stage) {
            PlantStage.Seed -> R.string.stage_seed
            PlantStage.Sprout -> R.string.stage_sprout
            PlantStage.Bud -> R.string.stage_bud
            PlantStage.Flower -> R.string.stage_flower
            PlantStage.FullBloom -> R.string.stage_full
        },
    )
    Column(
        modifier
            .clip(MerakiShapes.row)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "${plant.title}, $stageText" }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(104.dp)) { drawPlant(plant, ink, petal, pale, center) }
        Text(plant.title, style = Meraki.type.caption, color = Meraki.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp))
        Text(stageText, style = Meraki.type.caption, color = Meraki.colors.ink3, textAlign = TextAlign.Center)
    }
}

@Composable
private fun StoneCell(stone: Stone, ink: GardenInk, onClick: () -> Unit) {
    val color = ProjectPalette.byKey(stone.colorKey)
    val dark = Meraki.colors.isDark
    val fill = if (dark) color.darkSurface else color.tint
    val accent = if (dark) color.tint else color.accent
    val shape = remember(stone.projectId) { PebbleShape.forId(stone.projectId) }
    Column(
        Modifier
            .width(104.dp)
            .clip(MerakiShapes.row)
            .clickable(onClick = onClick)
            .semantics { contentDescription = stone.name }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(width = 72.dp, height = 52.dp)) {
            val w = size.width * 0.82f
            val h = size.height * 0.62f
            val left = (size.width - w) / 2
            val top = size.height - h - 2.dp.toPx()
            translate(left, top) {
                val path = shape.pebblePath(Size(w, h))
                val done = stone.state == ProjectState.Done
                drawPath(path, if (done) accent else fill)
                if (!done) drawPath(path, accent, style = Stroke(2.dp.toPx()))
                // Musgo: um pontinho por registro recente, ao longo do topo do seixo.
                for (i in 0 until stone.moss) {
                    val t = (i + 0.5f) / 8f
                    val x = w * (0.18f + 0.64f * t)
                    val arc = 1f - abs(t - 0.5f) * 2f
                    val y = h * (0.16f - 0.1f * arc) + (if (i % 2 == 0) 1.5f else -1f) * 1.dp.toPx()
                    drawCircle(ink.moss, radius = (if (i % 3 == 0) 3.6f else 2.8f) * 1.dp.toPx(), center = Offset(x, y))
                }
            }
            if (stone.state == ProjectState.Done) {
                // Projeto concluído: uma pequena flor em cima do seixo.
                drawFlower(5, 5, Color.White.copy(alpha = 0.95f), Color.White, accent, centerAt = Offset(size.width / 2, top + 1.dp.toPx()), radius = 8.dp.toPx())
            }
        }
        Text(stone.name, style = Meraki.type.caption, color = Meraki.colors.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Faixa de grama: um tufo por atividade concluída nesta semana. */
@Composable
private fun Grass(tufts: Int, ink: GardenInk) {
    Canvas(Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 16.dp)) {
        drawLine(ink.soilDark.copy(alpha = 0.6f), Offset(0f, size.height - 2.dp.toPx()), Offset(size.width, size.height - 2.dp.toPx()), strokeWidth = 1.5f.dp.toPx(), cap = StrokeCap.Round)
        for (i in 0 until tufts) {
            // Posições espalhadas de forma determinística (sequência de Weyl).
            val x = size.width * (0.04f + 0.92f * ((i * 0.618034f + 0.21f) % 1f))
            drawTuft(Offset(x, size.height - 2.dp.toPx()), size.height * (0.55f + 0.3f * ((i * 0.37f) % 1f)), ink.grass, 2.dp.toPx())
        }
    }
}

private fun DrawScope.drawTuft(base: Offset, height: Float, color: Color, width: Float) {
    listOf(-0.45f to 0.75f, 0f to 1f, 0.45f to 0.8f).forEach { (lean, scale) ->
        val tip = Offset(base.x + lean * height * 0.6f, base.y - height * scale)
        val path = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x + lean * height * 0.1f, base.y - height * scale * 0.6f, tip.x, tip.y)
        }
        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawLeaf(at: Offset, length: Float, angle: Float, color: Color) {
    rotate(angle, pivot = at) {
        val path = Path().apply {
            moveTo(at.x, at.y)
            cubicTo(at.x + length * 0.3f, at.y - length * 0.32f, at.x + length * 0.75f, at.y - length * 0.3f, at.x + length, at.y)
            cubicTo(at.x + length * 0.75f, at.y + length * 0.24f, at.x + length * 0.3f, at.y + length * 0.26f, at.x, at.y)
            close()
        }
        drawPath(path, color)
    }
}

private fun DrawScope.drawBud(at: Offset, r: Float, fill: Color, outline: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y - r * 1.5f)
        cubicTo(at.x + r * 1.1f, at.y - r * 0.6f, at.x + r * 1.0f, at.y + r * 0.9f, at.x, at.y + r)
        cubicTo(at.x - r * 1.0f, at.y + r * 0.9f, at.x - r * 1.1f, at.y - r * 0.6f, at.x, at.y - r * 1.5f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, outline, style = Stroke(r * 0.14f))
}

/** Desenha uma planta (ou uma semente vazia, com `plant` nulo) apoiada num montinho de terra. */
private fun DrawScope.drawPlant(plant: Plant?, ink: GardenInk, petal: Color, pale: Color, center: Color) {
    val w = size.width
    val h = size.height
    val cx = w / 2
    val ground = h * 0.9f
    val unit = minOf(w, h)
    // Montinho de terra
    drawOval(ink.soil, topLeft = Offset(cx - unit * 0.36f, ground - unit * 0.07f), size = Size(unit * 0.72f, unit * 0.16f))

    val stage = plant?.stage ?: PlantStage.Seed
    val resting = plant?.resting == true
    val leaf = if (resting) ink.rest else ink.leaf
    val leafDeep = if (resting) ink.rest else ink.leafDeep
    if (stage == PlantStage.Seed) {
        drawOval(ink.soilDark, topLeft = Offset(cx - unit * 0.05f, ground - unit * 0.05f), size = Size(unit * 0.1f, unit * 0.065f))
        if (plant != null) drawLeaf(Offset(cx, ground - unit * 0.04f), unit * 0.1f, -70f, leaf)
        return
    }
    val stemHeight = unit * when (stage) {
        PlantStage.Sprout -> 0.26f
        PlantStage.Bud -> 0.46f
        PlantStage.Flower -> 0.56f
        else -> 0.64f
    }
    val lean = if (resting) unit * 0.12f else unit * 0.02f
    val top = Offset(cx + lean, ground - stemHeight)
    val stem = Path().apply {
        moveTo(cx, ground)
        quadraticTo(cx - lean * 0.2f, ground - stemHeight * 0.55f, top.x, top.y)
    }
    drawPath(stem, leafDeep, style = Stroke(unit * 0.03f, cap = StrokeCap.Round))

    if (stage == PlantStage.Sprout) {
        drawLeaf(top, unit * 0.16f, -35f, leaf)
        drawLeaf(top, unit * 0.16f, -145f, leaf)
        return
    }
    val leafAt = Offset(cx + lean * 0.3f, ground - stemHeight * 0.38f)
    drawLeaf(leafAt, unit * 0.18f, -25f, leaf)
    drawLeaf(Offset(leafAt.x, leafAt.y - unit * 0.05f), unit * 0.16f, -160f, leaf)
    if (stage == PlantStage.FullBloom) {
        val upper = Offset(cx + lean * 0.5f, ground - stemHeight * 0.52f)
        // Um botão lateral: sinal de que a planta está sendo cuidada há tempo.
        val side = Offset(upper.x - unit * 0.2f, upper.y - unit * 0.12f)
        drawLine(leafDeep, upper, side, strokeWidth = unit * 0.02f, cap = StrokeCap.Round)
        drawBud(side, unit * 0.04f, if (resting) ink.rest else petal.copy(alpha = 0.85f), if (resting) ink.rest else petal)
    }
    when {
        stage == PlantStage.Bud || resting -> drawBud(top, unit * 0.07f, if (resting) ink.rest.copy(alpha = 0.6f) else petal.copy(alpha = 0.55f), if (resting) ink.rest else petal)
        else -> {
            val radius = unit * if (stage == PlantStage.FullBloom) 0.2f else 0.16f
            drawFlower(plant!!.petals, plant.openPetals, petal, pale, center, centerAt = top, radius = radius)
        }
    }
}
