package app.meraki.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.navigation.Destination
import com.github.takahirom.roborazzi.captureRoboImage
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

    private fun capture(destination: Destination, dark: Boolean, empty: Boolean = false) {
        val store = MerakiStore(folder.newFolder())
        if (!empty) store.save(SampleData.data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        compose.setContent {
            MerakiTheme(darkTheme = dark) { MerakiApp(repo, fixedToday = SampleData.today, initial = destination) }
        }
        val theme = if (dark) "escuro" else "claro"
        val suffix = if (empty) "-vazio" else ""
        compose.onRoot().captureRoboImage("screenshots/${destination.name.lowercase()}-$theme$suffix.png")
    }

    @Test fun todayLight() = capture(Destination.Today, dark = false)
    @Test fun todayDark() = capture(Destination.Today, dark = true)
    @Test fun todayEmpty() = capture(Destination.Today, dark = false, empty = true)
    @Test fun projectsLight() = capture(Destination.Projects, dark = false)
    @Test fun gardenLight() = capture(Destination.Garden, dark = false)
    @Test fun gardenDark() = capture(Destination.Garden, dark = true)
    @Test fun gardenEmpty() = capture(Destination.Garden, dark = false, empty = true)
    @Test fun journalLight() = capture(Destination.Journal, dark = false)
}
