package app.meraki.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

/**
 * Folha de prévia das plantas ilustradas (estilo orgânico): cada espécie em semente, muda, jovem,
 * adulta e auge, e depois doente, muito doente e morta. Vai para build/preview, não é referência.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PlantGalleryTest {
    @get:Rule val compose = createComposeRule()

    private fun sheet(keys: List<String>, file: String) {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFF5EFE4))) {
                val cols = 8
                val cw = size.width / cols
                val ch = cw * PlantPainter.H / PlantPainter.W
                keys.forEachIndexed { row, key ->
                    for (col in 0 until cols) {
                        val stage = if (col < 5) col else 3
                        val health = if (col < 5) 0 else col - 4
                        PlantPainter.draw(this, SpeciesLook(key, stage, health, 7L + row), Offset(col * cw, row * ch), Size(cw, ch))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun gallery1() = sheet(SpeciesArt.keys.take(8), "build/preview/plants1.png")
    @Test fun gallery2() = sheet(SpeciesArt.keys.drop(8).take(7), "build/preview/plants2.png")
    @Test fun gallery3() = sheet(SpeciesArt.keys.drop(15), "build/preview/plants3.png")

    /** Prancha ampliada: algumas espécies no auge, uma com sede, para conferir o detalhe. */
    @Test fun closeUp() {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFF5EFE4))) {
                val looks = listOf(
                    SpeciesLook("mangueira", 4, 0, 3), SpeciesLook("ipe_rosa", 4, 0, 4),
                    SpeciesLook("roseira", 4, 0, 5), SpeciesLook("girassol", 4, 0, 6),
                    SpeciesLook("laranjeira", 3, 0, 7), SpeciesLook("laranjeira", 3, 0, 7, thirsty = true),
                )
                val cw = size.width / 2; val ch = cw * PlantPainter.H / PlantPainter.W
                looks.forEachIndexed { i, l -> PlantPainter.draw(this, l, Offset((i % 2) * cw, (i / 2) * ch), Size(cw, ch)) }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/closeup.png")
    }

    /** Árvores e plantas no auge, em tamanho grande. */
    private fun big(looks: List<SpeciesLook>, file: String) {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFF5EFE4))) {
                val cw = size.width / 3; val ch = cw * PlantPainter.H / PlantPainter.W
                looks.forEachIndexed { i, l -> PlantPainter.draw(this, l, Offset((i % 3) * cw, (i / 3) * ch), Size(cw, ch)) }
            }
        }
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun trees() = big(
        listOf("mangueira", "jaqueira", "laranjeira", "goiabeira", "cajueiro", "flamboyant", "ipe_amarelo", "ipe_rosa", "laranjeira").mapIndexed { i, k ->
            SpeciesLook(k, if (i == 8) 2 else 4, 0, 3L + i)
        },
        "build/preview/trees.png",
    )

    private val newTrees = listOf("coqueiro", "palmeira_real", "salgueiro", "carvalho", "cerejeira", "coqueiro")

    @Test fun newTreesBig() = big(newTrees.mapIndexed { i, k -> SpeciesLook(k, if (i == 5) 3 else 4, 0, 5L + i) }, "build/preview/new-trees.png")

    private val focusTrees = listOf("salgueiro", "carvalho", "cerejeira", "ipe_amarelo", "ipe_rosa", "goiabeira")

    @Test fun focusTreesBig() = big(focusTrees.mapIndexed { i, k -> SpeciesLook(k, 4, 0, 5L + i) }, "build/preview/focus-trees.png")

    @Test fun focusTreesTropicalBig() {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFFFEFD6))) {
                val cw = size.width / 3; val ch = cw * PlantPainter.H / PlantPainter.W
                focusTrees.forEachIndexed { i, k -> PlantPainter.draw(this, SpeciesLook(k, 4, 0, 5L + i), Offset((i % 3) * cw, (i / 3) * ch), Size(cw, ch), tropical = true) }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/focus-trees-tropical.png")
    }

    @Test fun newTreesTropicalBig() {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFFFEFD6))) {
                val cw = size.width / 3; val ch = cw * PlantPainter.H / PlantPainter.W
                newTrees.forEachIndexed { i, k -> PlantPainter.draw(this, SpeciesLook(k, if (i == 5) 3 else 4, 0, 5L + i), Offset((i % 3) * cw, (i / 3) * ch), Size(cw, ch), tropical = true) }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/new-trees-tropical.png")
    }

    @Test fun smallPlants() = big(
        listOf("roseira", "girassol", "margarida", "lirio", "begonia", "cacto", "alecrim_dourado", "mangueira", "ipe_amarelo").mapIndexed { i, k ->
            SpeciesLook(k, 4, if (i == 7) 2 else if (i == 8) 3 else 0, 3L + i, thirsty = false)
        },
        "build/preview/small.png",
    )

    /** Jardim ilustrado: as espécies no auge, saudáveis, no estilo tropical. */
    private fun tropical(keys: List<String>, file: String) {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFFFEFD6))) {
                val cols = 4; val cw = size.width / cols; val ch = cw * PlantPainter.H / PlantPainter.W
                keys.forEachIndexed { i, k ->
                    PlantPainter.draw(this, SpeciesLook(k, 4, 0, 7L + i), Offset((i % cols) * cw, (i / cols) * ch), Size(cw, ch), tropical = true)
                }
            }
        }
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun tropical1() = tropical(SpeciesArt.keys.take(8), "build/preview/tropical1.png")
    @Test fun tropical2() = tropical(SpeciesArt.keys.drop(8).take(8), "build/preview/tropical2.png")
    @Test fun tropical3() = tropical(SpeciesArt.keys.drop(16), "build/preview/tropical3.png")

    /** Jardim ilustrado: cada espécie em semente, muda, jovem, adulta, auge, doente, muito doente e morta. */
    private fun tropicalStages(keys: List<String>, file: String) {
        compose.setContent {
            Canvas(Modifier.fillMaxSize().background(Color(0xFFFFEFD6))) {
                val cols = 8; val cw = size.width / cols; val ch = cw * PlantPainter.H / PlantPainter.W
                keys.forEachIndexed { row, key ->
                    for (col in 0 until cols) {
                        val stage = if (col < 5) col else 3
                        val health = if (col < 5) 0 else col - 4
                        PlantPainter.draw(this, SpeciesLook(key, stage, health, 7L + row), Offset(col * cw, row * ch), Size(cw, ch), tropical = true)
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun tropicalStages1() = tropicalStages(SpeciesArt.keys.take(8), "build/preview/tropical-stages1.png")
    @Test fun tropicalStages2() = tropicalStages(SpeciesArt.keys.drop(8).take(7), "build/preview/tropical-stages2.png")
    @Test fun tropicalStages3() = tropicalStages(SpeciesArt.keys.drop(15), "build/preview/tropical-stages3.png")

    /** Jardim ilustrado com seis plantas saudáveis (flores e frutos), de dia e de noite. */
    private fun tropicalGarden(night: Boolean, file: String) {
        compose.setContent {
            Canvas(Modifier.fillMaxSize()) {
                val units = 150
                val items = listOf("ipe_amarelo", "mangueira", "girassol", "roseira", "flamboyant", "lirio").mapIndexed { i, k ->
                    SceneItem.Tree("a$i", SpeciesLook(k, if (i == 2) 4 else 4, 0, 11L + i))
                }
                val (h, slots) = GardenScene.layout(units, items)
                val k = size.width / units
                val spec = GardenSpec(items, 9, 3, night, illustrated = true)
                OrganicScenes.garden(this, units, h, k, 0f, spec, slots)
            }
        }
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun tropicalGardenDay() = tropicalGarden(false, "build/preview/tropical-garden-day.png")
    @Test fun tropicalGardenNight() = tropicalGarden(true, "build/preview/tropical-garden-night.png")
}
