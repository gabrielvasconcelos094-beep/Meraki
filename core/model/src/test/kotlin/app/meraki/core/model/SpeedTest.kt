package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

/** Três anos de uso intenso: as contas de abrir o app não podem crescer até travar a tela. */
class SpeedTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val start = today.minusYears(3)
    private val t0 = Instant.EPOCH

    private val years: MerakiData by lazy {
        val days = generateSequence(start) { it.plusDays(1) }.takeWhile { it.isBefore(today) }.toList()
        val practices = (0..11).map { Practice(id = "p$it", title = "P$it", areaId = "a${it % 6}", colorKey = "rosa", rhythm = Rhythm(RhythmKind.Daily), slots = (1..7).map { d -> Slot(d, 360 + 60 * d, 45) }, startDate = start, createdAt = t0, updatedAt = t0) }
        MerakiData(
            areas = (0..5).map { Area("a$it", "A$it", "rosa", it, plantedOn = start, createdAt = t0, updatedAt = t0) },
            practices = practices,
            tasks = (0..1999).map { val d = days[it % days.size]; Task(id = "t$it", title = "T", plannedDate = d, doneDay = d, doneAt = t0, createdAt = t0, updatedAt = t0) },
            entries = days.flatMapIndexed { i, d -> practices.filterIndexed { k, _ -> (i + k) % 6 != 0 }.map { Entry("e$i${it.id}", EntryKind.Practice, d, t0, "UTC", practiceId = it.id, createdAt = t0, updatedAt = t0) } },
            misses = days.flatMapIndexed { i, d -> practices.filterIndexed { k, _ -> (i + k) % 6 == 0 }.map { Miss("m$i${it.id}", d, practiceId = it.id, createdAt = t0, updatedAt = t0) } },
            closedThrough = today.minusDays(1),
        )
    }

    /** Sem os índices isto levava perto de cinco segundos; o limite é folgado para não depender da máquina. */
    @Test fun gardenOfThreeYears() {
        GardenBuilder.build(years, today)
        val fresh = years.copy(closedThrough = today) // cópia nova, como a que cada edição faz: nada guardado
        val from = System.nanoTime()
        GardenBuilder.build(fresh, today); Progress.week(fresh, today, today); Timetable.day(fresh, today)
        val ms = (System.nanoTime() - from) / 1_000_000
        println("TIME jardim $ms ms")
        assertTrue(ms < 1000, "levou $ms ms")
    }
}
