package app.meraki.core.model

import java.time.LocalDate

/**
 * O jardim: um retrato do cuidado. Cada prática é uma planta em vaso que cresce com a
 * constância; cada projeto é um canteiro que floresce conforme as atividades são concluídas
 * e ganha musgo com os registros recentes; cada atividade concluída na semana é uma flor
 * silvestre no gramado. Plantas sem cuidado descansam, nunca morrem.
 */
data class Garden(
    val plants: List<Plant>,
    val stones: List<Stone>,
    val tufts: Int,
    val care: Care,
) {
    val isEmpty: Boolean get() = plants.isEmpty() && stones.isEmpty()
}

enum class PlantStage { Seed, Sprout, Bud, Flower, FullBloom }

data class Plant(
    val practiceId: String,
    val title: String,
    val colorKey: String,
    val constancy: Double,
    val stage: PlantStage,
    val petals: Int,
    val openPetals: Int,
    /** Sem nenhuma sessão nas últimas duas semanas, ou pausada: a planta fecha e descansa. */
    val resting: Boolean,
)

data class Stone(
    val projectId: String,
    val name: String,
    val colorKey: String,
    val state: ProjectState,
    /** Registros nos últimos 30 dias, até 8. */
    val moss: Int,
    val tasksDone: Int = 0,
    val tasksTotal: Int = 0,
)

enum class Care { Resting, Sprouting, Growing, Flourishing }

object GardenBuilder {
    fun stageFor(constancy: Double, ageDays: Long): PlantStage = when {
        ageDays < 3 && constancy < 0.2 -> PlantStage.Seed
        constancy < 0.2 -> PlantStage.Sprout
        constancy < 0.45 -> PlantStage.Bud
        constancy < 0.75 -> PlantStage.Flower
        else -> PlantStage.FullBloom
    }

    fun build(data: MerakiData, today: LocalDate): Garden {
        val entries = data.liveEntries
        val plants = data.livePractices.sortedBy { it.createdAt }.map { p ->
            val constancy = Constancy.of(p, entries, today)
            val recent = Constancy.sessionsBetween(p.id, entries, today.minusDays(13), today)
            val age = java.time.temporal.ChronoUnit.DAYS.between(p.startDate, today)
            Plant(
                practiceId = p.id,
                title = p.title,
                colorKey = data.project(p.projectId)?.colorKey ?: p.colorKey,
                constancy = constancy,
                stage = stageFor(constancy, age),
                petals = p.rhythm.expectedPerWeek,
                openPetals = Constancy.sessionsInWeek(p.id, entries, today).coerceAtMost(p.rhythm.expectedPerWeek),
                resting = p.paused || (age >= 14 && recent == 0),
            )
        }
        val monthAgo = today.minusDays(29)
        val stones = data.liveProjects
            .filter { it.state != ProjectState.Archived }
            .sortedWith(compareBy({ it.state == ProjectState.Done }, { it.createdAt }))
            .map { pr ->
                Stone(
                    projectId = pr.id,
                    name = pr.name,
                    colorKey = pr.colorKey,
                    state = pr.state,
                    moss = entries.count { it.projectId == pr.id && !it.day.isBefore(monthAgo) && !it.day.isAfter(today) }.coerceAtMost(8),
                    tasksDone = data.liveTasks.count { it.projectId == pr.id && it.isDone },
                    tasksTotal = data.liveTasks.count { it.projectId == pr.id },
                )
            }
        val weekStart = Constancy.weekStart(today)
        val tufts = data.liveTasks.count { t -> t.doneDay?.let { !it.isBefore(weekStart) && !it.isAfter(today) } == true }
        val growing = plants.filter { !it.resting }
        val avg = if (growing.isEmpty()) 0.0 else growing.sumOf { it.constancy } / plants.size
        val recentEntries = entries.count { !it.day.isBefore(today.minusDays(6)) && !it.day.isAfter(today) }
        val care = when {
            plants.isEmpty() && recentEntries == 0 -> Care.Resting
            plants.isEmpty() -> if (recentEntries >= 5) Care.Growing else Care.Sprouting
            avg >= 0.7 -> Care.Flourishing
            avg >= 0.4 -> Care.Growing
            avg > 0.0 || recentEntries > 0 -> Care.Sprouting
            else -> Care.Resting
        }
        return Garden(plants, stones, tufts.coerceAtMost(14), care)
    }
}
