package app.meraki.core.model

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DayCloseTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val sunday = monday.plusDays(6)
    private val daily = Rhythm(RhythmKind.Daily)

    private fun skip(day: LocalDate, practiceId: String? = null, taskId: String? = null) =
        Skip(id = "s-$day-$practiceId-$taskId", day = day, practiceId = practiceId, taskId = taskId, createdAt = T0, updatedAt = T0)

    private fun task(id: String, planned: LocalDate, projectId: String? = null) =
        Task(id = id, title = id, plannedDate = planned, projectId = projectId, createdAt = T0, updatedAt = T0)

    @Test fun dezAtividadesDiariasDuasFeitasOitoViramFalta() {
        val practices = (1..10).map { practice("p$it", daily) }
        val data = MerakiData(practices = practices, entries = listOf(session("p1", monday), session("p2", monday)))
        val pending = DayClose.pending(data, monday, monday)
        assertEquals(8, pending.size)
        assertEquals((3..10).map { "p$it" }.toSet(), pending.map { it.practiceId }.toSet())
    }

    @Test fun naoDuplicaNemSobrescreveRegistroManual() {
        val data = MerakiData(
            practices = listOf(practice("a", daily), practice("b", daily), practice("c", daily)),
            misses = listOf(miss("m", monday, practiceId = "a")),
            skips = listOf(skip(monday, practiceId = "b")),
        )
        // "a" já tem falta marcada; "b" está neutra: só "c" vira falta.
        assertEquals(listOf("c"), DayClose.pending(data, monday, monday).map { it.practiceId })
    }

    @Test fun praticaSemanalNaoFalhaEmDiaIsolado() {
        val p = practice("lit", Rhythm(RhythmKind.TimesPerWeek, 4))
        val data = MerakiData(practices = listOf(p), entries = listOf(session("lit", monday.plusDays(1))))
        // Segunda a sábado: nenhum dia isolado vira falta.
        assertTrue(DayClose.pending(data, monday, sunday.minusDays(1)).isEmpty())
        // Ao fechar o domingo, só o que faltou para a meta: 4 − 1 = 3.
        val end = DayClose.pending(data, sunday, sunday)
        assertEquals(3, end.size)
        assertTrue(end.all { it.day == sunday && it.practiceId == "lit" && it.closed })
    }

    @Test fun praticaSemanalContaVariasSessoesNoMesmoDia() {
        val p = practice("lit", Rhythm(RhythmKind.TimesPerWeek, 3))
        val three = (0 until 3).map { session("lit", sunday).copy(id = "s$it") }
        assertTrue(DayClose.pending(MerakiData(practices = listOf(p), entries = three), monday, sunday).isEmpty())
    }

    @Test fun praticaSemanalFechaNoUltimoDiaDaSemanaEscolhida() {
        // semana começando no domingo: o último dia é o sábado
        val p = practice("lit", Rhythm(RhythmKind.TimesPerWeek, 2), start = monday.minusDays(1))
        val data = MerakiData(settings = Settings(weekStartsOn = 7), practices = listOf(p))
        val end = DayClose.pending(data, monday, sunday)
        assertEquals(2, end.size)
        assertTrue(end.all { it.day == sunday.minusDays(1) })
    }

    @Test fun praticaSemanalDesuntaFaltasJaMarcadasEDiasNeutrosNaoMudamAMeta() {
        val p = practice("lit", Rhythm(RhythmKind.TimesPerWeek, 4))
        val data = MerakiData(
            practices = listOf(p),
            entries = listOf(session("lit", monday), session("lit", monday.plusDays(2))),
            misses = listOf(miss("m", monday.plusDays(3), practiceId = "lit")),
            skips = listOf(skip(monday.plusDays(1), practiceId = "lit")),
        )
        assertEquals(1, DayClose.pending(data, monday, sunday).size)
    }

    @Test fun diasMarcadosSoNosDiasDaPratica() {
        val p = practice("ing", Rhythm.weekdays(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.WEDNESDAY))
        val pending = DayClose.pending(MerakiData(practices = listOf(p)), monday, sunday)
        assertEquals(listOf(monday, monday.plusDays(2)), pending.map { it.day })
    }

    @Test fun praticaPausadaOuDeProjetoPausadoNaoCobra() {
        val project = Project(id = "pr", name = "pr", colorKey = "salvia", state = ProjectState.Paused, createdAt = T0, updatedAt = T0)
        val data = MerakiData(
            projects = listOf(project),
            practices = listOf(practice("a", daily).copy(paused = true), practice("b", daily).copy(projectId = "pr")),
            tasks = listOf(task("t", monday, projectId = "pr")),
        )
        assertTrue(DayClose.pending(data, monday, sunday).isEmpty())
    }

    @Test fun atividadeComDataQuePassouViraFaltaMasNaoSeFeitaOuNeutra() {
        val done = task("feita", monday).copy(doneAt = T0, doneDay = monday)
        val neutral = task("neutra", monday)
        val open = task("aberta", monday)
        val future = task("futura", sunday.plusDays(1))
        val data = MerakiData(tasks = listOf(done, neutral, open, future), skips = listOf(skip(monday, taskId = "neutra")))
        assertEquals(listOf("aberta"), DayClose.pending(data, monday, sunday).map { it.taskId })
    }

    @Test fun naoCobraAntesDoInicioDaPratica() {
        val p = practice("nova", daily, start = monday.plusDays(3))
        assertEquals(4, DayClose.pending(MerakiData(practices = listOf(p)), monday, sunday).size)
    }

    @Test fun diaNeutroTiraODiaDoPrevistoNaExecucao() {
        val p = practice("a", daily)
        val wednesday = monday.plusDays(2)
        val base = MerakiData(practices = listOf(p), entries = listOf(session("a", monday)))
        assertEquals(Tally(7.0, 1.0, 3.0, 1.0), Progress.practice(base, p, monday, wednesday)) // seg a qua devidas; terça perdida
        val withSkip = base.copy(skips = listOf(skip(monday.plusDays(1), practiceId = "a")))
        assertEquals(Tally(6.0, 1.0, 2.0, 0.0), Progress.practice(withSkip, p, monday, wednesday)) // terça neutra sai do previsto
        assertEquals(DayMark.Neutral, Week.mark(withSkip, p, monday.plusDays(1), wednesday))
    }

    @Test fun obstaculosMaisFrequentes() {
        val visita = Tag("t1", "Visita", T0, T0)
        val cansaco = Tag("t2", "Cansaço", T0, T0)
        val data = MerakiData(
            tags = listOf(visita, cansaco),
            misses = listOf(
                miss("m1", monday, practiceId = "a").copy(tagIds = listOf("t1")),
                miss("m2", monday.plusDays(1), practiceId = "a").copy(tagIds = listOf("t1", "t2")),
                miss("m3", monday.plusDays(2), practiceId = "b").copy(tagIds = listOf("t1")),
            ),
        )
        val top = Obstacles.top(data, monday, sunday)
        assertEquals(listOf("Visita" to 3, "Cansaço" to 1), top.map { it.tag.name to it.count })
        assertEquals(2, top.first().items)
    }

    @Test fun metaQuantitativaTemProgressoAsOutrasNao() {
        assertEquals(0.5, Goal(kind = GoalKind.Quantitative, text = "Capítulos", target = 4, current = 2).progress)
        assertEquals(null, Goal(kind = GoalKind.Qualitative, text = "Escrever com segurança").progress)
    }
}
