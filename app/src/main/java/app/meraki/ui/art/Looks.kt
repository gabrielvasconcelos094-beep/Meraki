package app.meraki.ui.art

import app.meraki.core.model.AreaPlant
import app.meraki.core.model.Garden
import app.meraki.core.model.GardenBuilder
import app.meraki.core.model.Health
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Project
import app.meraki.core.model.ProjectState
import app.meraki.core.model.Species
import app.meraki.designsystem.PlanterLook
import app.meraki.designsystem.ProjectPalette
import app.meraki.designsystem.SpeciesLook
import app.meraki.designsystem.px
import java.time.LocalDate
import kotlin.math.abs

fun seedOf(id: String): Long = abs(id.hashCode().toLong()) * 2654435761L + 17

/** Cor das flores: a do projeto; verdes viram flores brancas, para não sumirem nas folhas. */
fun flowerColor(colorKey: String): Int = when (colorKey) {
    "salvia" -> px(0xFFFFFF)
    "menta" -> px(0xF6D55C)
    else -> ProjectPalette.byKey(colorKey).accent.px()
}

/** Saúde no desenho: 0 saudável (com sede é saudável murcha), 1 doente, 2 muito doente, 3 morta. */
fun AreaPlant.look(): SpeciesLook = SpeciesLook(
    species.key, stage.ordinal,
    when (health) { Health.Healthy, Health.Thirsty -> 0; Health.Sick -> 1; Health.VerySick -> 2; Health.Dead -> 3 },
    seedOf(areaId), thirsty = health == Health.Thirsty,
)

fun speciesPreview(species: Species, stage: Int = 4): SpeciesLook = SpeciesLook(species.key, stage, 0, 11L + species.ordinal)

private var gardenCache: Triple<MerakiData, LocalDate, Garden>? = null

/** Jardim do dia, calculado uma vez por versão dos dados (o estado é imutável; compara por identidade). */
fun MerakiData.garden(today: LocalDate): Garden {
    gardenCache?.let { (d, t, g) -> if (d === this && t == today) return g }
    return GardenBuilder.build(this, today).also { gardenCache = Triple(this, today, it) }
}

/** Plantas de todas as áreas, indexadas pelo id da área. */
fun MerakiData.areaPlants(today: LocalDate): Map<String, AreaPlant> = garden(today).plants.associateBy { it.areaId }

/** Canteiro de um projeto: florindo conforme as atividades são concluídas. */
fun MerakiData.planterLook(project: Project, monthAgo: LocalDate): PlanterLook {
    val tasks = liveTasks.filter { it.projectId == project.id }
    return PlanterLook(
        seed = seedOf(project.id),
        flower = flowerColor(project.colorKey),
        done = tasks.count { it.isDone },
        total = tasks.size,
        finished = project.state == ProjectState.Done,
        moss = liveEntries.count { it.projectId == project.id && !it.day.isBefore(monthAgo) }.coerceAtMost(8),
        planned = project.state == ProjectState.Planned,
    )
}
