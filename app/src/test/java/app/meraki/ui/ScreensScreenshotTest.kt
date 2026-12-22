package app.meraki.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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
            // pinta as cenas na hora, para a captura não pegar o quadro ainda vazio
            androidx.compose.runtime.CompositionLocalProvider(app.meraki.ui.art.LocalScenePainter provides kotlinx.coroutines.Dispatchers.Unconfined) { MerakiTheme(darkTheme = dark, style = style) { MerakiApp(repo, fixedToday = SampleData.today, initial = destination, open = open) } }
        }
        val theme = (when (style) { UiStyle.Pixel -> "pixel-"; UiStyle.Illustrated -> "ilustrado-"; else -> "" }) + (if (dark) "escuro" else "claro")
        val suffix = if (empty) "-vazio" else ""
        val file = "screenshots/${name ?: destination.name.lowercase()}-$theme$suffix.png"
        // A vergonha abre por cima de tudo (outra janela): captura a tela inteira.
        if (then != null) { then(); compose.waitForIdle(); captureScreenRoboImage(file); return }
        if (name == "vergonha") { compose.mainClock.autoAdvance = false; compose.mainClock.advanceTimeBy(2200); captureScreenRoboImage(file) } else compose.onRoot().captureRoboImage(file)
    }

    /** Pousio ligado hoje, com um ritmo leve na primeira prática. */
    private val inRespite = SampleData.data.let { d ->
        val plan = app.meraki.core.model.RespitePlan(practices = listOf(app.meraki.core.model.RespiteItem(d.livePractices.first().id, app.meraki.core.model.RespiteMode.Minimum, 2)))
        d.copy(respites = listOf(app.meraki.core.model.Respites.create(d, plan, "r", SampleData.today, 7, SampleData.now)))
    }

    @Test fun todayRespite() = capture(Destination.Today, dark = false, name = "pousio-hoje", data = inRespite)
    @Test fun todayRespitePixel() = capture(Destination.Today, dark = false, name = "pousio-hoje", data = inRespite, style = UiStyle.Pixel)
    @Test fun weekRespite() = capture(Destination.Week, dark = false, name = "pousio-semana", data = inRespite)
    @Test fun gardenRespiteDark() = capture(Destination.Garden, dark = true, name = "pousio-jardim", data = inRespite)
    @Test fun respiteSetup() = capture(Destination.Today, dark = false, name = "pousio-preparar") {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Entrar em pousio").performScrollTo().performClick()
    }
    @Test fun respiteRunning() = capture(Destination.Today, dark = true, name = "pousio-ligado", data = inRespite) {
        compose.onNodeWithText("Em pousio até", substring = true).performClick()
    }

    private fun schedule(name: String, dark: Boolean, style: UiStyle, then: (() -> Unit)? = null) =
        capture(Destination.Week, dark = dark, open = OpenRequest("schedule", 1), name = name, style = style, then = then)
    /** Segura a corrida de segunda e a leva, sem soltar, três horas abaixo e um dia ao lado. */
    private fun holdBlock() {
        val grid = compose.onNodeWithTag("schedule-grid")
        val g = grid.fetchSemanticsNode().positionInRoot
        val n = compose.onNodeWithContentDescription("Corrida, segunda", substring = true).fetchSemanticsNode()
        grid.performTouchInput {
            down(androidx.compose.ui.geometry.Offset(n.positionInRoot.x + n.size.width / 2f - g.x, n.positionInRoot.y + n.size.height / 2f - g.y))
            advanceEventTime(700)
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(14f, 43f)); advanceEventTime(16) }
        }
    }
    @Test fun scheduleLight() = schedule("cronograma", dark = false, UiStyle.Organic)
    @Test fun scheduleIllustrated() = schedule("cronograma", dark = false, UiStyle.Illustrated)
    @Test fun schedulePixel() = schedule("cronograma", dark = false, UiStyle.Pixel)
    @Test fun scheduleHeldIllustrated() = schedule("cronograma-arrastando", dark = false, UiStyle.Illustrated, ::holdBlock)
    @Test fun scheduleHeldPixel() = schedule("cronograma-arrastando", dark = false, UiStyle.Pixel, ::holdBlock)
    @Test fun scheduleChosenDark() = schedule("cronograma-escolhido", dark = true, UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Piano, terça", substring = true).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    @Test fun schedulePrinted() = schedule("cronograma-impresso", dark = false, UiStyle.Illustrated) { compose.onNodeWithText("Como sai impresso").performClick() }
    @Test fun weekLight() = capture(Destination.Week, dark = false, name = "semana")
    @Test fun weekDark() = capture(Destination.Week, dark = true, name = "semana")
    @Test fun focusLight() = capture(Destination.Today, dark = false, open = OpenRequest("focus", 1), name = "foco")
    @Test fun focusPixel() = capture(Destination.Today, dark = false, open = OpenRequest("focus", 1), name = "foco", style = UiStyle.Pixel)
    @Test fun focusIllustrated() = capture(Destination.Today, dark = false, open = OpenRequest("focus", 1), name = "foco", style = UiStyle.Illustrated)
    @Test fun focusIllustratedDark() = capture(Destination.Today, dark = true, open = OpenRequest("focus", 1), name = "foco", style = UiStyle.Illustrated)
    /** Semana inteira feita: cada prática pede uma vez e já foi feita hoje. */
    private val fullWeek = SampleData.data.let { d ->
        val model = d.entries.first { it.practiceId != null }
        val kept = d.livePractices.map { it.copy(rhythm = app.meraki.core.model.Rhythm(timesPerWeek = 1), slots = emptyList()) }
        d.copy(practices = kept, tasks = emptyList(), misses = emptyList(), scheduleHistory = emptyList(),
            entries = kept.flatMap { p -> (0L..7L).map { w -> model.copy(id = p.id + w, practiceId = p.id, projectId = p.projectId, day = SampleData.today.minusWeeks(w)) } })
    }
    @Test fun gardenRain() = capture(Destination.Garden, dark = false, name = "chuva", data = fullWeek, style = UiStyle.Illustrated)
    @Test fun gardenRainPixel() = capture(Destination.Garden, dark = false, name = "chuva", data = fullWeek, style = UiStyle.Pixel)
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
    @Test fun todayIllustrated() = capture(Destination.Today, dark = false, style = UiStyle.Illustrated)
    @Test fun gardenIllustrated() = capture(Destination.Garden, dark = false, style = UiStyle.Illustrated)
    @Test fun gardenIllustratedDark() = capture(Destination.Garden, dark = true, style = UiStyle.Illustrated)
    @Test fun projectsIllustrated() = capture(Destination.Projects, dark = false, style = UiStyle.Illustrated)
    @Test fun gardenPixel() = capture(Destination.Garden, dark = false, style = UiStyle.Pixel)
    /** Nomes de área longos: o rótulo da planta quebra em duas linhas sem cobrir as vizinhas. */
    @Test fun gardenLongNames() = capture(
        Destination.Garden, dark = false, name = "garden-nomes-longos",
        data = SampleData.data.copy(areas = SampleData.data.areas.mapIndexed { i, a ->
            a.copy(name = listOf("Estudos de literatura brasileira", "Saúde e movimento", "Música")[i % 3])
        }),
    )
    @Test fun settingsLight() = capture(Destination.Today, dark = false, name = "ajustes") {
        compose.onNodeWithContentDescription("Ajustes").performClick()
    }
    @Test fun weekIllustrated() = capture(Destination.Week, dark = false, name = "semana", style = UiStyle.Illustrated)
    @Test fun weekIllustratedDark() = capture(Destination.Week, dark = true, name = "semana", style = UiStyle.Illustrated)
    @Test fun journalIllustrated() = capture(Destination.Journal, dark = false, style = UiStyle.Illustrated)
    @Test fun todayIllustratedDark() = capture(Destination.Today, dark = true, style = UiStyle.Illustrated)
    @Test fun projectsIllustratedDark() = capture(Destination.Projects, dark = true, style = UiStyle.Illustrated)
    @Test fun todayRespiteIllustrated() = capture(Destination.Today, dark = false, name = "pousio-hoje", data = inRespite, style = UiStyle.Illustrated)
    @Test fun respiteSetupIllustrated() = capture(Destination.Today, dark = false, name = "pousio-preparar", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Entrar em pousio").performScrollTo().performClick()
    }
    @Test fun settingsIllustrated() = capture(Destination.Today, dark = false, name = "ajustes", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
    }
    @Test fun settingsPixel() = capture(Destination.Today, dark = false, name = "ajustes", style = UiStyle.Pixel) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
    }
    @Test fun settingsLook() = capture(Destination.Today, dark = false, name = "ajustes-aparencia", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Aparência").performClick()
    }
    @Test fun newPracticeForm() = capture(Destination.Week, dark = false, name = "nova-pratica", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Adicionar").performClick()
    }
    @Test fun rewardsIllustrated() = capture(Destination.Today, dark = false, name = "recompensas", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Jardim e recompensas").performScrollTo().performClick()
        compose.onNodeWithText("A chuva fica sempre acima", substring = true).performScrollTo()
    }
    @Test fun rewardsIllustratedDark() = capture(Destination.Today, dark = true, name = "recompensas", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Jardim e recompensas").performScrollTo().performClick()
        compose.onNodeWithText("A chuva fica sempre acima", substring = true).performScrollTo()
    }
    @Test fun newPracticeIllustrated() = capture(Destination.Today, dark = false, name = "registro", style = UiStyle.Illustrated) {
        compose.onAllNodesWithContentDescription("Registrar Leitura antes de dormir")[0].performClick()
    }
    private val sectioned = SampleData.data.let { d ->
        val sections = listOf(
            app.meraki.core.model.Section("s1", "Qualificação"), app.meraki.core.model.Section("s2", "Escrita final"),
            app.meraki.core.model.Section("s0", "Matrícula", completedOn = SampleData.today.minusDays(1)),
        )
        val steps = listOf("Ler o que já existe" to true, "Escrever o primeiro parágrafo" to true, "Pedir leitura" to false).map { app.meraki.core.model.ChecklistItem(it.first, it.second) }
        d.copy(
            settings = d.settings.copy(todayTimeline = true),
            projects = d.projects.map { if (it.id == "tcc") it.copy(sections = sections) else it },
            tasks = d.tasks.map { t ->
                when (t.id) { "t1" -> t.copy(sectionId = "s1", checklist = steps, remindBefore = 10); "t4" -> t.copy(sectionId = "s2"); "t5" -> t.copy(sectionId = "s0"); else -> t }
            },
        )
    }
    private fun timeline(dark: Boolean, style: UiStyle) = capture(Destination.Today, dark, name = "linha-do-tempo", data = sectioned, style = style) { compose.onNodeWithText("Linha do tempo").performScrollTo() }
    @Test fun timelineLight() = timeline(false, UiStyle.Illustrated)
    @Test fun timelineDark() = timeline(true, UiStyle.Organic)
    @Test fun timelinePixel() = timeline(false, UiStyle.Pixel)
    private fun sections(dark: Boolean, style: UiStyle) = capture(Destination.Projects, dark, name = "projeto-secoes", data = sectioned, style = style) {
        compose.onNodeWithText("Dissertação de mestrado", substring = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nova seção").performScrollTo()
    }
    @Test fun sectionsLight() = sections(false, UiStyle.Illustrated)
    @Test fun sectionsDark() = sections(true, UiStyle.Organic)
    @Test fun sectionsPixel() = sections(false, UiStyle.Pixel)
    @Test fun checklistForm() = capture(Destination.Today, false, name = "checklist", data = sectioned, style = UiStyle.Illustrated) {
        compose.onNodeWithText("Reescrever a introdução").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithText("Salvar").performScrollTo()
    }
    @Test fun reminderForm() = capture(Destination.Today, true, name = "lembrete", data = sectioned) {
        compose.onNodeWithText("Reescrever a introdução").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithText("LEMBRETE").performScrollTo()
    }
    @Test fun reminderInPractice() = capture(Destination.Today, false, name = "lembrete-pratica", style = UiStyle.Illustrated, data = SampleData.data.let { d -> d.copy(practices = d.practices.map { if (it.id == "piano") it.copy(remindBefore = 30) else it }) }) {
        compose.onAllNodesWithText("Piano")[0].performClick(); compose.waitForIdle()
        if (compose.onAllNodesWithText("LEMBRETE").fetchSemanticsNodes().isEmpty()) { compose.onNodeWithText("Editar", substring = true).performScrollTo().performClick(); compose.waitForIdle() }
        compose.onNodeWithText("LEMBRETE").performScrollTo()
    }
    @Test fun sectionForm() = capture(Destination.Projects, true, name = "secao", data = sectioned) {
        compose.onNodeWithText("Dissertação de mestrado", substring = true).performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("Editar a seção Qualificação").performScrollTo().performClick()
    }
    @Test fun undoBar() = capture(Destination.Today, false, name = "desfazer", data = sectioned, style = UiStyle.Illustrated) {
        compose.onNodeWithText("Reescrever a introdução").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithText("Excluir").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithText("Confirmar exclusão").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Desfazer").assertExists()
    }
    @Test fun backupPage() = capture(Destination.Today, false, name = "ajustes-backup", style = UiStyle.Illustrated) {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Backup").performScrollTo().performClick()
    }
    @Test @Config(fontScale = 1.8f) fun timelineBigFont() = capture(Destination.Today, false, name = "letra-grande-linha", data = sectioned, style = UiStyle.Illustrated) { compose.onNodeWithText("Linha do tempo").performScrollTo() }
    @Test @Config(fontScale = 1.8f) fun todayBigFont() = capture(Destination.Today, false, name = "letra-grande-hoje", style = UiStyle.Illustrated)
    @Test @Config(fontScale = 1.8f) fun projectBigFont() = sections(false, UiStyle.Organic)

    @Test fun projectGoals() = capture(Destination.Projects, dark = false, name = "projeto-metas") {
        compose.onNodeWithText("Dissertação de mestrado", substring = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nova meta").performScrollTo()
    }
    @Test fun percentHelp() = capture(Destination.Today, dark = false, name = "porcentagens") {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Ajuda e sobre").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Como são calculadas as porcentagens").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Um exemplo, numa terça").performScrollTo()
    }
    @Test fun makeUpDay() = capture(
        Destination.Today, dark = false, name = "reposicao-no-dia",
        data = SampleData.data.copy(misses = SampleData.data.misses + app.meraki.core.model.Miss(
            id = "seg", day = SampleData.today.minusDays(1), practiceId = SampleData.data.livePractices.first { it.title.startsWith("Leitura") }.id,
            createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH,
        )),
    ) {
        compose.onNodeWithContentDescription("12 de dezembro", substring = true).performClick()
    }
    @Test fun guide() = capture(Destination.Today, dark = false, name = "guia") {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Ajuda e sobre").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Como o Meraki se organiza").let { it[it.fetchSemanticsNodes().size - 1] }.performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Um exemplo: estudar literatura").performScrollTo()
    }

    /** A imagem que sai ao compartilhar o jardim (claro, escuro e pixel). */
    @Test fun sharedGardenImage() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val garden = app.meraki.core.model.GardenBuilder.build(SampleData.data, SampleData.today)
        listOf(Triple(false, false, "claro"), Triple(false, true, "escuro"), Triple(true, false, "pixel")).forEach { (pixel, night, name) ->
            app.meraki.designsystem.ProjectPalette.style = if (pixel) UiStyle.Pixel else UiStyle.Organic
            val bmp = app.meraki.share.GardenImage.render(ctx, garden, SampleData.today, pixel, night)
            java.io.File("build/preview").mkdirs()
            java.io.File("build/preview/jardim-compartilhado-$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        app.meraki.designsystem.ProjectPalette.style = UiStyle.Organic
    }
}
