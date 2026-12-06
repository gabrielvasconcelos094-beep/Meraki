package app.meraki.data

import app.meraki.core.model.Area
import app.meraki.core.model.Entry
import app.meraki.core.model.EntryKind
import app.meraki.core.model.LogicalDay
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Miss
import app.meraki.core.model.Settings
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

    fun saveArea(id: String?, name: String, colorKey: String, plant: String = "") = edit { d, now ->
        if (id == null) {
            val order = (d.areas.maxOfOrNull { it.order } ?: -1) + 1
            d.copy(areas = d.areas + Area(newId(), name, colorKey, order, plant = plant, plantedOn = LogicalDay.of(now, zone()), createdAt = now, updatedAt = now))
        } else {
            d.copy(areas = d.areas.replace({ it.id == id }) { it.copy(name = name, colorKey = colorKey, plant = plant, updatedAt = now) })
        }
    }

    /** Replanta a planta de uma área: começa de novo hoje; as faltas antigas deixam de pesar. */
    fun replant(areaId: String) = edit { d, now ->
        d.copy(areas = d.areas.replace({ it.id == areaId }) { it.copy(plantedOn = LogicalDay.of(now, zone()), updatedAt = now) })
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

    /** Concluir gera um registro no diário (e repõe a falta, se houver); desfazer o remove. Devolve o registro criado. */
    fun toggleTask(id: String): String? {
        val entryId = newId()
        var created: String? = null
        edit { d, now ->
            val task = d.tasks.first { it.id == id }
            if (task.isDone) {
                created = null
                d.copy(
                    tasks = d.tasks.replace({ it.id == id }) { it.copy(doneAt = null, doneDay = null, updatedAt = now) },
                    entries = d.entries.replace({ it.taskId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
                    misses = d.misses.replace({ it.taskId == id && it.resolvedOn != null && !it.dismissed }) { it.copy(resolvedOn = null, updatedAt = now) },
                )
            } else {
                created = entryId
                val day = LogicalDay.of(now, zone())
                d.copy(
                    tasks = d.tasks.replace({ it.id == id }) { it.copy(doneAt = now, doneDay = day, updatedAt = now) },
                    entries = d.entries + Entry(
                        id = entryId, kind = EntryKind.Task, day = day, at = now, zone = zone().id,
                        text = task.title, projectId = task.projectId, taskId = id, createdAt = now, updatedAt = now,
                    ),
                    misses = d.misses.replace({ it.taskId == id && it.isOpen }) { it.copy(resolvedOn = day, updatedAt = now) },
                )
            }
        }
        return created
    }

    /**
     * Marca uma atividade como não feita: ela vai para a reposição e continua no dia em que estava
     * planejada, com o ✗.
     */
    fun missTask(id: String, day: LocalDate) = edit { d, now ->
        if (d.misses.any { it.taskId == id && it.isOpen }) d
        else d.copy(misses = d.misses + Miss(id = newId(), day = day, taskId = id, createdAt = now, updatedAt = now))
    }

    /**
     * O toque na caixa de uma atividade: vazio → feito → não feito → vazio. Devolve o registro
     * criado quando passa a feito. Uma atividade de um dia que ainda não chegou não fica "não feita".
     */
    fun cycleTask(id: String, today: LocalDate): String? {
        val d0 = _data.value
        val task = d0.task(id) ?: return null
        val open = d0.misses.any { it.taskId == id && it.isOpen }
        val day = task.plannedDate ?: task.doneDay ?: today
        return when {
            task.isDone && day.isAfter(today) -> toggleTask(id)
            task.isDone -> {
                edit { dd, now ->
                    val reopened = dd.misses.any { it.taskId == id && it.resolvedOn != null && it.deletedAt == null && !it.dismissed }
                    val undone = dd.copy(
                        tasks = dd.tasks.replace({ it.id == id }) { it.copy(doneAt = null, doneDay = null, updatedAt = now) },
                        entries = dd.entries.replace({ it.taskId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
                        misses = dd.misses.replace({ it.taskId == id && it.resolvedOn != null && it.deletedAt == null && !it.dismissed }) { it.copy(resolvedOn = null, updatedAt = now) },
                    )
                    if (reopened) undone
                    else undone.copy(misses = undone.misses + Miss(id = newId(), day = day, taskId = id, createdAt = now, updatedAt = now))
                }
                null
            }
            open -> {
                edit { dd, now -> dd.copy(misses = dd.misses.replace({ it.taskId == id && it.isOpen }) { it.copy(deletedAt = now, updatedAt = now) }) }
                null
            }
            else -> toggleTask(id)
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
        d.copy(
            practices = d.practices.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            misses = d.misses.replace({ it.practiceId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
        )
    }

    /**
     * Marca ou desmarca uma sessão da prática no dia indicado. Devolve o registro criado, se houver.
     * Não se marca sessão num dia que ainda não chegou.
     */
    fun togglePracticeOn(practiceId: String, day: LocalDate): String? {
        val entryId = newId()
        var created: String? = null
        edit { d, now ->
            val existing = d.entries.filter { it.practiceId == practiceId && it.countsOn == day && it.deletedAt == null }
            when {
                existing.isNotEmpty() -> {
                    created = null
                    removeSessions(d, existing, now)
                }
                day.isAfter(LogicalDay.of(now, zone())) -> d
                else -> {
                    created = entryId
                    d.copy(
                        entries = d.entries + sessionEntry(d, entryId, practiceId, day, now, null),
                        misses = d.misses.replace({ it.practiceId == practiceId && it.day == day && it.isOpen }) { it.copy(deletedAt = now, updatedAt = now) },
                    )
                }
            }
        }
        return created
    }

    /**
     * Apaga sessões. Uma sessão de reposição apagada devolve a falta à reposição (senão a falta
     * ficaria "reposta" sem nada feito).
     */
    private fun removeSessions(d: MerakiData, sessions: List<Entry>, now: Instant): MerakiData {
        val ids = sessions.map { it.id }.toSet()
        val reopened = sessions.filter { it.makeUpFor != null && it.practiceId != null }.map { it.practiceId to it.makeUpFor }.toSet()
        return d.copy(
            entries = d.entries.replace({ it.id in ids }) { it.copy(deletedAt = now, updatedAt = now) },
            misses = d.misses.replace({ (it.practiceId to it.day) in reopened && it.resolvedOn != null && it.deletedAt == null }) { it.copy(resolvedOn = null, updatedAt = now) },
        )
    }

    /**
     * Ciclo de um dia na grade da semana: vazio → feito → não feito (vai para a reposição) → vazio.
     * Devolve o registro criado quando o dia passa a feito.
     */
    fun cyclePracticeDay(practiceId: String, day: LocalDate): String? {
        val d0 = _data.value
        val sessions = d0.liveEntries.filter { it.practiceId == practiceId && it.countsOn == day }
        val missed = d0.misses.any { it.practiceId == practiceId && it.day == day && it.isOpen }
        return when {
            sessions.isNotEmpty() -> {
                // feito → não feito. Se era uma reposição, a falta original volta a ficar aberta.
                edit { d, now ->
                    val cleared = removeSessions(d, d.entries.filter { e -> sessions.any { it.id == e.id } }, now)
                    if (cleared.misses.any { it.practiceId == practiceId && it.day == day && it.isOpen }) cleared
                    else cleared.copy(misses = cleared.misses + Miss(id = newId(), day = day, practiceId = practiceId, createdAt = now, updatedAt = now))
                }
                null
            }
            missed -> {
                edit { d, now -> d.copy(misses = d.misses.replace({ it.practiceId == practiceId && it.day == day && it.isOpen }) { it.copy(deletedAt = now, updatedAt = now) }) }
                null
            }
            else -> togglePracticeOn(practiceId, day)
        }
    }

    private fun sessionEntry(d: MerakiData, id: String, practiceId: String, day: LocalDate, now: Instant, makeUpFor: LocalDate?): Entry {
        val practice = d.practices.first { it.id == practiceId }
        val today = LogicalDay.of(now, zone())
        val at = if (day == today) now else day.atTime(LocalTime.NOON).atZone(zone()).toInstant()
        return Entry(
            id = id, kind = EntryKind.Practice, day = day, at = at, zone = zone().id, text = practice.title,
            projectId = practice.projectId, practiceId = practiceId, makeUpFor = makeUpFor, createdAt = now, updatedAt = now,
        )
    }

    // Reposição

    /** Repõe uma falta hoje. Devolve o registro criado. */
    fun resolveMiss(missId: String): String? {
        val miss = _data.value.misses.firstOrNull { it.id == missId && it.isOpen } ?: return null
        if (miss.taskId != null) {
            val task = _data.value.task(miss.taskId) ?: return null
            return if (task.isDone) null else toggleTask(task.id)
        }
        val entryId = newId()
        edit { d, now ->
            val today = LogicalDay.of(now, zone())
            d.copy(
                entries = d.entries + sessionEntry(d, entryId, miss.practiceId!!, today, now, miss.day),
                misses = d.misses.replace({ it.id == missId }) { it.copy(resolvedOn = today, updatedAt = now) },
            )
        }
        return entryId
    }

    fun rescheduleMiss(missId: String, day: LocalDate) = edit { d, now ->
        d.copy(misses = d.misses.replace({ it.id == missId }) { it.copy(makeUpOn = day, updatedAt = now) })
    }

    fun dismissMiss(missId: String) = edit { d, now ->
        d.copy(misses = d.misses.replace({ it.id == missId }) { it.copy(dismissed = true, updatedAt = now) })
    }

    // Preferências

    fun updateSettings(change: (Settings) -> Settings) = edit { d, _ -> d.copy(settings = change(d.settings)) }

    // Foco

    /** Registra um período de foco: numa prática vira (ou soma a) a sessão de hoje; senão, um registro. */
    fun logFocus(practiceId: String?, projectId: String?, minutes: Int, label: String) = edit { d, now ->
        val today = LogicalDay.of(now, zone())
        val existing = practiceId?.let { pid -> d.entries.lastOrNull { it.practiceId == pid && it.countsOn == today && it.deletedAt == null } }
        when {
            existing != null -> d.copy(entries = d.entries.replace({ it.id == existing.id }) { it.copy(minutes = (it.minutes ?: 0) + minutes, updatedAt = now) })
            practiceId != null -> d.copy(
                entries = d.entries + sessionEntry(d, newId(), practiceId, today, now, null).copy(minutes = minutes),
                misses = d.misses.replace({ it.practiceId == practiceId && it.day == today && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
            )
            else -> d.copy(
                entries = d.entries + Entry(
                    id = newId(), kind = EntryKind.Note, day = today, at = now, zone = zone().id, text = label,
                    projectId = projectId, minutes = minutes, createdAt = now, updatedAt = now,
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

    /** O que foi feito: a descrição do registro, no diário. */
    fun describeEntry(id: String, note: String, minutes: Int?) = edit { d, now ->
        d.copy(entries = d.entries.replace({ it.id == id }) { it.copy(note = note, minutes = minutes ?: it.minutes, updatedAt = now) })
    }

    fun deleteEntry(id: String) = edit { d, now ->
        val entry = d.entries.first { it.id == id }
        val base = if (entry.practiceId != null) removeSessions(d, listOf(entry), now)
        else d.copy(entries = d.entries.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) })
        if (entry.taskId == null) base
        else base.copy(
            // Apagar o registro de uma atividade concluída a reabre, para não haver conclusão sem registro.
            tasks = base.tasks.replace({ it.id == entry.taskId }) { it.copy(doneAt = null, doneDay = null, updatedAt = now) },
            misses = base.misses.replace({ it.taskId == entry.taskId && it.resolvedOn != null && it.deletedAt == null && !it.dismissed }) { it.copy(resolvedOn = null, updatedAt = now) },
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
