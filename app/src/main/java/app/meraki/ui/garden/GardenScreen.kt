package app.meraki.ui.garden

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.art.look
import app.meraki.ui.art.sceneScale
import app.meraki.ui.common.*
import java.time.LocalDate

@Composable
fun GardenScreen(data: MerakiData, today: LocalDate, onOpenPractice: (String) -> Unit, onOpenProject: (String) -> Unit, onNewPractice: () -> Unit) {
    val garden = remember(data, today) { GardenBuilder.build(data, today) }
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
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        GardenView(garden, onOpenPractice, onOpenProject)

        if (garden.plants.isEmpty()) {
            EmptyCard(
                stringResource(R.string.garden_empty_title),
                stringResource(R.string.garden_empty_body),
                action = { PillButton(stringResource(R.string.action_plant), onNewPractice, icon = PixelIcons.Add) },
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(pluralStringResource(R.plurals.garden_plants, garden.plants.size, garden.plants.size), PixelIcons.Flower, Modifier.weight(1f))
            Stat(pluralStringResource(R.plurals.garden_beds, garden.stones.size, garden.stones.size), PixelIcons.Projects, Modifier.weight(1f))
            Stat(pluralStringResource(R.plurals.garden_wildflowers, garden.tufts, garden.tufts), PixelIcons.Check, Modifier.weight(1f))
        }

        SectionLabel(stringResource(R.string.garden_how_title), icon = PixelIcons.Garden)
        SurfaceCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HowLine(stringResource(R.string.garden_how_plants)) {
                    val look = PlantLook(seed = 21, stage = 3, blossoms = 3, open = 2, resting = false, flower = px(0xE06C8F), pot = px(0xC9693F))
                    PixelArt(look, PlantArt.W, PlantArt.H, Modifier.fillMaxSize(), alignBottom = true) { PlantArt.draw(this, 0, PlantArt.H, look) }
                }
                HowLine(stringResource(R.string.garden_how_beds)) {
                    val look = PlanterLook(seed = 5, flower = px(0x4FA3D9), done = 3, total = 5, finished = false, moss = 2)
                    PixelArt(look, 32, 22, Modifier.fillMaxSize(), alignBottom = true) { GardenScene.planter(this, 1, 21, look) }
                }
                HowLine(stringResource(R.string.garden_how_wild)) {
                    PixelArt("wild", 12, 12, Modifier.fillMaxSize()) {
                        val g = px(0x63A548); val p = px(0xF29BB5); val y = px(0xF6D55C)
                        vline(3, 6, 11, g); vline(8, 5, 11, g)
                        set(2, 5, p); set(4, 5, p); set(3, 4, p); set(3, 6, p); set(3, 5, y)
                        set(7, 4, px(0xFFFFFF)); set(9, 4, px(0xFFFFFF)); set(8, 3, px(0xFFFFFF)); set(8, 5, px(0xFFFFFF)); set(8, 4, y)
                    }
                }
                HowLine(stringResource(R.string.garden_how_rest)) {
                    val look = PlantLook(seed = 8, stage = 2, blossoms = 2, open = 0, resting = true, flower = px(0x8E7CD6), pot = px(0x6E7F8F))
                    PixelArt(look, PlantArt.W, PlantArt.H, Modifier.fillMaxSize(), alignBottom = true) { PlantArt.draw(this, 0, PlantArt.H, look) }
                }
            }
        }
    }
}

/** A cena inteira do jardim, com áreas tocáveis sobre cada vaso e canteiro. */
@Composable
private fun GardenView(garden: Garden, onOpenPractice: (String) -> Unit, onOpenProject: (String) -> Unit) {
    val night = Meraki.colors.isDark
    val items = remember(garden) {
        garden.plants.map { SceneItem.Potted(it.practiceId, it.look()) } + garden.stones.map { SceneItem.Bed(it.projectId, it.look()) }
    }
    val names = remember(garden) { (garden.plants.map { it.practiceId to it.title } + garden.stones.map { it.projectId to it.name }).toMap() }
    val care = garden.care.ordinal
    val scale = sceneScale()
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .pixelPanel(Meraki.colors.sunken, Meraki.colors.ink, Meraki.colors.shadow, radius = 16.dp, depth = 5.dp, borderWidth = 3.dp)
            .padding(3.dp)
            .clip(RoundedCornerShape(13.dp)),
    ) {
        val w = maxOf(60, constraints.maxWidth / scale)
        val (h, slots) = remember(items, w) { GardenScene.layout(w, items) }
        val image = remember(items, w, h, care, night) {
            PixelCanvas(w, h).apply { GardenScene.draw(this, GardenSpec(items, garden.tufts * 2, care, night), slots) }.toImageBitmap()
        }
        val unit: Dp = with(density) { scale.toDp() }
        val left = (constraints.maxWidth - w * scale) / 2
        val leftDp = with(density) { left.toDp() }
        Canvas(Modifier.fillMaxWidth().height(unit * h)) {
            drawImage(image, dstOffset = IntOffset(left, 0), dstSize = IntSize(w * scale, h * scale), filterQuality = FilterQuality.None)
        }
        slots.forEach { slot ->
            val id = slot.item.id
            val name = names[id].orEmpty()
            Box(
                Modifier
                    .offset(x = leftDp + unit * (slot.x - 3), y = unit * (slot.y - 2))
                    .size(unit * (slot.w + 6), unit * (slot.h + 4))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) {
                        when (slot.item) {
                            is SceneItem.Potted -> onOpenPractice(id)
                            is SceneItem.Bed -> onOpenProject(id)
                        }
                    }
                    .semantics { contentDescription = name },
            )
        }
        // plaquinhas com os nomes, embaixo de cada item
        slots.forEach { slot ->
            val name = names[slot.item.id].orEmpty()
            Text(
                name,
                style = PixelLabel.copy(fontSize = PixelLabel.fontSize * 0.66f, lineHeight = PixelLabel.lineHeight * 0.68f),
                color = Color(0xFF3A2E26),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(x = leftDp + unit * (slot.x + slot.w / 2 - (GardenScene.SLOT_W - 3) / 2), y = unit * (slot.y + slot.h + 1))
                    .width(unit * (GardenScene.SLOT_W - 3))
                    .pixelPanel(Color(0xFFFFF4D6), Color(0xFF8A6A48), Color.Transparent, radius = 4.dp, depth = 0.dp, borderWidth = 1.5.dp)
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
    }
}


@Composable
private fun Stat(text: String, icon: PixelIconData, modifier: Modifier) {
    Column(
        modifier.panel(radius = 12.dp).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PixelIcon(icon, Meraki.colors.ink2, size = 20.dp, fill = Meraki.colors.accent)
        Text(text, style = Meraki.type.caption, color = Meraki.colors.ink2, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HowLine(text: String, art: @Composable BoxScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 52.dp, height = 52.dp), contentAlignment = Alignment.BottomCenter, content = art)
        Spacer(Modifier.width(14.dp))
        Text(text, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.weight(1f))
    }
}
