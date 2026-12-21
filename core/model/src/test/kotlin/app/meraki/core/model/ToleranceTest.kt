package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tolerância do jardim (D-054): 3 a 5 semanas até morrer, só daí em diante, sem recontar o passado. */
class ToleranceTest {
    private val mon = LocalDate.of(2026, 11, 2)
    private val data = MerakiData(areas = listOf(area()), practices = listOf(practice("p", Rhythm(RhythmKind.Daily), start = mon).copy(areaId = "a")))

    private fun health(d: MerakiData, day: LocalDate) = GardenBuilder.build(d, day).plants.single().health
    private fun weeks(d: MerakiData) = (1..6).map { health(d, mon.plusWeeks(it.toLong())) }

    /** Tolerância valendo desde antes de tudo. */
    private fun from(n: Int) = data.copy(toleranceHistory = listOf(ToleranceChange(mon.minusWeeks(4), n)))

    @Test fun defaultIsThreeWeeksAsBefore() {
        assertEquals(listOf(Health.Sick, Health.VerySick, Health.Dead), weeks(data).take(3))
    }

    @Test fun higherToleranceStretchesDeathButNotTheFirstWarning() {
        assertEquals(listOf(Health.Sick, Health.VerySick, Health.VerySick, Health.Dead), weeks(from(4)).take(4))
        assertEquals(listOf(Health.Sick, Health.Sick, Health.VerySick, Health.VerySick, Health.Dead), weeks(from(5)).take(5))
    }

    @Test fun choiceIsClampedToTheAllowedRange() {
        assertEquals(3, from(1).toleranceWeeks(mon))
        assertEquals(5, from(40).toleranceWeeks(mon))
    }

    @Test fun changingItNeverChangesAnyPlantToday() {
        val day = mon.plusWeeks(3).plusDays(2)
        listOf(3, 4, 5).forEach { old ->
            listOf(3, 4, 5).forEach { new ->
                val before = from(old)
                val after = before.withTolerance(new, day)
                assertEquals(health(before, day), health(after, day), "$old → $new")
            }
        }
    }

    @Test fun itStartsNextWeekAndPastWeeksKeepTheirRule() {
        val wed = mon.plusWeeks(1).plusDays(2)
        val changed = data.withTolerance(5, wed)
        assertEquals(mon.plusWeeks(2), changed.pendingTolerance(wed)!!.from)
        assertEquals(3, changed.toleranceWeeks(changed.weekStart(wed)))
        assertEquals(5, changed.toleranceWeeks(mon.plusWeeks(2)))
        // as duas primeiras semanas perdidas contam 1/3 cada; as seguintes, 1/5
        assertEquals(Health.VerySick, health(changed, mon.plusWeeks(2)))
        assertEquals(Health.Dead, health(changed, mon.plusWeeks(3)))
        // voltar atrás antes de valer desfaz o que estava pendente
        assertNull(changed.withTolerance(3, wed).pendingTolerance(wed))
    }

    @Test fun recoveryIsTheSameForEveryTolerance() {
        val cared = from(5).copy(entries = (14 until 28).map { session("p", mon.plusDays(it.toLong())) })
        assertEquals(Health.Sick, health(cared, mon.plusWeeks(2)))
        assertEquals(Health.Healthy, health(cared, mon.plusWeeks(3)))
    }
}
