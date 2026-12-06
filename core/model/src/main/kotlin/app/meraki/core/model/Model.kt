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
    /** Espécie da planta da área (chave de [Species]); vazia = escolhida pelo id. */
    val plant: String = "",
    /** Quando a planta atual foi plantada (muda ao replantar uma planta morta). */
    val plantedOn: LocalDate? = null,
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
    /** Abreviação para o widget e o quadro semanal (ex.: "FEA", "1B ADM"). */
    val abbr: String = "",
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
    /** Horário opcional, em minutos desde a meia-noite, e duração em minutos. */
    val startMinute: Int? = null,
    val durationMinutes: Int = 60,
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

/** Horário fixo de uma prática num dia da semana (1 = segunda … 7 = domingo). */
@Serializable
data class Slot(val day: Int, val start: Int, val minutes: Int = 60) {
    val end: Int get() = start + minutes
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
    /** Área direta, para práticas sem projeto. */
    val areaId: String? = null,
    val abbr: String = "",
    /** Horários na semana (opcional). */
    val slots: List<Slot> = emptyList(),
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
    /** O que foi feito, nas palavras do usuário. */
    val note: String = "",
    /** Sessão feita como reposição de uma falta neste dia (conta na semana da falta). */
    val makeUpFor: LocalDate? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
) {
    /** Dia em que a sessão conta: o da falta, se for reposição. */
    val countsOn: LocalDate get() = makeUpFor ?: day
}

/**
 * Falta: uma prática ou atividade marcada como não realizada num dia. Fica na reposição até ser
 * reposta ([resolvedOn]) ou descartada ([dismissed]).
 */
@Serializable
data class Miss(
    val id: String,
    val day: LocalDate,
    val practiceId: String? = null,
    val taskId: String? = null,
    /** Dia escolhido para repor; sem escolha, o próximo dia de reposição. */
    val makeUpOn: LocalDate? = null,
    val resolvedOn: LocalDate? = null,
    val dismissed: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
) {
    val isOpen: Boolean get() = resolvedOn == null && !dismissed && deletedAt == null
}

/** Preferências do usuário (vão junto no backup). */
@Serializable
data class Settings(
    /** Dias da semana reservados para reposição (1 = segunda … 7 = domingo). */
    val makeUpDays: Set<Int> = setOf(6),
    /** Ao concluir algo, perguntar o que foi feito. */
    val askOnDone: Boolean = true,
    /** Fantasma, vergonha e outras provocações. */
    val teasing: Boolean = true,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val silenceOnFocus: Boolean = true,
    /** Mortes já anunciadas ("áreaId@dataDoPlantio"), para a vergonha aparecer uma vez só. */
    val shamed: Set<String> = emptySet(),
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
    val misses: List<Miss> = emptyList(),
    val settings: Settings = Settings(),
) {
    val liveAreas get() = areas.filter { it.deletedAt == null }.sortedBy { it.order }
    val liveProjects get() = projects.filter { it.deletedAt == null }
    val liveTasks get() = tasks.filter { it.deletedAt == null }
    val livePractices get() = practices.filter { it.deletedAt == null }
    val liveEntries get() = entries.filter { it.deletedAt == null }
    val openMisses get() = misses.filter { it.isOpen }

    fun project(id: String?): Project? = id?.let { pid -> projects.firstOrNull { it.id == pid && it.deletedAt == null } }
    fun area(id: String?): Area? = id?.let { aid -> areas.firstOrNull { it.id == aid && it.deletedAt == null } }
    fun practice(id: String?): Practice? = id?.let { pid -> practices.firstOrNull { it.id == pid && it.deletedAt == null } }
    fun task(id: String?): Task? = id?.let { tid -> tasks.firstOrNull { it.id == tid && it.deletedAt == null } }

    fun areaIdOf(practice: Practice): String? = practice.areaId?.takeIf { area(it) != null } ?: project(practice.projectId)?.areaId?.takeIf { area(it) != null }
    fun areaIdOf(task: Task): String? = project(task.projectId)?.areaId?.takeIf { area(it) != null }

    companion object {
        const val SCHEMA_VERSION = 2
    }
}
