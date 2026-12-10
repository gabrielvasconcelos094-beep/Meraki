package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MigrationsTest {
    @Test fun singleGoalBecomesTheFirstGoalOfTheList() {
        val old = Goal(kind = GoalKind.Quantitative, text = "Ler 12 livros", target = 12, current = 4, unit = "livros")
        val p = Project(id = "p", name = "Leitura", colorKey = "rosa", goal = old, targetDate = LocalDate.of(2026, 12, 31), createdAt = T0, updatedAt = T0)
        val up = Migrations.upgrade(MerakiData(schemaVersion = 3, projects = listOf(p)))
        val g = up.projects.single().goals.single()
        assertNull(up.projects.single().goal)
        assertEquals(5, up.schemaVersion)
        assertEquals("Ler 12 livros", g.text)
        assertEquals(4, g.current)
        assertEquals(GoalPeriod.Custom, g.period)
        assertEquals(LocalDate.of(2026, 1, 1), g.start)
        assertEquals(LocalDate.of(2026, 12, 31), g.end)
        // idempotente
        assertEquals(up, Migrations.upgrade(up))
    }

    @Test fun blankGoalIsDropped() {
        val p = Project(id = "p", name = "x", colorKey = "rosa", goal = Goal(), createdAt = T0, updatedAt = T0)
        assertEquals(emptyList(), Migrations.upgrade(MerakiData(schemaVersion = 3, projects = listOf(p))).projects.single().goals)
    }
}

class ScheduleMigrationTest {
    @Test fun everyPracticeGetsAFirstRecordDatedAtTheMigration() {
        val p = practice("p", Rhythm(RhythmKind.Daily)).copy(slots = listOf(Slot(1, 19 * 60)))
        val old = MerakiData(schemaVersion = 4, practices = listOf(p), closedThrough = LocalDate.of(2026, 11, 8))
        val up = Migrations.upgrade(old)
        val r = up.scheduleHistory.single()
        assertEquals(LocalDate.of(2026, 11, 9), r.from)
        assertEquals(p.slots, r.slots)
        // antes do registro o horário é desconhecido: nada é inventado
        assertNull(Schedules.slotsOn(up, "p", LocalDate.of(2026, 11, 8)))
        assertEquals(p.slots, Schedules.slotsOn(up, "p", LocalDate.of(2026, 11, 9)))
        assertEquals(up, Migrations.upgrade(up))
    }
}
