package app.meraki.data

import app.meraki.core.model.Area
import app.meraki.core.model.Entry
import app.meraki.core.model.EntryKind
import app.meraki.core.model.LogicalDay
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Practice
import app.meraki.core.model.Project
import app.meraki.core.model.Task
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/**
 * Fonte única do estado do app. Cada mudança atualiza a memória na hora e é gravada em disco
 * em segundo plano, sempre a versão mais recente.
 */
class MerakiRepository(
    private val store: MerakiStore,
    scope: CoroutineScope,
    private val clock: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _data = MutableStateFlow(store.load())
    val data: StateFlow<MerakiData> = _data.asStateFlow()
    private val pending = Channel<MerakiData>(Channel.CONFLATED)

    init {
        scope.launch(io) { for (d in pending) store.save(d) }
    }

    fun today(): LocalDate = LogicalDay.of(clock(), zone())

    private fun edit(change: (MerakiData, Instant) -> MerakiData) {
        val now = clock()
        pending.trySend(_data.updateAndGet { change(it, now) })
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun <T> List<T>.replace(match: (T) -> Boolean, change: (T) -> T) = map { if (match(it)) change(it) else it }

    // Áreas

    fun saveArea(id: String?, name: String, colorKey: String) = edit { d, now ->
        if (id == null) {
            val order = (d.areas.maxOfOrNull { it.order } ?: -1) + 1
            d.copy(areas = d.areas + Area(newId(), name, colorKey, order, now, now))
        } else {
            d.copy(areas = d.areas.replace({ it.id == id }) { it.copy(name = name, colorKey = colorKey, updatedAt = now) })
        }
    }

    /** Os projetos da área ficam sem área; nada se perde. */
    fun deleteArea(id: String) = edit { d, now ->
        d.copy(
            areas = d.areas.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            projects = d.projects.replace({ it.areaId == id }) { it.copy(areaId = null, updatedAt = now) },
        )
    }

    // Projetos

    fun saveProject(project: Project?, build: (Project) -> Project): String {
        val id = project?.id ?: newId()
        edit { d, now ->
            if (project == null) {
                val base = Project(id = id, name = "", colorKey = "salvia", createdAt = now, updatedAt = now)
                d.copy(projects = d.projects + build(base))
            } else {
                d.copy(projects = d.projects.replace({ it.id == id }) { build(it).copy(updatedAt = now) })
            }
        }
        return id
    }

    /** Excluir um projeto leva junto suas atividades e práticas; os registros continuam no diário. */
    fun deleteProject(id: String) = edit { d, now ->
        d.copy(
            projects = d.projects.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            tasks = d.tasks.replace({ it.projectId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
            practices = d.practices.replace({ it.projectId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
        )
    }

    // Atividades

    fun saveTask(task: Task?, build: (Task) -> Task) = edit { d, now ->
        if (task == null) {
            d.copy(tasks = d.tasks + build(Task(id = newId(), title = "", createdAt = now, updatedAt = now)))
        } else {
            d.copy(tasks = d.tasks.replace({ it.id == task.id }) { build(it).copy(updatedAt = now) })
        }
    }

    fun deleteTask(id: String) = edit { d, now ->
        d.copy(tasks = d.tasks.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) })
    }

    /** Concluir gera um registro no diário; desfazer o remove. */
    fun toggleTask(id: String) = edit { d, now ->
        val task = d.tasks.first { it.id == id }
        if (task.isDone) {
            d.copy(
                tasks = d.tasks.replace({ it.id == id }) { it.copy(doneAt = null, doneDay = null, updatedAt = now) },
                entries = d.entries.replace({ it.taskId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
            )
        } else {
            val day = LogicalDay.of(now, zone())
            d.copy(
                tasks = d.tasks.replace({ it.id == id }) { it.copy(doneAt = now, doneDay = day, updatedAt = now) },
                entries = d.entries + Entry(
                    id = newId(), kind = EntryKind.Task, day = day, at = now, zone = zone().id,
                    text = task.title, projectId = task.projectId, taskId = id, createdAt = now, updatedAt = now,
                ),
            )
        }
    }

    // Práticas

    fun savePractice(practice: Practice?, build: (Practice) -> Practice) = edit { d, now ->
        if (practice == null) {
            val base = Practice(id = newId(), title = "", colorKey = "salvia", startDate = LogicalDay.of(now, zone()), createdAt = now, updatedAt = now)
            d.copy(practices = d.practices + build(base))
        } else {
            d.copy(practices = d.practices.replace({ it.id == practice.id }) { build(it).copy(updatedAt = now) })
        }
    }

    fun deletePractice(id: String) = edit { d, now ->
        d.copy(practices = d.practices.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) })
    }

    /** Marca ou desmarca uma sessão da prática no dia indicado. */
    fun togglePracticeOn(practiceId: String, day: LocalDate) = edit { d, now ->
        val existing = d.entries.lastOrNull { it.practiceId == practiceId && it.day == day && it.deletedAt == null }
        if (existing != null) {
            d.copy(entries = d.entries.replace({ it.id == existing.id }) { it.copy(deletedAt = now, updatedAt = now) })
        } else {
            val practice = d.practices.first { it.id == practiceId }
            val today = LogicalDay.of(now, zone())
            val at = if (day == today) now else day.atTime(LocalTime.NOON).atZone(zone()).toInstant()
            d.copy(
                entries = d.entries + Entry(
                    id = newId(), kind = EntryKind.Practice, day = day, at = at, zone = zone().id,
                    text = practice.title, projectId = practice.projectId, practiceId = practiceId, createdAt = now, updatedAt = now,
                ),
            )
        }
    }

    // Registros

    fun saveNote(entry: Entry?, day: LocalDate, text: String, projectId: String?, minutes: Int?) = edit { d, now ->
        if (entry == null) {
            val today = LogicalDay.of(now, zone())
            val at = if (day == today) now else day.atTime(LocalTime.NOON).atZone(zone()).toInstant()
            d.copy(
                entries = d.entries + Entry(
                    id = newId(), kind = EntryKind.Note, day = day, at = at, zone = zone().id,
                    text = text, projectId = projectId, minutes = minutes, createdAt = now, updatedAt = now,
                ),
            )
        } else {
            d.copy(entries = d.entries.replace({ it.id == entry.id }) { it.copy(text = text, projectId = projectId, minutes = minutes, day = day, updatedAt = now) })
        }
    }

    fun deleteEntry(id: String) = edit { d, now ->
        val entry = d.entries.first { it.id == id }
        d.copy(
            entries = d.entries.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            // Apagar o registro de uma atividade concluída a reabre, para não haver conclusão sem registro.
            tasks = d.tasks.replace({ it.id == entry.taskId }) { it.copy(doneAt = null, doneDay = null, updatedAt = now) },
        )
    }

    // Backup

    /** Substitui tudo pelo conteúdo restaurado, guardando antes uma cópia do estado atual. */
    fun replaceAll(data: MerakiData) {
        store.snapshot(_data.value, "antes-da-restauracao-${System.currentTimeMillis()}.json")
        _data.value = data
        pending.trySend(data)
    }
}
