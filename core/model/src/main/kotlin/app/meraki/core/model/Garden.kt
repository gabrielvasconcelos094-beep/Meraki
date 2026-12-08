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

/** Saúde de uma planta: cai com faltas que não são repostas. */
enum class Health { Healthy, Sick, VerySick, Dead }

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
    /** Execução desta semana até agora, se houve algo previsto. */
    val week: Execution,
    /** Quantas coisas da área estão adoecendo a planta. */
    val failing: Int,
    val items: Int,
    val plantedOn: LocalDate,
)

data class Garden(
    val plants: List<AreaPlant>,
    val week: WeekSummary,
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
     */
    fun health(data: MerakiData, areaId: String, today: LocalDate): Triple<Health, Int, Int> {
        val practices = data.livePractices.filter { data.isActive(it) && data.areaIdOf(it) == areaId }
        val projects = data.liveProjects.filter { it.areaId == areaId && it.state == ProjectState.Active }
        if (practices.isEmpty() && projects.isEmpty()) return Triple(Health.Healthy, 0, 0)
        val strikes = mutableMapOf<String, Int>()
        val planted = data.area(areaId)?.plantedOn
        data.openMisses.forEach { m ->
            if (planted != null && m.day.isBefore(planted)) return@forEach
            val key = when {
                m.practiceId != null -> data.practice(m.practiceId)?.takeIf { p -> practices.any { it.id == p.id } }?.let { "practice:${it.id}" }
                m.taskId != null -> data.task(m.taskId)?.projectId?.takeIf { pid -> projects.any { it.id == pid } }?.let { "project:$it" }
                else -> null
            } ?: return@forEach
            val s = MakeUp.strikes(m, data.settings, today)
            if (s > (strikes[key] ?: 0)) strikes[key] = s
        }
        // Um projeto conta como item à parte só quando o trabalho dele não está nas práticas
        // (ou quando ele mesmo tem faltas): senão, um projeto "vazio" diluiria a falta da prática.
        val itemCount = practices.size + projects.count { p -> practices.none { it.projectId == p.id } || "project:${p.id}" in strikes }
        if (itemCount == 0) return Triple(Health.Healthy, 0, 0)
        val mean = strikes.values.sum().toDouble() / itemCount
        val worst = strikes.values.maxOrNull() ?: 0
        val health = when {
            mean >= 2.5 -> Health.Dead
            mean >= 1.5 -> Health.VerySick
            mean >= 0.5 || worst >= 2 -> Health.Sick
            else -> Health.Healthy
        }
        return Triple(health, strikes.count { it.value > 0 }, itemCount)
    }

    /** Execução de uma área numa semana. */
    fun areaWeek(data: MerakiData, areaId: String, weekStart: LocalDate, today: LocalDate): Execution {
        var e = Execution.Zero
        data.livePractices.filter { data.areaIdOf(it) == areaId }.forEach { e += Week.practice(data, it, weekStart, today) }
        data.liveTasks.filter { data.areaIdOf(it) == areaId }.forEach { e += Week.task(data, it, weekStart, today) }
        return e
    }

    /** Cuidado acumulado: média móvel (meia-vida de 3 semanas) da execução semanal da área. */
    fun care(data: MerakiData, areaId: String, since: LocalDate, today: LocalDate): Double {
        val current = Week.start(today)
        var week = maxOf(Week.start(since), current.minusWeeks(52))
        var value: Double? = null
        while (week.isBefore(current)) {
            areaWeek(data, areaId, week, week.plusDays(6)).ratio?.let { r -> value = value?.let { it + alpha * (r - it) } ?: r }
            week = week.plusWeeks(1)
        }
        val now = areaWeek(data, areaId, current, today).ratio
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
        val summary = Week.summary(data, today, today)
        val wild = data.liveTasks.count { t -> t.doneDay?.let { !it.isBefore(weekStart) && !it.isAfter(today) } == true }
        return Garden(plants, summary, Week.mood(summary, today), wild.coerceAtMost(14))
    }

    /** Áreas mortas cuja vergonha ainda não foi mostrada. */
    fun newlyDead(data: MerakiData, garden: Garden): List<AreaPlant> =
        garden.plants.filter { it.health == Health.Dead && shameKey(it) !in data.settings.shamed }

    fun shameKey(p: AreaPlant) = "${p.areaId}@${p.plantedOn}"
}
