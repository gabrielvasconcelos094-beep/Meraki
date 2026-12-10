package app.meraki.ui.art

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.meraki.designsystem.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Project
import java.time.LocalDate

/** Escala de um pixel da arte em pixels reais: grande o bastante para ler como pixel art. */
@Composable
fun sceneScale(): Int = maxOf(2, (LocalDensity.current.density * 2.0f).roundToInt())

/**
 * Cena em pixels que ocupa a largura disponível. [height] recebe a largura lógica (em pixels da arte)
 * e devolve a altura lógica; [draw] desenha na tela. [overlay] recebe a escala em dp por pixel da arte.
 */
@Composable
fun PixelScene(
    key: Any,
    modifier: Modifier = Modifier,
    height: (Int) -> Int,
    draw: PixelCanvas.() -> Unit,
    overlay: @Composable BoxWithConstraintsScope.(unit: Dp) -> Unit = {},
) {
    val scale = sceneScale()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        val w = maxOf(40, widthPx / scale)
        val h = height(w)
        val image = remember(key, w, h) { PixelCanvas(w, h).apply(draw).toImageBitmap() }
        val unit = with(density) { scale.toDp() }
        Canvas(Modifier.fillMaxWidth().height(unit * h)) {
            val left = ((size.width - w * scale) / 2).toInt()
            drawImage(image, dstOffset = IntOffset(left, 0), dstSize = IntSize(w * scale, h * scale), filterQuality = FilterQuality.None)
        }
        overlay(unit)
    }
}

/**
 * A planta de um projeto: a mesma espécie da área do projeto, do jeito que ela aparece no Jardim
 * (mesmo estágio e mesma saúde). Um projeto só planejado ainda é broto; um concluído está no auge.
 * Sem área, fica o vaso com a muda.
 */
@Composable
fun ProjectPlant(project: Project, data: MerakiData, today: LocalDate, modifier: Modifier) {
    val look = remember(data, today, project.id) { data.projectPlantLook(project, today) }
    if (look != null) SpeciesPlant(look, modifier) else EmptyPotArt(modifier)
}

/** Vaso com uma muda, para os estados vazios. */
@Composable
fun EmptyPotArt(modifier: Modifier) {
    if (Meraki.isPixel) {
        PixelArt("empty-pot", PlantArt.W, PlantArt.H, modifier) {
            PlantArt.draw(this, 0, PlantArt.H, PlantLook(seed = 3, stage = 1, blossoms = 1, open = 0, resting = false, flower = px(0xE06C8F), pot = px(0xC9693F)))
        }
    } else Canvas(modifier) { OrganicScenes.pot(this) }
}
