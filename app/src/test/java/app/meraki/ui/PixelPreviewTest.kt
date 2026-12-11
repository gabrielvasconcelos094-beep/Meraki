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

    /** Cada espécie: estágios 1 a 4 saudável, depois doente, muito doente e morta (no estágio 3). */
    @Test fun speciesSheet() {
        compose.setContent {
            val cols = 7; val rows = SpeciesArt.keys.size
            PixelArt("species", SpeciesArt.W * cols, SpeciesArt.H * 8, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
                SpeciesArt.keys.take(8).forEachIndexed { row, key ->
                    for (col in 0 until cols) {
                        val stage = if (col < 4) col + 1 else 3
                        val health = if (col < 4) 0 else col - 3
                        SpeciesArt.draw(this, col * SpeciesArt.W, (row + 1) * SpeciesArt.H, SpeciesLook(key, stage, health, 7L + row))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/species1.png")
    }

    @Test fun speciesSheet2() {
        compose.setContent {
            val cols = 7
            PixelArt("species2", SpeciesArt.W * cols, SpeciesArt.H * 7, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
                SpeciesArt.keys.drop(8).take(7).forEachIndexed { row, key ->
                    for (col in 0 until cols) {
                        val stage = if (col < 4) col + 1 else 3
                        val health = if (col < 4) 0 else col - 3
                        SpeciesArt.draw(this, col * SpeciesArt.W, (row + 1) * SpeciesArt.H, SpeciesLook(key, stage, health, 7L + row))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/species2.png")
    }

    @Test fun speciesSheet3() {
        val keys = SpeciesArt.keys.drop(15)
        compose.setContent {
            val cols = 7
            PixelArt("species3", SpeciesArt.W * cols, SpeciesArt.H * keys.size, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
                keys.forEachIndexed { row, key ->
                    for (col in 0 until cols) {
                        val stage = if (col < 4) col + 1 else 3
                        val health = if (col < 4) 0 else col - 3
                        SpeciesArt.draw(this, col * SpeciesArt.W, (row + 1) * SpeciesArt.H, SpeciesLook(key, stage, health, 7L + row))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/species3.png")
    }

    @Test fun newTreesPixelBig() {
        val keys = listOf("coqueiro", "palmeira_real", "salgueiro", "carvalho", "cerejeira", "coqueiro")
        compose.setContent {
            PixelArt("trees-big", SpeciesArt.W * 3, SpeciesArt.H * 2, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
                keys.forEachIndexed { i, k -> SpeciesArt.draw(this, (i % 3) * SpeciesArt.W, (i / 3 + 1) * SpeciesArt.H, SpeciesLook(k, if (i == 5) 3 else 4, 0, 5L + i)) }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/new-trees-pixel.png")
    }

    @Test fun focusTreesPixelBig() {
        val keys = listOf("salgueiro", "carvalho", "cerejeira", "ipe_amarelo", "ipe_rosa", "goiabeira")
        compose.setContent {
            PixelArt("focus-big", SpeciesArt.W * 3, SpeciesArt.H * 2, Modifier.fillMaxSize().background(Color(0xFFFBF3DC))) {
                keys.forEachIndexed { i, k -> SpeciesArt.draw(this, (i % 3) * SpeciesArt.W, (i / 3 + 1) * SpeciesArt.H, SpeciesLook(k, 4, 0, 5L + i)) }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/focus-trees-pixel.png")
    }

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
