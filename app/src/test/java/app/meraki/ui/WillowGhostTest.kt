package app.meraki.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.meraki.designsystem.*
import app.meraki.ui.garden.Ghost
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Prévias do salgueiro (3 estilos) e do fantasma com a plaquinha (vão para build/preview). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WillowGhostTest {
    @get:Rule val compose = createComposeRule()
    private val looks = listOf(SpeciesLook("salgueiro", 2, 0, 4L), SpeciesLook("salgueiro", 3, 0, 4L), SpeciesLook("salgueiro", 4, 0, 4L),
        SpeciesLook("salgueiro", 4, 0, 9L), SpeciesLook("salgueiro", 4, 0, 4L, thirsty = true), SpeciesLook("salgueiro", 4, 3, 4L))

    @Test fun willowOrganic() {
        compose.setContent { Canvas(Modifier.fillMaxSize().background(Color(0xFFF5EFE4))) {
            val cw = size.width / 3; val ch = cw * PlantPainter.H / PlantPainter.W
            looks.forEachIndexed { i, l -> PlantPainter.draw(this, l, Offset((i % 3) * cw, (i / 3) * ch), Size(cw, ch)) } } }
        compose.onRoot().captureRoboImage("build/preview/willow-organic.png")
    }
    @Test fun willowTropical() {
        compose.setContent { Canvas(Modifier.fillMaxSize().background(Color(0xFFFFEFD6))) {
            val cw = size.width / 3; val ch = cw * PlantPainter.H / PlantPainter.W
            looks.forEachIndexed { i, l -> PlantPainter.draw(this, l, Offset((i % 3) * cw, (i / 3) * ch), Size(cw, ch), tropical = true) } } }
        compose.onRoot().captureRoboImage("build/preview/willow-tropical.png")
    }
    @Test fun willowPixel() {
        compose.setContent { PixelArt("willow", SpeciesArt.W * 3, SpeciesArt.H * 2, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
            looks.forEachIndexed { i, l -> SpeciesArt.draw(this, (i % 3) * SpeciesArt.W, (i / 3 + 1) * SpeciesArt.H, l) } } }
        compose.onRoot().captureRoboImage("build/preview/willow-pixel.png")
    }
    private fun ghost(style: UiStyle, dark: Boolean, file: String) {
        compose.setContent { MerakiTheme(darkTheme = dark, style = style) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(200.dp).background(if (dark) Color(0xFF1C2230) else Color(0xFFEAF1F4))) {
                Ghost(maxWidth, maxHeight, maxWidth / 90)
            } } }
        compose.onRoot().captureRoboImage(file)
    }
    @Test fun ghostOrganic() = ghost(UiStyle.Organic, false, "build/preview/ghost-organic.png")
    @Test fun ghostNight() = ghost(UiStyle.Organic, true, "build/preview/ghost-organic-night.png")
    @Test fun ghostPixel() = ghost(UiStyle.Pixel, false, "build/preview/ghost-pixel.png")
    @Test fun ghostIllustrated() = ghost(UiStyle.Illustrated, false, "build/preview/ghost-illustrated.png")

    @Test fun groundLeavesTropical() {
        val keys = listOf("goiabeira", "salgueiro", "mangueira", "carvalho", "ipe_amarelo", "cerejeira", "coqueiro", "alecrim_dourado", "girassol")
        compose.setContent { Canvas(Modifier.fillMaxSize().background(Color(0xFF7DB85A))) {
            val cw = size.width / 3; val ch = cw * PlantPainter.H / PlantPainter.W
            keys.forEachIndexed { i, k -> PlantPainter.draw(this, SpeciesLook(k, if (i % 2 == 0) 3 else 2, 0, 5L + i), Offset((i % 3) * cw, (i / 3) * ch), Size(cw, ch), tropical = true) } } }
        compose.onRoot().captureRoboImage("build/preview/ground-leaves.png")
    }
}
