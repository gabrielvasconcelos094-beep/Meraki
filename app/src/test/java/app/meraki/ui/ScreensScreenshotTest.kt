package app.meraki.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.navigation.Destination
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Capturas das telas em claro e escuro, com data fixa.
 * `./gradlew recordRoborazziDebug` grava as referências; `verifyRoborazziDebug` compara.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val day = LocalDate.of(2026, 12, 8)

    private fun capture(destination: Destination, dark: Boolean) {
        compose.setContent {
            MerakiTheme(darkTheme = dark) { MerakiApp(today = day, initial = destination) }
        }
        val theme = if (dark) "escuro" else "claro"
        compose.onRoot().captureRoboImage("screenshots/${destination.name.lowercase()}-$theme.png")
    }

    @Test fun todayLight() = capture(Destination.Today, dark = false)
    @Test fun todayDark() = capture(Destination.Today, dark = true)
    @Test fun projectsLight() = capture(Destination.Projects, dark = false)
    @Test fun journalLight() = capture(Destination.Journal, dark = false)
}
