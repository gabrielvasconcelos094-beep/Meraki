package app.meraki.ui.art

import app.meraki.core.model.GardenBuilder
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Plant
import app.meraki.core.model.Practice
import app.meraki.core.model.Stone
import app.meraki.core.model.ProjectState
import app.meraki.designsystem.PlantLook
import app.meraki.designsystem.PlanterLook
import app.meraki.designsystem.ProjectPalette
import app.meraki.designsystem.px
import java.time.LocalDate
import kotlin.math.abs

/** Vasos naturais, como numa varanda: a cor do projeto fica nas flores. */
private val potColors = intArrayOf(px(0xC9693F), px(0xEDE3CF), px(0x6E7F8F), px(0x8FB39A), px(0x5E86C9), px(0xE3A0A8), px(0xD9A35B))

fun seedOf(id: String): Long = abs(id.hashCode().toLong()) * 2654435761L + 17

/** Cor das flores: a do projeto ou da prática; verdes viram flores brancas, para não sumirem nas folhas. */
fun flowerColor(colorKey: String): Int = when (colorKey) {
    "salvia" -> px(0xFFFFFF)
    "menta" -> px(0xF6D55C)
    else -> ProjectPalette.byKey(colorKey).accent.px()
}

fun Plant.look(): PlantLook {
    val seed = seedOf(practiceId)
    return PlantLook(
        seed = seed,
        stage = stage.ordinal,
        blossoms = petals,
        open = openPetals,
        resting = resting,
        flower = flowerColor(colorKey),
        pot = potColors[(seed % potColors.size).toInt()],
    )
}

fun Stone.look(): PlanterLook = PlanterLook(
    seed = seedOf(projectId),
    flower = flowerColor(colorKey),
    done = tasksDone,
    total = tasksTotal,
    finished = state == ProjectState.Done,
    moss = moss,
    planned = state == ProjectState.Planned,
)

/** Plantas de todas as práticas, indexadas pelo id. */
fun MerakiData.plantLooks(today: LocalDate): Map<String, PlantLook> =
    GardenBuilder.build(this, today).plants.associate { it.practiceId to it.look() }

fun MerakiData.plantLook(practice: Practice, today: LocalDate): PlantLook =
    plantLooks(today)[practice.id] ?: PlantLook(seedOf(practice.id), 0, 1, 0, false, flowerColor(practice.colorKey), potColors[0])
