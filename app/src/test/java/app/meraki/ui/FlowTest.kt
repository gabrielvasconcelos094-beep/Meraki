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
        compose.onNodeWithContentDescription("Marcar Comprar sementes: feito, não fiz ou vazio").performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
        // Ao concluir, abre a caixinha do diário.
        compose.onNodeWithText("O que você fez?").assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasText("Conte um pouco: o que avançou, o que aprendeu…")).performTextInput("Comprei sementes de manjericão.")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        assertEquals("Comprei sementes de manjericão.", repo.data.value.liveEntries.single().note)
    }

    @Test fun taskTimeIsSavedAndEditable() {
        val repo = start()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Reunião")
        compose.onNodeWithText("Escolher horário").performScrollTo().performClick()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        assertEquals(9 * 60, repo.data.value.liveTasks.single().startMinute)
        // Ao editar e salvar de novo, o horário continua.
        compose.onNodeWithText("Reunião").performClick()
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        assertEquals(9 * 60, repo.data.value.liveTasks.single().startMinute)
    }

    @Test fun taskOnTodayCyclesDoneMissedEmpty() {
        val repo = start()
        repo.updateSettings { it.copy(askOnDone = false) }
        repo.saveTask(null) { it.copy(title = "Ligar para a gráfica", plannedDate = SampleData.today) }
        val mark = compose.onNodeWithContentDescription("Marcar Ligar para a gráfica: feito, não fiz ou vazio")
        mark.performClick() // ✓
        assertEquals(1, repo.data.value.liveEntries.size)
        mark.performClick() // ✗
        assertEquals(0, repo.data.value.liveEntries.size)
        val miss = repo.data.value.openMisses.single()
        assertEquals(repo.data.value.liveTasks.single().id, miss.taskId)
        // Continua no dia, marcada com o X, em vez de sumir.
        assertEquals(SampleData.today, repo.data.value.liveTasks.single().plannedDate)
        compose.onNodeWithText("não fiz · na reposição", substring = true).assertIsDisplayed()
        mark.performClick() // vazio
        assertEquals(0, repo.data.value.openMisses.size)
        assertEquals(0, repo.data.value.liveEntries.size)
    }

    @Test fun practiceOnTodayCyclesDoneMissedEmpty() {
        val repo = start()
        repo.updateSettings { it.copy(askOnDone = false) }
        repo.savePractice(null) { it.copy(title = "Alongar", rhythm = app.meraki.core.model.Rhythm(app.meraki.core.model.RhythmKind.Daily), startDate = SampleData.today.minusWeeks(1)) }
        val mark = compose.onNodeWithContentDescription("Marcar Alongar: feito, não fiz ou vazio")
        mark.performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
        mark.performClick()
        assertEquals(0, repo.data.value.liveEntries.size)
        assertEquals(SampleData.today, repo.data.value.openMisses.single().day)
        mark.performClick()
        assertEquals(0, repo.data.value.openMisses.size)
    }

    @Test fun scheduleOpensFromTheWeekTab() {
        val repo = start()
        repo.savePractice(null) { it.copy(title = "Piano", rhythm = app.meraki.core.model.Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.WEDNESDAY), slots = listOf(app.meraki.core.model.Slot(1, 7 * 60), app.meraki.core.model.Slot(3, 7 * 60))) }
        compose.onNodeWithContentDescription("Semana").performClick()
        compose.onNodeWithText("Ver cronograma semanal").performScrollTo().performClick()
        compose.onNodeWithText("Cronograma semanal").assertIsDisplayed()
        compose.onNodeWithContentDescription("Prévia do cronograma semanal").assertExists()
        compose.onNodeWithText("seg, qua 07:00–08:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Exportar PDF").assertIsDisplayed()
    }

    @Test fun makeUpDaysCanBeChosenInTheWeekTab() {
        val repo = start()
        compose.onNodeWithContentDescription("Semana").performClick()
        compose.onNodeWithText("Dias da semana para repor").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("qua").performScrollTo().performClick()
        assertEquals(setOf(3, 6), repo.data.value.settings.makeUpDays)
    }

    @Test fun weekCirclesCycleDoneMissedEmpty() {
        val repo = start()
        repo.updateSettings { it.copy(askOnDone = false) }
        repo.savePractice(null) { it.copy(title = "Inglês", rhythm = app.meraki.core.model.Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY), startDate = SampleData.today.minusWeeks(1)) }
        compose.onNodeWithContentDescription("Semana").performClick()
        compose.onNodeWithText("Inglês").assertIsDisplayed()
        // Quarta não é dia dessa prática: cinza e sem toque.
        compose.onNodeWithContentDescription("quarta, não é dia").assertIsNotEnabled()
        val monday = compose.onNodeWithContentDescription("segunda, em aberto")
        monday.performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
        compose.onNodeWithContentDescription("segunda, feito").performClick()
        assertEquals(0, repo.data.value.liveEntries.size)
        assertEquals(1, repo.data.value.openMisses.size)
        // A falta vai para a reposição.
        compose.onNodeWithText("Reposição").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("segunda, não feito").performClick()
        assertEquals(0, repo.data.value.openMisses.size)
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
