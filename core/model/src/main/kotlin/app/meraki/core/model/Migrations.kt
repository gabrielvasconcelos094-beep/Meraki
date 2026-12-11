package app.meraki.core.model

import java.time.ZoneOffset

/**
 * Atualiza dados de esquemas antigos para o atual, sem perder nada. Roda ao abrir o arquivo e ao
 * restaurar um backup; é idempotente.
 *
 * - 3 → 4: a meta única do projeto ([Project.goal]) vira a primeira meta da lista [Project.goals],
 *   com período "datas escolhidas": começa na criação do projeto e vai até o prazo do projeto.
 * - 4 → 5: nasce o histórico de horários. Cada prática ganha um primeiro registro com o horário de
 *   hoje, datado do dia da migração: antes disso o horário é desconhecido, e nada é inventado.
 * - 5 → 6: projetos deixam de ter abreviação (D-041). A que já existia passa a quem a herdava, para
 *   nada mudar na tela: práticas e atividades sem abreviação própria recebem a do projeto.
 * - 7 → 8 (D-048): projetos pausados, concluídos ou arquivados e práticas pausadas ganham um período em aberto,
 *   datado do dia da última alteração; daí em diante o passado deles não muda mais. Itens sem período
 *   registrado continuam valendo pelo estado de agora.
 * - 6 → 7: o foco padrão passa de 25 a 30 min; quem ainda estava nos 25 do padrão antigo vai para 30 (o 25 continua à escolha).
 */
object Migrations {
    fun upgrade(data: MerakiData): MerakiData {
        if (data.schemaVersion >= MerakiData.SCHEMA_VERSION && data.projects.none { it.goal != null || it.abbr.isNotBlank() }) return data
        val day = data.closedThrough?.plusDays(1) ?: java.time.LocalDate.now()
        val seeded = data.scheduleHistory + data.practices
            .filter { p -> data.scheduleHistory.none { it.practiceId == p.id } }
            .map { p -> ScheduleRecord("${p.id}-h1", p.id, day, p.slots, p.rhythm, p.updatedAt) }
        val projects = data.projects.map { p ->
            val old = p.goal ?: return@map p
            val migrated = if (old.isBlank) null else old.copy(
                id = old.id.ifBlank { "${p.id}-meta-1" },
                period = GoalPeriod.Custom,
                start = old.start ?: p.createdAt.atZone(ZoneOffset.UTC).toLocalDate(),
                end = old.end ?: p.targetDate,
            )
            p.copy(goal = null, goals = if (migrated == null || p.goals.any { it.id == migrated.id }) p.goals else listOf(migrated) + p.goals)
        }
        val inherited = { projectId: String? -> data.projects.firstOrNull { it.id == projectId }?.abbr.orEmpty() }
        return data.copy(
            schemaVersion = MerakiData.SCHEMA_VERSION,
            settings = if (data.schemaVersion < 7 && data.settings.focusMinutes == 25) data.settings.copy(focusMinutes = 30) else data.settings,
            projects = projects.map { p ->
                val spans = if (data.schemaVersion < 8 && p.isDormant && p.dormantSpans.isEmpty()) listOf(DaySpan(p.updatedAt.atZone(ZoneOffset.UTC).toLocalDate())) else p.dormantSpans
                p.copy(abbr = "", dormantSpans = spans)
            },
            practices = data.practices.map { p ->
                val spans = if (data.schemaVersion < 8 && p.paused && p.pausedSpans.isEmpty()) listOf(DaySpan(p.updatedAt.atZone(ZoneOffset.UTC).toLocalDate())) else p.pausedSpans
                p.copy(abbr = p.abbr.ifBlank { inherited(p.projectId) }, pausedSpans = spans)
            },
            tasks = data.tasks.map { t -> if (t.abbr.isBlank()) t.copy(abbr = inherited(t.projectId)) else t },
            scheduleHistory = seeded,
        )
    }
}
