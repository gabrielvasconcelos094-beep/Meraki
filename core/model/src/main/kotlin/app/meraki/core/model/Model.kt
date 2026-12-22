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
    /** Legado (D-041): projetos não têm abreviação; só a migração 5 → 6 lê isto, para passá-la às práticas e atividades. */
    val abbr: String = "",
    /** Formato antigo (até o esquema 3): uma meta só. Migrada para [goals] ao abrir. */
    val goal: Goal? = null,
    /** Metas do projeto, de vários períodos; as encerradas ficam como histórico. */
    val goals: List<Goal> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    /**
     * Períodos em que o projeto esteve pausado, concluído ou arquivado (D-048). O passado não muda
     * quando o projeto se encerra: as semanas anteriores continuam nas estatísticas.
     */
    val dormantSpans: List<DaySpan> = emptyList(),
    /** Seções, na ordem em que aparecem (D-064). */
    val sections: List<Section> = emptyList(),
) {
    val isOpen: Boolean get() = state == ProjectState.Active || state == ProjectState.Planned || state == ProjectState.Paused

    /** Pausado, concluído ou arquivado: o que é dele deixa de ser cobrado. */
    val isDormant: Boolean get() = state == ProjectState.Paused || state == ProjectState.Done || state == ProjectState.Archived

    /**
     * Estava pausado, concluído ou arquivado em [day]? Sem períodos registrados (dados anteriores à
     * migração), vale o estado de agora para qualquer dia.
     */
    fun dormantOn(day: LocalDate): Boolean = if (dormantSpans.isEmpty()) isDormant else dormantSpans.any { it.covers(day) }
}

/** Seção: uma etapa de um projeto, na ordem da lista. Só organiza; a conclusão é marcada pela pessoa. */
@Serializable
data class Section(val id: String, val name: String, val completedOn: LocalDate? = null)

/** Um passo simples de uma atividade. */
@Serializable
data class ChecklistItem(val text: String, val done: Boolean = false)

/** Intervalo de dias: de [from] a [to], inclusive; sem [to], segue em aberto. */
@Serializable
data class DaySpan(val from: LocalDate, val to: LocalDate? = null) {
    fun covers(day: LocalDate): Boolean = !day.isBefore(from) && (to == null || !day.isAfter(to))
}

/** Abre ou fecha o período em aberto conforme a pessoa passou a estar [inactive] em [today]. */
fun List<DaySpan>.toggled(inactive: Boolean, today: LocalDate): List<DaySpan> {
    val open = lastOrNull()?.takeIf { it.to == null }
    return when {
        inactive && open == null -> this + DaySpan(today)
        !inactive && open != null ->
            if (open.from.isBefore(today)) dropLast(1) + open.copy(to = today.minusDays(1)) else dropLast(1)   // aberto e fechado no mesmo dia: nunca existiu
        else -> this
    }
}

/**
 * Tipo de meta. Nem toda meta é um número: desenvolver uma capacidade é qualitativo; terminar um
 * capítulo é concreto; ler 12 livros é quantitativo.
 */
@Serializable
enum class GoalKind { Qualitative, Concrete, Quantitative }

/** Período de uma meta: a semana, o mês ou datas escolhidas. */
@Serializable
enum class GoalPeriod { Week, Month, Custom }

/** Situação de uma meta num dia. */
enum class GoalStatus { InProgress, Late, Achieved, NotAchieved }

/**
 * Meta de um projeto: o que se quer alcançar num período (a pergunta "para quê?"). Não é a
 * frequência (essa fica nas práticas) nem a conclusão do projeto: um projeto tem várias metas ao
 * longo do tempo, e as que passaram ficam no histórico.
 */
@Serializable
data class Goal(
    val id: String = "",
    val kind: GoalKind = GoalKind.Qualitative,
    val text: String = "",
    /** Só para metas quantitativas: quanto se quer, quanto já foi e em quê ("capítulos"). */
    val target: Int? = null,
    val current: Int = 0,
    val unit: String = "",
    /** Quando foi alcançada (marcada pelo usuário; nas quantitativas, também ao chegar ao alvo). */
    val achievedOn: LocalDate? = null,
    val period: GoalPeriod = GoalPeriod.Custom,
    val start: LocalDate? = null,
    /** Prazo (inclusive). Sem prazo, a meta fica em andamento até ser alcançada ou encerrada. */
    val end: LocalDate? = null,
    /** Encerrada sem ser alcançada, por escolha do usuário. */
    val closedOn: LocalDate? = null,
) {
    val isBlank: Boolean get() = text.isBlank() && target == null

    /** Progresso de 0 a 1, só quando há um número a alcançar. */
    val progress: Double? get() = target?.takeIf { kind == GoalKind.Quantitative && it > 0 }?.let { (current.toDouble() / it).coerceIn(0.0, 1.0) }

    /**
     * Em andamento até o prazo. Passado o prazo: uma meta da semana ou do mês vira "não
     * alcançada" (o período acabou); uma meta de datas escolhidas fica "atrasada" até ser
     * alcançada ou encerrada.
     */
    fun status(today: LocalDate): GoalStatus = when {
        achievedOn != null -> GoalStatus.Achieved
        closedOn != null -> GoalStatus.NotAchieved
        end == null || !today.isAfter(end) -> GoalStatus.InProgress
        period == GoalPeriod.Custom -> GoalStatus.Late
        else -> GoalStatus.NotAchieved
    }

    /** Quanto já foi, por valor: chegar ao alvo alcança a meta, voltar para baixo dele a reabre. */
    fun withCurrent(value: Int, today: LocalDate): Goal {
        val n = value.coerceAtLeast(0)
        val reached = target != null && n >= target
        return copy(current = n, achievedOn = if (reached) achievedOn ?: today else if (n < current) null else achievedOn)
    }

    /** Meta atual (em andamento ou atrasada), e não histórico. */
    fun isCurrent(today: LocalDate): Boolean = status(today).let { it == GoalStatus.InProgress || it == GoalStatus.Late }

    companion object {
        /** Início e fim de um período que contém [day] ([GoalPeriod.Custom] devolve nulos). */
        fun range(period: GoalPeriod, day: LocalDate, firstDay: Int = 1): Pair<LocalDate?, LocalDate?> = when (period) {
            GoalPeriod.Week -> Week.start(day, firstDay).let { it to it.plusDays(6) }
            GoalPeriod.Month -> day.withDayOfMonth(1) to day.withDayOfMonth(day.lengthOfMonth())
            GoalPeriod.Custom -> null to null
        }
    }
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
    /** Abreviação no quadro e no widget; vazia = sugerida pelo título (D-041). */
    val abbr: String = "",
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    /** Seção do projeto; some quando a atividade muda de projeto. */
    val sectionId: String? = null,
    val checklist: List<ChecklistItem> = emptyList(),
    /** Lembrar tantos minutos antes do horário (0 = na hora); nulo = sem lembrete (D-063). */
    val remindBefore: Int? = null,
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
    /** Períodos em que a prática esteve pausada (D-048); o passado não muda ao pausar. */
    val pausedSpans: List<DaySpan> = emptyList(),
    /** Área direta, para práticas sem projeto. */
    val areaId: String? = null,
    val abbr: String = "",
    /** Horários na semana (opcional). */
    val slots: List<Slot> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    /** Nos dias com horário: lembrar tantos minutos antes (0 = na hora); nulo = sem lembrete (D-063). */
    val remindBefore: Int? = null,
    /** Nos dias sem horário: lembrar a esta hora, em minutos desde a meia-noite; nulo = sem lembrete. */
    val remindAt: Int? = null,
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
    /**
     * Horário planejado da atividade quando ela foi feita (início em minutos e duração); editar a atividade depois não o altera.
     * [plannedMinutes] preenchido marca que a foto existe: com [plannedStart] nulo, a atividade não tinha horário.
     */
    val plannedStart: Int? = null,
    val plannedMinutes: Int? = null,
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
    /** Dia escolhido para repor; sem escolha, o próximo dia de reposição da mesma semana. */
    val makeUpOn: LocalDate? = null,
    /** Horário escolhido para repor (minutos desde a meia-noite); opcional. */
    val makeUpAt: Int? = null,
    /**
     * A semana da falta terminou sem reposição: fica no histórico como "não reposta". Reposição
     * não passa para a semana seguinte (D-031).
     */
    val expiredOn: LocalDate? = null,
    val resolvedOn: LocalDate? = null,
    val dismissed: Boolean = false,
    /** O que impediu, nas palavras do usuário. */
    val note: String = "",
    /** Marcadores de obstáculo ([Tag]). */
    val tagIds: List<String> = emptyList(),
    /** Criada pelo encerramento automático do dia (nada foi marcado). */
    val auto: Boolean = false,
    /** Horário planejado da atividade quando a falta nasceu (só atividades; mesma regra de foto que em [Entry]). */
    val plannedStart: Int? = null,
    val plannedMinutes: Int? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
) {
    val isOpen: Boolean get() = resolvedOn == null && !dismissed && deletedAt == null && expiredOn == null
}

/**
 * Dia neutro: não foi feito, mas não é falha (ex.: segunda sem estudar numa prática de 4× por
 * semana). Não conta como feito nem como falta; num dia marcado, tira o dia do previsto.
 */
@Serializable
data class Skip(
    val id: String,
    val day: LocalDate,
    val practiceId: String? = null,
    val taskId: String? = null,
    val note: String = "",
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

/** Marcador de obstáculo ("Visita", "Cansaço"), criado pelo usuário e reutilizável. */
@Serializable
data class Tag(
    val id: String,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

/**
 * Horários fixos de uma prática a partir de [from] (D-038). O vigente num dia é o último registro
 * com [from] até aquele dia; antes do primeiro, o horário é desconhecido.
 */
@Serializable
data class ScheduleRecord(
    val id: String,
    val practiceId: String,
    val from: LocalDate,
    val slots: List<Slot> = emptyList(),
    /** O ritmo vigente nesta data; guardado para análises futuras (nulo em registros antigos). */
    val rhythm: Rhythm? = null,
    val createdAt: Instant,
)

/** Estilo visual do app. */
@Serializable
enum class VisualStyle { Organic, Pixel, Illustrated }

/** Tema claro ou escuro: acompanha o sistema (padrão) ou fica fixo. */
@Serializable
enum class ThemeMode { System, Light, Dark }

/** Preferências do usuário (vão junto no backup). */
@Serializable
data class Settings(
    /** Dias da semana reservados para reposição (1 = segunda … 7 = domingo). */
    val makeUpDays: Set<Int> = setOf(6),
    /** Ao concluir algo, perguntar o que foi feito. */
    val askOnDone: Boolean = true,
    /** Fantasma, vergonha e outras provocações. */
    val teasing: Boolean = true,
    val focusMinutes: Int = 30,
    val breakMinutes: Int = 5,
    val silenceOnFocus: Boolean = true,
    /** Mortes já anunciadas ("áreaId@dataDoPlantio"), para a vergonha aparecer uma vez só. */
    val shamed: Set<String> = emptySet(),
    /** Hora em que o dia vira (0 = meia-noite; 4 = quem dorme tarde). */
    val dayStartHour: Int = 0,
    /** Dia em que a semana começa (1 = segunda … 7 = domingo). */
    val weekStartsOn: Int = 1,
    /** Jardim ilustrado é o padrão de quem começa (D-058); quem já usava o app continua com o que tinha. */
    val style: VisualStyle = VisualStyle.Illustrated,
    val themeMode: ThemeMode = ThemeMode.System,
    /** Ambiente sonoro do foco (D-044): camadas e volumes. Vazio = sem som (padrão). */
    val soundMix: List<app.meraki.core.model.sound.SoundLayer> = emptyList(),
    /** Volume geral do ambiente sonoro (0–100). */
    val soundMaster: Int = 80,
    val soundFavorites: List<app.meraki.core.model.sound.SoundFavorite> = emptyList(),
    /** Último volume de cada som (chave → 0–100): quem sai da mistura e volta recupera o volume que tinha. */
    val soundVolumes: Map<String, Int> = emptyMap(),
    /** Tocar o ambiente também na pausa entre focos. */
    val soundOnBreak: Boolean = false,
    /** Tamanho do texto do widget, em % do padrão (70–200). */
    val widgetTextPercent: Int = 100,
    /** As práticas com ritmo leve sugerido quando entrar em pousio (D-055). */
    val respitePlan: RespitePlan = RespitePlan(),
    /** A partir de quanto da semana aparecem a chuva de flores, o beija-flor e o fantasma (D-056). Use [RewardLimits.valid]. */
    val rewards: RewardLimits = RewardLimits(),
    /** Último backup guardado fora do app, pela pessoa (D-061). */
    val lastBackupOn: LocalDate? = null,
    /** De quantos em quantos dias lembrar de guardar um backup (0 = nunca). */
    val backupEveryDays: Int = 30,
    /** "Agora não": o lembrete só volta a partir deste dia. */
    val backupSnoozedUntil: LocalDate? = null,
    /** Hoje como linha do tempo, e não como lista (D-065). */
    val todayTimeline: Boolean = false,
)

/**
 * Limites das recompensas da semana, em % (D-056): chuva de flores com [rain] ou mais, beija-flor com [bird] ou mais,
 * fantasma quando já não dá para chegar a [ghost].
 */
@Serializable
data class RewardLimits(val rain: Int = 100, val bird: Int = 90, val ghost: Int = 50) {
    /**
     * Os limites que valem de verdade: a chuva nunca abaixo de 85, o beija-flor sempre abaixo da chuva e o fantasma sempre
     * abaixo do beija-flor. Um backup editado à mão ou uma mudança isolada não quebram a ordem.
     */
    fun valid(): RewardLimits {
        val r = rain.coerceIn(MIN_RAIN, 100)
        val b = bird.coerceIn(MIN_BIRD, minOf(MAX_BIRD, r - STEP))
        return RewardLimits(r, b, ghost.coerceIn(MIN_GHOST, MAX_GHOST))
    }

    companion object {
        const val STEP = 5
        const val MIN_RAIN = 85
        const val MIN_BIRD = 70
        const val MAX_BIRD = 95
        const val MIN_GHOST = 20
        const val MAX_GHOST = 60
        val RAIN = listOf(100, 95, 90, 85)
        val BIRD = listOf(95, 90, 85, 80, 75, 70)
        val GHOST = listOf(60, 50, 40, 30, 20)
    }
}

/** A partir da semana que começa em [from], uma planta precisa de [percent] % da semana da área para não adoecer (D-057). */
@Serializable
data class CareLimitChange(val from: LocalDate, val percent: Int)

/** A partir da semana que começa em [from], uma planta leva [weeks] semanas sem cuidado para morrer (D-054). */
@Serializable
data class ToleranceChange(val from: LocalDate, val weeks: Int)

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
    val skips: List<Skip> = emptyList(),
    val tags: List<Tag> = emptyList(),
    /**
     * Histórico dos horários fixos das práticas (só se acrescenta; D-038). Sem registro para um dia,
     * o horário daquele dia é desconhecido e não entra nas análises de horário.
     */
    val scheduleHistory: List<ScheduleRecord> = emptyList(),
    /** Último dia já encerrado (o que ficou sem marcação virou falta). Nulo: ainda não começou. */
    val closedThrough: LocalDate? = null,
    val settings: Settings = Settings(),
    /** Períodos de pousio (D-053): só se acrescenta; encerrar antes apenas encurta o que ainda não passou. */
    val respites: List<Respite> = emptyList(),
    /** Ajustes de tolerância do jardim (D-054), cada um valendo a partir de uma semana: o passado não é recontado. */
    val toleranceHistory: List<ToleranceChange> = emptyList(),
    /** Mudanças do mínimo da semana para a planta não adoecer (D-057), cada uma valendo a partir de uma semana. */
    val careLimitHistory: List<CareLimitChange> = emptyList(),
    /**
     * Primeira semana contada pelo mínimo da D-057. As de antes ficam como foram contadas (D-034, item por item): a
     * atualização não muda a saúde de nenhuma planta. Nulo em quem começou depois.
     */
    val careLimitSince: LocalDate? = null,
) {
    // Os dados não mudam depois de criados (cada edição faz uma cópia): o que se deriva deles é calculado uma vez, na
    // primeira leitura, e não a cada consulta. Com anos de registros é a diferença entre segundos e milésimos.
    val liveAreas by derived { areas.filter { it.deletedAt == null }.sortedBy { it.order } }
    val liveProjects by derived { projects.filter { it.deletedAt == null } }
    val liveTasks by derived { tasks.filter { it.deletedAt == null } }
    val livePractices by derived { practices.filter { it.deletedAt == null } }
    val liveEntries by derived { entries.filter { it.deletedAt == null } }
    val openMisses by derived { misses.filter { it.isOpen } }
    val liveSkips by derived { skips.filter { it.deletedAt == null } }
    val liveTags by derived { tags.filter { it.deletedAt == null }.sortedBy { it.name.lowercase() } }

    private val areaById by derived { liveAreas.index { it.id } }
    private val projectById by derived { liveProjects.index { it.id } }
    private val practiceById by derived { livePractices.index { it.id } }
    private val taskById by derived { liveTasks.index { it.id } }
    private val entriesByPractice by derived { liveEntries.filter { it.practiceId != null }.groupBy { it.practiceId!! } }
    private val entriesByDay by derived { liveEntries.groupBy { it.day } }
    private val missesByPractice by derived { misses.filter { it.deletedAt == null && it.practiceId != null }.groupBy { it.practiceId!! } }
    private val missesByTask by derived { misses.filter { it.deletedAt == null && it.taskId != null }.groupBy { it.taskId!! } }
    private val skipsByPractice by derived { liveSkips.filter { it.practiceId != null }.groupBy({ it.practiceId!! }, { it.day }) }
    private val skipsByTask by derived { liveSkips.filter { it.taskId != null }.groupBy({ it.taskId!! }, { it.day }) }
    private val weekItems by derived { java.util.concurrent.ConcurrentHashMap<Pair<LocalDate, LocalDate>, List<WeekItem>>() }

    /** Os registros de uma prática, na ordem em que foram gravados. */
    fun entriesOf(practiceId: String): List<Entry> = entriesByPractice[practiceId].orEmpty()
    fun entriesOn(day: LocalDate): List<Entry> = entriesByDay[day].orEmpty()
    /** As faltas (não apagadas) de uma prática ou de uma atividade. */
    fun missesOf(practiceId: String): List<Miss> = missesByPractice[practiceId].orEmpty()
    fun missesOfTask(taskId: String): List<Miss> = missesByTask[taskId].orEmpty()

    /** Os compromissos de uma semana vistos num dia: a mesma conta serve a todas as áreas. */
    internal fun weekItems(weekStart: LocalDate, today: LocalDate, compute: () -> List<WeekItem>): List<WeekItem> =
        weekItems.getOrPut(weekStart to today, compute)

    fun project(id: String?): Project? = id?.let { projectById[it] }
    fun area(id: String?): Area? = id?.let { areaById[it] }
    fun practice(id: String?): Practice? = id?.let { practiceById[it] }
    fun task(id: String?): Task? = id?.let { taskById[it] }

    /**
     * A cor de uma prática, a mesma em todo lugar (app, quadro semanal, PDF, widget): a do projeto,
     * se ela tem projeto; senão, a escolhida para ela. Atividades levam a cor do projeto.
     */
    fun colorKeyOf(practice: Practice): String = project(practice.projectId)?.colorKey ?: practice.colorKey
    fun colorKeyOf(task: Task): String = project(task.projectId)?.colorKey ?: NEUTRAL_COLOR

    fun areaIdOf(practice: Practice): String? = practice.areaId?.takeIf { area(it) != null } ?: project(practice.projectId)?.areaId?.takeIf { area(it) != null }
    fun areaIdOf(task: Task): String? = project(task.projectId)?.areaId?.takeIf { area(it) != null }

    /** Prática em andamento: não pausada e sem um projeto pausado, concluído ou arquivado. */
    fun isActive(practice: Practice): Boolean = practice.deletedAt == null && !practice.paused && project(practice.projectId)?.isDormant != true

    /** Atividade cobrada: não pertence a um projeto pausado, concluído ou arquivado. */
    fun isActive(task: Task): Boolean = task.deletedAt == null && project(task.projectId)?.isDormant != true

    /** A prática estava em andamento em [day]? Olha o que era verdade naquele dia, não o estado de agora (D-048), e não olha o pousio. */
    fun isRunning(practice: Practice, day: LocalDate): Boolean = practice.deletedAt == null &&
        (if (practice.pausedSpans.isEmpty()) !practice.paused else practice.pausedSpans.none { it.covers(day) }) &&
        project(practice.projectId)?.dormantOn(day) != true

    /** Cobrada pelo ritmo normal neste dia: em andamento e fora do pousio. No pousio ela continua à vista, mas opcional (D-055). */
    fun isCharged(practice: Practice, day: LocalDate): Boolean =
        isRunning(practice, day) && Respites.modeOf(this, practice.id, day) == null

    /** A atividade pertencia a um projeto em andamento em [day]? */
    fun isRunning(task: Task, day: LocalDate): Boolean = task.deletedAt == null && project(task.projectId)?.dormantOn(day) != true

    /** Atividade cobrada em [day]: projeto em andamento e fora do pousio. */
    fun isCharged(task: Task, day: LocalDate): Boolean = isRunning(task, day) && !Respites.tasksResting(this, task, day)

    /**
     * A prática com o ritmo que valia na semana de [weekStart]. Numa semana encerrada vale o registrado no último
     * dia dela (antes do primeiro registro, o mais antigo): trocar 3× por 7× hoje não transforma semanas cumpridas em falhas (D-057).
     */
    fun asOf(practice: Practice, weekStart: LocalDate, today: LocalDate): Practice {
        val end = weekStart.plusDays(6)
        if (!end.isBefore(today)) return practice
        val records = Schedules.records(this, practice.id)
        val rhythm = (records.lastOrNull { !it.from.isAfter(end) } ?: records.firstOrNull())?.rhythm ?: return practice
        return if (rhythm == practice.rhythm) practice else practice.copy(rhythm = rhythm)
    }

    /** Primeiro dia da semana que contém [day], conforme os ajustes. */
    fun weekStart(day: LocalDate): LocalDate = Week.start(day, settings.weekStartsOn)
    fun weekEnd(day: LocalDate): LocalDate = weekStart(day).plusDays(6)

    /** Semanas sem cuidado até a morte que valiam na semana que começa em [weekStart]. */
    fun toleranceWeeks(weekStart: LocalDate): Int =
        toleranceHistory.filter { !it.from.isAfter(weekStart) }.maxByOrNull { it.from }?.weeks?.coerceIn(MIN_TOLERANCE, MAX_TOLERANCE) ?: MIN_TOLERANCE

    /** O ajuste já escolhido que só começa a valer depois de hoje (nulo: nada pendente). */
    fun pendingTolerance(today: LocalDate): ToleranceChange? = toleranceHistory.filter { it.from.isAfter(today) }.maxByOrNull { it.from }

    /** Escolher uma tolerância vale da semana que vem em diante; escolher a atual desfaz o que estava pendente. */
    fun withTolerance(weeks: Int, today: LocalDate): MerakiData {
        val from = weekStart(today).plusDays(7)
        val kept = toleranceHistory.filter { it.from.isBefore(from) }
        val now = copy(toleranceHistory = kept).toleranceWeeks(weekStart(today))
        val chosen = weeks.coerceIn(MIN_TOLERANCE, MAX_TOLERANCE)
        return copy(toleranceHistory = if (chosen == now) kept else kept + ToleranceChange(from, chosen))
    }

    /** O mínimo da semana (em %) que valia na semana que começa em [weekStart]; nunca abaixo de [CARE_FLOOR]. */
    fun careLimit(weekStart: LocalDate): Int =
        careLimitHistory.filter { !it.from.isAfter(weekStart) }.maxByOrNull { it.from }?.percent?.coerceIn(CARE_FLOOR, 100) ?: DEFAULT_CARE_LIMIT

    fun pendingCareLimit(today: LocalDate): CareLimitChange? = careLimitHistory.filter { it.from.isAfter(today) }.maxByOrNull { it.from }

    /** Escolher um mínimo vale da semana que vem em diante, como a tolerância; escolher o atual desfaz o que estava pendente. */
    fun withCareLimit(percent: Int, today: LocalDate): MerakiData {
        val from = weekStart(today).plusDays(7)
        val kept = careLimitHistory.filter { it.from.isBefore(from) }
        val now = copy(careLimitHistory = kept).careLimit(weekStart(today))
        val chosen = percent.coerceIn(CARE_FLOOR, 100)
        return copy(careLimitHistory = if (chosen == now) kept else kept + CareLimitChange(from, chosen))
    }

    fun skipped(practiceId: String, day: LocalDate): Boolean = skipsByPractice[practiceId]?.contains(day) == true
    fun skippedTask(taskId: String, day: LocalDate): Boolean = skipsByTask[taskId]?.contains(day) == true

    companion object {
        const val SCHEMA_VERSION = 10
        /** Padrão e mais exigente (D-034): três semanas sem cuidado matam a planta. */
        const val MIN_TOLERANCE = 3
        const val MAX_TOLERANCE = 5
        /** Com menos da metade da semana feita a planta adoece sempre, qualquer que seja a escolha (D-057). */
        const val CARE_FLOOR = 50
        const val DEFAULT_CARE_LIMIT = 80
        val CARE_LIMITS = listOf(100, 90, 80, 70, 60, 50)
        const val NEUTRAL_COLOR = "neutro"
    }
}

/** Calculado na primeira leitura; duas linhas ao mesmo tempo podem calcular as duas, com o mesmo resultado, sem trava. */
private fun <T> derived(compute: () -> T): Lazy<T> = lazy(LazyThreadSafetyMode.PUBLICATION, compute)

/** Por id; com ids repetidos (não deveria haver) vale o primeiro, como numa busca. */
private fun <T> List<T>.index(id: (T) -> String): Map<String, T> = LinkedHashMap<String, T>(size * 2).also { m -> forEach { m.putIfAbsent(id(it), it) } }
