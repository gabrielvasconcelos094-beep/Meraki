package app.meraki.core.model

import java.time.LocalDate

/** Um bloco do quadro de horários: uma prática num horário fixo ou uma tarefa com hora. */
data class TimeBlock(
    val day: LocalDate,
    val start: Int,
    val minutes: Int,
    val abbr: String,
    val title: String,
    val colorKey: String,
    val areaId: String?,
    val practiceId: String? = null,
    val taskId: String? = null,
    val missId: String? = null,
    val done: Boolean = false,
    /** Em pousio: aparece, mas não é cobrado (D-055). */
    val optional: Boolean = false,
) {
    val end: Int get() = start + minutes
}

/** Um item do dia sem horário (aparece no widget abaixo dos que têm hora). */
data class DayItem(val abbr: String, val title: String, val colorKey: String, val areaId: String?, val done: Boolean, val makeUp: Boolean = false, val taskId: String? = null, val optional: Boolean = false)

object Abbr {
    private val small = setOf("de", "da", "do", "das", "dos", "para", "pra", "o", "a", "os", "as", "e", "com", "em", "no", "na", "nos", "nas", "um", "uma")

    /** Sugestão de abreviação: iniciais das palavras importantes, ou o começo de uma palavra só. */
    fun suggest(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val important = words.filter { it.lowercase() !in small }.ifEmpty { words }
        return when {
            important.isEmpty() -> ""
            important.size == 1 -> important[0].take(5).uppercase()
            else -> important.take(4).joinToString("") { w -> if (w.any { it.isDigit() }) w else w.take(1) }.uppercase()
        }
    }

    fun of(data: MerakiData, practice: Practice): String =
        practice.abbr.ifBlank { suggest(practice.title) }

    fun of(data: MerakiData, task: Task): String =
        task.abbr.ifBlank { suggest(task.title) }
}

object Timetable {
    /** Os blocos com horário de um dia: práticas com horário fixo nesse dia e tarefas com hora. */
    fun day(data: MerakiData, day: LocalDate): List<TimeBlock> {
        val practices = data.livePractices.filter { p ->
            data.isRunning(p, day) && !day.isBefore(p.startDate) && p.rhythm.isScheduledOn(day)
        }.mapNotNull { p ->
            val slot = p.slots.firstOrNull { it.day == day.dayOfWeek.value } ?: return@mapNotNull null
            TimeBlock(
                day, slot.start, slot.minutes, Abbr.of(data, p), p.title, data.colorKeyOf(p), data.areaIdOf(p), practiceId = p.id,
                done = data.entriesOf(p.id).any { it.countsOn == day }, optional = !data.isCharged(p, day),
            )
        }
        val tasks = data.liveTasks.filter { t ->
            t.startMinute != null && (t.plannedDate == day || (t.doneDay == day && t.plannedDate == null))
        }.map { t ->
            TimeBlock(
                day, t.startMinute!!, t.durationMinutes, Abbr.of(data, t), t.title,
                data.colorKeyOf(t), data.areaIdOf(t), taskId = t.id, done = t.doneAt != null, optional = Respites.tasksResting(data, t, day),
            )
        }
        return (practices + tasks).sortedWith(compareBy({ it.start }, { it.abbr }))
    }

    fun week(data: MerakiData, weekStart: LocalDate): List<TimeBlock> = (0L..6L).flatMap { day(data, weekStart.plusDays(it)) }

    /**
     * O que é do dia mas não tem hora: práticas previstas, tarefas planejadas e reposições. Com
     * [flexible], também as práticas "N vezes por semana" que ainda não fecharam a cota da semana.
     */
    fun untimed(data: MerakiData, day: LocalDate, flexible: Boolean = false): List<DayItem> {
        val practices = data.livePractices.filter { p ->
            data.isRunning(p, day) && !day.isBefore(p.startDate) && p.rhythm.kind != RhythmKind.TimesPerWeek &&
                p.rhythm.isScheduledOn(day) && p.slots.none { it.day == day.dayOfWeek.value }
        }.map { p ->
            DayItem(Abbr.of(data, p), p.title, data.colorKeyOf(p), data.areaIdOf(p), data.entriesOf(p.id).any { it.countsOn == day }, optional = !data.isCharged(p, day))
        }
        val tasks = data.liveTasks.filter { it.startMinute == null && it.plannedDate == day }.map { t ->
            DayItem(Abbr.of(data, t), t.title, data.colorKeyOf(t), data.areaIdOf(t), t.doneAt != null, taskId = t.id, optional = Respites.tasksResting(data, t, day))
        }
        val makeUps = MakeUp.dueToday(data, day).mapNotNull { m ->
            val p = m.practiceId?.let(data::practice); val t = m.taskId?.let(data::task)
            when {
                p != null -> DayItem(Abbr.of(data, p), p.title, data.colorKeyOf(p), data.areaIdOf(p), false, makeUp = true)
                t != null -> DayItem(Abbr.of(data, t), t.title, data.colorKeyOf(t), data.areaIdOf(t), false, makeUp = true, taskId = t.id)
                else -> null
            }
        }
        val free = if (!flexible) emptyList() else {
            val ws = data.weekStart(day)
            data.livePractices.filter { p -> data.isRunning(p, day) && !day.isBefore(p.startDate) && p.rhythm.kind == RhythmKind.TimesPerWeek }.mapNotNull { p ->
                val week = data.entriesOf(p.id).filter { !it.countsOn.isBefore(ws) && !it.countsOn.isAfter(ws.plusDays(6)) }
                val doneToday = week.any { it.countsOn == day }
                if (!doneToday && week.size >= p.rhythm.timesPerWeek) null
                else DayItem(Abbr.of(data, p), p.title, data.colorKeyOf(p), data.areaIdOf(p), doneToday, optional = !data.isCharged(p, day))
            }
        }
        return makeUps + practices + tasks + free
    }
}

/** Um bloco do cronograma semanal fixo: num dia da semana (1 = segunda … 7 = domingo), num horário. */
data class ScheduleBlock(val weekday: Int, val start: Int, val minutes: Int, val abbr: String, val title: String, val colorKey: String, val areaId: String?, val practiceId: String) {
    val end: Int get() = start + minutes
}

/** Algo do cronograma que tem dia mas não tem hora. */
data class ScheduleItem(val weekday: Int, val abbr: String, val title: String, val colorKey: String, val areaId: String?, val practiceId: String)

/**
 * O cronograma semanal: o que a pessoa costuma fazer, dia a dia e hora a hora. Não depende de uma
 * semana específica nem do que foi feito; vem das práticas em andamento (dias e horários).
 */
data class Schedule(val blocks: List<ScheduleBlock>, val untimed: List<ScheduleItem>, val flexible: List<Practice>) {
    val isEmpty: Boolean get() = blocks.isEmpty() && untimed.isEmpty() && flexible.isEmpty()

    companion object {
        fun of(data: MerakiData): Schedule {
            val practices = data.livePractices.filter { data.isActive(it) }
            val blocks = practices.flatMap { p ->
                (1..7).filter { p.rhythm.kind != RhythmKind.TimesPerWeek && it in p.rhythm.weekdaysSet() }.mapNotNull { d ->
                    p.slots.firstOrNull { it.day == d }?.let { s -> ScheduleBlock(d, s.start, s.minutes, Abbr.of(data, p), p.title, data.colorKeyOf(p), data.areaIdOf(p), p.id) }
                }
            }.sortedWith(compareBy({ it.weekday }, { it.start }, { it.abbr }))
            val untimed = practices.flatMap { p ->
                (1..7).filter { p.rhythm.kind != RhythmKind.TimesPerWeek && it in p.rhythm.weekdaysSet() && p.slots.none { s -> s.day == it } }
                    .map { d -> ScheduleItem(d, Abbr.of(data, p), p.title, data.colorKeyOf(p), data.areaIdOf(p), p.id) }
            }
            val flexible = practices.filter { it.rhythm.kind == RhythmKind.TimesPerWeek }
            return Schedule(blocks, untimed, flexible)
        }

        /** Blocos de um dia que se cruzam ficam lado a lado: cada um com sua faixa e o total de faixas. */
        fun lanes(day: List<ScheduleBlock>): List<Triple<ScheduleBlock, Int, Int>> = lanes(day, { it.start }, { it.end })

        fun <T> lanes(day: List<T>, start: (T) -> Int, end: (T) -> Int): List<Triple<T, Int, Int>> {
            val out = mutableListOf<Triple<T, Int, Int>>()
            var cluster = mutableListOf<Pair<T, Int>>()
            var clusterEnd = -1
            fun flush() {
                val n = (cluster.maxOfOrNull { it.second } ?: -1) + 1
                cluster.forEach { (b, l) -> out += Triple(b, l, n) }
                cluster = mutableListOf()
            }
            for (b in day.sortedBy(start)) {
                if (start(b) >= clusterEnd) { flush(); clusterEnd = end(b) }
                val used = cluster.filter { end(it.first) > start(b) }.map { it.second }.toSet()
                val lane = generateSequence(0) { it + 1 }.first { it !in used }
                cluster += b to lane
                clusterEnd = maxOf(clusterEnd, end(b))
            }
            flush()
            return out
        }
    }
}

/** Os dias da semana (1…7) em que o ritmo tem dia marcado. */
fun Rhythm.weekdaysSet(): Set<Int> = when (kind) {
    RhythmKind.Daily -> (1..7).toSet()
    RhythmKind.Weekdays -> days
    RhythmKind.TimesPerWeek -> emptySet()
}


/**
 * Mudanças feitas arrastando no cronograma (D-059). Funções puras: devolvem a prática mudada, a mesma
 * se nada mudou, ou nulo quando a mudança não é possível.
 */
object ScheduleEdit {
    /** Passo do arraste, em minutos. Horários exatos continuam no relógio. */
    const val STEP = 15
    private const val DAY = 24 * 60

    fun snap(minute: Int): Int = Math.floorDiv(minute + STEP / 2, STEP) * STEP

    /** Se a sessão de [from] pode ir para [to]: "todo dia" não troca de dia, e um dia só tem uma sessão. */
    fun canMove(p: Practice, from: Int, to: Int): Boolean = when {
        from !in p.rhythm.weekdaysSet() -> false
        from == to -> true
        else -> p.rhythm.kind == RhythmKind.Weekdays && to !in p.rhythm.days
    }

    /** Leva a sessão de [from] para [to], começando em [start]. A duração fica; sem horário ainda, vale a de outro dia ou 1 h. */
    fun move(p: Practice, from: Int, to: Int, start: Int): Practice? {
        if (!canMove(p, from, to)) return null
        val slot = p.slots.firstOrNull { it.day == from }
        val moved = Slot(to, start.coerceIn(0, DAY - STEP), slot?.minutes ?: defaultMinutes(p))
        if (moved == slot) return p
        val rhythm = if (from == to) p.rhythm else p.rhythm.copy(days = p.rhythm.days - from + to)
        // sem hora, o lembrete era a uma hora escolhida; com hora, passa a ser na hora dela (senão sumiria em silêncio)
        val before = p.remindBefore ?: if (slot == null && p.remindAt != null) 0 else null
        return p.copy(rhythm = rhythm, slots = p.slots.filter { it.day != from && it.day != to } + moved, remindBefore = before)
    }

    /** Muda o início e a duração exatos da sessão de um dia. */
    fun setTime(p: Practice, day: Int, start: Int, minutes: Int): Practice? {
        if (p.slots.none { it.day == day } || minutes <= 0) return null
        return p.copy(slots = p.slots.map { if (it.day == day) it.copy(start = start, minutes = minutes) else it })
    }

    /** Puxa o término até [end] (no mesmo dia, com ao menos um passo de duração). */
    fun resize(p: Practice, day: Int, end: Int): Practice? {
        val slot = p.slots.firstOrNull { it.day == day } ?: return null
        return setTime(p, day, slot.start, (end.coerceAtMost(DAY) - slot.start).coerceAtLeast(STEP))
    }

    /** O horário de [day] vale para todos os dias da prática. */
    fun useOnAllDays(p: Practice, day: Int): Practice? {
        val slot = p.slots.firstOrNull { it.day == day } ?: return null
        return p.copy(slots = p.rhythm.weekdaysSet().sorted().map { slot.copy(day = it) })
    }

    /** Se algum outro dia da prática tem horário diferente do de [day]. */
    fun differsOnOtherDays(p: Practice, day: Int): Boolean {
        val slot = p.slots.firstOrNull { it.day == day } ?: return false
        return p.rhythm.weekdaysSet().any { d -> p.slots.firstOrNull { it.day == d } != slot.copy(day = d) }
    }

    fun defaultMinutes(p: Practice): Int = p.slots.firstOrNull()?.minutes ?: 60
}
