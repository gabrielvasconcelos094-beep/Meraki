package app.meraki.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.meraki.data.MerakiRepository
import app.meraki.ui.navigation.Destination
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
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

/** Telas de análise do Balanço, numa janela alta para caberem inteiras. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2300dp-xxhdpi")
class InsightsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private fun shot(name: String, dark: Boolean = false, steps: () -> Unit) {
        val store = MerakiStore(folder.newFolder())
        store.save(SampleData.insights)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        compose.setContent { MerakiTheme(darkTheme = dark) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Week) } }
        compose.onNodeWithText("Balanço").performClick()
        steps()
        compose.waitForIdle()
        captureScreenRoboImage("screenshots/balanco-$name-${if (dark) "escuro" else "claro"}.png")
    }

    @Test fun tags() = shot("marcadores") { compose.onNodeWithText("Marcadores").performClick(); compose.onNodeWithText("Cansaço").performClick() }
    @Test fun item() = shot("item") { compose.onNodeWithText("Por item").performClick(); compose.onNodeWithText("Piano").performClick() }
    @Test fun time() = shot("horarios") { compose.onNodeWithText("Horários").performClick(); compose.onNodeWithText("Piano").performClick() }
    @Test fun item26() = shot("item26") { compose.onNodeWithText("Por item").performClick(); compose.onNodeWithText("26 sem").performClick(); compose.onNodeWithText("Piano").performClick() }
    @Test fun itemDark() = shot("item", dark = true) { compose.onNodeWithText("Por item").performClick(); compose.onNodeWithText("Piano").performClick() }
    @Test fun timeDark() = shot("horarios", dark = true) { compose.onNodeWithText("Horários").performClick() }
}
