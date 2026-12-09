package app.meraki.core.model

import java.time.LocalDate
import kotlin.math.pow

/**
 * Constância de uma prática (docs/dominio.md): média móvel exponencial do cumprimento semanal,
 * com meia-vida de 4 semanas. Uma semana ruim pesa pouco; semanas seguidas pesam muito. O
 * cumprimento de cada semana vem de [Progress.practice] (o mesmo da aba Semana): dias neutros
 * saem do previsto e semanas parciais esperam proporcionalmente menos.
 */
object Constancy {
    const val HALF_LIFE_WEEKS = 4.0
    private val alpha = 1 - 0.5.pow(1 / HALF_LIFE_WEEKS)
    private const val MAX_WEEKS = 52

    fun weekStart(day: LocalDate, firstDay: Int = 1): LocalDate = Week.start(day, firstDay)

    fun sessionsBetween(practiceId: String, entries: List<Entry>, from: LocalDate, toInclusive: LocalDate): Int =
        entries.count { it.deletedAt == null && it.practiceId == practiceId && !it.countsOn.isBefore(from) && !it.countsOn.isAfter(toInclusive) }

    fun sessionsInWeek(practiceId: String, entries: List<Entry>, anyDayOfWeek: LocalDate, firstDay: Int = 1): Int {
        val start = weekStart(anyDayOfWeek, firstDay)
        return sessionsBetween(practiceId, entries, start, start.plusDays(6))
    }

    /** Cumprimento de uma semana já encerrada, de 0 a 1 (nulo se nada era previsto). */
    fun weekRatio(data: MerakiData, practice: Practice, weekStart: LocalDate): Double? =
        Progress.practice(data, practice.copy(paused = false), weekStart, weekStart.plusDays(7))?.weekShare

    /**
     * Constância em [0, 1] no dia [today]. A semana corrente só entra se melhorar o valor:
     * ninguém perde constância numa segunda-feira por ainda não ter praticado.
     */
    fun of(data: MerakiData, practice: Practice, today: LocalDate): Double {
        val currentWeek = data.weekStart(today)
        val firstWeek = maxOf(data.weekStart(practice.startDate), currentWeek.minusWeeks(MAX_WEEKS.toLong()))
        if (firstWeek.isAfter(currentWeek)) return 0.0
        var value: Double? = null
        var week = firstWeek
        while (week.isBefore(currentWeek)) {
            weekRatio(data, practice, week)?.let { r -> value = value?.let { it + alpha * (r - it) } ?: r }
            week = week.plusWeeks(1)
        }
        val current = Progress.practice(data, practice.copy(paused = false), currentWeek, today)?.weekShare
        val withCurrent = current?.let { c -> value?.let { it + alpha * (c - it) } ?: c }
        return maxOf(value ?: 0.0, withCurrent ?: 0.0)
    }
}
