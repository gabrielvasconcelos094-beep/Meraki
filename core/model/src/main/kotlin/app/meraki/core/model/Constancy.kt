package app.meraki.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.pow

/**
 * Constância de uma prática (docs/dominio.md): média móvel exponencial do cumprimento semanal,
 * com meia-vida de 4 semanas. Uma semana ruim pesa pouco; semanas seguidas pesam muito.
 */
object Constancy {
    const val HALF_LIFE_WEEKS = 4.0
    private val alpha = 1 - 0.5.pow(1 / HALF_LIFE_WEEKS)
    private const val MAX_WEEKS = 52

    fun weekStart(day: LocalDate): LocalDate = day.with(DayOfWeek.MONDAY)

    fun sessionsBetween(practiceId: String, entries: List<Entry>, from: LocalDate, toInclusive: LocalDate): Int =
        entries.count { it.deletedAt == null && it.practiceId == practiceId && !it.countsOn.isBefore(from) && !it.countsOn.isAfter(toInclusive) }

    fun sessionsInWeek(practiceId: String, entries: List<Entry>, anyDayOfWeek: LocalDate): Int {
        val start = weekStart(anyDayOfWeek)
        return sessionsBetween(practiceId, entries, start, start.plusDays(6))
    }

    /** Cumprimento de uma semana, de 0 a 1. Semanas parciais (início da prática) esperam proporcionalmente menos. */
    fun weekRatio(practice: Practice, entries: List<Entry>, weekStart: LocalDate): Double {
        val weekEnd = weekStart.plusDays(6)
        val activeFrom = maxOf(weekStart, practice.startDate)
        if (activeFrom.isAfter(weekEnd)) return 0.0
        val activeDays = ChronoUnit.DAYS.between(activeFrom, weekEnd) + 1
        val expected = expectedIn(practice.rhythm, activeFrom, weekEnd, activeDays.toInt())
        if (expected <= 0.0) return 1.0
        val done = sessionsBetween(practice.id, entries, weekStart, weekEnd)
        return min(1.0, done / expected)
    }

    private fun expectedIn(rhythm: Rhythm, from: LocalDate, to: LocalDate, days: Int): Double = when (rhythm.kind) {
        RhythmKind.Weekdays -> generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.count { rhythm.isScheduledOn(it) }.toDouble()
        else -> rhythm.expectedPerWeek * days / 7.0
    }

    /**
     * Constância em [0, 1] no dia [today]. A semana corrente só entra se melhorar o valor:
     * ninguém perde constância numa segunda-feira por ainda não ter praticado.
     */
    fun of(practice: Practice, entries: List<Entry>, today: LocalDate): Double {
        val currentWeek = weekStart(today)
        val firstWeek = maxOf(weekStart(practice.startDate), currentWeek.minusWeeks(MAX_WEEKS.toLong()))
        if (firstWeek.isAfter(currentWeek)) return 0.0
        var value: Double? = null
        var week = firstWeek
        while (week.isBefore(currentWeek)) {
            val r = weekRatio(practice, entries, week)
            value = value?.let { it + alpha * (r - it) } ?: r
            week = week.plusWeeks(1)
        }
        val current = weekRatio(practice, entries, currentWeek)
        val withCurrent = value?.let { it + alpha * (current - it) } ?: current
        return maxOf(value ?: 0.0, withCurrent)
    }
}
