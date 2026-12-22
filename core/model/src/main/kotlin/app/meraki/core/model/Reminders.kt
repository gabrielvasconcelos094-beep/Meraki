package app.meraki.core.model

import java.time.LocalDate
import java.time.LocalDateTime

/** Um lembrete: do que é, de que dia (lógico) e a que hora toca. [start] é o horário do item, se ele tem um. */
data class Reminder(val day: LocalDate, val at: LocalDateTime, val title: String, val start: Int?, val practiceId: String? = null, val taskId: String? = null) {
    /** Identifica o lembrete de um item num dia (a notificação é a mesma se ele tocar de novo). */
    val key: String get() = "${practiceId ?: taskId}@$day"
}

/**
 * Lembretes (D-063). Nada fica gravado sobre eles: a cada mudança calcula-se de novo quando toca o próximo, e na hora de
 * tocar confere-se se ainda faz sentido. Não lembra do que já foi marcado (feito, não feito ou "hoje não"), do que está
 * pausado, nem do que está em pousio.
 */
object Reminders {
    val BEFORE = listOf(0, 10, 30, 60)

    /** Os lembretes de um dia que ainda fazem sentido, na ordem em que tocam. */
    fun on(data: MerakiData, day: LocalDate): List<Reminder> = on(data, day, orAutoMissed = false)

    private fun on(data: MerakiData, day: LocalDate, orAutoMissed: Boolean): List<Reminder> {
        fun decided(mark: Mark?, misses: List<Miss>) = mark != null && !(orAutoMissed && mark == Mark.Missed && misses.any { it.day == day && it.auto && it.isOpen })
        val practices = data.livePractices.filter { it.remindBefore != null || it.remindAt != null }.mapNotNull { p ->
            if (day.isBefore(p.startDate) || !p.rhythm.isScheduledOn(day) || !data.isCharged(p, day) || decided(Records.practice(data, p.id, day), data.missesOf(p.id))) return@mapNotNull null
            val weekly = p.rhythm.kind == RhythmKind.TimesPerWeek
            if (weekly && Constancy.sessionsInWeek(p.id, data.entriesOf(p.id), day, data.settings.weekStartsOn) >= p.rhythm.expectedPerWeek) return@mapNotNull null
            val slot = if (weekly) null else p.slots.firstOrNull { it.day == day.dayOfWeek.value }
            val at = if (slot != null) p.remindBefore?.let { moment(data, day, slot.start).minusMinutes(it.toLong()) } else p.remindAt?.let { moment(data, day, it) }
            at?.let { Reminder(day, it, p.title, slot?.start, practiceId = p.id) }
        }
        val tasks = data.liveTasks.filter { it.remindBefore != null && it.startMinute != null && it.plannedDate == day }.mapNotNull { t ->
            if (!data.isCharged(t, day) || decided(Records.task(data, t, day), data.missesOfTask(t.id))) null
            else Reminder(day, moment(data, day, t.startMinute!!).minusMinutes(t.remindBefore!!.toLong()), t.title, t.startMinute, taskId = t.id)
        }
        return (practices + tasks).sortedBy { it.at }
    }

    /** O próximo a tocar depois de [after], olhando até uma semana à frente. */
    fun next(data: MerakiData, after: LocalDateTime): Reminder? {
        // de véspera (um dia que vira às 4h ainda corre de madrugada) até o mesmo dia da semana que vem
        val first = after.toLocalDate().minusDays(1)
        return (0L..10L).flatMap { on(data, first.plusDays(it)) }.filter { it.at.isAfter(after) }.minByOrNull { it.at }
    }

    /** Os que deviam tocar depois de [after] e até [until], inclusive. */
    fun due(data: MerakiData, after: LocalDateTime, until: LocalDateTime): List<Reminder> {
        if (!until.isAfter(after)) return emptyList()
        val first = after.toLocalDate().minusDays(1)
        val last = until.toLocalDate().plusDays(1)
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.flatMap { on(data, it) }
            .filter { it.at.isAfter(after) && !it.at.isAfter(until) }.sortedBy { it.at }.toList()
    }

    /**
     * O aviso já mostrado ainda serve? Sim, enquanto a pessoa não marcou o item. A falta que o app cria sozinho ao virar o
     * dia não conta como marca: quem leu às 22h e toca em "Feito" à 0h10 ainda registra o dia de ontem. Uma prática de
     * semana encerrada não se remarca (D-032).
     */
    fun isOpen(data: MerakiData, key: String, today: LocalDate): Boolean {
        val day = runCatching { LocalDate.parse(key.substringAfterLast('@')) }.getOrNull() ?: return false
        return on(data, day, orAutoMissed = true).any { it.key == key && (it.taskId != null || !day.isBefore(data.weekStart(today))) }
    }

    /** O momento de [minute] no dia lógico [day]: com o dia virando às 4h, a 1h de segunda acontece na madrugada de terça. */
    private fun moment(data: MerakiData, day: LocalDate, minute: Int): LocalDateTime {
        val turn = data.settings.dayStartHour.coerceIn(0, 6) * 60
        val m = minute.coerceIn(0, 24 * 60 - 1)
        return (if (m < turn) day.plusDays(1) else day).atTime(m / 60, m % 60)
    }
}
