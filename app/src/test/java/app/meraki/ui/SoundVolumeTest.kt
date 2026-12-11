package app.meraki.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import app.meraki.core.model.sound.SoundLayer
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.focus.SoundDraft
import app.meraki.ui.focus.SoundPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Controles de volume individuais do ambiente sonoro: cada barra tem de mexer no volume do seu próprio som, sempre. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1900dp-xxhdpi")
class SoundVolumeTest {
    @get:Rule val compose = createComposeRule()

    private fun panel(draft: SoundDraft) {
        compose.setContent { MerakiTheme(darkTheme = false) { SoundPanel(draft, previewing = false, onPreview = {}, audition = {}, changed = {}) } }
    }

    private fun tapBar(sound: String, fraction: Float) {
        compose.onNodeWithContentDescription("Volume de $sound").performTouchInput { click(Offset(width * fraction, centerY)) }
        compose.waitForIdle()
    }

    private fun DraftVolumes(d: SoundDraft) = d.layers.associate { it.key to it.volume }

    @Test fun barKeepsDrivingItsOwnSoundAfterAnotherIsRemoved() {
        val draft = SoundDraft(listOf(SoundLayer("rain", 60), SoundLayer("frogs", 70)), 80, emptyList(), false)
        panel(draft)
        compose.onAllNodesWithText("Chuva leve")[0].performClick()        // sai a chuva: a barra dos sapos passa para a primeira linha
        compose.waitForIdle()
        tapBar("Sapos", 0.21f)
        assertEquals(20, DraftVolumes(draft)["frogs"])
        tapBar("Sapos", 0.91f)
        assertEquals(90, DraftVolumes(draft)["frogs"])
    }

    @Test fun barFollowsTheSoundWhenSingleModeSwapsIt() {
        val draft = SoundDraft(listOf(SoundLayer("rain", 60)), 80, emptyList(), false)
        panel(draft)
        compose.onNodeWithText("Animais").performClick()
        compose.onNodeWithText("Sapos").performClick()             // um som por vez: sapos tomam o lugar da chuva
        compose.waitForIdle()
        tapBar("Sapos", 0.31f)
        assertEquals(setOf("frogs"), DraftVolumes(draft).keys)
        assertEquals(30, DraftVolumes(draft)["frogs"])
    }

    @Test fun repeatedUpAndDownAlwaysLands() {
        val draft = SoundDraft(listOf(SoundLayer("rain", 50), SoundLayer("birds", 50), SoundLayer("frogs", 50)), 80, emptyList(), false)
        panel(draft)
        repeat(4) { i ->
            tapBar("Pássaros", 0.91f); assertEquals(90, DraftVolumes(draft)["birds"])
            tapBar("Pássaros", 0.11f); assertEquals(10, DraftVolumes(draft)["birds"])
            assertEquals(50, DraftVolumes(draft)["rain"])
        }
    }
}
