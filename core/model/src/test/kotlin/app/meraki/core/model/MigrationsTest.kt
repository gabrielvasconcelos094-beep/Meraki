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
        assertEquals(MerakiData.SCHEMA_VERSION, up.schemaVersion)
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

class ProjectAbbreviationMigrationTest {
    @Test fun projectAbbreviationMovesToWhoInheritedItAndNothingChangesOnScreen() {
        val proj = Project(id = "pr", name = "Inglês para o intercâmbio", colorKey = "ceu", abbr = "ENG", createdAt = T0, updatedAt = T0)
        val own = practice("own").copy(projectId = "pr", abbr = "PODC")
        val inheriting = practice("inh").copy(projectId = "pr")
        val loose = practice("loose")
        val task = Task("t", "Fazer a inscrição", projectId = "pr", createdAt = T0, updatedAt = T0)
        val old = MerakiData(schemaVersion = 5, projects = listOf(proj), practices = listOf(own, inheriting, loose), tasks = listOf(task))
        val up = Migrations.upgrade(old)
        assertEquals(MerakiData.SCHEMA_VERSION, up.schemaVersion)
        assertEquals("", up.projects.single().abbr)                       // projeto sem abreviação
        assertEquals("PODC", Abbr.of(up, up.practices.first { it.id == "own" }))   // a própria é mantida
        assertEquals("ENG", Abbr.of(up, up.practices.first { it.id == "inh" }))    // a herdada foi materializada
        assertEquals(Abbr.suggest("loose"), Abbr.of(up, up.practices.first { it.id == "loose" }))
        assertEquals("ENG", Abbr.of(up, up.tasks.single()))
        assertEquals(up, Migrations.upgrade(up))                           // idempotente
    }

    @Test fun projectsWithoutAbbreviationLeaveTheOthersAlone() {
        val data = MerakiData(projects = listOf(Project(id = "p", name = "Horta", colorKey = "menta", createdAt = T0, updatedAt = T0)), practices = listOf(practice("x")))
        assertEquals(data, Migrations.upgrade(data))
        assertEquals(Abbr.suggest("Fazer a inscrição"), Abbr.of(data, Task("t", "Fazer a inscrição", createdAt = T0, updatedAt = T0)))
    }

    @Test fun focusDefaultMovesFrom25To30Once() {
        val old = MerakiData(schemaVersion = 6, settings = Settings(focusMinutes = 25))
        assertEquals(30, Migrations.upgrade(old).settings.focusMinutes)
        assertEquals(45, Migrations.upgrade(MerakiData(schemaVersion = 6, settings = Settings(focusMinutes = 45))).settings.focusMinutes)
        val now = MerakiData(schemaVersion = 7, settings = Settings(focusMinutes = 25)) // escolheu 25 depois: respeitado
        assertEquals(25, Migrations.upgrade(now).settings.focusMinutes)
        assertEquals(100, Settings().widgetTextPercent)
        assertEquals(ThemeMode.System, Settings().themeMode)
    }
}

class SchemaTenTest {
    @Test fun nineToTenChangesNothingElse() {
        val t0 = java.time.Instant.parse("2026-10-01T12:00:00Z"); val day = LocalDate.of(2026, 12, 7)
        val old = MerakiData(
            schemaVersion = 9, closedThrough = day, careLimitSince = LocalDate.of(2026, 11, 2),
            areas = listOf(Area("a", "Música", "rosa", plantedOn = day.minusWeeks(8), createdAt = t0, updatedAt = t0)),
            projects = listOf(Project(id = "j", name = "Recital", areaId = "a", colorKey = "rosa", createdAt = t0, updatedAt = t0)),
            practices = listOf(Practice(id = "p", title = "Piano", projectId = "j", colorKey = "rosa", abbr = "PIA", startDate = day.minusWeeks(8), createdAt = t0, updatedAt = t0)),
            tasks = listOf(Task(id = "t", title = "Afinar", projectId = "j", createdAt = t0, updatedAt = t0)),
            misses = (1L..6L).map { Miss("m$it", day.minusWeeks(it), practiceId = "p", expiredOn = day.minusWeeks(it), createdAt = t0, updatedAt = t0) },
            scheduleHistory = listOf(ScheduleRecord("p-h1", "p", day.minusWeeks(8), rhythm = Rhythm(), createdAt = t0)),
        )
        val up = Migrations.upgrade(old)
        assertEquals(old.copy(schemaVersion = MerakiData.SCHEMA_VERSION), up)
        assertEquals(GardenBuilder.build(old, day.plusDays(1)), GardenBuilder.build(up, day.plusDays(1)))
    }
}
