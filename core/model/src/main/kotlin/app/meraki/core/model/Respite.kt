@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** Como um item é tratado no Pousio (D-053). */
@Serializable
enum class RespiteMode { Pause, Minimum, Keep }

/** A escolha para uma prática: o modo e, na rega mínima, quantas sessões no período. */
@Serializable
data class RespiteItem(val id: String, val mode: RespiteMode, val times: Int = 2)

/** O que a pessoa prefere quando entrar em pousio; o que não estiver aqui fica em repouso. */
@Serializable
data class RespitePlan(
    val practices: List<RespiteItem> = emptyList(),
    /** Projetos cujas atividades continuam sendo cobradas. */
    val keepProjects: Set<String> = emptySet(),
) {
    fun of(practiceId: String): RespiteItem = practices.firstOrNull { it.id == practiceId } ?: RespiteItem(practiceId, RespiteMode.Pause)
}

/**
 * Um período de pousio, de [from] a [to] inclusive. Encerrado antes, [endedOn] é o último dia
 * protegido. É uma foto da escolha na ativação e só se acrescenta: o passado não é reescrito.
 */
@Serializable
data class Respite(
    val id: String,
    val from: LocalDate,
    val to: LocalDate,
    val endedOn: LocalDate? = null,
    val practices: List<RespiteItem> = emptyList(),
    /** Projetos cujas atividades ficam em repouso. */
    val projects: Set<String> = emptySet(),
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** Último dia protegido. */
    val last: LocalDate get() = endedOn ?: to
    val endedEarly: Boolean get() = endedOn != null && endedOn.isBefore(to)
    val length: Int get() = ChronoUnit.DAYS.between(from, to).toInt() + 1
    fun covers(day: LocalDate): Boolean = !day.isBefore(from) && !day.isAfter(last)
}

/** Situação da rega mínima de uma prática no período em curso. */
data class MinimumStatus(val done: Int, val target: Int, val until: LocalDate)

object Respites {
    const val MAX_DAYS = 7
    /** E no máximo tantos períodos: sem isso, um dia solto toda semana livraria para sempre o que é semanal. */
    const val MAX_PERIODS = 2
    /** Em qualquer janela de tantos dias, no máximo [MAX_DAYS] ficam protegidos, em até [MAX_PERIODS] períodos. */
    const val WINDOW_DAYS = 28
    /** Até quantos dias à frente um pousio pode ser marcado. */
    const val MAX_LEAD_DAYS = 14
    const val MAX_MINIMUM_TIMES = 3

    fun active(data: MerakiData, today: LocalDate): Respite? = data.respites.firstOrNull { it.covers(today) }

    fun scheduled(data: MerakiData, today: LocalDate): Respite? = data.respites.firstOrNull { it.from.isAfter(today) }

    /** O pousio em curso ou marcado (só existe um por vez). */
    fun current(data: MerakiData, today: LocalDate): Respite? = active(data, today) ?: scheduled(data, today)

    private fun covering(data: MerakiData, day: LocalDate): Respite? =
        if (data.respites.isEmpty()) null else data.respites.firstOrNull { it.covers(day) }

    /** O modo da prática no dia; nulo fora de pousio ou quando ela segue como sempre. */
    fun modeOf(data: MerakiData, practiceId: String, day: LocalDate): RespiteMode? =
        covering(data, day)?.practices?.firstOrNull { it.id == practiceId }?.mode?.takeIf { it != RespiteMode.Keep }

    /** As atividades do projeto (ou as avulsas, sem projeto) estão em repouso no dia? */
    fun tasksResting(data: MerakiData, task: Task, day: LocalDate): Boolean {
        val r = covering(data, day) ?: return false
        val pid = task.projectId?.takeIf { data.project(it) != null } ?: return true
        return pid in r.projects
    }

    /** Dias já protegidos (ou marcados) que caem na janela de [WINDOW_DAYS] que termina em [end]. */
    private fun protectedIn(data: MerakiData, end: LocalDate): Set<LocalDate> {
        val start = end.minusDays(WINDOW_DAYS - 1L)
        return data.respites.flatMap { r ->
            generateSequence(maxOf(r.from, start)) { it.plusDays(1) }.takeWhile { !it.isAfter(minOf(r.last, end)) }.toList()
        }.toSet()
    }

    /** Quantos dias um pousio começando em [from] pode ter sem passar do limite (0 a [MAX_DAYS]). */
    fun availableDays(data: MerakiData, from: LocalDate): Int {
        if (data.respites.count { !it.last.isBefore(from.minusDays(WINDOW_DAYS - 1L)) } >= MAX_PERIODS) return 0
        var length = 0
        while (length < MAX_DAYS) {
            val next = from.plusDays(length.toLong())
            val fits = (0 until WINDOW_DAYS).all { offset ->
                val end = next.plusDays(offset.toLong())
                val taken = protectedIn(data, end).toMutableSet()
                var d = maxOf(from, end.minusDays(WINDOW_DAYS - 1L))
                while (!d.isAfter(next)) { taken += d; d = d.plusDays(1) }
                taken.size <= MAX_DAYS
            }
            if (!fits) break
            length++
        }
        return length
    }

    /** O primeiro dia em que sobra algum dia de pousio, a partir de [today]. */
    fun nextAvailable(data: MerakiData, today: LocalDate): LocalDate {
        var d = today
        while (availableDays(data, d) == 0 && d.isBefore(today.plusDays(WINDOW_DAYS.toLong() * 2))) d = d.plusDays(1)
        return d
    }

    fun canStart(data: MerakiData, today: LocalDate, from: LocalDate, days: Int): Boolean =
        current(data, today) == null && !from.isBefore(today) && !from.isAfter(today.plusDays(MAX_LEAD_DAYS.toLong())) &&
            days >= 1 && days <= availableDays(data, from)

    /** A foto da escolha para um novo período: todas as práticas e projetos que existem agora. */
    fun create(data: MerakiData, plan: RespitePlan, id: String, from: LocalDate, days: Int, now: Instant): Respite = Respite(
        id = id, from = from, to = from.plusDays(days - 1L),
        practices = data.livePractices.map { plan.of(it.id) }.filter { it.mode != RespiteMode.Keep },
        projects = data.liveProjects.map { it.id }.filter { it !in plan.keepProjects }.toSet(),
        createdAt = now, updatedAt = now,
    )

    /** Sessões pedidas pela rega mínima: a escolhida, limitada ao ritmo normal da prática e aos dias do período. */
    fun minimumTarget(p: Practice, times: Int, days: Int): Int =
        min(min(times.coerceIn(1, MAX_MINIMUM_TIMES), ceil(p.rhythm.expectedPerWeek * days / 7.0 - 1e-9).toInt().coerceAtLeast(1)), days)

    fun minimumStatus(data: MerakiData, p: Practice, day: LocalDate): MinimumStatus? {
        val r = covering(data, day) ?: return null
        val item = r.practices.firstOrNull { it.id == p.id && it.mode == RespiteMode.Minimum } ?: return null
        val done = data.liveEntries.count { it.practiceId == p.id && !it.countsOn.isBefore(r.from) && !it.countsOn.isAfter(r.last) }
        val target = minimumTarget(p, item.times, r.length)
        return MinimumStatus(min(done, target), target, r.last)
    }
}
