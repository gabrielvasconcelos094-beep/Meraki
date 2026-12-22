package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class RemindersTest {
    private val t0 = Instant.EPOCH
    private val mon = LocalDate.of(2026, 12, 7)
    private fun practice(rhythm: Rhythm, slots: List<Slot> = emptyList(), before: Int? = null, at: Int? = null) =
        Practice(id = "p", title = "Piano", colorKey = "rosa", rhythm = rhythm, slots = slots, startDate = mon.minusYears(1), remindBefore = before, remindAt = at, createdAt = t0, updatedAt = t0)
    private fun entry(day: LocalDate) = Entry(id = "e$day", kind = EntryKind.Practice, day = day, at = t0, zone = "UTC", practiceId = "p", createdAt = t0, updatedAt = t0)
    private val fixed = Rhythm(RhythmKind.Weekdays, days = setOf(1, 3))

    @Test fun offUnlessChosen() {
        assertNull(Reminders.next(MerakiData(practices = listOf(practice(fixed, listOf(Slot(1, 600, 60))))), mon.atTime(0, 0)))
    }

    @Test fun slotsAndDaysWithoutATime() {
        val d = MerakiData(practices = listOf(practice(fixed, listOf(Slot(1, 600, 60)), before = 30, at = 480)))
        assertEquals(mon.atTime(9, 30), Reminders.next(d, mon.atTime(9, 0))!!.at)
        assertEquals(mon.plusDays(2).atTime(8, 0), Reminders.next(d, mon.atTime(9, 30))!!.at)   // quarta, sem horário
        assertEquals(mon.plusDays(7).atTime(9, 30), Reminders.next(d, mon.plusDays(2).atTime(8, 0))!!.at)
    }

    @Test fun midnightItemsBelongToTheDayThatTurnsAtFour() {
        val d = MerakiData(settings = Settings(dayStartHour = 4), practices = listOf(practice(fixed, listOf(Slot(1, 60, 30)), before = 0)))
        val r = Reminders.next(d, mon.atTime(12, 0))!!
        assertEquals(mon, r.day)
        assertEquals(mon.plusDays(1).atTime(1, 0), r.at)
        assertEquals(mon.atTime(1, 0), Reminders.next(d.copy(settings = Settings()), mon.minusDays(1).atTime(12, 0))!!.at)
        // o lembrete antes da meia-noite de um item logo depois dela
        val early = d.copy(settings = Settings(), practices = listOf(practice(fixed, listOf(Slot(1, 20, 30)), before = 30)))
        assertEquals(mon.minusDays(1).atTime(23, 50), Reminders.next(early, mon.minusDays(1).atTime(12, 0))!!.at)
    }

    @Test fun nothingForWhatIsMarkedPausedOrResting() {
        val base = MerakiData(practices = listOf(practice(fixed, listOf(Slot(1, 600, 60)), before = 0)))
        assertEquals(1, Reminders.on(base, mon).size)
        assertTrue(Reminders.on(base.copy(entries = listOf(entry(mon))), mon).isEmpty())
        assertTrue(Reminders.on(base.copy(skips = listOf(Skip("s", mon, practiceId = "p", createdAt = t0, updatedAt = t0))), mon).isEmpty())
        assertTrue(Reminders.on(base.copy(misses = listOf(Miss("m", mon, practiceId = "p", createdAt = t0, updatedAt = t0))), mon).isEmpty())
        assertTrue(Reminders.on(base.copy(practices = base.practices.map { it.copy(paused = true, pausedSpans = listOf(DaySpan(mon))) }), mon).isEmpty())
        assertTrue(Reminders.on(base.copy(respites = listOf(Respites.create(base, RespitePlan(), "r", mon, 7, t0))), mon).isEmpty())
        val key = "p@$mon"; val tue = mon.plusDays(1)
        fun miss(auto: Boolean) = base.copy(misses = listOf(Miss("m", mon, practiceId = "p", auto = auto, createdAt = t0, updatedAt = t0)))
        assertTrue(Reminders.isOpen(base, key, mon))
        assertFalse(Reminders.isOpen(base.copy(entries = listOf(entry(mon))), key, mon))
        assertTrue(Reminders.isOpen(miss(auto = true), key, tue))      // o dia virou sem ninguém marcar
        assertFalse(Reminders.isOpen(miss(auto = false), key, tue))    // a pessoa disse que não fez
        assertFalse(Reminders.isOpen(miss(auto = true), key, mon.plusDays(7)))
    }

    @Test fun timesPerWeekStopsWhenTheWeekIsDone() {
        val d = MerakiData(practices = listOf(practice(Rhythm(RhythmKind.TimesPerWeek, 2), at = 1200)))
        assertEquals(mon.atTime(20, 0), Reminders.next(d, mon.atTime(8, 0))!!.at)
        val met = d.copy(entries = listOf(entry(mon), entry(mon.plusDays(1))))
        assertEquals(mon.plusDays(7).atTime(20, 0), Reminders.next(met, mon.plusDays(2).atTime(8, 0))!!.at)
    }

    @Test fun tasksNeedADayAndATime() {
        fun task(day: LocalDate?, start: Int?) = Task(id = "t", title = "Dentista", plannedDate = day, startMinute = start, remindBefore = 60, createdAt = t0, updatedAt = t0)
        assertEquals(mon.atTime(13, 0), Reminders.next(MerakiData(tasks = listOf(task(mon, 840))), mon.atTime(8, 0))!!.at)
        assertNull(Reminders.next(MerakiData(tasks = listOf(task(mon, null))), mon.atTime(8, 0)))
        assertNull(Reminders.next(MerakiData(tasks = listOf(task(null, 840))), mon.atTime(8, 0)))
        assertNull(Reminders.next(MerakiData(tasks = listOf(task(mon, 840).copy(doneAt = t0, doneDay = mon))), mon.atTime(8, 0)))
    }

    @Test fun draggingAnUntimedPracticeKeepsItsReminder() {
        val p = practice(fixed, at = 1200)
        val moved = ScheduleEdit.move(p, 1, 1, 600)!!
        assertEquals(mon.atTime(10, 0), Reminders.next(MerakiData(practices = listOf(moved)), mon.atTime(8, 0))!!.at)
        assertNull(ScheduleEdit.move(practice(fixed), 1, 1, 600)!!.remindBefore)
    }

    @Test fun dueIsAHalfOpenWindow() {
        val d = MerakiData(practices = listOf(practice(fixed, listOf(Slot(1, 600, 60)), before = 0)))
        val at: LocalDateTime = mon.atTime(10, 0)
        assertEquals(1, Reminders.due(d, at.minusMinutes(1), at).size)
        assertTrue(Reminders.due(d, at, at.plusHours(1)).isEmpty())
        assertTrue(Reminders.due(d, at, at.minusHours(1)).isEmpty())
    }
}
