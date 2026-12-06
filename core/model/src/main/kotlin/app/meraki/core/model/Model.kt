@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package app.meraki.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/*
 * Modelo de domínio (docs/dominio.md). Todas as entidades têm id UUID, carimbos de criação e
 * atualização e exclusão lógica (`deletedAt`). Datas planejadas e prazos são datas locais;
 * registros guardam instante, fuso de origem e o dia lógico em que aconteceram.
 */

@Serializable
data class Area(
    val id: String,
    val name: String,
    val colorKey: String,
    val order: Int = 0,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

@Serializable
enum class ProjectState { Planned, Active, Paused, Done, Archived }

@Serializable
data class Project(
    val id: String,
    val name: String,
    val areaId: String? = null,
    val colorKey: String,
    val state: ProjectState = ProjectState.Active,
    val description: String = "",
    val targetDate: LocalDate? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
) {
    val isOpen: Boolean get() = state == ProjectState.Active || state == ProjectState.Planned || state == ProjectState.Paused
}

/** Atividade: algo a fazer uma vez. Sem projeto, fica em "A organizar". */
@Serializable
data class Task(
    val id: String,
    val title: String,
    val projectId: String? = null,
    val notes: String = "",
    val plannedDate: LocalDate? = null,
    val deadline: LocalDate? = null,
    val doneAt: Instant? = null,
    val doneDay: LocalDate? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
) {
    val isDone: Boolean get() = doneAt != null
}

@Serializable
enum class RhythmKind { Daily, TimesPerWeek, Weekdays }

/** Ritmo de uma prática. `days` usa a numeração ISO: 1 = segunda … 7 = domingo. */
@Serializable
data class Rhythm(
    val kind: RhythmKind = RhythmKind.TimesPerWeek,
    val timesPerWeek: Int = 3,
    val days: Set<Int> = emptySet(),
) {
    /** Sessões esperadas numa semana completa. */
    val expectedPerWeek: Int
        get() = when (kind) {
            RhythmKind.Daily -> 7
            RhythmKind.TimesPerWeek -> timesPerWeek.coerceIn(1, 7)
            RhythmKind.Weekdays -> days.size.coerceIn(1, 7)
        }

    /** Se a prática tem um dia marcado nesta data (para ritmos semanais livres, qualquer dia serve). */
    fun isScheduledOn(date: LocalDate): Boolean = when (kind) {
        RhythmKind.Daily, RhythmKind.TimesPerWeek -> true
        RhythmKind.Weekdays -> date.dayOfWeek.value in days
    }

    companion object {
        fun weekdays(vararg days: DayOfWeek) = Rhythm(RhythmKind.Weekdays, days = days.map { it.value }.toSet())
    }
}

/** Prática: algo que se repete num ritmo e é cultivado com constância. */
@Serializable
data class Practice(
    val id: String,
    val title: String,
    val projectId: String? = null,
    val colorKey: String,
    val rhythm: Rhythm = Rhythm(),
    val startDate: LocalDate,
    val paused: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

@Serializable
enum class EntryKind { Task, Practice, Note }

/** Registro: a única fonte do que aconteceu. */
@Serializable
data class Entry(
    val id: String,
    val kind: EntryKind,
    val day: LocalDate,
    val at: Instant,
    val zone: String,
    val text: String = "",
    val projectId: String? = null,
    val taskId: String? = null,
    val practiceId: String? = null,
    val minutes: Int? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

/** Todo o conteúdo do usuário. É também o formato do backup. */
@Serializable
data class MerakiData(
    val schemaVersion: Int = SCHEMA_VERSION,
    val areas: List<Area> = emptyList(),
    val projects: List<Project> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val practices: List<Practice> = emptyList(),
    val entries: List<Entry> = emptyList(),
) {
    val liveAreas get() = areas.filter { it.deletedAt == null }.sortedBy { it.order }
    val liveProjects get() = projects.filter { it.deletedAt == null }
    val liveTasks get() = tasks.filter { it.deletedAt == null }
    val livePractices get() = practices.filter { it.deletedAt == null }
    val liveEntries get() = entries.filter { it.deletedAt == null }

    fun project(id: String?): Project? = id?.let { pid -> projects.firstOrNull { it.id == pid && it.deletedAt == null } }
    fun area(id: String?): Area? = id?.let { aid -> areas.firstOrNull { it.id == aid && it.deletedAt == null } }

    companion object {
        const val SCHEMA_VERSION = 1
    }
}
