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
 */
object Migrations {
    fun upgrade(data: MerakiData): MerakiData {
        if (data.schemaVersion >= MerakiData.SCHEMA_VERSION && data.projects.none { it.goal != null }) return data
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
        return data.copy(schemaVersion = MerakiData.SCHEMA_VERSION, projects = projects, scheduleHistory = seeded)
    }
}
