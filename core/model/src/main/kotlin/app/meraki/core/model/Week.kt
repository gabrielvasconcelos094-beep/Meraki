package app.meraki.core.model

import java.time.LocalDate

/** Estado de um dia de uma prática na grade da semana. */
enum class DayMark { Locked, Off, Future, Open, Done, Missed, Neutral, Resting }

object Week {
    /** Primeiro dia da semana que contém [day]; [firstDay] é o dia em que a semana começa (1 = segunda … 7 = domingo). */
    fun start(day: LocalDate, firstDay: Int = 1): LocalDate =
        day.minusDays(((day.dayOfWeek.value - firstDay.coerceIn(1, 7) + 7) % 7).toLong())

    /** Último dia da semana (o anterior ao [firstDay]). */
    fun lastDayOfWeek(firstDay: Int): Int = (firstDay + 5) % 7 + 1

    /** Marca de um dia na grade de uma prática. */
    fun mark(data: MerakiData, practice: Practice, day: LocalDate, today: LocalDate): DayMark {
        val done = data.liveEntries.any { it.practiceId == practice.id && it.countsOn == day }
        val missed = data.misses.any { it.deletedAt == null && it.practiceId == practice.id && it.day == day && !it.dismissed }
        val skipped = data.skipped(practice.id, day)
        val rest = Respites.modeOf(data, practice.id, day)
        return when {
            day.isBefore(practice.startDate) && !done -> DayMark.Locked
            // na rega mínima qualquer dia serve
            !practice.rhythm.isScheduledOn(day) && !done && !skipped && rest != RespiteMode.Minimum -> DayMark.Off
            done -> DayMark.Done
            missed -> DayMark.Missed
            skipped -> DayMark.Neutral
            rest == RespiteMode.Pause || (rest == RespiteMode.Minimum && day.isBefore(today)) -> DayMark.Resting
            day.isAfter(today) -> DayMark.Future
            else -> DayMark.Open
        }
    }
}

/**
 * Reposição (D-031): uma falta pode ser reposta só dentro da semana em que aconteceu. O Meraki
 * sugere o próximo dia de reposição da mesma semana (ou o último dia dela); a pessoa pode escolher
 * outro dia até o fim da semana e um horário. Quando a semana termina, o que não foi reposto fecha
 * como "não reposto" ([Miss.expiredOn]) e não passa para a semana seguinte.
 *
 * Práticas "N× por semana" não têm reposição: a flexibilidade da frequência já é a reposição, e
 * várias sessões no mesmo dia valem (D-033).
 */
object MakeUp {
    /** A falta pede reposição? As de práticas "N× por semana", não. */
    fun applies(data: MerakiData, miss: Miss): Boolean {
        val id = miss.practiceId
        if (id == null) return data.task(miss.taskId)?.let { !Respites.tasksResting(data, it, miss.day) } ?: true
        // uma falta em dia de pousio (marcada antes de ativar) não pede reposição
        return Respites.modeOf(data, id, miss.day) == null &&
            data.practices.firstOrNull { it.id == id }?.rhythm?.kind != RhythmKind.TimesPerWeek
    }

    /** Último dia para repor: o fim da semana da falta. */
    fun deadline(data: MerakiData, miss: Miss): LocalDate = data.weekEnd(miss.day)

    /** Dia sugerido: o próximo dia de reposição da mesma semana; sem nenhum, o último dia dela. Nulo se a falta foi no último dia. */
    fun suggested(data: MerakiData, miss: Miss): LocalDate? {
        val end = deadline(data, miss)
        var d = miss.day.plusDays(1)
        while (!d.isAfter(end)) {
            if (d.dayOfWeek.value in data.settings.makeUpDays) return d
            d = d.plusDays(1)
        }
        return if (miss.day.isBefore(end)) end else null
    }

    /** Dia marcado para repor (o escolhido ou o sugerido); nulo: só resta o próprio dia da falta. */
    fun dueOn(data: MerakiData, miss: Miss): LocalDate? =
        // Um dia escolhido fora da semana (remarcações de versões anteriores) vira o último dia dela.
        miss.makeUpOn?.let { minOf(it, deadline(data, miss)) } ?: suggested(data, miss)

    /** O dia marcado já passou, mas a semana ainda não acabou. */
    fun late(data: MerakiData, miss: Miss, today: LocalDate): Boolean = dueOn(data, miss)?.isBefore(today) == true

    /** Reposições em aberto: faltas que pedem reposição e cuja semana ainda não acabou. */
    fun open(data: MerakiData, today: LocalDate): List<Miss> =
        data.openMisses.filter { applies(data, it) && !today.isAfter(deadline(data, it)) && !restingNow(data, it, today) }.sortedBy { it.day }

    /** O item da falta está em repouso hoje: a reposição não é lembrada durante o pousio. */
    private fun restingNow(data: MerakiData, miss: Miss, today: LocalDate): Boolean =
        miss.practiceId?.let { Respites.modeOf(data, it, today) == RespiteMode.Pause }
            ?: data.task(miss.taskId)?.let { Respites.tasksResting(data, it, today) } ?: false

    /** As que aparecem em Hoje: marcadas para hoje ou atrasadas. */
    fun dueToday(data: MerakiData, today: LocalDate): List<Miss> =
        open(data, today).filter { m -> dueOn(data, m)?.isAfter(today) != true }

    /**
     * O que aparece num dia escolhido no Hoje: hoje, as marcadas para hoje e as atrasadas; num dia
     * que ainda vem, as marcadas (ou sugeridas) para aquele dia; num dia que passou, nada.
     */
    fun on(data: MerakiData, day: LocalDate, today: LocalDate): List<Miss> = when {
        day == today -> dueToday(data, today)
        day.isBefore(today) -> emptyList()
        else -> open(data, today).filter { m -> (dueOn(data, m) ?: deadline(data, m)) == day }
    }

    /** Faltas abertas cuja semana já terminou até [lastClosed]: fecham como não repostas. */
    fun expiring(data: MerakiData, lastClosed: LocalDate): List<Miss> =
        data.openMisses.filter { !deadline(data, it).isAfter(lastClosed) }
}

/**
 * Encerramento do dia: o que estava previsto e ficou sem marcação vira falta (vermelho), sem
 * duplicar e sem mexer no que o usuário já marcou.
 *
 * - Prática de todo dia ou de dias marcados: cada dia marcado sem sessão, sem falta e sem dia
 *   neutro vira uma falta daquele dia.
 * - Prática "N× por semana": nenhum dia isolado é falha, e várias sessões no mesmo dia valem.
 *   Quando a semana termina, o que faltou para a meta vira "não realizado" (datado no último dia
 *   da semana e já encerrado: não há reposição), descontadas as faltas já marcadas nela.
 * - Atividade com data: se o dia passou sem ser feita, sem falta e sem dia neutro, vira falta.
 * - Nada de práticas pausadas nem de projetos pausados, concluídos ou arquivados.
 */
object DayClose {
    data class Pending(val day: LocalDate, val practiceId: String? = null, val taskId: String? = null, val closed: Boolean = false)

    /** Faltas a criar para os dias de [from] a [to], inclusive. */
    fun pending(data: MerakiData, from: LocalDate, to: LocalDate): List<Pending> {
        if (to.isBefore(from)) return emptyList()
        val out = mutableListOf<Pending>()
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
        val entries = data.liveEntries
        val misses = data.misses.filter { it.deletedAt == null }
        data.livePractices.forEach { p ->
            when (p.rhythm.kind) {
                RhythmKind.Daily, RhythmKind.Weekdays -> days.forEach { d ->
                    val owed = !d.isBefore(p.startDate) && data.isCharged(p, d) && p.rhythm.isScheduledOn(d) &&
                        entries.none { it.practiceId == p.id && it.countsOn == d } &&
                        misses.none { it.practiceId == p.id && it.day == d } &&
                        !data.skipped(p.id, d)
                    if (owed) out += Pending(d, practiceId = p.id)
                }
                RhythmKind.TimesPerWeek -> days.filter { it.dayOfWeek.value == Week.lastDayOfWeek(data.settings.weekStartsOn) }.forEach { last ->
                    val ws = last.minusDays(6)
                    if ((0..6).any { !data.isRunning(p, ws.plusDays(it.toLong())) }) return@forEach   // pausada ou encerrada na semana: meta pela metade não se cobra
                    val goal = Progress.chargedWeeklyTarget(data, p, ws)
                    if (goal <= 0) return@forEach
                    fun counts(day: LocalDate) = !day.isBefore(ws) && !day.isAfter(last) && Respites.modeOf(data, p.id, day) != RespiteMode.Minimum
                    val done = entries.count { it.practiceId == p.id && counts(it.countsOn) }
                    val marked = misses.count { it.practiceId == p.id && counts(it.day) }
                    repeat((goal - done - marked).coerceAtLeast(0)) { out += Pending(last, practiceId = p.id, closed = true) }
                }
            }
        }
        // rega mínima que terminou o período sem ser cumprida: uma vez só, sem reposição
        data.respites.filter { !it.endedEarly && !it.to.isBefore(from) && !it.to.isAfter(to) }.forEach { r ->
            r.practices.filter { it.mode == RespiteMode.Minimum }.forEach items@{ item ->
                val p = data.practice(item.id) ?: return@items
                val start = maxOf(r.from, p.startDate)
                if (start.isAfter(r.to) || generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(r.to) }.any { !data.isRunning(p, it) }) return@items
                val done = entries.count { it.practiceId == p.id && !it.countsOn.isBefore(r.from) && !it.countsOn.isAfter(r.to) }
                val marked = misses.count { it.practiceId == p.id && !it.day.isBefore(r.from) && !it.day.isAfter(r.to) }
                repeat((Respites.minimumTarget(p, item.times, r.length) - done - marked).coerceAtLeast(0)) { out += Pending(r.to, practiceId = p.id, closed = true) }
            }
        }
        data.liveTasks.filter { !it.isDone }.forEach { t ->
            val d = t.plannedDate ?: return@forEach
            if (d.isBefore(from) || d.isAfter(to) || !data.isActive(t, d)) return@forEach
            if (misses.none { it.taskId == t.id && it.day == d } && !data.skippedTask(t.id, d)) out += Pending(d, taskId = t.id)
        }
        return out
    }
}

/** Obstáculo e quantas vezes apareceu. */
data class ObstacleCount(val tag: Tag, val count: Int, val items: Int)

/** Estatísticas de obstáculos: quais marcadores aparecem mais nas faltas de um período. */
object Obstacles {
    fun top(data: MerakiData, from: LocalDate, to: LocalDate): List<ObstacleCount> {
        val misses = data.misses.filter { it.deletedAt == null && !it.day.isBefore(from) && !it.day.isAfter(to) }
        return data.liveTags.mapNotNull { tag ->
            val hit = misses.filter { tag.id in it.tagIds }
            if (hit.isEmpty()) null else ObstacleCount(tag, hit.size, hit.map { it.practiceId ?: it.taskId }.distinct().size)
        }.sortedWith(compareByDescending<ObstacleCount> { it.count }.thenBy { it.tag.name.lowercase() })
    }

    /** Faltas por área: quais áreas o obstáculo mais atinge. */
    fun byArea(data: MerakiData, tagId: String): Map<String?, Int> =
        data.misses.filter { it.deletedAt == null && tagId in it.tagIds }.groupingBy { m ->
            m.practiceId?.let { id -> data.practices.firstOrNull { it.id == id }?.let(data::areaIdOf) }
                ?: m.taskId?.let { id -> data.tasks.firstOrNull { it.id == id }?.let(data::areaIdOf) }
        }.eachCount()
}

/** Os três estados de um registro: feito (verde ✓), não feito (vermelho ✗) e neutro (cinza —). */
enum class Mark { Done, Missed, Neutral }

/** Leitura do estado registrado de uma prática ou atividade num dia. */
object Records {
    fun practice(data: MerakiData, practiceId: String, day: LocalDate): Mark? = when {
        data.liveEntries.any { it.practiceId == practiceId && it.countsOn == day } -> Mark.Done
        data.misses.any { it.deletedAt == null && it.practiceId == practiceId && it.day == day && it.resolvedOn == null && !it.dismissed } -> Mark.Missed
        data.skipped(practiceId, day) -> Mark.Neutral
        data.misses.any { it.deletedAt == null && it.practiceId == practiceId && it.day == day && it.dismissed } -> Mark.Neutral
        else -> null
    }

    /** O dia de uma atividade: o planejado; sem data, o dia em que foi feita ou hoje. */
    fun dayOf(task: Task, today: LocalDate): LocalDate = task.plannedDate ?: task.doneDay ?: today

    fun task(data: MerakiData, task: Task, day: LocalDate): Mark? = when {
        task.isDone -> Mark.Done
        data.misses.any { it.deletedAt == null && it.taskId == task.id && it.isOpen } -> Mark.Missed
        data.skippedTask(task.id, day) -> Mark.Neutral
        data.misses.any { it.deletedAt == null && it.taskId == task.id && it.day == day && it.dismissed } -> Mark.Neutral
        else -> null
    }
}
