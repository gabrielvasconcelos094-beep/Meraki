package app.meraki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.meraki.designsystem.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Folha de prévia das plantas: cada espécie em cada estágio. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PixelPreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun plantSheet() {
        val colors = ProjectPalette.all
        compose.setContent {
            PixelArt("sheet", PlantArt.W * 6 + 6, PlantArt.H * 5 + 10, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
                PlantKind.entries.forEachIndexed { row, kind ->
                    for (stage in 0..5) {
                        val c = colors[(row * 3 + stage) % colors.size]
                        val look = PlantLook(seed = row * 31L + stage, stage = stage.coerceAtMost(4), blossoms = 3 + row % 3, open = 2, resting = stage == 5, flower = c.accent.px(), pot = colors[(row * 5 + stage + 7) % colors.size].accent.px(), kind = kind)
                        PlantArt.draw(this, 1 + stage * PlantArt.W, (row + 1) * PlantArt.H + 1, look)
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/plants.png")
    }
}
