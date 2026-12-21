package app.meraki.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import app.meraki.core.model.sound.SoundLayer
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
import app.meraki.designsystem.UiStyle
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

/** Tela de foco inteira (alta), com uma mistura de sons escolhida, nos três estilos. Vai para build/preview. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1900dp-xxhdpi")
class FocusSoundShotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private fun shot(style: UiStyle, file: String) {
        val data = SampleData.data.let { it.copy(settings = it.settings.copy(soundMix = listOf(SoundLayer("rain", 60), SoundLayer("birds", 35)))) }
        val store = MerakiStore(folder.newFolder()); store.save(data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        compose.setContent { androidx.compose.runtime.CompositionLocalProvider(app.meraki.ui.art.LocalScenePainter provides kotlinx.coroutines.Dispatchers.Unconfined) { MerakiTheme(darkTheme = false, style = style) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today, open = OpenRequest("focus", 1)) } } }
        compose.onRoot().captureRoboImage(file)
        compose.onNodeWithText("Configurar ambiente sonoro").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(file.replace(".png", "-folha.png"))
    }

    @Test fun organic() = shot(UiStyle.Organic, "build/preview/foco-som-organico.png")
    @Test fun pixel() = shot(UiStyle.Pixel, "build/preview/foco-som-pixel.png")
    @Test fun illustrated() = shot(UiStyle.Illustrated, "build/preview/foco-som-ilustrado.png")
}
