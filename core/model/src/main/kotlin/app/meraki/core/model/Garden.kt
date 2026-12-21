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
 * reposta. Doença e morte vêm das semanas encerradas abaixo do mínimo escolhido (D-057).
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
    /** Com sede: quantas coisas da área ficaram para trás nesta semana, de quantas. */
    val failing: Int,
    val items: Int,
    val plantedOn: LocalDate,
    /** A planta adoece porque nada na área está em andamento (tudo pausado, concluído ou arquivado), não por algo em falta. */
    val idle: Boolean = false,
    /** A última semana encerrada pelo mínimo da D-057; nulo se nada foi cobrado nela (ou se é de antes dessa regra). */
    val lastWeek: LastWeek? = null,
)

/** Quanto da semana passada a área fez e o mínimo que valia, em %. */
data class LastWeek(val percent: Int, val limit: Int) {
    val enough: Boolean get() = percent >= limit
}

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
    /** Entre a metade e o mínimo escolhido, a planta adoece mas não passa disto (D-057): só menos da metade leva adiante. */
    private const val MILD_CAP = VERY_SICK_AT - 1
    /** Regra antiga (D-034): uma coisa só, muito descuidada, já adoecia a planta mesmo com as outras bem. */
    private const val WORST_SICK_AT = 40

    private fun missedWeek(data: MerakiData, week: LocalDate) = DEBT_SCALE / data.toleranceWeeks(week)

    /** As coisas em andamento de uma área: são elas que a planta reflete. */
    private class AreaItems(data: MerakiData, areaId: String) {
        val practices = data.livePractices.filter { data.isActive(it) && data.areaIdOf(it) == areaId }
        val projects = data.liveProjects.filter { it.areaId == areaId && it.state == ProjectState.Active }
        val practiceIds = practices.map { it.id }.toSet()
        val projectIds = projects.map { it.id }.toSet()
        val isEmpty get() = practices.isEmpty() && projects.isEmpty()

        fun keyOf(item: WeekItem): String? = when {
            item.kind == ItemKind.Practice && item.id in practiceIds -> "practice:${item.id}"
            item.kind == ItemKind.Task && item.projectId in projectIds -> "project:${item.projectId}"
            else -> null
        }

        /** Um projeto só conta à parte quando o trabalho dele não está nas práticas ou quando ele mesmo está em [flagged]. */
        fun count(flagged: Set<String>): Int =
            practices.size + projects.count { p -> practices.none { it.projectId == p.id } || "project:${p.id}" in flagged }
    }

    /**
     * Saúde de uma área (D-057). Cada semana encerrada compara o feito com o previsto da área inteira: abaixo do mínimo
     * escolhido a dívida sobe; a partir dele, desce; semana sem nada cobrado ou que terminou em pousio não a aumenta.
     * Com menos da metade a planta piora até morrer; entre a metade e o mínimo ela adoece, mas não passa disso.
     *
     * Antes de adoecer, a planta pode ficar com sede: quando ao menos um quarto das coisas da área
     * tem, nesta semana, uma falta esperando reposição ou algo que já ficou para trás. Em pousio ninguém tem sede.
     */
    fun health(data: MerakiData, areaId: String, today: LocalDate): Triple<Health, Int, Int> {
        val byItems = itemHealth(data, areaId, today)
        val idle = healthOf(idleDebt(data, areaId, today).toDouble())
        // Área parada: vale o pior dos dois (uma área parada há duas semanas não fica "saudável" só porque a prática nova está em dia).
        return if (idle.ordinal > byItems.first.ordinal) Triple(idle, 1, 1) else byItems
    }

    private fun itemHealth(data: MerakiData, areaId: String, today: LocalDate): Triple<Health, Int, Int> {
        val area = AreaItems(data, areaId)
        if (area.isEmpty) return Triple(Health.Healthy, 0, 0)
        val byDebt = healthOf(areaDebt(data, areaId, today, area))
        if (Respites.open(data, today)) return Triple(byDebt, 0, 0)
        val thirsty = mutableSetOf<String>()
        MakeUp.open(data, today).forEach { m ->
            val key = if (m.practiceId != null) "practice:${m.practiceId}".takeIf { m.practiceId in area.practiceIds }
            else data.task(m.taskId)?.projectId?.takeIf { it in area.projectIds }?.let { "project:$it" }
            if (key != null) thirsty += key
        }
        // o que já ficou para trás nesta semana (o que ainda está por vir não pesa)
        Progress.items(data, data.weekStart(today), today).filter { it.tally.lost > 0 }.forEach { item -> area.keyOf(item)?.let { thirsty += it } }
        val items = area.count(thirsty)
        val health = if (byDebt == Health.Healthy && items > 0 && thirsty.size / items.toDouble() >= 0.25) Health.Thirsty else byDebt
        return Triple(health, thirsty.size, items)
    }

    /** Primeira semana que conta para a planta: a inteira seguinte ao plantio, no máximo um ano atrás. */
    private fun firstWeek(data: MerakiData, areaId: String, today: LocalDate): LocalDate? {
        val planted = data.area(areaId)?.let { plantedOn(it) } ?: return null
        val first = data.weekStart(planted).let { if (it == planted) it else it.plusWeeks(1) }
        return maxOf(first, data.weekStart(today).minusWeeks(52))
    }

    /** O previsto e o feito da área numa semana encerrada, só das coisas em andamento. */
    private fun closedWeek(data: MerakiData, week: LocalDate, area: AreaItems): Share? =
        Share.of(Progress.items(data, week, week.plusDays(7)).filter { area.keyOf(it) != null })?.takeIf { it.target > 0 }

    /** A dívida da área ao fim da última semana encerrada, de 0 a [DEBT_SCALE]. */
    private fun areaDebt(data: MerakiData, areaId: String, today: LocalDate, area: AreaItems): Double {
        val current = data.weekStart(today)
        val first = firstWeek(data, areaId, today) ?: return 0.0
        val since = data.careLimitSince?.let { minOf(it, current) }
        var debt = if (since != null && first.isBefore(since)) oldDebt(data, areaId, since, area) else 0.0
        var week = if (since != null) maxOf(first, since) else first
        while (week.isBefore(current)) {
            val share = closedWeek(data, week, area)
            if (share != null) debt = when {
                Progress.reaches(share.weekRatio, data.careLimit(week)) -> (debt - RECOVERY).coerceAtLeast(0.0)
                Respites.shieldsWeek(data, week) -> debt
                Progress.reaches(share.weekRatio, MerakiData.CARE_FLOOR) -> maxOf(debt, (debt + missedWeek(data, week)).coerceAtMost(MILD_CAP.toDouble()))
                else -> (debt + missedWeek(data, week)).coerceAtMost(DEBT_SCALE.toDouble())
            }
            week = week.plusWeeks(1)
        }
        return debt
    }

    /** A dívida contada como até a 0.9.12 (D-034): a média das dívidas de cada coisa, com qualquer falta pesando. */
    private fun oldDebt(data: MerakiData, areaId: String, until: LocalDate, area: AreaItems): Double {
        val owing = debts(data, areaId, until, area::keyOf).filterValues { it > 0 }
        val items = area.count(owing.keys)
        if (items == 0) return 0.0
        val mean = owing.values.sum().toDouble() / items
        return if ((owing.values.maxOrNull() ?: 0) >= WORST_SICK_AT) maxOf(mean, SICK_AT.toDouble()) else mean
    }

    /** Quanto da semana passada a área fez e quanto precisava. */
    fun lastWeek(data: MerakiData, areaId: String, today: LocalDate): LastWeek? {
        val week = data.weekStart(today).minusWeeks(1)
        if (data.careLimitSince?.let { week.isBefore(it) } == true) return null
        if (firstWeek(data, areaId, today)?.let { week.isBefore(it) } != false) return null
        val share = closedWeek(data, week, AreaItems(data, areaId)) ?: return null
        return LastWeek(kotlin.math.floor(share.weekRatio * 100 + 1e-6).toInt(), data.careLimit(week))
    }

    /** A dívida de cada coisa, semana a semana, na regra antiga (D-034): previsto não cumprido soma, cumprido desconta. */
    private fun debts(data: MerakiData, areaId: String, today: LocalDate, keyOf: (WeekItem) -> String?): Map<String, Int> {
        val current = data.weekStart(today)
        var week = firstWeek(data, areaId, today) ?: return emptyMap()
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

    private fun healthOf(debt: Double): Health = when {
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
        if (Respites.shieldsWeek(data, weekStart)) return null   // terminou em pousio: nem piora nem melhora (D-055)
        val projects = data.liveProjects.filter { it.areaId == areaId && !startedOn(it).isAfter(end) }
        val practices = data.livePractices.filter { data.areaIdOf(it) == areaId && !it.startDate.isAfter(end) }
        if (projects.isEmpty() && practices.isEmpty()) return null
        // Em andamento só em dias de pousio: semana neutra, nem adoece a planta nem a cura (D-053).
        var resting = false
        (0L..6L).map { weekStart.plusDays(it) }.forEach { d ->
            val rest = data.respites.firstOrNull { it.covers(d) }
            val running = practices.filter { !it.startDate.isAfter(d) && data.isRunning(it, d) }.map { Respites.modeOf(data, it.id, d) != null } +
                projects.filter { !startedOn(it).isAfter(d) && !it.dormantOn(d) }.map { rest != null && (rest.everything || it.id in rest.projects) }
            if (running.any { !it }) return false
            if (running.isNotEmpty()) resting = true
        }
        if (resting) return null
        return data.liveEntries.none { e -> !e.day.isBefore(weekStart) && !e.day.isAfter(end) && areaOfEntry(data, e) == areaId }
    }

    private fun startedOn(p: Project): LocalDate = p.createdAt.atZone(java.time.ZoneOffset.UTC).toLocalDate()

    private fun areaOfEntry(data: MerakiData, e: Entry): String? =
        e.practiceId?.let { data.practice(it)?.let { p -> data.areaIdOf(p) } } ?: data.project(e.projectId)?.areaId

    /** Dívida de semanas paradas ao fim da última semana encerrada: cada semana parada soma como uma perdida; uma com algo em andamento desconta como uma cuidada. */
    fun idleDebt(data: MerakiData, areaId: String, today: LocalDate): Int {
        val current = data.weekStart(today)
        var week = firstWeek(data, areaId, today) ?: return 0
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
            val idleHealth = healthOf(idleDebt(data, area.id, today).toDouble())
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
                lastWeek = lastWeek(data, area.id, today),
            )
        }
        val week = Progress.week(data, today, today)
        val wild = data.liveTasks.count { t -> t.doneDay?.let { !it.isBefore(weekStart) && !it.isAfter(today) } == true }
        return Garden(plants, week, Progress.mood(data, week, today), wild.coerceAtMost(14))
    }

    /** Áreas mortas cuja vergonha ainda não foi mostrada. */
    fun newlyDead(data: MerakiData, garden: Garden): List<AreaPlant> =
        garden.plants.filter { it.health == Health.Dead && shameKey(it) !in data.settings.shamed }

    fun shameKey(p: AreaPlant) = "${p.areaId}@${p.plantedOn}"
}
