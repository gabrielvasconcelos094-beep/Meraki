package app.meraki.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.meraki.designsystem.UiStyle
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.navigation.Destination
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Capturas das telas com dados de exemplo, em claro e escuro, com data fixa.
 * `./gradlew recordRoborazziDebug` grava as referências em app/screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private fun capture(destination: Destination, dark: Boolean, empty: Boolean = false, open: OpenRequest? = null, name: String? = null, data: app.meraki.core.model.MerakiData = SampleData.data, style: UiStyle = UiStyle.Organic, then: (() -> Unit)? = null) {
        val store = MerakiStore(folder.newFolder())
        if (!empty) store.save(data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        compose.setContent {
            MerakiTheme(darkTheme = dark, style = style) { MerakiApp(repo, fixedToday = SampleData.today, initial = destination, open = open) }
        }
        val theme = (if (style == UiStyle.Pixel) "pixel-" else "") + (if (dark) "escuro" else "claro")
        val suffix = if (empty) "-vazio" else ""
        val file = "screenshots/${name ?: destination.name.lowercase()}-$theme$suffix.png"
        // A vergonha abre por cima de tudo (outra janela): captura a tela inteira.
        if (then != null) { then(); compose.waitForIdle(); captureScreenRoboImage(file); return }
        if (name == "vergonha") { compose.mainClock.autoAdvance = false; compose.mainClock.advanceTimeBy(2200); captureScreenRoboImage(file) } else compose.onRoot().captureRoboImage(file)
    }

    @Test fun scheduleLight() = capture(Destination.Week, dark = false, open = OpenRequest("schedule", 1), name = "cronograma")
    @Test fun weekLight() = capture(Destination.Week, dark = false, name = "semana")
    @Test fun weekDark() = capture(Destination.Week, dark = true, name = "semana")
    @Test fun focusLight() = capture(Destination.Today, dark = false, open = OpenRequest("focus", 1), name = "foco")
    @Test fun shame() = capture(Destination.Garden, dark = false, name = "vergonha", data = SampleData.dead)
    @Test fun todayLight() = capture(Destination.Today, dark = false)
    @Test fun todayDark() = capture(Destination.Today, dark = true)
    @Test fun todayEmpty() = capture(Destination.Today, dark = false, empty = true)
    @Test fun projectsLight() = capture(Destination.Projects, dark = false)
    @Test fun gardenLight() = capture(Destination.Garden, dark = false)
    @Test fun gardenDark() = capture(Destination.Garden, dark = true)
    @Test fun gardenEmpty() = capture(Destination.Garden, dark = false, empty = true)
    @Test fun journalLight() = capture(Destination.Journal, dark = false)
    @Test fun markSheet() = capture(Destination.Today, dark = false, name = "registro") {
        compose.onAllNodesWithContentDescription("Registrar Leitura antes de dormir")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Não feito").performClick()
    }
    @Test fun todayPixel() = capture(Destination.Today, dark = false, style = UiStyle.Pixel)
    @Test fun gardenPixel() = capture(Destination.Garden, dark = false, style = UiStyle.Pixel)
    @Test fun settingsLight() = capture(Destination.Today, dark = false, name = "ajustes") {
        compose.onNodeWithContentDescription("Ajustes").performClick()
    }
}
