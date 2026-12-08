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
        assertEquals(4, up.schemaVersion)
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
