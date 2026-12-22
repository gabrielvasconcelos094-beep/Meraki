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
 *   datado do dia seguinte à última atividade do item (no máximo, o dia da última alteração); daí em diante o passado deles não muda mais. Itens sem período
 *   registrado continuam valendo pelo estado de agora.
 * - 8 → 9: o mínimo da semana (D-057) só conta semanas a partir da atual, então nenhuma planta muda de saúde ao atualizar;
 *   um pousio em curso ou marcado passa às regras novas (D-055: tudo opcional); quem vem de antes dos estilos visuais
 *   continua no orgânico, que era o padrão de então (D-058).
 * - 9 → 10: nada a converter; seções, checklist e lembretes nascem vazios. O número sobe para uma versão anterior recusar o
 *   backup em vez de abri-lo e perder esses campos.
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
        // D-048: o período parado começa no dia seguinte à última atividade do item, nunca depois da última alteração
        // (renomear um projeto arquivado há um ano não pode inventar um ano de faltas).
        val updatedDay = { i: java.time.Instant -> i.atZone(ZoneOffset.UTC).toLocalDate() }
        val entryDays = data.entries.filter { it.deletedAt == null }
        val missDays = data.misses.filter { it.deletedAt == null }
        fun dormantFrom(updated: java.time.Instant, created: java.time.Instant, floor: java.time.LocalDate?, practiceIds: Set<String>, taskIds: Set<String>, projectId: String?): DaySpan {
            val last = listOfNotNull(
                entryDays.filter { it.practiceId in practiceIds || it.taskId in taskIds || (projectId != null && it.projectId == projectId) }.maxOfOrNull { it.countsOn },
                data.tasks.filter { it.id in taskIds }.mapNotNull { it.doneDay }.maxOrNull(),
                missDays.filter { it.practiceId in practiceIds || it.taskId in taskIds }.maxOfOrNull { it.day },
            ).maxOrNull()
            val anchor = last?.plusDays(1) ?: floor ?: updatedDay(created)
            return DaySpan(minOf(anchor, updatedDay(updated)))
        }
        val old = data.schemaVersion < 9
        val inherited = { projectId: String? -> data.projects.firstOrNull { it.id == projectId }?.abbr.orEmpty() }
        return data.copy(
            schemaVersion = MerakiData.SCHEMA_VERSION,
            settings = data.settings.copy(
                focusMinutes = if (data.schemaVersion < 7 && data.settings.focusMinutes == 25) 30 else data.settings.focusMinutes,
                style = if (data.schemaVersion < 3) VisualStyle.Organic else data.settings.style,   // o campo nasceu no esquema 3
            ),
            careLimitSince = if (old && data.areas.isNotEmpty()) data.weekStart(day) else data.careLimitSince,
            respites = if (old) data.respites.map { if (it.last.isBefore(day)) it else it.copy(everything = true) } else data.respites,
            projects = projects.map { p ->
                val spans = if (data.schemaVersion < 8 && p.isDormant && p.dormantSpans.isEmpty()) {
                    val mine = data.practices.filter { it.projectId == p.id }.map { it.id }.toSet()
                    val tasks = data.tasks.filter { it.projectId == p.id }.map { it.id }.toSet()
                    listOf(dormantFrom(p.updatedAt, p.createdAt, null, mine, tasks, p.id))
                } else p.dormantSpans
                p.copy(abbr = "", dormantSpans = spans)
            },
            practices = data.practices.map { p ->
                val spans = if (data.schemaVersion < 8 && p.paused && p.pausedSpans.isEmpty()) listOf(dormantFrom(p.updatedAt, p.createdAt, p.startDate.takeIf { it != java.time.LocalDate.MIN }, setOf(p.id), emptySet(), null)) else p.pausedSpans
                p.copy(abbr = p.abbr.ifBlank { inherited(p.projectId) }, pausedSpans = spans)
            },
            tasks = data.tasks.map { t -> if (t.abbr.isBlank()) t.copy(abbr = inherited(t.projectId)) else t },
            scheduleHistory = seeded,
        )
    }
}
