package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class WeekTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val mwf = Rhythm(RhythmKind.Weekdays, days = setOf(1, 3, 5))

    @Test fun offDaysAreLockedAndTodayIsNotCharged() {
        val p = practice("p", mwf)
        val data = MerakiData(practices = listOf(p), entries = listOf(session("p", monday)))
        assertEquals(DayMark.Off, Week.mark(data, p, monday.plusDays(1), monday.plusDays(2)))
        assertEquals(DayMark.Done, Week.mark(data, p, monday, monday.plusDays(2)))
        assertEquals(DayMark.Open, Week.mark(data, p, monday.plusDays(2), monday.plusDays(2)))
        assertEquals(DayMark.Future, Week.mark(data, p, monday.plusDays(4), monday.plusDays(2)))
        // Até quarta (hoje inteiro): 2 devidas, 1 feita; sexta ainda não entra; nada perdido.
        assertEquals(Tally(3.0, 1.0, 2.0, 0.0), Progress.practice(data, p, monday, monday.plusDays(2)))
    }

    @Test fun makeUpSessionCountsInTheMissedWeek() {
        val p = practice("p", mwf)
        val madeUp = session("p", monday.plusDays(5)).copy(makeUpFor = monday.plusDays(2))
        val data = MerakiData(practices = listOf(p), entries = listOf(session("p", monday), madeUp, session("p", monday.plusDays(4))))
        assertEquals(Tally(3.0, 3.0, 3.0, 0.0), Progress.practice(data, p, monday, monday.plusDays(6)))
    }

    @Test fun moods() {
        val p = practice("p", Rhythm(RhythmKind.Daily))
        val q = practice("q", Rhythm(RhythmKind.Daily))
        val full = MerakiData(practices = listOf(p, q), entries = (0..6).flatMap { listOf(session("p", monday.plusDays(it.toLong())), session("q", monday.plusDays(it.toLong()))) })
        val sunday = monday.plusDays(6)
        assertEquals(Mood.FlowerRain, Progress.mood(Progress.week(full, sunday, sunday), sunday))
        val poor = MerakiData(practices = listOf(p, q), entries = listOf(session("p", monday)))
        assertEquals(Mood.Ghost, Progress.mood(Progress.week(poor, sunday, sunday), sunday))
    }

    @Test fun aTaskMarkedNotDoneStillCountsAsExpected() {
        val t = Task(id = "t", title = "Ligar", createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH)
        val data = MerakiData(tasks = listOf(t), misses = listOf(miss("m", monday, taskId = "t")))
        // "Não fiz" tira a data planejada, mas a atividade continua devendo na semana.
        assertEquals(Tally(1.0, 0.0, 1.0, 1.0), Progress.task(data, t, monday, monday.plusDays(2)))
        val dismissed = data.copy(misses = data.misses.map { it.copy(dismissed = true) })
        assertEquals(null, Progress.task(dismissed, t, monday, monday.plusDays(2)))
    }

    @Test fun timetableHasTimedTasksSlotsAndUntimedItems() {
        val p = practice("p", mwf).copy(abbr = "ENG", slots = listOf(Slot(1, 19 * 60, 60)))
        val free = practice("q", Rhythm(RhythmKind.Weekdays, days = setOf(1))).copy(title = "Leitura")
        val t = Task(id = "t", title = "Reunião", plannedDate = monday, startMinute = 9 * 60, durationMinutes = 30, createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH)
        val data = MerakiData(practices = listOf(p, free), tasks = listOf(t))
        val blocks = Timetable.day(data, monday)
        assertEquals(listOf(9 * 60, 19 * 60), blocks.map { it.start })
        assertEquals("ENG", blocks.last().abbr)
        assertEquals(listOf("Leitura"), Timetable.untimed(data, monday).map { it.title })
    }

    @Test fun scheduleIsTheUsualWeekWithoutTasksOrDates() {
        val p = practice("p", mwf).copy(abbr = "ENG", slots = listOf(Slot(1, 19 * 60, 60), Slot(3, 7 * 60, 30)))
        val flex = practice("q").copy(title = "Leitura")
        val paused = practice("r", mwf).copy(paused = true, slots = listOf(Slot(1, 8 * 60)))
        val t = Task(id = "t", title = "Reunião", plannedDate = monday, startMinute = 9 * 60, durationMinutes = 30, createdAt = java.time.Instant.EPOCH, updatedAt = java.time.Instant.EPOCH)
        val s = Schedule.of(MerakiData(practices = listOf(p, flex, paused), tasks = listOf(t), entries = listOf(session("p", monday))))
        assertEquals(listOf(1 to 19 * 60, 3 to 7 * 60), s.blocks.map { it.weekday to it.start })
        // Sexta é dia da prática mas não tem hora: fica na faixa "sem hora".
        assertEquals(listOf(5), s.untimed.map { it.weekday })
        assertEquals(listOf("Leitura"), s.flexible.map { it.title })
    }

    // Reposição dentro da semana (D-031/D-033). Dia de reposição padrão: sábado.

    @Test fun makeUpGoesToTheNextMakeUpDayOfTheSameWeek() {
        val p = practice("p", mwf)
        val data = MerakiData(practices = listOf(p), misses = listOf(miss("m", monday, practiceId = "p")))
        val m = data.misses.single()
        assertEquals(monday.plusDays(5), MakeUp.suggested(data, m)) // sábado
        assertEquals(monday.plusDays(6), MakeUp.deadline(data, m)) // domingo
        // sem dia de reposição depois da falta: o último dia da semana
        val sundayOnly = data.copy(settings = Settings(makeUpDays = emptySet()))
        assertEquals(monday.plusDays(6), MakeUp.suggested(sundayOnly, m))
        // falta no último dia: não há outro dia, só o próprio
        val last = miss("l", monday.plusDays(6), practiceId = "p")
        assertEquals(null, MakeUp.suggested(data, last))
    }

    @Test fun makeUpsNeverCrossTheWeek() {
        val p = practice("p", mwf)
        val data = MerakiData(practices = listOf(p), misses = listOf(miss("m", monday, practiceId = "p")))
        assertEquals(1, MakeUp.open(data, monday.plusDays(6)).size)
        assertEquals(0, MakeUp.open(data, monday.plusDays(7)).size) // segunda seguinte: já não dá
        assertEquals(listOf("m"), MakeUp.expiring(data, monday.plusDays(6)).map { it.id })
        assertEquals(0, MakeUp.expiring(data, monday.plusDays(5)).size)
        // encerrada não reabre: não é mais falta aberta
        val expired = data.copy(misses = data.misses.map { it.copy(expiredOn = monday.plusDays(6)) })
        assertEquals(0, MakeUp.open(expired, monday.plusDays(3)).size)
    }

    @Test fun lateMakeUpStillShowsTodayUntilTheWeekEnds() {
        val p = practice("p", mwf)
        val m = miss("m", monday, practiceId = "p").copy(makeUpOn = monday.plusDays(2), makeUpAt = 19 * 60)
        val data = MerakiData(practices = listOf(p), misses = listOf(m))
        assertEquals(emptyList(), MakeUp.dueToday(data, monday.plusDays(1)).map { it.id })
        assertEquals(listOf("m"), MakeUp.dueToday(data, monday.plusDays(2)).map { it.id })
        assertEquals(true, MakeUp.late(data, m, monday.plusDays(4)))
        assertEquals(listOf("m"), MakeUp.dueToday(data, monday.plusDays(4)).map { it.id })
    }

    @Test fun weeklyPracticesHaveNoMakeUp() {
        val p = practice("p", Rhythm(RhythmKind.TimesPerWeek, 3))
        val data = MerakiData(practices = listOf(p), misses = listOf(miss("m", monday, practiceId = "p")))
        assertEquals(0, MakeUp.open(data, monday.plusDays(1)).size)
    }

    @Test fun weekStartCanBeSunday() {
        val wednesday = monday.plusDays(2)
        assertEquals(monday.minusDays(1), Week.start(wednesday, 7))
        assertEquals(monday, Week.start(wednesday, 1))
        assertEquals(6, Week.lastDayOfWeek(7)) // sábado
        assertEquals(7, Week.lastDayOfWeek(1)) // domingo
        val data = MerakiData(settings = Settings(weekStartsOn = 7))
        assertEquals(monday.plusDays(5), data.weekEnd(wednesday))
        assertEquals(monday.minusDays(1) to monday.plusDays(5), Goal.range(GoalPeriod.Week, wednesday, 7).let { it.first to it.second })
    }

    @Test fun makeUpDayBeyondTheWeekStillShowsBeforeItEnds() {
        // remarcada (na 0.5) para a quarta da semana seguinte: aparece no domingo, último dia possível
        val m = miss("m", monday, practiceId = "p").copy(makeUpOn = monday.plusDays(9))
        val data = MerakiData(practices = listOf(practice("p", mwf)), misses = listOf(m))
        assertEquals(monday.plusDays(6), MakeUp.dueOn(data, m))
        assertEquals(listOf("m"), MakeUp.dueToday(data, monday.plusDays(6)).map { it.id })
    }

    @Test fun aFutureMakeUpDayShowsWhatIsPlannedForIt() {
        // reposição aos domingos; faltas na segunda e na terça; olhando o domingo na quarta
        val p = practice("p", Rhythm(RhythmKind.Daily))
        val data = MerakiData(
            settings = Settings(makeUpDays = setOf(7)),
            practices = listOf(p),
            misses = listOf(miss("a", monday, practiceId = "p"), miss("b", monday.plusDays(1), practiceId = "p")),
        )
        val wednesday = monday.plusDays(2)
        assertEquals(listOf("a", "b"), MakeUp.on(data, monday.plusDays(6), wednesday).map { it.id })
        assertEquals(emptyList(), MakeUp.on(data, monday.plusDays(5), wednesday).map { it.id })
        assertEquals(emptyList(), MakeUp.on(data, wednesday, wednesday).map { it.id }) // hoje não é dia de repor
        assertEquals(listOf("a", "b"), MakeUp.on(data, monday.plusDays(6), monday.plusDays(6)).map { it.id })
    }
}
