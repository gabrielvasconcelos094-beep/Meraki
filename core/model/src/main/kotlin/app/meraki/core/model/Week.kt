package app.meraki.core.model

import java.time.LocalDate

/** Estado de um dia de uma prática na grade da semana. */
enum class DayMark { Locked, Off, Future, Open, Done, Missed, Neutral }

object Week {
    fun start(day: LocalDate): LocalDate = Constancy.weekStart(day)

    /** Marca de um dia na grade de uma prática. */
    fun mark(data: MerakiData, practice: Practice, day: LocalDate, today: LocalDate): DayMark {
        val done = data.liveEntries.any { it.practiceId == practice.id && it.countsOn == day }
        val missed = data.misses.any { it.deletedAt == null && it.practiceId == practice.id && it.day == day && !it.dismissed }
        val skipped = data.skipped(practice.id, day)
        return when {
            day.isBefore(practice.startDate) && !done -> DayMark.Locked
            !practice.rhythm.isScheduledOn(day) && !done && !skipped -> DayMark.Off
            done -> DayMark.Done
            missed -> DayMark.Missed
            skipped -> DayMark.Neutral
            day.isAfter(today) -> DayMark.Future
            else -> DayMark.Open
        }
    }
}

/** Reposição: faltas, dias de repor e quantas reposições já passaram sem a falta ser reposta. */
object MakeUp {
    /** Próximo dia de reposição depois de [day] (ou o próprio dia seguinte, se não houver dias marcados). */
    fun nextDay(day: LocalDate, settings: Settings): LocalDate {
        if (settings.makeUpDays.isEmpty()) return day.plusDays(1)
        var d = day.plusDays(1)
        while (d.dayOfWeek.value !in settings.makeUpDays) d = d.plusDays(1)
        return d
    }

    /** Quando a falta está marcada para ser reposta. */
    fun dueOn(miss: Miss, settings: Settings): LocalDate = miss.makeUpOn ?: nextDay(miss.day, settings)

    /**
     * Reposições perdidas (0 a 3): quantas oportunidades de repor já passaram sem a falta ser
     * reposta. A primeira é o dia escolhido (ou o próximo dia de reposição); depois, cada dia de
     * reposição seguinte (ou cada semana, se não houver dias marcados).
     */
    fun strikes(miss: Miss, settings: Settings, today: LocalDate): Int {
        if (!miss.isOpen) return 0
        val first = dueOn(miss, settings)
        if (!first.isBefore(today)) return 0
        var count = 1
        var d = first
        while (count < 3) {
            d = if (settings.makeUpDays.isEmpty()) d.plusDays(7) else nextDay(d, settings)
            if (d.isBefore(today)) count++ else break
        }
        return count
    }

    /** Faltas que aparecem em Hoje: as marcadas para hoje e as atrasadas. */
    fun dueToday(data: MerakiData, today: LocalDate): List<Miss> =
        data.openMisses.filter { !dueOn(it, data.settings).isAfter(today) }.sortedBy { it.day }
}

/**
 * Encerramento do dia: o que estava previsto e ficou sem marcação vira falta (vermelho), sem
 * duplicar e sem mexer no que o usuário já marcou.
 *
 * - Prática de todo dia ou de dias marcados: cada dia marcado sem sessão, sem falta e sem dia
 *   neutro vira uma falta daquele dia.
 * - Prática "N× por semana": nenhum dia isolado é falha. Quando a semana termina, só o que faltou
 *   para a meta da semana vira falta (datada no último dia da semana), descontadas as faltas que
 *   o usuário já marcou nela.
 * - Atividade com data: se o dia passou sem ser feita, sem falta e sem dia neutro, vira falta.
 * - Nada de práticas pausadas nem de projetos pausados, concluídos ou arquivados.
 */
object DayClose {
    data class Pending(val day: LocalDate, val practiceId: String? = null, val taskId: String? = null)

    /** Faltas a criar para os dias de [from] a [to], inclusive. */
    fun pending(data: MerakiData, from: LocalDate, to: LocalDate): List<Pending> {
        if (to.isBefore(from)) return emptyList()
        val out = mutableListOf<Pending>()
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
        val entries = data.liveEntries
        val misses = data.misses.filter { it.deletedAt == null }
        data.livePractices.filter { data.isActive(it) }.forEach { p ->
            when (p.rhythm.kind) {
                RhythmKind.Daily, RhythmKind.Weekdays -> days.forEach { d ->
                    val owed = !d.isBefore(p.startDate) && p.rhythm.isScheduledOn(d) &&
                        entries.none { it.practiceId == p.id && it.countsOn == d } &&
                        misses.none { it.practiceId == p.id && it.day == d } &&
                        !data.skipped(p.id, d)
                    if (owed) out += Pending(d, practiceId = p.id)
                }
                RhythmKind.TimesPerWeek -> days.filter { it.dayOfWeek.value == 7 }.forEach { sunday ->
                    val ws = sunday.minusDays(6)
                    val goal = Progress.weeklyTarget(p, ws)
                    if (goal <= 0) return@forEach
                    val done = entries.filter { it.practiceId == p.id && !it.countsOn.isBefore(ws) && !it.countsOn.isAfter(sunday) }.map { it.countsOn }.distinct().size
                    val marked = misses.count { it.practiceId == p.id && !it.day.isBefore(ws) && !it.day.isAfter(sunday) }
                    repeat((goal - done - marked).coerceAtLeast(0)) { out += Pending(sunday, practiceId = p.id) }
                }
            }
        }
        data.liveTasks.filter { data.isActive(it) && !it.isDone }.forEach { t ->
            val d = t.plannedDate ?: return@forEach
            if (d.isBefore(from) || d.isAfter(to)) return@forEach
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
