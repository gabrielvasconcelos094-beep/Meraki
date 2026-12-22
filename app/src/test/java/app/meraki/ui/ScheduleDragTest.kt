package app.meraki.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.meraki.core.model.*
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.art.LocalScenePainter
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
import org.robolectric.annotation.GraphicsMode

/** Arrastar no cronograma (D-059), com o dedo de verdade: segurar, mover, soltar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScheduleDragTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private fun practice(id: String, title: String, rhythm: Rhythm, vararg slots: Slot) =
        Practice(id = id, title = title, colorKey = "salvia", rhythm = rhythm, startDate = SampleData.today.minusDays(60), slots = slots.toList(), createdAt = SampleData.now, updatedAt = SampleData.now)

    private val run = practice("run", "Corrida", Rhythm(RhythmKind.Weekdays, days = setOf(1, 3)), Slot(1, 400, 60), Slot(3, 540, 60))
    private val read = practice("read", "Leitura", Rhythm(RhythmKind.Daily), *(1..7).map { Slot(it, 720, 60) }.toTypedArray())
    private val draw = practice("draw", "Desenho", Rhythm(RhythmKind.Weekdays, days = setOf(2)))

    private fun start(vararg practices: Practice): MerakiRepository {
        val store = MerakiStore(folder.newFolder())
        store.save(MerakiData(practices = practices.toList(), scheduleHistory = practices.map { ScheduleRecord("h-" + it.id, it.id, it.startDate, it.slots, it.rhythm, SampleData.now) }))
        val repo = MerakiRepository(store, CoroutineScope(Dispatchers.Unconfined), clock = { SampleData.now }, zone = { SampleData.zone }, io = Dispatchers.Unconfined)
        compose.setContent {
            CompositionLocalProvider(LocalScenePainter provides Dispatchers.Unconfined) {
                MerakiTheme(darkTheme = false) { MerakiApp(repo, fixedToday = SampleData.today, open = OpenRequest("schedule", 1)) }
            }
        }
        return repo
    }

    private fun MerakiRepository.of(id: String) = data.value.practice(id)!!
    private fun MerakiRepository.slot(id: String, day: Int) = of(id).slots.firstOrNull { it.day == day }
    private val grid get() = compose.onNodeWithTag("schedule-grid")

    /** O centro de um bloco, nas coordenadas da grade. */
    private fun center(description: String): Offset {
        val g = grid.fetchSemanticsNode().positionInRoot
        return compose.onNodeWithContentDescription(description).fetchSemanticsNode().let { n -> Offset(n.positionInRoot.x + n.size.width / 2f - g.x, n.positionInRoot.y + n.size.height / 2f - g.y) }
    }

    private fun drag(from: Offset, dx: Float = 0f, dy: Float = 0f) {
        grid.performTouchInput {
            down(from)
            advanceEventTime(700)
            repeat(10) { moveBy(Offset(dx / 10, dy / 10)); advanceEventTime(16) }
            up()
        }
        compose.waitForIdle()
    }

    private val hour get() = 48 * 3f // 48 dp por hora, em xxhdpi
    private val column get() = (411 - 40 - 30) / 7f * 3f

    @Test fun holdingAndDraggingDownChangesOnlyThatDaysHour() {
        val repo = start(run)
        drag(center("Corrida, segunda, 06:40–07:40"), dy = 2 * hour)
        assertEquals(Slot(1, 525, 60), repo.slot("run", 1)) // 08:40 encaixa em 08:45
        assertEquals(Slot(3, 540, 60), repo.slot("run", 3))
        assertEquals(2, repo.data.value.scheduleHistory.size)

        // desfazer devolve tudo, sem deixar uma mudança de horário no histórico
        compose.onNodeWithText("Desfazer").performClick()
        compose.waitForIdle()
        assertEquals(run.slots, repo.of("run").slots.sortedBy { it.day })
        assertEquals(1, repo.data.value.scheduleHistory.size)
    }

    @Test fun draggingSidewaysChangesTheDayAndATakenDayIsRefused() {
        val repo = start(run)
        val monday = "Corrida, segunda, 06:40–07:40"
        drag(center(monday), dx = 2 * column)
        assertEquals(run.slots, repo.of("run").slots)
        compose.onNodeWithText("Nada mudou", substring = true).assertExists()

        drag(center(monday), dx = 1 * column)
        assertEquals(setOf(2, 3), repo.of("run").rhythm.days)
        assertEquals(Slot(2, 400, 60), repo.slot("run", 2)) // de lado, a hora não se arredonda
        assertEquals(null, repo.slot("run", 1))
    }

    @Test fun aDailyPracticeStaysInItsColumnAndCanSetTheOtherDays() {
        val repo = start(read)
        drag(center("Leitura, segunda, 12:00–13:00"), dx = 2 * column, dy = hour)
        assertEquals(780, repo.slot("read", 1)!!.start)
        assertEquals(720, repo.slot("read", 3)!!.start)
        compose.onNodeWithText("Usar nos outros dias").performClick()
        assertTrue(repo.of("read").slots.all { it.start == 780 } && repo.of("read").slots.size == 7)
    }

    @Test fun aQuickSwipeScrollsAndHoldingStillChangesNothing() {
        val repo = start(run, read)
        val at = center("Leitura, terça, 12:00–13:00")
        val before = grid.fetchSemanticsNode().positionInRoot.y
        grid.performTouchInput { down(at); repeat(8) { moveBy(Offset(0f, -40f)); advanceEventTime(8) }; up() }
        compose.waitForIdle()
        assertTrue("a tela rolou", grid.fetchSemanticsNode().positionInRoot.y < before)
        assertEquals(read.slots, repo.of("read").slots)

        val still = center("Corrida, segunda, 06:40–07:40")
        grid.performTouchInput { down(still); advanceEventTime(900); up() }
        compose.waitForIdle()
        assertEquals(run.slots, repo.of("run").slots) // 06:40 não vira 06:45
        compose.onNodeWithText("Corrida · segunda").assertExists()
    }

    @Test fun theHandleOfTheSelectedBlockChangesTheEnd() {
        val repo = start(run)
        val name = "Corrida, quarta, 09:00–10:00"
        grid.performTouchInput { click(center(name)) }
        compose.onNodeWithText("Corrida · quarta").assertExists()
        val c = center(name)
        grid.performTouchInput {
            down(Offset(c.x, c.y + hour / 2))
            repeat(10) { moveBy(Offset(0f, hour / 20)); advanceEventTime(16) }
            up()
        }
        compose.waitForIdle()
        assertEquals(Slot(3, 540, 90), repo.slot("run", 3))
    }

    @Test fun theHandleNeverTakesTheBlockRightBelow() {
        val next = practice("next", "Banho", Rhythm(RhythmKind.Weekdays, days = setOf(3)), Slot(3, 600, 30))
        val repo = start(run, next)
        grid.performTouchInput { click(center("Corrida, quarta, 09:00–10:00")) }
        grid.performTouchInput { click(center("Banho, quarta, 10:00–10:30")) }
        compose.onNodeWithText("Banho · quarta").assertExists()
        grid.performTouchInput { click(center("Corrida, quarta, 09:00–10:00")) }
        drag(center("Banho, quarta, 10:00–10:30"), dy = 2 * hour)
        assertEquals(Slot(3, 540, 60), repo.slot("run", 3))
        assertEquals(Slot(3, 720, 30), repo.slot("next", 3))
    }

    @Test fun thePanelLeavesTheWayDuringADragAndNeverCoversTheDroppedBlock() {
        val repo = start(run)
        drag(center("Corrida, quarta, 09:00–10:00"), dy = hour)
        compose.onNodeWithText("Desfazer").assertExists()
        val at = center("Corrida, quarta, 10:00–11:00")
        val low = 891 * 3f - 330f - grid.fetchSemanticsNode().positionInRoot.y // onde o painel estava, antes da borda
        grid.performTouchInput {
            down(at); advanceEventTime(700)
            repeat(10) { moveBy(Offset(0f, (low - at.y) / 10)); advanceEventTime(16) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Desfazer").assertDoesNotExist()
        grid.performTouchInput { up() }
        compose.waitForIdle()
        val s = repo.slot("run", 3)!!
        assertTrue(s.start > 720)
        val block = compose.onNodeWithContentDescription("Corrida, quarta", substring = true).fetchSemanticsNode()
        val panel = compose.onNodeWithText("Corrida · quarta").fetchSemanticsNode()
        assertTrue(block.positionInRoot.y + block.size.height < panel.positionInRoot.y)
    }

    @Test fun aBlockAcrossMidnightIsNotCutByTheHandle() {
        val late = practice("late", "Astronomia", Rhythm(RhythmKind.Weekdays, days = setOf(3)), Slot(3, 1410, 60))
        val repo = start(late)
        val name = "Astronomia, quarta, 23:30–00:30"
        compose.onNodeWithContentDescription(name).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        val c = center(name)
        grid.performTouchInput { down(Offset(c.x, c.y + 30f)); repeat(5) { moveBy(Offset(0f, 8f)); advanceEventTime(16) }; up() }
        compose.waitForIdle()
        assertEquals(Slot(3, 1410, 60), repo.slot("late", 3))
    }

    /** Hoje é terça: o que acontece com a semana quando o dia trocado já passou. */
    @Test fun movingADayMidWeek() {
        val repo = start(run)
        repo.markPractice("run", SampleData.today.minusDays(1), Mark.Done)
        fun week() = Progress.week(repo.data.value, repo.data.value.weekStart(SampleData.today), SampleData.today).practices!!.let { "${it.done.toInt()}/${it.due.toInt()}/${it.target.toInt()}" } + " faltas " + repo.data.value.openMisses.size
        val seen = mutableListOf(week())
        repo.savePractice(repo.of("run")) { ScheduleEdit.move(it, 1, 5, 400)!! }
        repo.closeDays(); seen += week()
        repo.savePractice(repo.of("run")) { it.copy(rhythm = run.rhythm, slots = run.slots) }
        repo.markPractice("run", SampleData.today.minusDays(1), null)
        repo.savePractice(repo.of("run")) { it.copy(rhythm = it.rhythm.copy(days = setOf(3)), slots = it.slots.filter { s -> s.day == 3 }) }
        repo.closeDays(); seen += week()
        repo.savePractice(repo.of("run")) { ScheduleEdit.move(it, 3, 1, 540)!! }
        repo.closeDays(); seen += week()
        // feito/devido/previsto: a segunda feita e levada para sexta continua contando;
        // a quarta levada para a segunda que já passou passa a ser devida, como pelo formulário
        assertEquals(listOf("1/1/2 faltas 0", "1/1/2 faltas 0", "0/0/1 faltas 0", "0/1/1 faltas 0"), seen)
    }

    @Test fun anUntimedPracticeIsDraggedIntoTheGrid() {
        val repo = start(run, draw)
        val from = center("Desenho, terça, sem hora")
        val nine = center("Corrida, quarta, 09:00–10:00").y
        drag(from, dy = nine - from.y)
        assertEquals(Slot(2, 540, 60), repo.slot("draw", 2))
    }

    @Test fun nearTheEdgeTheGridScrollsUnderAFingerThatStandsStill() {
        val repo = start(run)
        val at = center("Corrida, quarta, 09:00–10:00")
        val top = grid.fetchSemanticsNode().positionInRoot.y
        val bottom = 891 * 3f - 60f
        grid.performTouchInput {
            down(at); advanceEventTime(700)
            repeat(10) { moveBy(Offset(0f, (bottom - top - at.y) / 10)); advanceEventTime(16) }
        }
        compose.waitForIdle()
        assertTrue(grid.fetchSemanticsNode().positionInRoot.y < top)
        grid.performTouchInput { up() }
        compose.waitForIdle()
        assertTrue("foi parar mais tarde do que o dedo sozinho levaria", repo.slot("run", 3)!!.start > 540 + (bottom - top - at.y) / hour * 60 + 30)
    }

    @Test fun withoutDraggingTheBlockCanStillBeOpened() {
        start(run)
        compose.onNodeWithContentDescription("Corrida, segunda, 06:40–07:40").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasText("06:40") and hasClickAction()).assertExists()
        compose.onNodeWithText("Editar prática").performClick()
        compose.onNodeWithText("Salvar").assertExists()
    }
}
