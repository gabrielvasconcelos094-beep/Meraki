package app.meraki.data

import app.meraki.core.model.toggled
import app.meraki.core.model.Area
import app.meraki.core.model.Entry
import app.meraki.core.model.Schedules
import app.meraki.core.model.EntryKind
import app.meraki.core.model.LogicalDay
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Miss
import app.meraki.core.model.Settings
import app.meraki.core.model.Practice
import app.meraki.core.model.Project
import app.meraki.core.model.Task
import app.meraki.core.model.Goal
import app.meraki.core.model.Mark
import app.meraki.core.model.Records
import app.meraki.core.model.Section
import app.meraki.core.model.Skip
import app.meraki.core.model.Tag
import app.meraki.core.model.DayClose
import app.meraki.core.model.MakeUp
import app.meraki.core.model.Respites
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/** O que foi excluído, para o aviso de "Desfazer". */
enum class Deleted { Area, Project, Section, Goal, Task, Practice, Entry, Tag }

/** Uma exclusão que ainda pode ser desfeita: o conteúdo de antes e o de depois. */
class Undo(val what: Deleted, val before: MerakiData, val after: MerakiData)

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

    /** A última versão que chegou ao disco. */
    private val saved = MutableStateFlow(_data.value)

    private val _saveFailed = MutableStateFlow(false)
    /** Verdadeiro enquanto as mudanças não conseguem ser gravadas (aparelho sem espaço, por exemplo). */
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private val _notice = MutableStateFlow(store.notice())
    /** O arquivo de dados estava ilegível ao abrir: o que foi feito, até a pessoa ler. */
    val loadNotice: StateFlow<LoadNotice?> = _notice.asStateFlow()

    fun dismissLoadNotice() { store.dismissNotice(); _notice.value = null }

    init {
        scope.launch(io) { for (d in pending) persist(d) }
    }

    /** Grava, e insiste enquanto falhar, sempre com a versão mais nova: um erro nunca encerra a gravação. */
    private suspend fun persist(first: MerakiData) {
        var current = first
        var wait = 1_000L
        while (true) {
            val ok = try { store.save(current); true } catch (e: Exception) { false }
            _saveFailed.value = !ok
            if (ok) { saved.value = current; return }
            delay(wait)
            wait = (wait * 2).coerceAtMost(30_000)
            pending.tryReceive().getOrNull()?.let { current = it }
        }
    }

    /** Espera (até [millis]) a versão atual chegar ao disco: para quem mexe nos dados com o app fechado. */
    suspend fun awaitSaved(millis: Long = 5_000) { withTimeoutOrNull(millis) { saved.first { it === _data.value } } }

    // Cópias automáticas no aparelho (D-061)

    fun localCopies(): List<LocalCopy> = store.localCopies()
    fun readCopy(copy: LocalCopy): MerakiData? = store.readCopy(copy)

    // Desfazer a última exclusão (D-062)

    private val _undo = MutableStateFlow<Undo?>(null)
    /** A última exclusão, enquanto nada mais mudou depois dela. */
    val undo: StateFlow<Undo?> = _undo.asStateFlow()

    /** Uma exclusão, com o conteúdo de antes. */
    private fun deleting(what: Deleted, change: (MerakiData, Instant) -> MerakiData) {
        var before = _data.value
        edit { d, now -> before = d; change(d, now) }
        _undo.value = Undo(what, before, _data.value)
    }

    /** Volta ao que era antes da exclusão; falso se algo mudou desde então. */
    fun undoDelete(): Boolean {
        val u = _undo.value ?: return false
        _undo.value = null
        if (!_data.compareAndSet(u.after, u.before)) return false
        pending.trySend(u.before)
        return true
    }

    fun forgetUndo(u: Undo) { _undo.compareAndSet(u, null) }

    fun today(): LocalDate = dayOf(clock())

    /** Dia (lógico) de um instante, com a hora de virada escolhida nas preferências. */
    private fun dayOf(instant: Instant): LocalDate = LogicalDay.of(instant, zone(), LogicalDay.startAt(_data.value.settings.dayStartHour))

    /** Quando começa o próximo dia: para a tela e o widget virarem sozinhos. */
    fun nextDayStart(): Instant = LogicalDay.nextStart(clock(), zone(), LogicalDay.startAt(_data.value.settings.dayStartHour))

    private fun edit(change: (MerakiData, Instant) -> MerakiData) {
        val now = clock()
        val before = _data.value
        val after = _data.updateAndGet { change(it, now) }
        if (after !== before) { pending.trySend(after); _undo.value = null }
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun <T> List<T>.replace(match: (T) -> Boolean, change: (T) -> T) = map { if (match(it)) change(it) else it }

    // Áreas

    fun saveArea(id: String?, name: String, colorKey: String, plant: String = "") = edit { d, now ->
        if (id == null) {
            val order = (d.areas.maxOfOrNull { it.order } ?: -1) + 1
            d.copy(areas = d.areas + Area(newId(), name, colorKey, order, plant = plant, plantedOn = dayOf(now), createdAt = now, updatedAt = now))
        } else {
            d.copy(areas = d.areas.replace({ it.id == id }) { it.copy(name = name, colorKey = colorKey, plant = plant, updatedAt = now) })
        }
    }

    /** Replanta a planta de uma área: começa de novo hoje; as faltas antigas deixam de pesar. */
    fun replant(areaId: String) = edit { d, now ->
        d.copy(areas = d.areas.replace({ it.id == areaId }) { it.copy(plantedOn = dayOf(now), updatedAt = now) })
    }

    /** Os projetos da área ficam sem área; nada se perde. */
    fun deleteArea(id: String) = deleting(Deleted.Area) { d, now ->
        d.copy(
            areas = d.areas.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            projects = d.projects.replace({ it.areaId == id }) { it.copy(areaId = null, updatedAt = now) },
        )
    }

    // Projetos

    fun saveProject(project: Project?, build: (Project) -> Project): String {
        val id = project?.id ?: newId()
        edit { d, now ->
            // D-048: pausar, concluir ou arquivar abre um período; reativar o fecha. O passado do projeto não muda.
            val today = dayOf(now)
            val track = { p: Project -> p.copy(dormantSpans = p.dormantSpans.toggled(p.isDormant, today)) }
            if (project == null) {
                val base = Project(id = id, name = "", colorKey = "salvia", createdAt = now, updatedAt = now)
                d.copy(projects = d.projects + track(build(base)))
            } else {
                d.copy(projects = d.projects.replace({ it.id == id }) { track(build(it)).copy(updatedAt = now) })
            }
        }
        return id
    }

    /** Excluir um projeto leva junto suas atividades e práticas; os registros continuam no diário. */
    fun deleteProject(id: String) = deleting(Deleted.Project) { d, now ->
        val taskIds = d.tasks.filter { it.projectId == id && it.deletedAt == null }.map { it.id }.toSet()
        val practiceIds = d.practices.filter { it.projectId == id && it.deletedAt == null }.map { it.id }.toSet()
        d.copy(
            projects = d.projects.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            tasks = d.tasks.replace({ it.id in taskIds }) { it.copy(deletedAt = now, updatedAt = now) },
            practices = d.practices.replace({ it.id in practiceIds }) { it.copy(deletedAt = now, updatedAt = now) },
            misses = d.misses.replace({ it.isOpen && (it.taskId in taskIds || it.practiceId in practiceIds) }) { it.copy(deletedAt = now, updatedAt = now) },
        )
    }

    /** Cria ou altera uma meta do projeto (sem id, é nova). */
    fun saveGoal(projectId: String, goal: Goal) = edit { d, now ->
        d.copy(projects = d.projects.replace({ it.id == projectId }) { p ->
            val g = if (goal.id.isBlank()) goal.copy(id = newId()) else goal
            val goals = if (p.goals.any { it.id == g.id }) p.goals.map { if (it.id == g.id) g else it } else p.goals + g
            p.copy(goals = goals, updatedAt = now)
        })
    }

    /** Atualiza o andamento de uma meta (quanto já foi; alcançada; encerrada). */
    fun updateGoal(projectId: String, goalId: String, change: (Goal) -> Goal) = edit { d, now ->
        d.copy(projects = d.projects.replace({ it.id == projectId }) { p ->
            p.copy(goals = p.goals.map { if (it.id == goalId) change(it) else it }, updatedAt = now)
        })
    }

    fun deleteGoal(projectId: String, goalId: String) = deleting(Deleted.Goal) { d, now ->
        d.copy(projects = d.projects.replace({ it.id == projectId }) { p -> p.copy(goals = p.goals.filter { it.id != goalId }, updatedAt = now) })
    }

    /** Repete uma meta da semana ou do mês no período atual, com o andamento zerado. */
    fun repeatGoal(projectId: String, goalId: String, today: LocalDate) = edit { d, now ->
        d.copy(projects = d.projects.replace({ it.id == projectId }) { p ->
            val g = p.goals.firstOrNull { it.id == goalId } ?: return@replace p
            val (start, end) = Goal.range(g.period, today, d.settings.weekStartsOn)
            p.copy(goals = p.goals + g.copy(id = newId(), current = 0, achievedOn = null, closedOn = null, start = start ?: today, end = end), updatedAt = now)
        })
    }

    // Atividades

    fun saveTask(task: Task?, build: (Task) -> Task) = edit { d, now ->
        if (task == null) {
            d.copy(tasks = d.tasks + inOwnSection(d, build(Task(id = newId(), title = "", createdAt = now, updatedAt = now))))
        } else {
            d.copy(tasks = d.tasks.replace({ it.id == task.id }) { inOwnSection(d, build(it)).copy(updatedAt = now) })
        }
    }

    /** Uma seção é de um projeto só: quem muda de projeto sai dela. */
    private fun inOwnSection(d: MerakiData, t: Task): Task =
        if (t.sectionId == null || d.project(t.projectId)?.sections?.any { it.id == t.sectionId } == true) t else t.copy(sectionId = null)

    // Seções (D-064)

    private fun editSections(projectId: String, change: (List<Section>) -> List<Section>) = edit { d, now ->
        d.copy(projects = d.projects.replace({ it.id == projectId }) { it.copy(sections = change(it.sections), updatedAt = now) })
    }

    /** Cria (sem id, no fim da lista) ou altera uma seção. */
    fun saveSection(projectId: String, id: String?, name: String, completedOn: LocalDate? = null) = editSections(projectId) { list ->
        if (id == null) list + Section(newId(), name) else list.replace({ it.id == id }) { it.copy(name = name, completedOn = completedOn) }
    }

    fun moveSection(projectId: String, id: String, by: Int) = editSections(projectId) { list ->
        val i = list.indexOfFirst { it.id == id }
        val to = i + by
        if (i < 0 || to !in list.indices) list else list.toMutableList().apply { add(to, removeAt(i)) }
    }

    /** A seção sai; as atividades dela continuam no projeto. */
    fun deleteSection(projectId: String, id: String) = deleting(Deleted.Section) { d, now ->
        d.copy(
            projects = d.projects.replace({ it.id == projectId }) { p -> p.copy(sections = p.sections.filter { it.id != id }, updatedAt = now) },
            tasks = d.tasks.replace({ it.sectionId == id }) { it.copy(sectionId = null, updatedAt = now) },
        )
    }

    /** A atividade sai, com suas faltas abertas e dias neutros (senão ficariam órfãos na reposição). */
    fun deleteTask(id: String) = deleting(Deleted.Task) { d, now ->
        d.copy(
            tasks = d.tasks.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            misses = d.misses.replace({ it.taskId == id && it.isOpen }) { it.copy(deletedAt = now, updatedAt = now) },
            skips = d.skips.replace({ it.taskId == id && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
        )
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
                val day = dayOf(now)
                d.copy(
                    tasks = d.tasks.replace({ it.id == id }) { it.copy(doneAt = now, doneDay = day, updatedAt = now) },
                    entries = d.entries + Entry(
                        id = entryId, kind = EntryKind.Task, day = day, at = now, zone = zone().id,
                        text = task.title, projectId = task.projectId, taskId = id, createdAt = now, updatedAt = now,
                        plannedStart = task.startMinute, plannedMinutes = task.durationMinutes,
                    ),
                    misses = d.misses.replace({ it.taskId == id && it.isOpen }) { it.copy(resolvedOn = day, updatedAt = now) },
                )
            }
        }
        return created
    }

    // Práticas

    fun savePractice(practice: Practice?, build: (Practice) -> Practice) = edit { d, now ->
        if (practice == null) {
            val base = Practice(id = newId(), title = "", colorKey = "salvia", startDate = dayOf(now), createdAt = now, updatedAt = now)
            val made = build(base).let { it.copy(pausedSpans = it.pausedSpans.toggled(it.paused, dayOf(now))) }
            d.copy(practices = d.practices + made, scheduleHistory = Schedules.record(d.scheduleHistory, made, dayOf(now), ::newId, now))
        } else {
            val saved = build(practice).let { it.copy(pausedSpans = it.pausedSpans.toggled(it.paused, dayOf(now))) }.copy(updatedAt = now)
            d.copy(
                practices = d.practices.replace({ it.id == practice.id }) { saved },
                scheduleHistory = Schedules.record(d.scheduleHistory, saved, Schedules.effectiveFrom(d, saved.id, dayOf(now)), ::newId, now),
            )
        }
    }

    fun deletePractice(id: String) = deleting(Deleted.Practice) { d, now ->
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
                    if (day.isBefore(d.weekStart(dayOf(now)))) d else removeSessions(d, existing, now)
                }
                day.isAfter(dayOf(now)) || day.isBefore(d.weekStart(dayOf(now))) -> d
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

    // Registro em três estados

    /** O que acompanha o estado: descrição, minutos (feito) e marcadores (não feito). */
    data class Detail(val note: String = "", val minutes: Int? = null, val tagIds: List<String> = emptyList())

    /**
     * Registra o estado de uma prática num dia: feito (cria a sessão), não feito (falta, vai para a
     * reposição), neutro (nem feito nem falta) ou nulo (limpa). Trocar de estado desfaz o anterior;
     * repetir o mesmo estado só atualiza os detalhes, sem duplicar. Devolve o registro da sessão.
     * Não se marca feito nem não feito num dia que ainda não chegou.
     */
    fun markPractice(practiceId: String, day: LocalDate, mark: Mark?, detail: Detail = Detail()): String? {
        var result: String? = null
        val newId = newId()
        edit { d, now ->
            val today = dayOf(now)
            if (d.practice(practiceId) == null || (day.isAfter(today) && (mark == Mark.Done || mark == Mark.Missed))) return@edit d
            // Semana encerrada não se remarca (D-032): o que passou fica como ficou.
            if (day.isBefore(d.weekStart(today))) return@edit d
            val current = Records.practice(d, practiceId, day)
            val sessions = d.entries.filter { it.practiceId == practiceId && it.countsOn == day && it.deletedAt == null }
            if (current == mark && mark != null) {
                return@edit when (mark) {
                    Mark.Done -> {
                        result = sessions.first().id
                        d.copy(entries = d.entries.replace({ it.id == sessions.first().id }) { it.copy(note = detail.note, minutes = detail.minutes ?: it.minutes, updatedAt = now) })
                    }
                    Mark.Missed -> d.copy(misses = d.misses.replace({ it.practiceId == practiceId && it.day == day && it.isOpen }) { it.copy(note = detail.note, tagIds = detail.tagIds, updatedAt = now) })
                    Mark.Neutral -> d.copy(skips = d.skips.replace({ it.practiceId == practiceId && it.day == day && it.deletedAt == null }) { it.copy(note = detail.note, updatedAt = now) })
                }
            }
            // Limpa o que havia no dia (sessão, falta aberta ou descartada, dia neutro).
            var c = if (sessions.isNotEmpty()) removeSessions(d, sessions, now) else d
            c = c.copy(
                misses = c.misses.replace({ it.practiceId == practiceId && it.day == day && it.deletedAt == null && it.resolvedOn == null && mark != Mark.Missed }) { it.copy(deletedAt = now, updatedAt = now) },
                skips = c.skips.replace({ it.practiceId == practiceId && it.day == day && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
            )
            when (mark) {
                null -> c
                Mark.Done -> {
                    result = newId
                    c.copy(entries = c.entries + sessionEntry(c, newId, practiceId, day, now, null).copy(note = detail.note, minutes = detail.minutes))
                }
                Mark.Missed -> {
                    val existing = c.misses.firstOrNull { it.practiceId == practiceId && it.day == day && it.deletedAt == null && it.resolvedOn == null && it.expiredOn == null }
                    if (existing != null) c.copy(misses = c.misses.replace({ it.id == existing.id }) { it.copy(dismissed = false, note = detail.note, tagIds = detail.tagIds, auto = false, updatedAt = now) })
                    else c.copy(misses = c.misses + Miss(id = newId(), day = day, practiceId = practiceId, note = detail.note, tagIds = detail.tagIds, createdAt = now, updatedAt = now))
                }
                Mark.Neutral -> c.copy(skips = c.skips + Skip(id = newId(), day = day, practiceId = practiceId, note = detail.note, createdAt = now, updatedAt = now))
            }
        }
        return result
    }

    /**
     * Registra o estado de uma atividade no seu dia ([day]: o planejado, ou hoje). Feita num dia que
     * já passou conta naquele dia (corrige um dia que ficou vermelho); feita hoje repõe as faltas
     * abertas. Devolve o registro criado.
     */
    fun markTask(taskId: String, markedDay: LocalDate, mark: Mark?, detail: Detail = Detail()): String? {
        var result: String? = null
        val newId = newId()
        edit { d, now ->
            val task = d.task(taskId) ?: return@edit d
            val today = dayOf(now)
            // Semana encerrada não se remarca (D-032); uma atividade atrasada ainda pode ser feita, hoje.
            val frozen = markedDay.isBefore(d.weekStart(today))
            if (frozen && (mark != Mark.Done || task.isDone)) return@edit d
            val day = if (frozen) today else markedDay
            if (mark == Mark.Missed && day.isAfter(today)) return@edit d
            val current = Records.task(d, task, day)
            if (current == mark && mark != null) {
                return@edit when (mark) {
                    Mark.Done -> {
                        result = d.entries.lastOrNull { it.taskId == taskId && it.deletedAt == null }?.id
                        d.copy(entries = d.entries.replace({ it.taskId == taskId && it.deletedAt == null }) { it.copy(note = detail.note, minutes = detail.minutes ?: it.minutes, updatedAt = now) })
                    }
                    Mark.Missed -> d.copy(misses = d.misses.replace({ it.taskId == taskId && it.isOpen }) { it.copy(note = detail.note, tagIds = detail.tagIds, updatedAt = now) })
                    Mark.Neutral -> d.copy(skips = d.skips.replace({ it.taskId == taskId && it.day == day && it.deletedAt == null }) { it.copy(note = detail.note, updatedAt = now) })
                }
            }
            // Desfaz o que havia: conclusão (e as reposições que ela fez), faltas e dia neutro.
            var c = d
            if (task.isDone) {
                c = c.copy(
                    tasks = c.tasks.replace({ it.id == taskId }) { it.copy(doneAt = null, doneDay = null, updatedAt = now) },
                    entries = c.entries.replace({ it.taskId == taskId && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
                    misses = c.misses.replace({ it.taskId == taskId && it.resolvedOn != null && it.deletedAt == null && !it.dismissed }) { it.copy(resolvedOn = null, updatedAt = now) },
                )
            }
            if (mark != Mark.Missed) {
                // A falta do próprio dia some; as de dias anteriores, num estado neutro ou limpo,
                // ficam no histórico como descartadas (sem pesar na planta).
                c = c.copy(misses = c.misses.replace({ it.taskId == taskId && it.deletedAt == null && it.resolvedOn == null && it.expiredOn == null }) { m ->
                    when {
                        m.day == day -> m.copy(deletedAt = now, updatedAt = now)
                        mark == Mark.Done -> m
                        else -> m.copy(dismissed = true, updatedAt = now)
                    }
                })
            }
            c = c.copy(skips = c.skips.replace({ it.taskId == taskId && it.day == day && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) })
            when (mark) {
                null -> c
                Mark.Done -> {
                    result = newId
                    val doneDay = if (day.isBefore(today)) day else today
                    val at = if (doneDay == today) now else doneDay.atTime(LocalTime.NOON).atZone(zone()).toInstant()
                    c.copy(
                        tasks = c.tasks.replace({ it.id == taskId }) { it.copy(doneAt = at, doneDay = doneDay, updatedAt = now) },
                        entries = c.entries + Entry(
                            id = newId, kind = EntryKind.Task, day = doneDay, at = at, zone = zone().id, text = task.title,
                            projectId = task.projectId, taskId = taskId, note = detail.note, minutes = detail.minutes, createdAt = now, updatedAt = now,
                            plannedStart = task.startMinute, plannedMinutes = task.durationMinutes,
                        ),
                        // Faltas de dias anteriores: feita agora, ficam repostas.
                        misses = c.misses.replace({ it.taskId == taskId && it.isOpen }) { it.copy(resolvedOn = doneDay, updatedAt = now) },
                    )
                }
                Mark.Missed -> {
                    val existing = c.misses.firstOrNull { it.taskId == taskId && it.deletedAt == null && it.resolvedOn == null && it.expiredOn == null }
                    if (existing != null) c.copy(misses = c.misses.replace({ it.id == existing.id }) {
                        // faltas antigas, de antes da foto do horário, ganham a foto agora
                        val snap = if (it.plannedMinutes == null) it.copy(plannedStart = task.startMinute, plannedMinutes = task.durationMinutes) else it
                        snap.copy(dismissed = false, note = detail.note, tagIds = detail.tagIds, auto = false, updatedAt = now)
                    })
                    else c.copy(misses = c.misses + Miss(
                        id = newId(), day = day, taskId = taskId, note = detail.note, tagIds = detail.tagIds, createdAt = now, updatedAt = now,
                        plannedStart = task.startMinute, plannedMinutes = task.durationMinutes,
                    ))
                }
                Mark.Neutral -> c.copy(skips = c.skips + Skip(id = newId(), day = day, taskId = taskId, note = detail.note, createdAt = now, updatedAt = now))
            }
        }
        return result
    }

    // Marcadores de obstáculo

    /** Cria um marcador (ou devolve o que já tem o mesmo nome, sem diferenciar maiúsculas). */
    fun createTag(name: String): String? {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(40)
        if (clean.isBlank()) return null
        _data.value.liveTags.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return it.id }
        val id = newId()
        edit { d, now -> d.copy(tags = d.tags + Tag(id, clean, now, now)) }
        return id
    }

    fun renameTag(id: String, name: String) = edit { d, now ->
        val clean = name.trim().take(40)
        if (clean.isBlank()) d else d.copy(tags = d.tags.replace({ it.id == id }) { it.copy(name = clean, updatedAt = now) })
    }

    /** Apaga o marcador; as faltas antigas continuam com a descrição, só perdem a etiqueta. */
    fun deleteTag(id: String) = deleting(Deleted.Tag) { d, now ->
        d.copy(
            tags = d.tags.replace({ it.id == id }) { it.copy(deletedAt = now, updatedAt = now) },
            misses = d.misses.replace({ id in it.tagIds }) { it.copy(tagIds = it.tagIds - id, updatedAt = now) },
        )
    }

    // Encerramento do dia

    /**
     * Encerra os dias que já terminaram: o que estava previsto e ficou sem marcação vira falta
     * ([DayClose]). Idempotente: guarda até onde já encerrou e não duplica nem sobrescreve o que o
     * usuário marcou. Na primeira vez (dados de versões anteriores), só começa a contar a partir de
     * hoje, para não cobrar o passado de uma vez. Depois, as reposições cuja semana acabou são
     * encerradas como não repostas (D-031): não passam para a semana seguinte, nunca reabrem.
     * Roda ao abrir o app e na virada do dia, então a semana se encerra mesmo com o app fechado.
     * Devolve quantas faltas criou.
     */
    fun closeDays(): Int {
        var created = 0
        edit { d, now ->
            val yesterday = dayOf(now).minusDays(1)
            val from = d.closedThrough?.plusDays(1)
            val closed = when {
                from == null -> d.copy(closedThrough = yesterday)
                from.isAfter(yesterday) -> d
                else -> {
                    val pending = DayClose.pending(d, from, yesterday)
                    created = pending.size
                    d.copy(
                        misses = d.misses + pending.map {
                            val task = d.task(it.taskId)
                            Miss(
                                id = newId(), day = it.day, practiceId = it.practiceId, taskId = it.taskId, auto = true,
                                expiredOn = it.day.takeIf { _ -> it.closed }, createdAt = now, updatedAt = now,
                                plannedStart = task?.startMinute, plannedMinutes = task?.durationMinutes,
                            )
                        },
                        closedThrough = yesterday,
                    )
                }
            }
            expire(closed, yesterday, now)
        }
        return created
    }

    private fun expire(d: MerakiData, lastClosed: LocalDate, now: Instant): MerakiData {
        val ids = MakeUp.expiring(d, lastClosed).map { it.id }.toSet()
        if (ids.isEmpty()) return d
        return d.copy(misses = d.misses.replace({ it.id in ids }) { it.copy(expiredOn = MakeUp.deadline(d, it), updatedAt = now) })
    }

    private fun sessionEntry(d: MerakiData, id: String, practiceId: String, day: LocalDate, now: Instant, makeUpFor: LocalDate?): Entry {
        val practice = d.practices.first { it.id == practiceId }
        val today = dayOf(now)
        val at = if (day == today) now else day.atTime(LocalTime.NOON).atZone(zone()).toInstant()
        return Entry(
            id = id, kind = EntryKind.Practice, day = day, at = at, zone = zone().id, text = practice.title,
            projectId = practice.projectId, practiceId = practiceId, makeUpFor = makeUpFor, createdAt = now, updatedAt = now,
        )
    }

    // Reposição

    /** Repõe uma falta hoje, se a semana dela ainda não acabou. Devolve o registro criado. */
    fun resolveMiss(missId: String): String? {
        val miss = MakeUp.open(_data.value, today()).firstOrNull { it.id == missId } ?: return null
        if (miss.taskId != null) {
            val task = _data.value.task(miss.taskId) ?: return null
            return if (task.isDone) null else toggleTask(task.id)
        }
        val entryId = newId()
        edit { d, now ->
            val today = dayOf(now)
            d.copy(
                entries = d.entries + sessionEntry(d, entryId, miss.practiceId!!, today, now, miss.day),
                misses = d.misses.replace({ it.id == missId }) { it.copy(resolvedOn = today, updatedAt = now) },
            )
        }
        return entryId
    }

    /**
     * Muda o dia (e, se quiser, o horário em minutos desde a meia-noite) de uma reposição. O dia
     * fica entre hoje e o fim da semana da falta (D-033): a reposição não atravessa a semana.
     */
    fun rescheduleMiss(missId: String, day: LocalDate, at: Int? = null) = edit { d, now ->
        val miss = d.misses.firstOrNull { it.id == missId && it.isOpen } ?: return@edit d
        val today = dayOf(now)
        val end = MakeUp.deadline(d, miss)
        if (today.isAfter(end)) return@edit d
        val clamped = minOf(maxOf(day, today), end)
        d.copy(misses = d.misses.replace({ it.id == missId }) { it.copy(makeUpOn = clamped, makeUpAt = at?.coerceIn(0, 24 * 60 - 1), updatedAt = now) })
    }

    // Sessões extras (práticas "N× por semana")

    /**
     * Mais uma sessão de uma prática no dia: várias no mesmo dia valem para a meta da semana
     * (D-029). Só em dias da semana corrente que já chegaram.
     */
    fun addSession(practiceId: String, day: LocalDate): String? {
        val id = newId()
        var created: String? = null
        edit { d, now ->
            val today = dayOf(now)
            if (d.practice(practiceId) == null || day.isAfter(today) || day.isBefore(d.weekStart(today))) return@edit d
            created = id
            d.copy(
                entries = d.entries + sessionEntry(d, id, practiceId, day, now, null),
                misses = d.misses.replace({ it.practiceId == practiceId && it.day == day && it.isOpen }) { it.copy(deletedAt = now, updatedAt = now) },
                skips = d.skips.replace({ it.practiceId == practiceId && it.day == day && it.deletedAt == null }) { it.copy(deletedAt = now, updatedAt = now) },
            )
        }
        return created
    }

    /** Tira a última sessão do dia (as outras ficam). */
    fun removeSession(practiceId: String, day: LocalDate) = edit { d, now ->
        if (day.isBefore(d.weekStart(dayOf(now)))) return@edit d
        val last = d.entries.filter { it.practiceId == practiceId && it.countsOn == day && it.deletedAt == null }.maxByOrNull { it.createdAt }
            ?: return@edit d
        removeSessions(d, listOf(last), now)
    }

    // Preferências

    fun updateSettings(change: (Settings) -> Settings) = edit { d, _ -> d.copy(settings = change(d.settings)) }

    // Pousio (D-053) e tolerância do jardim (D-054)

    /** Liga o pousio por uma ou duas semanas (D-055); falso se ainda não chegou a vez ou já houver um. */
    fun startRespite(from: LocalDate, days: Int): Boolean {
        var started = false
        edit { d, now ->
            started = Respites.canStart(d, dayOf(now), from, days)
            if (!started) d else d.copy(respites = d.respites + Respites.create(d, d.settings.respitePlan, newId(), from, days, now))
        }
        return started
    }

    /** Encerra: hoje continua protegido e os dias que sobram voltam. O que ainda não começou é cancelado. */
    fun endRespite(id: String) = edit { d, now ->
        val today = dayOf(now)
        d.copy(respites = d.respites.mapNotNull { r ->
            when {
                r.id != id || r.last.isBefore(today) -> r
                r.from.isAfter(today) -> null
                else -> r.copy(endedOn = today, updatedAt = now)
            }
        })
    }

    /** O mínimo da semana para uma planta não adoecer (D-057): vale da semana seguinte em diante. */
    fun setCareLimit(percent: Int) = edit { d, now -> d.withCareLimit(percent, dayOf(now)) }

    fun setTolerance(weeks: Int) = edit { d, now -> d.withTolerance(weeks, dayOf(now)) }

    // Foco

    /** Registra um período de foco: numa prática vira (ou soma a) a sessão de hoje; senão, um registro. */
    fun logFocus(practiceId: String?, projectId: String?, minutes: Int, label: String) = edit { d, now ->
        val today = dayOf(now)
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
            val today = dayOf(now)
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

    fun deleteEntry(id: String) = deleting(Deleted.Entry) { d, now ->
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

    /** Substitui tudo pelo conteúdo restaurado, guardando antes uma cópia do estado atual. Falso se a cópia não pôde ser feita. */
    fun replaceAll(data: MerakiData): Boolean {
        // sem a cópia de segurança (falta de espaço), nada é substituído
        if (runCatching { store.snapshot(_data.value, "antes-da-restauracao-${System.currentTimeMillis()}.json") }.isFailure) return false
        _data.value = data
        _undo.value = null
        pending.trySend(data)
        return true
    }
}
