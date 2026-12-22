package app.meraki.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.meraki.MainActivity
import app.meraki.MerakiApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** O app inteiro, com a tela girando (ou o tema mudando) no meio do que se escreve. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RecreateTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val repo get() = (compose.activity.application as MerakiApplication).repository

    @Test fun aHalfWrittenTaskSurvivesARotation() {
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Comprar sementes")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("Comprar sementes")).assertExists()
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("Comprar sementes", repo.data.value.liveTasks.single().title)
    }

    @Test fun switchingTabsKeepsWhatWasTyped() {
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Podar a roseira")
        compose.onNodeWithText("Registro").performClick()
        compose.onNodeWithText("Atividade").performClick()
        compose.onNode(hasSetTextAction() and hasText("Podar a roseira")).assertExists()
    }

    @Test fun closingAHalfWrittenFormAsksFirst() {
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Regar")
        compose.onNodeWithContentDescription("Arraste", substring = true).let { }
        compose.onNode(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Dismiss)).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.Dismiss)
        compose.waitForIdle()
        compose.onNodeWithText("Descartar o que você escreveu?").assertExists()
        compose.onNodeWithText("Continuar editando").performClick()
        compose.onNode(hasSetTextAction() and hasText("Regar")).assertExists()
    }
}
