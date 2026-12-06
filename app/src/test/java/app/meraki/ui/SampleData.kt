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

    private fun area(id: String, name: String, color: String, order: Int) = Area(id, name, color, order, t0, t0)
    private fun project(id: String, name: String, area: String?, color: String, state: ProjectState = ProjectState.Active) =
        Project(id = id, name = name, areaId = area, colorKey = color, state = state, createdAt = t0, updatedAt = t0)
    private fun task(id: String, title: String, project: String?, planned: LocalDate? = null, deadline: LocalDate? = null, doneDay: LocalDate? = null) =
        Task(id = id, title = title, projectId = project, plannedDate = planned, deadline = deadline,
            doneAt = doneDay?.atTime(10, 0)?.atZone(zone)?.toInstant(), doneDay = doneDay, createdAt = t0, updatedAt = t0)
    private fun practice(id: String, title: String, project: String?, color: String, rhythm: Rhythm, weeksAgo: Long) =
        Practice(id = id, title = title, projectId = project, colorKey = color, rhythm = rhythm, startDate = today.minusWeeks(weeksAgo), createdAt = t0, updatedAt = t0)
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
        for (w in listOf(1, 3, 4)) sessions += entry(++n, EntryKind.Practice, monday.minusWeeks(w.toLong()).plusDays(1), "Piano", "piano", "piano", minutes = 40)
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
            areas = listOf(area("a1", "Estudos", "lavanda", 0), area("a2", "Saúde", "salvia", 1), area("a3", "Música", "rosa", 2)),
            projects = listOf(
                project("tcc", "Dissertação de mestrado", "a1", "lavanda"),
                project("ingles", "Inglês para o intercâmbio", "a1", "ceu", ProjectState.Planned),
                project("saude", "Meia maratona", "a2", "salvia"),
                project("piano", "Recital de junho", "a3", "rosa"),
                project("horta", "Horta na varanda", null, "mostarda", ProjectState.Done),
            ),
            tasks = listOf(
                task("t1", "Reescrever a introdução", "tcc", planned = today),
                task("t2", "Marcar reunião com a orientadora", "tcc", planned = today, deadline = today.plusDays(2)),
                task("t3", "Comprar tênis novo", "saude", planned = today, doneDay = today),
                task("t4", "Revisar referências do capítulo 1", "tcc", planned = today.minusDays(2)),
                task("t5", "Enviar formulário de matrícula", "tcc", doneDay = today.minusDays(1)),
                task("t6", "Inscrição na prova de proficiência", "ingles", deadline = today.plusDays(5)),
                task("t7", "Ligar para o dentista", null, planned = today),
                task("t8", "Escolher a segunda peça do recital", "piano", planned = today.plusDays(2)),
            ),
            practices = listOf(
                practice("corrida", "Corrida", "saude", "salvia", Rhythm(RhythmKind.TimesPerWeek, 3), 8),
                practice("leitura", "Leitura antes de dormir", null, "damasco", Rhythm(RhythmKind.Daily), 6),
                practice("piano", "Piano", "piano", "rosa", Rhythm.weekdays(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), 5),
                practice("along", "Alongamento", "saude", "menta", Rhythm(RhythmKind.TimesPerWeek, 2), 7),
                practice("ingles-p", "Inglês com podcast", "ingles", "ceu", Rhythm(RhythmKind.TimesPerWeek, 4), 0),
            ),
            entries = sessions + notes,
        )
    }
}
