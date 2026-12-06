package app.meraki.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fluxos de ponta a ponta pela interface, a partir de um app vazio. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FlowTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private fun start(): MerakiRepository {
        val repo = MerakiRepository(MerakiStore(folder.newFolder()), CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        compose.setContent { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today) } }
        return repo
    }

    @Test fun addTaskFromTodayAndComplete() {
        val repo = start()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Comprar sementes")
        compose.onNodeWithText("Salvar").performClick()
        compose.onNodeWithText("Comprar sementes").assertIsDisplayed()
        assertEquals(SampleData.today, repo.data.value.liveTasks.single().plannedDate)
        compose.onNodeWithContentDescription("Concluir").performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
    }

    @Test fun createAreaAndProjectThenPractice() {
        val repo = start()
        compose.onNodeWithContentDescription("Projetos").performClick()
        compose.onNodeWithText("Nova área").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Saúde")
        compose.onNodeWithText("Salvar").performClick()
        compose.onNodeWithText("Saúde").assertIsDisplayed()
        compose.onNodeWithContentDescription("Novo projeto em Saúde").performClick()
        compose.onNode(hasSetTextAction() and hasText("Nome do projeto")).performTextInput("Meia maratona")
        compose.onNodeWithText("Salvar").performClick()
        // Depois de criar, o app abre o projeto.
        compose.onNodeWithText("Adicionar prática").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("O que você quer cultivar?")).performTextInput("Corrida")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        val data = repo.data.value
        assertEquals(data.liveAreas.single().id, data.liveProjects.single().areaId)
        assertEquals(data.liveProjects.single().id, data.livePractices.single().projectId)
        compose.onNodeWithText("Corrida").assertIsDisplayed()
    }

    @Test fun writeANoteInTheJournal() {
        val repo = start()
        compose.onNodeWithContentDescription("Diário").performClick()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que aconteceu? Como foi?")).performTextInput("Um bom dia de estudo.")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.onNodeWithText("Um bom dia de estudo.").assertIsDisplayed()
        assertEquals(1, repo.data.value.liveEntries.size)
    }
}
