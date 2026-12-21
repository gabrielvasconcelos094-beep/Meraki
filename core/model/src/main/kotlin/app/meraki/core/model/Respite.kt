@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Como uma prática fica no Pousio: livre ([Pause]) ou com um ritmo leve sugerido ([Minimum]). Desde a D-055 nenhum
 * dos dois é cobrado; [Keep] só existe em períodos e planos antigos (D-053).
 */
@Serializable
enum class RespiteMode { Pause, Minimum, Keep }

/** A escolha para uma prática: o modo e, no ritmo leve, quantas vezes por semana. */
@Serializable
data class RespiteItem(val id: String, val mode: RespiteMode, val times: Int = 2)

/** O que a pessoa prefere quando entrar em pousio; o que não estiver aqui fica em repouso. */
@Serializable
data class RespitePlan(
    val practices: List<RespiteItem> = emptyList(),
    /** Só em planos antigos (D-053): projetos que continuavam cobrados. */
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
    /** Só nos períodos antigos (D-053): projetos cujas atividades ficavam em repouso. */
    val projects: Set<String> = emptySet(),
    /** Tudo é opcional no período, inclusive o que for criado nele (D-055). Falso só nos períodos da D-053. */
    val everything: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** Último dia protegido. */
    val last: LocalDate get() = endedOn ?: to
    val endedEarly: Boolean get() = endedOn != null && endedOn.isBefore(to)
    val length: Int get() = ChronoUnit.DAYS.between(from, to).toInt() + 1
    fun covers(day: LocalDate): Boolean = !day.isBefore(from) && !day.isAfter(last)
}

/** Situação do ritmo leve de uma prática no período em curso. */
data class MinimumStatus(val done: Int, val target: Int, val until: LocalDate)

object Respites {
    /** As duas durações possíveis (D-055): uma semana ou duas seguidas. */
    const val ONE_WEEK = 7
    const val TWO_WEEKS = 14
    /** Até quantos dias à frente um pousio pode ser marcado. */
    const val MAX_LEAD_DAYS = 14
    /** Limite antigo da rega mínima (D-053), só para reler períodos daquela época. */
    private const val OLD_MAX_TIMES = 3

    fun active(data: MerakiData, today: LocalDate): Respite? = covering(data, today)

    fun scheduled(data: MerakiData, today: LocalDate): Respite? = data.respites.firstOrNull { it.from.isAfter(today) }

    /** O pousio em curso ou marcado (só existe um por vez). */
    fun current(data: MerakiData, today: LocalDate): Respite? = active(data, today) ?: scheduled(data, today)

    private fun covering(data: MerakiData, day: LocalDate): Respite? =
        if (data.respites.isEmpty()) null else data.respites.firstOrNull { it.covers(day) }

    /** O dia está num pousio em que tudo é opcional (D-055)? */
    fun open(data: MerakiData, day: LocalDate): Boolean = covering(data, day)?.everything == true

    /**
     * O modo da prática no dia; nulo fora de pousio. Num pousio de agora (D-055) toda prática descansa,
     * também a criada depois; num dos antigos (D-053), só as que estavam na foto.
     */
    fun modeOf(data: MerakiData, practiceId: String, day: LocalDate): RespiteMode? {
        val r = covering(data, day) ?: return null
        val mode = r.practices.firstOrNull { it.id == practiceId }?.mode?.takeIf { it != RespiteMode.Keep }
        return if (r.everything) mode ?: RespiteMode.Pause else mode
    }

    /** Dia de rega mínima cobrada, como nos pousios antigos (D-053). */
    fun oldMinimum(data: MerakiData, practiceId: String, day: LocalDate): Boolean =
        covering(data, day)?.let { r -> !r.everything && r.practices.any { it.id == practiceId && it.mode == RespiteMode.Minimum } } == true

    /** As atividades do projeto (ou as avulsas, sem projeto) estão em repouso no dia? */
    fun tasksResting(data: MerakiData, task: Task, day: LocalDate): Boolean {
        val r = covering(data, day) ?: return false
        if (r.everything) return true
        val pid = task.projectId?.takeIf { data.project(it) != null } ?: return true
        return pid in r.projects
    }

    /** A semana de [weekStart] terminou em pousio: nela nenhuma planta piora (D-055). */
    fun shieldsWeek(data: MerakiData, weekStart: LocalDate): Boolean = open(data, weekStart.plusDays(6))

    /**
     * O primeiro dia, a partir de [today], em que cabe um pousio de [days] dias (D-055):
     * o de uma semana, um mês depois do início do último pousio; o de duas, um ano depois do início do último de duas.
     */
    fun nextStart(data: MerakiData, days: Int, today: LocalDate): LocalDate {
        val free = data.respites.maxOfOrNull { it.last }?.plusDays(1)
        val turn = if (days == TWO_WEEKS) data.respites.filter { it.length >= TWO_WEEKS }.maxOfOrNull { it.from }?.plusYears(1)
        else data.respites.maxOfOrNull { it.from }?.plusMonths(1)
        return listOfNotNull(today, free, turn).max()
    }

    fun canStart(data: MerakiData, today: LocalDate, from: LocalDate, days: Int): Boolean =
        (days == ONE_WEEK || days == TWO_WEEKS) && current(data, today) == null &&
            !from.isAfter(today.plusDays(MAX_LEAD_DAYS.toLong())) && !from.isBefore(nextStart(data, days, today))

    /** Um novo período: tudo fica opcional; da escolha salva só se guardam os ritmos leves. */
    fun create(data: MerakiData, plan: RespitePlan, id: String, from: LocalDate, days: Int, now: Instant): Respite = Respite(
        id = id, from = from, to = from.plusDays(days - 1L), everything = true,
        practices = data.livePractices.map { plan.of(it.id) }.filter { it.mode == RespiteMode.Minimum },
        createdAt = now, updatedAt = now,
    )

    /** Sessões do ritmo leve no período: N por semana (D-055). Nos pousios antigos, N no período, limitado ao ritmo da prática. */
    fun lightTarget(r: Respite, p: Practice, times: Int): Int =
        if (r.everything) times.coerceIn(1, 7) * ceil(r.length / 7.0).toInt()
        else min(min(times.coerceIn(1, OLD_MAX_TIMES), ceil(p.rhythm.expectedPerWeek * r.length / 7.0 - 1e-9).toInt().coerceAtLeast(1)), r.length)

    fun minimumStatus(data: MerakiData, p: Practice, day: LocalDate): MinimumStatus? {
        val r = covering(data, day) ?: return null
        val item = r.practices.firstOrNull { it.id == p.id && it.mode == RespiteMode.Minimum } ?: return null
        val done = data.liveEntries.count { it.practiceId == p.id && !it.countsOn.isBefore(r.from) && !it.countsOn.isAfter(r.last) }
        val target = lightTarget(r, p, item.times)
        return MinimumStatus(min(done, target), target, r.last)
    }
}
