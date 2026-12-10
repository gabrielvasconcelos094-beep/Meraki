package app.meraki.ui

import app.meraki.core.model.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Dados de exemplo inspirados nos cenários de docs/cenarios.md. */
object SampleData {
    val zone: ZoneId = ZoneId.of("America/Sao_Paulo")
    val today: LocalDate = LocalDate.of(2026, 12, 8)
    val now: Instant = today.atTime(LocalTime.of(9, 30)).atZone(zone).toInstant()
    private val t0 = today.minusWeeks(8).atStartOfDay(zone).toInstant()

    private fun area(id: String, name: String, color: String, order: Int, plant: String) =
        Area(id, name, color, order, plant = plant, plantedOn = today.minusWeeks(8), createdAt = t0, updatedAt = t0)
    private fun project(id: String, name: String, area: String?, color: String, state: ProjectState = ProjectState.Active, abbr: String = "") =
        Project(id = id, name = name, areaId = area, colorKey = color, state = state, abbr = abbr, createdAt = t0, updatedAt = t0)
    private fun task(id: String, title: String, project: String?, planned: LocalDate? = null, deadline: LocalDate? = null, doneDay: LocalDate? = null, at: Int? = null, minutes: Int = 60) =
        Task(id = id, title = title, projectId = project, plannedDate = planned, deadline = deadline, startMinute = at, durationMinutes = minutes,
            doneAt = doneDay?.atTime(10, 0)?.atZone(zone)?.toInstant(), doneDay = doneDay, createdAt = t0, updatedAt = t0)
    private fun practice(id: String, title: String, project: String?, color: String, rhythm: Rhythm, weeksAgo: Long, abbr: String = "", slots: List<Slot> = emptyList(), area: String? = null) =
        Practice(id = id, title = title, projectId = project, colorKey = color, rhythm = rhythm, startDate = today.minusWeeks(weeksAgo), abbr = abbr, slots = slots, areaId = area, createdAt = t0, updatedAt = t0)
    private fun slots(days: List<Int>, at: Int, minutes: Int) = days.map { Slot(it, at, minutes) }
    private fun entry(n: Int, kind: EntryKind, day: LocalDate, text: String, project: String? = null, practice: String? = null, task: String? = null, minutes: Int? = null) =
        Entry(id = "e$n", kind = kind, day = day, at = day.atTime(LocalTime.of(7 + n % 12, (n * 7) % 60)).atZone(zone).toInstant(), zone = zone.id,
            text = text, projectId = project, practiceId = practice, taskId = task, minutes = minutes, createdAt = t0, updatedAt = t0)

    val data: MerakiData by lazy {
        val monday = today.with(DayOfWeek.MONDAY)
        val sessions = mutableListOf<Entry>()
        var n = 0
        // Corrida: 3×/semana, constante há 8 semanas.
        for (w in 1..8) for (d in listOf(0L, 2L, 4L)) sessions += entry(++n, EntryKind.Practice, monday.minusWeeks(w.toLong()).plusDays(d), "Corrida", "saude", "corrida", minutes = 35)
        sessions += entry(++n, EntryKind.Practice, monday, "Corrida", "saude", "corrida", minutes = 30)
        // Piano: dias fixos, irregular.
        for (w in 1..4) sessions += entry(++n, EntryKind.Practice, monday.minusWeeks(w.toLong()).plusDays(1), "Piano", "piano", "piano", minutes = 40)
        for (w in 2..4) sessions += entry(++n, EntryKind.Practice, monday.minusWeeks(w.toLong()).plusDays(3), "Piano", "piano", "piano", minutes = 40)
        sessions += entry(++n, EntryKind.Practice, today, "Piano", "piano", "piano", minutes = 25)
        // Leitura: diária, quase constante.
        for (d in 1..40) if (d % 5 != 0) sessions += entry(++n, EntryKind.Practice, today.minusDays(d.toLong()), "Leitura", null, "leitura", minutes = 20)
        // Alongamento: abandonado há semanas.
        sessions += entry(++n, EntryKind.Practice, today.minusWeeks(5), "Alongamento", "saude", "along")
        val notes = listOf(
            entry(++n, EntryKind.Note, today, "Revisei o capítulo 2 com calma. A estrutura finalmente fez sentido.", "tcc", minutes = 90),
            entry(++n, EntryKind.Task, today.minusDays(1), "Enviar formulário de matrícula", "tcc", task = "t5"),
            entry(++n, EntryKind.Note, today.minusDays(1), "Primeira vez tocando a peça inteira sem parar.", "piano"),
        )
        MerakiData(
            areas = listOf(area("a1", "Estudos", "lavanda", 0, "ipe_amarelo"), area("a2", "Saúde", "salvia", 1, "laranjeira"), area("a3", "Música", "rosa", 2, "girassol")),
            projects = listOf(
                project("tcc", "Dissertação de mestrado", "a1", "lavanda", abbr = "DISS").copy(
                    goals = listOf(
                        Goal(id = "g1", kind = GoalKind.Quantitative, text = "Revisar os capítulos da qualificação", target = 3, current = 1, unit = "capítulos", period = GoalPeriod.Month, start = today.withDayOfMonth(1), end = today.withDayOfMonth(today.lengthOfMonth())),
                        Goal(id = "g2", kind = GoalKind.Concrete, text = "Enviar a introdução para a orientadora", period = GoalPeriod.Week, start = today.with(DayOfWeek.MONDAY), end = today.with(DayOfWeek.SUNDAY)),
                        Goal(id = "g0", kind = GoalKind.Concrete, text = "Fechar o sumário", period = GoalPeriod.Week, start = today.minusWeeks(1).with(DayOfWeek.MONDAY), end = today.minusWeeks(1).with(DayOfWeek.SUNDAY), achievedOn = today.minusDays(9)),
                    ),
                ),
                project("ingles", "Inglês para o intercâmbio", "a1", "ceu", ProjectState.Planned, abbr = "ENG"),
                project("saude", "Meia maratona", "a2", "salvia", abbr = "MM"),
                project("piano", "Recital de junho", "a3", "rosa", abbr = "REC"),
                project("horta", "Horta na varanda", null, "mostarda", ProjectState.Done),
            ),
            tasks = listOf(
                task("t1", "Reescrever a introdução", "tcc", planned = today, at = 9 * 60, minutes = 120),
                task("t2", "Marcar reunião com a orientadora", "tcc", planned = today, deadline = today.plusDays(2), at = 14 * 60, minutes = 30),
                task("t3", "Comprar tênis novo", "saude", planned = today, doneDay = today),
                task("t4", "Revisar referências do capítulo 1", "tcc", planned = today.minusDays(2)),
                task("t5", "Enviar formulário de matrícula", "tcc", doneDay = today.minusDays(1)),
                task("t6", "Inscrição na prova de proficiência", "ingles", deadline = today.plusDays(5)),
                task("t7", "Ligar para o dentista", null, planned = today),
                task("t8", "Escolher a segunda peça do recital", "piano", planned = today.plusDays(2)),
            ),
            practices = listOf(
                practice("corrida", "Corrida", "saude", "salvia", Rhythm.weekdays(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), 8, abbr = "RUN", slots = slots(listOf(1, 3, 5), 6 * 60 + 30, 45)),
                practice("leitura", "Leitura antes de dormir", null, "damasco", Rhythm(RhythmKind.Daily), 6, abbr = "LEIT", slots = slots((1..7).toList(), 22 * 60, 30), area = "a1"),
                practice("piano", "Piano", "piano", "rosa", Rhythm.weekdays(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), 5, abbr = "PIA", slots = slots(listOf(2, 4), 19 * 60, 60)),
                practice("along", "Alongamento", "saude", "menta", Rhythm(RhythmKind.TimesPerWeek, 2), 7),
                practice("ingles-p", "Inglês com podcast", "ingles", "ceu", Rhythm(RhythmKind.TimesPerWeek, 4), 0),
            ),
            entries = sessions + notes,
            // Piano na quinta passada ficou sem fazer e a semana acabou sem reposição: Música adoece.
            misses = listOf(Miss(id = "m1", day = monday.minusDays(4), practiceId = "piano", createdAt = t0, updatedAt = t0)),
        )
    }

    /** Música sem cuidado há semanas: três semanas seguidas sem cumprir, a planta morre. */
    val dead: MerakiData by lazy {
        val monday = today.with(DayOfWeek.MONDAY)
        val misses = (1..4).map { w -> Miss(id = "d$w", day = monday.minusWeeks(w.toLong()).plusDays(1), practiceId = "piano", createdAt = t0, updatedAt = t0) }
        data.copy(entries = data.entries.filter { it.practiceId != "piano" && it.projectId != "piano" }, tasks = data.tasks.filter { it.projectId != "piano" }, misses = misses)
    }

    /**
     * Para as telas de análise do Balanço: marcadores nas faltas, uma mudança de horário do piano
     * (19h → 7h30) e uma leitura que passou de sem horário a 22h, para comparar o antes e o depois.
     */
    val insights: MerakiData by lazy {
        val monday = today.with(DayOfWeek.MONDAY)
        val tags = listOf("Cansaço", "Visita", "Trabalho", "Chuva").mapIndexed { i, n -> Tag("tag$i", n, t0, t0) }
        fun rec(p: String, n: Int, from: LocalDate, slots: List<Slot>) = ScheduleRecord("$p-h$n", p, from, slots, createdAt = t0)
        val history = listOf(
            rec("corrida", 1, today.minusWeeks(8), slots(listOf(1, 3, 5), 6 * 60 + 30, 45)),
            rec("piano", 1, today.minusWeeks(5), slots(listOf(2, 4), 19 * 60, 60)),
            rec("piano", 2, monday.minusWeeks(2), slots(listOf(2, 4), 7 * 60 + 30, 60)),
            rec("leitura", 1, today.minusWeeks(6), emptyList()),
            rec("leitura", 2, monday.minusWeeks(3), slots((1..7).toList(), 22 * 60, 30)),
        )
        // Leitura: dias sem sessão (de 5 em 5) ficam como falta, com motivos variados.
        val reasons = listOf(listOf("tag0"), listOf("tag1"), listOf("tag0", "tag2"), emptyList(), listOf("tag0"), listOf("tag3"), listOf("tag0"), listOf("tag2"))
        val readingMisses = (1..8).map { k ->
            val d = today.minusDays(5L * k)
            Miss(id = "r$k", day = d, practiceId = "leitura", tagIds = reasons[k - 1], auto = reasons[k - 1].isEmpty(),
                resolvedOn = if (k % 3 == 0) d.plusDays(1) else null, expiredOn = if (k % 3 != 0) d.with(DayOfWeek.SUNDAY).plusDays(0) else null,
                createdAt = t0, updatedAt = t0)
        }
        val pianoMisses = (1..5).map { k ->
            val d = monday.minusWeeks(k.toLong()).plusDays(3)
            Miss(id = "pm$k", day = d, practiceId = "piano", tagIds = if (k % 2 == 0) listOf("tag1") else listOf("tag0", "tag2"), expiredOn = d.with(DayOfWeek.SUNDAY), createdAt = t0, updatedAt = t0)
        }
        data.copy(tags = tags, scheduleHistory = history, misses = data.misses + readingMisses + pianoMisses)
    }
}
