package app.meraki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.meraki.core.model.Care
import app.meraki.core.model.CareAct
import app.meraki.core.model.CareStep
import app.meraki.designsystem.*
import app.meraki.ui.focus.care.CareScene
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pranchas das cenas de cuidado do foco nos três estilos (vão para build/preview; não são referência). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CareGalleryTest {
    @get:Rule val compose = createComposeRule()

    private val acts = listOf(CareAct.Light, CareAct.Water, CareAct.Soil, CareAct.Leaves, CareAct.Breeze, CareAct.Rest)

    private fun sheet(style: UiStyle, dark: Boolean, look: SpeciesLook?, file: String, time: Long = 2600L) {
        compose.setContent { androidx.compose.runtime.CompositionLocalProvider(app.meraki.ui.art.LocalScenePainter provides kotlinx.coroutines.Dispatchers.Unconfined) { 
            MerakiTheme(darkTheme = dark, style = style) {
                Column(Modifier.fillMaxSize().background(Meraki.colors.ground).padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    acts.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { act ->
                                Box(Modifier.weight(1f)) {
                                    CareScene(look, CareStep(act, 0.5f, 0, 5), { time }, true, "cena", Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        } }
        compose.onRoot().captureRoboImage(file)
    }

    private val tree = SpeciesLook("ipe_amarelo", 3, 0, 7L)
    private val shrub = SpeciesLook("roseira", 3, 0, 5L)

    @Test fun organicDay() = sheet(UiStyle.Organic, false, tree, "build/preview/care-organic-day.png")
    @Test fun organicNight() = sheet(UiStyle.Organic, true, shrub, "build/preview/care-organic-night.png")
    @Test fun pixelDay() = sheet(UiStyle.Pixel, false, tree, "build/preview/care-pixel-day.png")
    @Test fun pixelNight() = sheet(UiStyle.Pixel, true, shrub, "build/preview/care-pixel-night.png")
    @Test fun illustratedDay() = sheet(UiStyle.Illustrated, false, tree, "build/preview/care-illustrated-day.png")
    @Test fun illustratedNight() = sheet(UiStyle.Illustrated, true, shrub, "build/preview/care-illustrated-night.png")
    private val palm = SpeciesLook("coqueiro", 4, 0, 9L)
    private val willow = SpeciesLook("salgueiro", 3, 0, 4L)
    private val orchid = SpeciesLook("orquidea", 4, 0, 2L)

    @Test fun palmOrganic() = sheet(UiStyle.Organic, false, palm, "build/preview/care-palm-organic.png")
    @Test fun palmPixel() = sheet(UiStyle.Pixel, false, palm, "build/preview/care-palm-pixel.png")
    @Test fun willowIllustrated() = sheet(UiStyle.Illustrated, false, willow, "build/preview/care-willow-illustrated.png")
    @Test fun orchidOrganic() = sheet(UiStyle.Organic, false, orchid, "build/preview/care-orchid-organic.png")

    @Test fun noPlantOrganic() = sheet(UiStyle.Organic, false, null, "build/preview/care-organic-noplant.png")
    @Test fun noPlantPixel() = sheet(UiStyle.Pixel, false, null, "build/preview/care-pixel-noplant.png")
}
