package app.meraki.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow

/** As espécies do jardim. As que dão fruto mostram frutos grandes no auge; as demais, flores. */
enum class Species(val key: String, val fruits: Boolean, val tree: Boolean) {
    Cacto("cacto", false, false),
    Goiabeira("goiabeira", true, true),
    Mangueira("mangueira", true, true),
    Roseira("roseira", false, false),
    Begonia("begonia", false, false),
    Girassol("girassol", false, false),
    Margarida("margarida", false, false),
    Lirio("lirio", false, false),
    Cajueiro("cajueiro", true, true),
    IpeAmarelo("ipe_amarelo", false, true),
    IpeRosa("ipe_rosa", false, true),
    Flamboyant("flamboyant", false, true),
    AlecrimDourado("alecrim_dourado", false, false),
    Jaqueira("jaqueira", true, true),
    Laranjeira("laranjeira", true, true),

    // Desde a 0.9.9. Sempre no fim da lista: a ordem não muda as plantas já escolhidas.
    Salgueiro("salgueiro", false, true),
    Carvalho("carvalho", true, true),
    Cerejeira("cerejeira", false, true),
    Coqueiro("coqueiro", true, true),
    PalmeiraReal("palmeira_real", false, true),
    Tulipa("tulipa", false, false),
    Lavanda("lavanda", false, false),
    Hortensia("hortensia", false, false),
    Papoula("papoula", false, false),
    Orquidea("orquidea", false, false);

    companion object {
        /** As 15 primeiras: o sorteio de quem não escolheu planta continua o de antes. */
        private const val ORIGINAL = 15

        fun of(key: String, fallbackId: String): Species =
            entries.firstOrNull { it.key == key } ?: entries[abs(fallbackId.hashCode()) % ORIGINAL]
    }
}

/**
 * Saúde de uma planta. "Com sede" é o primeiro aviso, leve: algo da área ficou para trás nesta
 * semana (um dia marcado passou ou há uma falta esperando reposição). Some quando a falta é
 * reposta. Doença e morte vêm das semanas encerradas sem cumprir o previsto (D-034).
 */
enum class Health { Healthy, Thirsty, Sick, VerySick, Dead }

enum class PlantStage { Seed, Sprout, Young, Adult, Peak }

/** A planta de uma área. */
data class AreaPlant(
    val areaId: String,
    val name: String,
    val species: Species,
    val stage: PlantStage,
    val health: Health,
    /** Cuidado acumulado, de 0 a 1 (média móvel das semanas). */
    val care: Double,
    /** Esta semana até hoje: feito, devido e previsto (nulo se nada é previsto). */
    val week: Share?,
    /** Quantas coisas da área estão adoecendo a planta. */
    val failing: Int,
    val items: Int,
    val plantedOn: LocalDate,
    /** A planta adoece porque nada na área está em andamento (tudo pausado, concluído ou arquivado), não por algo em falta. */
    val idle: Boolean = false,
)

data class Garden(
    val plants: List<AreaPlant>,
    val week: WeekProgress,
    val mood: Mood,
    /** Atividades concluídas na semana: viram flores do campo. */
    val wildflowers: Int,
) {
    val isEmpty: Boolean get() = plants.isEmpty()
}

object GardenBuilder {
    private const val HALF_LIFE_WEEKS = 3.0
    private val alpha = 1 - 0.5.pow(1 / HALF_LIFE_WEEKS)

    /**
     * A dívida de cada coisa vai de 0 a [DEBT_SCALE]. Uma semana perdida soma [DEBT_SCALE] ÷ N (N = semanas
     * até morrer, D-054) e uma semana cuidada desconta [RECOVERY]. Os limiares são fixos. Com N = 3, o
     * resultado é o de sempre: dívida de 1, 2 ou 3 semanas.
     */
    const val DEBT_SCALE = 60
    private const val RECOVERY = 20
    private const val SICK_AT = 10
    private const val VERY_SICK_AT = 30
    private const val DEAD_AT = 50
    /** Uma coisa só, muito descuidada, já adoece a planta mesmo com as outras bem. */
    private const val WORST_SICK_AT = 40

    private fun missedWeek(data: MerakiData, week: LocalDate) = DEBT_SCALE / data.toleranceWeeks(week)

    /**
     * Saúde de uma área (D-034). Cada coisa da área (prática ativa ou projeto em andamento) tem uma
     * dívida contada semana a semana desde o plantio: uma semana encerrada com algo não feito soma;
     * uma semana bem cuidada desconta; semana sem nada previsto não mexe. Faltas não
     * repostas não passam para a semana seguinte: a consequência fica só aqui, e a planta se
     * recupera aos poucos com semanas bem cuidadas. A planta reflete a média das dívidas: se só um
     * de três projetos vai mal, ela adoece, mas não morre.
     *
     * Antes de adoecer, a planta pode ficar com sede: quando ao menos um quarto das coisas da área
     * tem, nesta semana, uma falta esperando reposição ou algo que já ficou para trás.
     */
    fun health(data: MerakiData, areaId: String, today: LocalDate): Triple<Health, Int, Int> {
        val byItems = itemHealth(data, areaId, today)
        val idle = idleHealth(idleDebt(data, areaId, today))
        // Área parada: vale o pior dos dois (uma área parada há duas semanas não fica "saudável" só porque a prática nova está em dia).
        return if (idle.ordinal > byItems.first.ordinal) Triple(idle, 1, 1) else byItems
    }

    private fun itemHealth(data: MerakiData, areaId: String, today: LocalDate): Triple<Health, Int, Int> {
        val practices = data.livePractices.filter { data.isActive(it) && data.areaIdOf(it) == areaId }
        val projects = data.liveProjects.filter { it.areaId == areaId && it.state == ProjectState.Active }
        if (practices.isEmpty() && projects.isEmpty()) return Triple(Health.Healthy, 0, 0)
        val practiceIds = practices.map { it.id }.toSet()
        val projectIds = projects.map { it.id }.toSet()
        val keyOf = { item: WeekItem ->
            when {
                item.kind == ItemKind.Practice && item.id in practiceIds -> "practice:${item.id}"
                item.kind == ItemKind.Task && item.projectId in projectIds -> "project:${item.projectId}"
                else -> null
            }
        }
        val debt = debts(data, areaId, today, keyOf)
        val thirsty = mutableSetOf<String>()
        MakeUp.open(data, today).forEach { m ->
            val key = if (m.practiceId != null) "practice:${m.practiceId}".takeIf { m.practiceId in practiceIds }
            else data.task(m.taskId)?.projectId?.takeIf { it in projectIds }?.let { "project:$it" }
            if (key != null) thirsty += key
        }
        // o que já ficou para trás nesta semana (o que ainda está por vir não pesa)
        Progress.items(data, data.weekStart(today), today).filter { it.tally.lost > 0 }.forEach { item -> keyOf(item)?.let { thirsty += it } }
        val sick = debt.filterValues { it > 0 }
        // Um projeto conta como item à parte só quando o trabalho dele não está nas práticas
        // (ou quando ele mesmo vai mal): senão, um projeto "vazio" diluiria a falta da prática.
        val itemCount = practices.size + projects.count { p -> practices.none { it.projectId == p.id } || "project:${p.id}" in sick || "project:${p.id}" in thirsty }
        if (itemCount == 0) return Triple(Health.Healthy, 0, 0)
        val mean = sick.values.sum().toDouble() / itemCount
        val worst = sick.values.maxOrNull() ?: 0
        val health = when {
            mean >= DEAD_AT -> Health.Dead
            mean >= VERY_SICK_AT -> Health.VerySick
            mean >= SICK_AT || worst >= WORST_SICK_AT -> Health.Sick
            thirsty.size / itemCount.toDouble() >= 0.25 -> Health.Thirsty
            else -> Health.Healthy
        }
        val failing = if (health == Health.Thirsty) thirsty.size else sick.size
        return Triple(health, failing, itemCount)
    }

    /**
     * Dívida de cada coisa da área ao fim da última semana encerrada. Começa na primeira semana
     * inteira depois do plantio (no máximo um ano atrás) e olha cada semana inteira: previsto não cumprido soma, cumprido
     * desconta.
     */
    fun debts(data: MerakiData, areaId: String, today: LocalDate, keyOf: (WeekItem) -> String?): Map<String, Int> {
        val planted = data.area(areaId)?.let { plantedOn(it) } ?: return emptyMap()
        val current = data.weekStart(today)
        // Replantada (ou criada) no meio de uma semana: começa a contar na semana seguinte.
        val first = data.weekStart(planted).let { if (it == planted) it else it.plusWeeks(1) }
        var week = maxOf(first, current.minusWeeks(52))
        val debt = mutableMapOf<String, Int>()
        while (week.isBefore(current)) {
            val after = week.plusDays(7)
            val byKey = mutableMapOf<String, Pair<Double, Double>>()
            Progress.items(data, week, after).forEach { item ->
                val key = keyOf(item) ?: return@forEach
                val (d, t) = byKey[key] ?: (0.0 to 0.0)
                byKey[key] = (d + item.tally.done) to (t + item.tally.target)
            }
            byKey.forEach { (key, dt) ->
                val (done, target) = dt
                if (target <= 0) return@forEach
                val now = debt[key] ?: 0
                debt[key] = if (done + 1e-9 < target) (now + missedWeek(data, week)).coerceAtMost(DEBT_SCALE) else (now - RECOVERY).coerceAtLeast(0)
            }
            week = week.plusWeeks(1)
        }
        return debt
    }

    /** Saúde de uma área parada, pela dívida de parada (a mesma escala de uma coisa só). */
    fun idleHealth(debt: Int): Health = when {
        debt >= DEAD_AT -> Health.Dead
        debt >= VERY_SICK_AT -> Health.VerySick
        debt >= SICK_AT -> Health.Sick
        else -> Health.Healthy
    }

    /**
     * A área esteve parada nesta semana inteira? Verdadeiro quando ela já tinha algo seu (projeto ou prática),
     * nenhum dia teve algo em andamento (tudo pausado, concluído ou arquivado) e não houve registro nela.
     * Nulo quando ainda não tinha nada: uma área recém-criada, sem projetos, não adoece.
     * É o que faz a planta piorar se a pessoa pausa tudo e não começa outra coisa (D-052).
     */
    fun idleWeek(data: MerakiData, areaId: String, weekStart: LocalDate): Boolean? {
        val end = weekStart.plusDays(6)
        val projects = data.liveProjects.filter { it.areaId == areaId && !startedOn(it).isAfter(end) }
        val practices = data.livePractices.filter { data.areaIdOf(it) == areaId && !it.startDate.isAfter(end) }
        if (projects.isEmpty() && practices.isEmpty()) return null
        // semana tocada pelo pousio não é semana parada: nem adoece a planta, nem a cura (D-053)
        val practiceIds = practices.map { it.id }.toSet()
        val projectIds = projects.map { it.id }.toSet()
        if (data.respites.any { r ->
                !r.from.isAfter(end) && !r.last.isBefore(weekStart) &&
                    (r.practices.any { it.id in practiceIds } || r.projects.any { it in projectIds })
            }
        ) return null
        val running = (0L..6L).map { weekStart.plusDays(it) }.any { d ->
            practices.any { !it.startDate.isAfter(d) && data.isActive(it, d) } ||
                projects.any { !startedOn(it).isAfter(d) && !it.dormantOn(d) }
        }
        if (running) return false
        return data.liveEntries.none { e -> !e.day.isBefore(weekStart) && !e.day.isAfter(end) && areaOfEntry(data, e) == areaId }
    }

    private fun startedOn(p: Project): LocalDate = p.createdAt.atZone(java.time.ZoneOffset.UTC).toLocalDate()

    private fun areaOfEntry(data: MerakiData, e: Entry): String? =
        e.practiceId?.let { data.practice(it)?.let { p -> data.areaIdOf(p) } } ?: data.project(e.projectId)?.areaId

    /** Dívida de semanas paradas ao fim da última semana encerrada: cada semana parada soma como uma perdida; uma com algo em andamento desconta como uma cuidada. */
    fun idleDebt(data: MerakiData, areaId: String, today: LocalDate): Int {
        val planted = data.area(areaId)?.let { plantedOn(it) } ?: return 0
        val current = data.weekStart(today)
        var week = maxOf(data.weekStart(planted).let { if (it == planted) it else it.plusWeeks(1) }, current.minusWeeks(52))
        var debt = 0
        while (week.isBefore(current)) {
            when (idleWeek(data, areaId, week)) {
                true -> debt = (debt + missedWeek(data, week)).coerceAtMost(DEBT_SCALE)
                false -> debt = (debt - RECOVERY).coerceAtLeast(0)
                null -> {}
            }
            week = week.plusWeeks(1)
        }
        return debt
    }

    /** Uma área numa semana: feito, perdido e em aberto dos compromissos dela. */
    fun areaWeek(data: MerakiData, areaId: String, weekStart: LocalDate, today: LocalDate): Share? =
        Share.of(Progress.items(data, weekStart, today).filter { it.areaId == areaId })

    /**
     * Cuidado acumulado: média móvel (meia-vida de 3 semanas) da parte feita de cada semana da
     * área. A semana corrente só entra se melhorar o valor: o que está em aberto não desconta.
     */
    fun care(data: MerakiData, areaId: String, since: LocalDate, today: LocalDate): Double {
        val current = data.weekStart(today)
        var week = maxOf(data.weekStart(since), current.minusWeeks(52))
        var value: Double? = null
        while (week.isBefore(current)) {
            // semana parada (nada em andamento na área) conta como zero: o cuidado acumulado também desce
            val ratio = areaWeek(data, areaId, week, week.plusDays(7))?.weekRatio ?: if (idleWeek(data, areaId, week) == true) 0.0 else null
            ratio?.let { r -> value = value?.let { it + alpha * (r - it) } ?: r }
            week = week.plusWeeks(1)
        }
        val now = areaWeek(data, areaId, current, today)?.weekRatio
        val withNow = if (now == null) value else (value?.let { it + alpha * (now - it) } ?: now)
        return maxOf(value ?: 0.0, withNow ?: 0.0)
    }

    /** Estágio: o cuidado diz até onde a planta chega; o tempo desde o plantio limita a pressa. */
    fun stage(care: Double, weeksPlanted: Long, anyActivity: Boolean): PlantStage {
        if (!anyActivity) return PlantStage.Seed
        val byCare = when {
            care < 0.15 -> PlantStage.Sprout
            care < 0.4 -> PlantStage.Young
            care < 0.7 -> PlantStage.Adult
            else -> PlantStage.Peak
        }
        val byAge = PlantStage.entries[(2 + weeksPlanted).coerceAtMost(4).toInt()]
        return minOf(byCare, byAge)
    }

    fun plantedOn(area: Area): LocalDate = area.plantedOn ?: area.createdAt.atZone(java.time.ZoneOffset.UTC).toLocalDate()

    fun build(data: MerakiData, today: LocalDate): Garden {
        val weekStart = data.weekStart(today)
        val plants = data.liveAreas.map { area ->
            val since = plantedOn(area)
            val (health, failing, items) = health(data, area.id, today)
            val care = care(data, area.id, since, today)
            val any = data.liveEntries.any { e -> !e.day.isBefore(since) && areaOfEntry(data, e) == area.id }
            val idleHealth = idleHealth(idleDebt(data, area.id, today))
            AreaPlant(
                areaId = area.id,
                name = area.name,
                species = Species.of(area.plant, area.id),
                stage = stage(care, ChronoUnit.WEEKS.between(since, today), any),
                health = health,
                care = care,
                week = areaWeek(data, area.id, weekStart, today),
                failing = failing,
                items = items,
                plantedOn = since,
                idle = idleHealth != Health.Healthy && idleHealth == health,
            )
        }
        val week = Progress.week(data, today, today)
        val wild = data.liveTasks.count { t -> t.doneDay?.let { !it.isBefore(weekStart) && !it.isAfter(today) } == true }
        // em pousio não há fantasma (D-053)
        val mood = Progress.mood(week, today).let { if (it == Mood.Ghost && Respites.active(data, today) != null) Mood.None else it }
        return Garden(plants, week, mood, wild.coerceAtMost(14))
    }

    /** Áreas mortas cuja vergonha ainda não foi mostrada. */
    fun newlyDead(data: MerakiData, garden: Garden): List<AreaPlant> =
        garden.plants.filter { it.health == Health.Dead && shameKey(it) !in data.settings.shamed }

    fun shameKey(p: AreaPlant) = "${p.areaId}@${p.plantedOn}"
}
