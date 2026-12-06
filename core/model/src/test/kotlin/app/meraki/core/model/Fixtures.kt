package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate

val T0: Instant = Instant.parse("2026-01-01T12:00:00Z")

fun practice(id: String = "p", rhythm: Rhythm = Rhythm(RhythmKind.TimesPerWeek, 3), start: LocalDate = LocalDate.of(2026, 11, 2)) =
    Practice(id = id, title = id, colorKey = "salvia", rhythm = rhythm, startDate = start, createdAt = T0, updatedAt = T0)

fun session(practiceId: String, day: LocalDate) = Entry(
    id = "$practiceId-$day-${day.hashCode()}", kind = EntryKind.Practice, day = day, at = T0, zone = "UTC",
    practiceId = practiceId, createdAt = T0, updatedAt = T0,
)

fun area(id: String = "a", planted: LocalDate = LocalDate.of(2026, 10, 1)) =
    Area(id = id, name = id, colorKey = "salvia", plant = "ipe_amarelo", plantedOn = planted, createdAt = T0, updatedAt = T0)

fun miss(id: String, day: LocalDate, practiceId: String? = null, taskId: String? = null) =
    Miss(id = id, day = day, practiceId = practiceId, taskId = taskId, createdAt = T0, updatedAt = T0)
