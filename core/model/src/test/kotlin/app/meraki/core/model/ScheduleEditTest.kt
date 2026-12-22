package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleEditTest {
    private val day = LocalDate.of(2026, 12, 8)
    private fun practice(rhythm: Rhythm, vararg slots: Slot) =
        Practice(id = "p", title = "Corrida", colorKey = "salvia", rhythm = rhythm, startDate = day, slots = slots.toList(), createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
    private val weekdays = practice(Rhythm(RhythmKind.Weekdays, days = setOf(1, 3)), Slot(1, 400, 45), Slot(3, 420, 60))
    private val daily = practice(Rhythm(RhythmKind.Daily), Slot(1, 1320, 30))

    @Test fun movingKeepsTheDurationAndTheOtherDays() {
        assertEquals(listOf(Slot(3, 420, 60), Slot(1, 600, 45)), ScheduleEdit.move(weekdays, 1, 1, 600)!!.slots)
    }

    @Test fun movingToAnotherDayTakesTheRhythmAlong() {
        val p = ScheduleEdit.move(weekdays, 1, 5, 600)!!
        assertEquals(setOf(3, 5), p.rhythm.days)
        assertEquals(Slot(5, 600, 45), p.slots.first { it.day == 5 })
        assertTrue(p.slots.none { it.day == 1 })
    }

    @Test fun refusesTakenDaysDailyAndFlexible() {
        assertNull(ScheduleEdit.move(weekdays, 1, 3, 600))
        assertNull(ScheduleEdit.move(daily, 1, 2, 600))
        assertNull(ScheduleEdit.move(practice(Rhythm(RhythmKind.TimesPerWeek, 3)), 1, 1, 600))
    }

    @Test fun droppingWhereItWasChangesNothing() = assertEquals(weekdays, ScheduleEdit.move(weekdays, 1, 1, 400))

    @Test fun untimedGetsTheDurationOfAnotherDayOrAnHour() {
        assertEquals(30, ScheduleEdit.move(daily, 4, 4, 600)!!.slots.first { it.day == 4 }.minutes)
        val none = practice(Rhythm(RhythmKind.Weekdays, days = setOf(2)))
        assertEquals(Slot(2, 600, 60), ScheduleEdit.move(none, 2, 2, 600)!!.slots.single())
    }

    @Test fun startAndEndStayInsideTheDay() {
        assertEquals(0, ScheduleEdit.move(weekdays, 1, 1, -90)!!.slots.first { it.day == 1 }.start)
        assertEquals(1425, ScheduleEdit.move(weekdays, 1, 1, 2000)!!.slots.first { it.day == 1 }.start)
        assertEquals(15, ScheduleEdit.resize(weekdays, 1, 300)!!.slots.first { it.day == 1 }.minutes)
        assertEquals(1040, ScheduleEdit.resize(weekdays, 1, 3000)!!.slots.first { it.day == 1 }.minutes)
    }

    @Test fun oneDayCanSetAllTheOthers() {
        assertTrue(ScheduleEdit.differsOnOtherDays(daily, 1))
        val p = ScheduleEdit.useOnAllDays(daily, 1)!!
        assertEquals((1..7).map { Slot(it, 1320, 30) }, p.slots)
        assertFalse(ScheduleEdit.differsOnOtherDays(p, 1))
    }

    @Test fun snapsToQuarters() = assertEquals(listOf(0, 0, 15, 405, 1440), listOf(0, 7, 8, 400, 1435).map(ScheduleEdit::snap))

    @Test fun undoingOnTheSameDayLeavesNoTraceInTheHistory() {
        var n = 0
        val id = { "r${n++}" }
        val first = Schedules.record(emptyList(), weekdays, day.minusDays(30), id, Instant.EPOCH)
        val changed = Schedules.record(first, ScheduleEdit.move(weekdays, 1, 5, 600)!!, day, id, Instant.EPOCH)
        assertEquals(2, changed.size)
        assertEquals(first, Schedules.record(changed, weekdays, day, id, Instant.EPOCH))
    }
}
