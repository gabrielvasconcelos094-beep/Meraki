package app.meraki.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.navigation.Destination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fluxos de ponta a ponta pela interface, a partir de um app vazio. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FlowTest {
    @get:Rule val compose = createComposeRule()

    /** As cenas são pintadas na própria linha do teste: assim nenhuma pintura sobra para o teste seguinte. */
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        androidx.compose.runtime.CompositionLocalProvider(app.meraki.ui.art.LocalScenePainter provides Dispatchers.Unconfined, content = content)
    }

    @get:Rule val folder = TemporaryFolder()

    private fun start(): MerakiRepository {
        val repo = MerakiRepository(MerakiStore(folder.newFolder()), CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today) } }
        return repo
    }

    @Test fun addTaskFromTodayAndComplete() {
        val repo = start()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Comprar sementes")
        compose.onNodeWithText("Salvar").performClick()
        compose.onNodeWithText("Comprar sementes").assertIsDisplayed()
        assertEquals(SampleData.today, repo.data.value.liveTasks.single().plannedDate)
        // O toque no círculo abre os três estados; "Feito" já registra.
        compose.onNodeWithContentDescription("Registrar Comprar sementes").performClick()
        compose.onNodeWithContentDescription("Feito").performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
        // A descrição é opcional e fica no registro ao fechar.
        compose.onNode(hasSetTextAction() and hasText("Como foi? (opcional)")).performTextInput("Comprei sementes de manjericão.")
        compose.onNodeWithText("Pronto").performScrollTo().performClick()
        compose.waitForIdle()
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

    @Test fun taskOnTodayHasThreeStatesInOneSheet() {
        val repo = start()
        repo.saveTask(null) { it.copy(title = "Ligar para a gráfica", plannedDate = SampleData.today) }
        compose.onNodeWithContentDescription("Registrar Ligar para a gráfica").performClick()
        compose.onNodeWithContentDescription("Feito").performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
        // Trocar para "Não feito" na mesma folha, sem fechar nada.
        compose.onNodeWithContentDescription("Não feito").performClick()
        assertEquals(0, repo.data.value.liveEntries.size)
        assertEquals(repo.data.value.liveTasks.single().id, repo.data.value.openMisses.single().taskId)
        compose.onNode(hasSetTextAction() and hasText("O que impediu? (opcional)")).performTextInput("Recebi uma visita")
        compose.onNodeWithText("Novo marcador").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Ex.: Visita, Cansaço, Imprevisto")).performTextInput("Visita")
        compose.onNodeWithText("Adicionar").performScrollTo().performClick()
        compose.onNodeWithText("Pronto").performScrollTo().performClick()
        compose.waitForIdle()
        val miss = repo.data.value.openMisses.single()
        assertEquals("Recebi uma visita", miss.note)
        assertEquals(listOf(repo.data.value.liveTags.single().id), miss.tagIds)
        // Continua no dia, marcada com o X.
        assertEquals(SampleData.today, repo.data.value.liveTasks.single().plannedDate)
        compose.onNodeWithText("na reposição", substring = true).assertIsDisplayed()
        // Neutro: não é falha, a atividade fica pendente.
        compose.onNodeWithContentDescription("Registrar Ligar para a gráfica").performClick()
        compose.onNodeWithContentDescription("Hoje não").performClick()
        assertEquals(0, repo.data.value.openMisses.size)
        assertEquals(1, repo.data.value.liveSkips.size)
        compose.onNodeWithText("Limpar").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(0, repo.data.value.liveSkips.size)
    }

    @Test fun weeklyPracticeNeutralDayIsNotAFailure() {
        val repo = start()
        repo.savePractice(null) { it.copy(title = "Literatura", rhythm = app.meraki.core.model.Rhythm(app.meraki.core.model.RhythmKind.TimesPerWeek, 4), startDate = SampleData.today.minusWeeks(1)) }
        compose.onNodeWithContentDescription("Registrar Literatura").performClick()
        compose.onNodeWithContentDescription("Hoje não").performClick()
        compose.onNodeWithText("A meta da semana (4×) continua", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Pronto").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(0, repo.data.value.openMisses.size)
        assertEquals(app.meraki.core.model.Mark.Neutral, app.meraki.core.model.Records.practice(repo.data.value, repo.data.value.livePractices.single().id, SampleData.today))
    }

    @Test fun scheduleOpensFromTheWeekTab() {
        val repo = start()
        repo.savePractice(null) { it.copy(title = "Piano", rhythm = app.meraki.core.model.Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.WEDNESDAY), slots = listOf(app.meraki.core.model.Slot(1, 7 * 60), app.meraki.core.model.Slot(3, 7 * 60))) }
        compose.onNodeWithContentDescription("Semana").performClick()
        // Rolar só até o botão aparecer o deixa sob a barra flutuante: aciona pelo semântico.
        compose.onNodeWithText("Ver cronograma semanal").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithText("Cronograma semanal").assertIsDisplayed()
        compose.onNodeWithTag("schedule-grid").assertExists()
        compose.onNodeWithText("seg, qua 07:00–08:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Exportar PDF").assertIsDisplayed()
    }

    @Test fun makeUpDaysCanBeChosenInTheWeekTab() {
        val repo = start()
        compose.onNodeWithContentDescription("Semana").performClick()
        compose.onNodeWithText("Reposições", substring = true).performClick()
        compose.onNodeWithText("Dias da semana para repor").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("qua").performScrollTo().performClick()
        assertEquals(setOf(3, 6), repo.data.value.settings.makeUpDays)
    }

    @Test fun weekCirclesOpenTheSameThreeStates() {
        val repo = start()
        repo.savePractice(null) { it.copy(title = "Inglês", rhythm = app.meraki.core.model.Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY), startDate = SampleData.today.minusWeeks(1)) }
        compose.onNodeWithContentDescription("Semana").performClick()
        compose.onNodeWithText("Inglês").assertIsDisplayed()
        // Quarta não é dia dessa prática: apagada e sem toque.
        compose.onNodeWithContentDescription("quarta, não é dia").assertIsNotEnabled()
        compose.onNodeWithContentDescription("segunda, em aberto").performClick()
        compose.onNodeWithContentDescription("Não feito").performClick()
        compose.onNodeWithText("Pronto").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, repo.data.value.openMisses.size)
        // A falta vai para a reposição (a aba mostra a contagem).
        compose.onNodeWithText("Reposições (1)").assertIsDisplayed()
        compose.onNodeWithContentDescription("segunda, não feito").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Feito").performClick()
        assertEquals(0, repo.data.value.openMisses.size)
        assertEquals(1, repo.data.value.liveEntries.size)
    }

    @Test fun createAreaAndProjectThenPractice() {
        val repo = start()
        compose.onNodeWithContentDescription("Projetos").performClick()
        compose.onNodeWithText("Nova área").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Saúde")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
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

    /** O Balanço tem quatro leituras; cada uma mostra os próprios números, com a amostra ao lado. */
    @Test fun balancoViewsAnswerFromTheRecords() {
        val store = MerakiStore(folder.newFolder())
        store.save(SampleData.insights)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today) } }
        compose.onNodeWithContentDescription("Semana").performClick()
        compose.onNodeWithText("Balanço").performClick()
        // Marcadores: ranking por frequência, e a nota de que o marcador só existe nas faltas
        compose.onNodeWithText("Marcadores").performClick()
        compose.onNodeWithText("Cansaço").assertExists()
        compose.onNodeWithText("7 faltas").assertExists()
        // Por item: a série semanal e as faltas do item
        compose.onNodeWithText("Por item").performClick()
        compose.onNodeWithText("Piano").performClick()
        compose.onNodeWithText("70% (7 de 10)").assertExists()
        compose.onNodeWithText("Horário mudou em 23 nov: ter, qui 07:30", substring = true).assertExists()
        // Horários: com e sem horário fixo; práticas N× por semana ficam de fora e isso é dito
        compose.onNodeWithText("Horários").performClick()
        compose.onNodeWithText("Com horário fixo").assertExists()
        compose.onNodeWithText("2 práticas “N× por semana” não entram", substring = true).assertExists()
        // O período muda o recorte
        compose.onNodeWithText("4 sem").performClick()
        compose.onNodeWithText("4 sem").assertExists()
    }

    /** Projetos usam sempre o nome completo: o formulário não tem abreviação (práticas continuam com ela). */
    @Test fun projectsHaveNoAbbreviationButPracticesDo() {
        val repo = start()
        compose.onNodeWithContentDescription("Projetos").performClick()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNodeWithText("Projeto").performClick()
        compose.onNode(hasSetTextAction() and hasText("Nome do projeto")).performTextInput("Horta na varanda")
        compose.onNodeWithText("Abreviação").assertDoesNotExist()
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.waitForIdle()
        val project = repo.data.value.liveProjects.single()
        assertEquals("Horta na varanda", project.name)
        assertEquals("", project.abbr)
        compose.onNodeWithText("Horta na varanda").assertExists()
    }

    @Test fun focusSoundMixIsSavedAndFavoriteCanBeCreated() {
        val store = MerakiStore(folder.newFolder()); store.save(SampleData.data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today, open = OpenRequest("focus", 1)) } }
        assertEquals(emptyList<Any>(), repo.data.value.settings.soundMix) // padrão: sem som
        // o painel de sons fica numa folha, atrás de um botão (o "Começar" não vai para longe)
        compose.onNodeWithText("Configurar ambiente sonoro").performScrollTo().performClick()
        // padrão: um som por vez; escolher outro troca o anterior
        compose.onNodeWithText("Chuva leve").performScrollTo().performClick()
        compose.onNodeWithText("Chuva forte").performScrollTo().performClick()
        assertEquals(listOf("heavy_rain"), repo.data.value.settings.soundMix.map { it.key })
        compose.onNodeWithText("Chuva leve").performScrollTo().performClick()
        assertEquals(listOf("rain"), repo.data.value.settings.soundMix.map { it.key })
        // misturar vários: liga a chave
        compose.onNodeWithContentDescription("Misturar vários sons").performScrollTo().performClick()
        compose.onNodeWithText("Cidade e viagem").performScrollTo().performClick()
        compose.onNode(hasText("Café") and hasClickAction()).performScrollTo().performClick()
        assertEquals(listOf("rain", "cafe"), repo.data.value.settings.soundMix.map { it.key })
        compose.onNodeWithText("Guardar esta combinação").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Nome da combinação")).performTextInput("Tarde de estudo")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()
        assertEquals("Tarde de estudo", repo.data.value.settings.soundFavorites.single().name)
        assertEquals(2, repo.data.value.settings.soundFavorites.single().layers.size)
        // desligar um som tira da mistura
        compose.onNode(hasText("Café") and hasClickAction()).performScrollTo().performClick()
        assertEquals(listOf("rain"), repo.data.value.settings.soundMix.map { it.key })
    }

    @Test fun focusHas30MinutesByDefaultAndAnExactOption() {
        val store = MerakiStore(folder.newFolder()); store.save(SampleData.data.copy(settings = SampleData.data.settings.copy(focusMinutes = 30)))
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today, open = OpenRequest("focus", 1)) } }
        compose.onNodeWithText("30 min").performScrollTo().assertExists()
        compose.onNodeWithText("Outro").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("30")).performTextReplacement("37")
        compose.onNodeWithText("37").assertExists()
        assertEquals(30, app.meraki.core.model.Settings().focusMinutes)
    }

    @Test fun respiteIsTurnedOnFromSettingsAndToleranceWaitsForNextWeek() {
        val store = MerakiStore(folder.newFolder()); store.save(SampleData.data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today) } }
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Jardim e recompensas").performScrollTo().performClick()
        compose.onNodeWithText("Paciente · 5").performScrollTo().performClick()
        assertEquals(5, repo.data.value.pendingTolerance(SampleData.today)!!.weeks)
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("Entrar em pousio").performScrollTo().performClick()
        compose.onNodeWithText("Começar pousio").performScrollTo().performClick()
        compose.waitForIdle()
        val respite = repo.data.value.respites.single()
        assertEquals(SampleData.today, respite.from)
        assertEquals(SampleData.today.plusDays(6), respite.to)
        compose.onNodeWithText("Encerrar o pousio").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(SampleData.today, repo.data.value.respites.single().last)
    }

    @Test fun rewardsAndCareLimitAreChosenInSettingsAndKeepTheirOrder() {
        val store = MerakiStore(folder.newFolder()); store.save(SampleData.data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today) } }
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Jardim e recompensas").performScrollTo().performClick()
        compose.onNodeWithText("Valendo agora: 80%", substring = true).assertExists()
        // o primeiro "60%" da tela é o do mínimo da planta; o segundo, o do fantasma
        compose.onAllNodesWithText("60%")[0].performScrollTo().performClick()
        assertEquals(60, repo.data.value.pendingCareLimit(SampleData.today)!!.percent)
        assertEquals(80, repo.data.value.careLimit(repo.data.value.weekStart(SampleData.today)))
        compose.onNodeWithText("Com 90% ou mais, até começar a chuva.").assertExists()
        // baixar a chuva para 85 % puxa o beija-flor para 80 %
        compose.onAllNodesWithText("85%")[0].performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(app.meraki.core.model.RewardLimits(85, 80, 50), repo.data.value.settings.rewards)
        compose.onNodeWithText("Com 80% ou mais, até começar a chuva.").assertExists()
        // não existe opção abaixo de 85 % para a chuva nem abaixo de 50 % para a planta
        assertEquals(1, compose.onAllNodesWithText("20%").fetchSemanticsNodes().size)
    }

    @Test fun duringPousioPracticesStayVisibleAndCanBeMarked() {
        val store = MerakiStore(folder.newFolder()); store.save(SampleData.data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        assertTrue(repo.startRespite(SampleData.today, 14))
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today) } }
        compose.onNodeWithText("Leitura antes de dormir").assertExists()
        compose.onAllNodesWithText("Opcional, em pousio", substring = true)[0].assertExists()
        compose.onAllNodesWithContentDescription("Registrar Leitura antes de dormir")[0].performScrollTo()
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Registrar Leitura antes de dormir")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Feito").performClick()
        val id = SampleData.data.livePractices.first { it.title == "Leitura antes de dormir" }.id
        assertTrue(repo.data.value.liveEntries.any { it.practiceId == id && it.countsOn == SampleData.today })
    }

    @Test fun themeModeCanBeChosenInSettings() {
        val store = MerakiStore(folder.newFolder()); store.save(SampleData.data)
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        show { MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, initial = Destination.Today) } }
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Aparência").performScrollTo().performClick()
        assertEquals(app.meraki.core.model.ThemeMode.System, repo.data.value.settings.themeMode)
        compose.onNodeWithText("Escuro").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithText("Escuro").performClick()
        compose.waitForIdle()
        assertEquals(app.meraki.core.model.ThemeMode.Dark, repo.data.value.settings.themeMode)
        compose.onNodeWithText("Claro").performScrollTo().performClick()
        assertEquals(app.meraki.core.model.ThemeMode.Light, repo.data.value.settings.themeMode)
    }

    /** Nada se perdeu na arrumação (D-060): cada assunto dos Ajustes abre e tem tudo o que tinha na tela única. */
    @Test fun everySettingIsStillThereUnderItsSubject() {
        val repo = start()
        repo.createTag("Cansaço")
        compose.onNodeWithContentDescription("Ajustes").performClick()
        mapOf(
            "Aparência" to listOf("Automático", "Claro", "Escuro", "Jardim ilustrado", "Orgânico", "Pixel", "Widget", "170%"),
            "Jardim e recompensas" to listOf("Mínimo da semana para não adoecer", "Semanas até morrer", "Chuva de flores", "Beija-flor", "Fantasma", "Provocações"),
            "Dia e semana" to listOf("Virada do dia", "Meia-noite", "6 h", "A semana começa em", "Domingo", "Dias de reposição", "qua"),
            "Diário e marcadores" to listOf("Perguntar o que fiz ao concluir", "Marcadores de obstáculo", "Cansaço"),
            "Foco" to listOf("PAUSA DEPOIS DO FOCO", "15 min", "Silenciar notificações"),
            "Backup" to listOf("Exportar", "Restaurar"),
            "Ajuda e sobre" to listOf("Como o Meraki se organiza", "Como são calculadas as porcentagens", "Sobre", "Versão"),
        ).forEach { (page, controls) ->
            compose.onNodeWithText(page).performScrollTo().performClick()
            controls.forEach { c -> assertTrue("$page › $c", compose.onAllNodesWithText(c, substring = true).fetchSemanticsNodes().isNotEmpty()) }
            compose.onNodeWithContentDescription("Voltar").performClick()
        }
        // o cronograma volta para os Ajustes, de onde foi aberto
        compose.onNodeWithText("Cronograma semanal").performScrollTo().performClick()
        compose.onNodeWithText("Exportar PDF").assertExists()
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("Entrar em pousio").assertExists()
    }

    /** Os campos opcionais ficam recolhidos ao criar e já vêm abertos quando têm algo escrito. */
    @Test fun optionalFieldsAreFoldedButNeverHideWhatWasWritten() {
        val repo = start()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNodeWithText("PRAZO").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("O que precisa ser feito?")).performTextInput("Relatório")
        compose.onNodeWithText("Mais opções: prazo, notas, checklist").performScrollTo().performClick()
        compose.onNodeWithText("PRAZO").assertExists()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("Levar os anexos")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        assertEquals("Levar os anexos", repo.data.value.liveTasks.single().notes)
        compose.onNodeWithText("Relatório").performClick()
        compose.onNodeWithText("Levar os anexos").assertExists()

        // a prática guarda cor e abreviação mesmo sem abrir as opções
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Adicionar").performClick()
        compose.onNodeWithText("Prática").performClick()
        compose.onNode(hasSetTextAction() and hasText("O que você quer cultivar?")).performTextInput("Yoga")
        compose.onNodeWithText("Mais opções: abreviação e cor").assertExists()
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        assertEquals("YOGA", repo.data.value.livePractices.single().abbr)
    }

    /** Editar só o título não pode apagar o que os outros campos guardam. */
    @Test fun editingTheTitleKeepsReminderSectionAndChecklist() {
        val repo = start()
        repo.saveProject(null) { it.copy(name = "Livro") }
        val project = repo.data.value.liveProjects.single().id
        repo.saveSection(project, null, "Rascunho")
        val section = repo.data.value.project(project)!!.sections.single().id
        val steps = listOf(app.meraki.core.model.ChecklistItem("Abrir", true), app.meraki.core.model.ChecklistItem("Fechar"))
        repo.saveTask(null) { it.copy(title = "Capítulo", projectId = project, plannedDate = SampleData.today, startMinute = 600, remindBefore = 10, sectionId = section, checklist = steps) }
        repo.savePractice(null) { it.copy(title = "Escrita", rhythm = app.meraki.core.model.Rhythm(app.meraki.core.model.RhythmKind.Weekdays, days = setOf(1, 2)), slots = listOf(app.meraki.core.model.Slot(2, 600, 60)), startDate = SampleData.today, remindBefore = 30, remindAt = 1200) }
        compose.waitForIdle()
        compose.onNodeWithText("Capítulo").performClick()
        compose.onNode(hasSetTextAction() and hasText("Capítulo")).performTextReplacement("Capítulo 1")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.waitForIdle()
        val t = repo.data.value.liveTasks.single()
        assertEquals(listOf("Capítulo 1", 10, section, steps), listOf(t.title, t.remindBefore, t.sectionId, t.checklist))
        val p = repo.data.value.livePractices.single()
        repo.savePractice(p) { it.copy(title = "Escrever") }
        assertEquals(30 to 1200, repo.data.value.livePractices.single().let { it.remindBefore to it.remindAt })
        // outro projeto, outra etapa: a seção não acompanha
        repo.saveProject(null) { it.copy(name = "Outro") }
        val other = repo.data.value.liveProjects.first { it.name == "Outro" }.id
        repo.saveTask(repo.data.value.liveTasks.single()) { it.copy(projectId = other) }
        assertEquals(null, repo.data.value.liveTasks.single().sectionId)
    }

    @Test fun editingThePracticeFormKeepsItsReminders() {
        val repo = start()
        repo.savePractice(null) { it.copy(title = "Escrita", rhythm = app.meraki.core.model.Rhythm(app.meraki.core.model.RhythmKind.Weekdays, days = setOf(1, 2)), slots = listOf(app.meraki.core.model.Slot(2, 600, 60)), startDate = SampleData.today, remindBefore = 30, remindAt = 1200) }
        compose.waitForIdle()
        compose.onNodeWithText("Escrita").performClick()
        compose.waitForIdle()
        if (compose.onAllNodes(hasSetTextAction() and hasText("Escrita")).fetchSemanticsNodes().isEmpty()) { compose.onNodeWithText("Editar", substring = true).performScrollTo().performClick(); compose.waitForIdle() }
        compose.onNode(hasSetTextAction() and hasText("Escrita")).performTextReplacement("Escrever")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.waitForIdle()
        val p = repo.data.value.livePractices.single()
        assertEquals(listOf("Escrever", 30, 1200), listOf(p.title, p.remindBefore, p.remindAt))
    }

    @Test fun checklistFromTheForm() {
        val repo = start()
        repo.saveTask(null) { it.copy(title = "Mala", plannedDate = SampleData.today) }
        compose.onNodeWithText("Mala").performClick()
        compose.onNode(hasSetTextAction() and hasText("Novo passo")).performScrollTo().performTextInput("Meias")
        compose.onNodeWithContentDescription("Adicionar passo").performScrollTo().performClick()
        // o segundo fica escrito sem tocar em adicionar, e entra do mesmo jeito
        compose.onNode(hasSetTextAction() and hasText("Novo passo")).performScrollTo().performTextInput("Livro")
        compose.onNodeWithText("Salvar").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("Meias", "Livro"), repo.data.value.liveTasks.single().checklist.map { it.text })
        compose.onNodeWithText("0 de 2 passos", substring = true).assertExists()
        // riscar um passo vale na hora
        compose.onNodeWithText("Mala").performClick()
        compose.onNodeWithContentDescription("Passo: Meias").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf(true, false), repo.data.value.liveTasks.single().checklist.map { it.done })
    }

    @Test fun sectionsGroupTheProjectAndDeletingOneKeepsTheTasks() {
        val repo = start()
        repo.saveProject(null) { it.copy(name = "Livro") }
        val project = repo.data.value.liveProjects.single().id
        listOf("Pesquisa", "Rascunho").forEach { repo.saveSection(project, null, it) }
        val (first, second) = repo.data.value.project(project)!!.sections
        repo.saveTask(null) { it.copy(title = "Ler fontes", projectId = project, sectionId = first.id) }
        repo.moveSection(project, second.id, -1)
        assertEquals(listOf("Rascunho", "Pesquisa"), repo.data.value.project(project)!!.sections.map { it.name })
        repo.moveSection(project, second.id, -1) // já é a primeira
        assertEquals("Rascunho", repo.data.value.project(project)!!.sections.first().name)
        repo.deleteSection(project, first.id)
        assertEquals(null, repo.data.value.liveTasks.single().sectionId)
        repo.undoDelete()
        assertEquals(first.id, repo.data.value.liveTasks.single().sectionId)
    }

    @Test fun timelineShowsTheHoursAndKeepsTheRestInTheList() {
        val repo = start()
        repo.saveTask(null) { it.copy(title = "Reunião", plannedDate = SampleData.today, startMinute = 840, durationMinutes = 30) }
        repo.saveTask(null) { it.copy(title = "Dentista", plannedDate = SampleData.today) }
        compose.waitForIdle()
        compose.onNodeWithText("Linha do tempo").performClick()
        compose.waitForIdle()
        assertTrue(repo.data.value.settings.todayTimeline)
        compose.onNodeWithText("14:00–14:30").assertExists()
        compose.onNodeWithContentDescription("Agora, 10:00").assertExists()
        compose.onAllNodesWithText("Reunião").assertCountEquals(1)
        compose.onNodeWithText("Dentista").assertExists()
        compose.onNodeWithContentDescription("Registrar Reunião").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Feito").performClick()
        assertEquals(1, repo.data.value.liveEntries.size)
    }

    /** Trocar de vista não pode esconder nada: o que a lista mostra está na grade ou nas listas de baixo dela. */
    @Test fun timelineHidesNothingTheListShows() {
        val repo = start()
        val model = SampleData.data
        val paused = model.liveProjects.first { it.id == "tcc" }.copy(state = app.meraki.core.model.ProjectState.Paused, dormantSpans = listOf(app.meraki.core.model.DaySpan(SampleData.today.minusDays(2))))
        val variants = listOf(
            model,
            model.copy(projects = model.projects.map { if (it.id == "tcc") paused else it }),
            model.copy(respites = listOf(app.meraki.core.model.Respites.create(model, app.meraki.core.model.RespitePlan(), "r", SampleData.today, 7, SampleData.now))),
        )
        val titles = (model.liveTasks.map { it.title } + model.livePractices.map { it.title }).distinct()
        fun shown() = titles.filter { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithContentDescription("Registrar $it").fetchSemanticsNodes().isNotEmpty() }.toSet()
        for (v in variants) for (day in listOf("8 de dezembro", "7 de dezembro", "10 de dezembro")) {
            repo.replaceAll(v); compose.waitForIdle()
            if (day != "8 de dezembro") compose.onAllNodesWithContentDescription(day, substring = true).onFirst().performClick()
            compose.waitForIdle()
            repo.updateSettings { it.copy(todayTimeline = false) }; compose.waitForIdle(); val list = shown()
            repo.updateSettings { it.copy(todayTimeline = true) }; compose.waitForIdle(); val grid = shown()
            assertEquals(day, emptySet<String>(), list - grid)
        }
    }
}
