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
    Laranjeira("laranjeira", true, true);

    companion object {
        fun of(key: String, fallbackId: String): Species =
            entries.firstOrNull { it.key == key } ?: entries[abs(fallbackId.hashCode()) % entries.size]
    }
}

/**
 * Saúde de uma planta. "Com sede" é o primeiro aviso, leve: algo da área ficou para trás nesta
 * semana (um dia marcado passou, a frequência já não cabe nos dias que restam ou há uma falta
 * esperando reposição). Some quando a falta é reposta. Doença e morte vêm das reposições perdidas.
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
    /** Esta semana: feito, perdido e em aberto (nulo se nada era previsto). */
    val week: Share?,
    /** Quantas coisas da área estão adoecendo a planta. */
    val failing: Int,
    val items: Int,
    val plantedOn: LocalDate,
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
     * Saúde de uma área: cada coisa da área (prática ativa ou projeto em andamento) recebe a pior
     * marca das suas faltas abertas (0 a 3 reposições perdidas). A planta reflete a média: se só
     * um de três projetos vai mal, ela adoece, mas não morre. Morre quando quase tudo na área
     * passou três reposições sem ser feito.
     *
     * Antes de adoecer, a planta pode ficar com sede: quando ao menos um quarto das coisas da área
     * ficou para trás nesta semana (dia marcado que passou, frequência que já não cabe na semana,
     * atividade com a data vencida) ou tem uma falta esperando reposição. Em aberto não conta.
     */
    fun health(data: MerakiData, areaId: String, today: LocalDate): Triple<Health, Int, Int> {
        val practices = data.livePractices.filter { data.isActive(it) && data.areaIdOf(it) == areaId }
        val projects = data.liveProjects.filter { it.areaId == areaId && it.state == ProjectState.Active }
        if (practices.isEmpty() && projects.isEmpty()) return Triple(Health.Healthy, 0, 0)
        val strikes = mutableMapOf<String, Int>()
        val thirsty = mutableSetOf<String>()
        val planted = data.area(areaId)?.plantedOn
        val keyOfPractice = { id: String? -> id?.takeIf { pid -> practices.any { it.id == pid } }?.let { "practice:$it" } }
        val keyOfTask = { id: String? -> data.task(id)?.projectId?.takeIf { pid -> projects.any { it.id == pid } }?.let { "project:$it" } }
        data.openMisses.forEach { m ->
            if (planted != null && m.day.isBefore(planted)) return@forEach
            val key = (if (m.practiceId != null) keyOfPractice(m.practiceId) else keyOfTask(m.taskId)) ?: return@forEach
            val s = MakeUp.strikes(m, data.settings, today)
            if (s > (strikes[key] ?: 0)) strikes[key] = s
            if (s == 0) thirsty += key
        }
        // o que já ficou para trás nesta semana (o que ainda está em aberto não pesa)
        val ws = Week.start(today)
        Progress.items(data, ws, today).filter { it.tally.lost > 0 }.forEach { item ->
            val key = if (item.kind == ItemKind.Practice) keyOfPractice(item.id) else keyOfTask(item.id)
            if (key != null) thirsty += key
        }
        // Um projeto conta como item à parte só quando o trabalho dele não está nas práticas
        // (ou quando ele mesmo tem faltas): senão, um projeto "vazio" diluiria a falta da prática.
        val itemCount = practices.size + projects.count { p -> practices.none { it.projectId == p.id } || "project:${p.id}" in strikes || "project:${p.id}" in thirsty }
        if (itemCount == 0) return Triple(Health.Healthy, 0, 0)
        val mean = strikes.values.sum().toDouble() / itemCount
        val worst = strikes.values.maxOrNull() ?: 0
        val health = when {
            mean >= 2.5 -> Health.Dead
            mean >= 1.5 -> Health.VerySick
            mean >= 0.5 || worst >= 2 -> Health.Sick
            thirsty.size / itemCount.toDouble() >= 0.25 -> Health.Thirsty
            else -> Health.Healthy
        }
        val failing = if (health == Health.Thirsty) thirsty.size else strikes.count { it.value > 0 }
        return Triple(health, failing, itemCount)
    }

    /** Uma área numa semana: feito, perdido e em aberto dos compromissos dela. */
    fun areaWeek(data: MerakiData, areaId: String, weekStart: LocalDate, today: LocalDate): Share? =
        Share.of(Progress.items(data, weekStart, today).filter { it.areaId == areaId })

    /**
     * Cuidado acumulado: média móvel (meia-vida de 3 semanas) da parte feita de cada semana da
     * área. A semana corrente só entra se melhorar o valor: o que está em aberto não desconta.
     */
    fun care(data: MerakiData, areaId: String, since: LocalDate, today: LocalDate): Double {
        val current = Week.start(today)
        var week = maxOf(Week.start(since), current.minusWeeks(52))
        var value: Double? = null
        while (week.isBefore(current)) {
            areaWeek(data, areaId, week, week.plusDays(7))?.done?.let { r -> value = value?.let { it + alpha * (r - it) } ?: r }
            week = week.plusWeeks(1)
        }
        val now = areaWeek(data, areaId, current, today)?.done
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
        val weekStart = Week.start(today)
        val plants = data.liveAreas.map { area ->
            val since = plantedOn(area)
            val (health, failing, items) = health(data, area.id, today)
            val care = care(data, area.id, since, today)
            val any = data.liveEntries.any { e ->
                !e.day.isBefore(since) && (
                    e.practiceId?.let { data.practice(it)?.let { p -> data.areaIdOf(p) } } ?: data.project(e.projectId)?.areaId
                    ) == area.id
            }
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
            )
        }
        val week = Progress.week(data, today, today)
        val wild = data.liveTasks.count { t -> t.doneDay?.let { !it.isBefore(weekStart) && !it.isAfter(today) } == true }
        return Garden(plants, week, Progress.mood(week, today), wild.coerceAtMost(14))
    }

    /** Áreas mortas cuja vergonha ainda não foi mostrada. */
    fun newlyDead(data: MerakiData, garden: Garden): List<AreaPlant> =
        garden.plants.filter { it.health == Health.Dead && shameKey(it) !in data.settings.shamed }

    fun shameKey(p: AreaPlant) = "${p.areaId}@${p.plantedOn}"
}
