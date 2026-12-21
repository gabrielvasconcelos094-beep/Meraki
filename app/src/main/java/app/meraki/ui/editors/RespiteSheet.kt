package app.meraki.ui.editors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.*
import app.meraki.ui.common.*
import java.time.LocalDate

/** A frase do estado do pousio (nula quando não há nenhum em curso nem marcado). */
@Composable
internal fun respiteStatus(data: MerakiData, today: LocalDate): String? {
    val active = Respites.active(data, today)
    if (active != null) return stringResource(R.string.respite_active_until, active.last.weekdayName(), active.last.dayMonth())
    val next = Respites.scheduled(data, today) ?: return null
    return stringResource(R.string.respite_scheduled, next.from.dayMonth(), next.last.dayMonth())
}

/** Faixa de aviso no Hoje e no Jardim: o período, o que ele guarda e o caminho até os detalhes. */
@Composable
internal fun RespiteBanner(data: MerakiData, today: LocalDate, onOpen: () -> Unit) {
    val respite = Respites.current(data, today) ?: return
    SurfaceCard(Modifier.clickable(role = Role.Button, onClick = onOpen), background = Meraki.colors.sunken, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.Pause, Meraki.colors.ink2, size = 20.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(respiteStatus(data, today).orEmpty(), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                Text(respiteSummary(data, respite), style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
    }
}

@Composable
private fun respiteSummary(data: MerakiData, respite: Respite): String {
    val live = data.livePractices.map { it.id }.toSet()
    val paused = respite.practices.count { it.mode == RespiteMode.Pause && it.id in live }
    val minimum = respite.practices.count { it.mode == RespiteMode.Minimum && it.id in live }
    val parts = mutableListOf(plural(R.plurals.respite_paused_count, paused, paused))
    if (minimum > 0) parts += plural(R.plurals.respite_minimum_count, minimum, minimum)
    return parts.joinToString(" · ")
}

/**
 * Pousio (D-053): liga um período de até sete dias. A escolha de cada prática e projeto fica salva
 * para a próxima vez; um período já ligado não muda.
 */
@Composable
internal fun RespiteContent(data: MerakiData, repo: MerakiRepository, today: LocalDate) {
    val current = Respites.current(data, today)
    Text(stringResource(R.string.respite_title), style = Meraki.type.title, color = Meraki.colors.ink)
    Text(stringResource(R.string.respite_intro), style = Meraki.type.support, color = Meraki.colors.ink2)

    if (current != null) {
        CurrentRespite(data, repo, today, current)
        return
    }

    var from by remember { mutableStateOf(today) }
    var days by remember { mutableIntStateOf(Respites.MAX_DAYS) }
    val available = Respites.availableDays(data, from)
    val length = days.coerceAtMost(available)
    val tooFar = from.isBefore(today) || from.isAfter(today.plusDays(Respites.MAX_LEAD_DAYS.toLong()))

    FieldLabel(stringResource(R.string.respite_from))
    DateChooser(from, { if (it != null) from = it }, today, null)
    if (tooFar) Text(stringResource(R.string.respite_out_of_range, Respites.MAX_LEAD_DAYS), style = Meraki.type.caption, color = Meraki.colors.ink3)

    FieldLabel(stringResource(R.string.respite_length))
    if (available == 0) {
        Text(stringResource(R.string.respite_none_left, Respites.nextAvailable(data, today).dayMonth()), style = Meraki.type.support, color = Meraki.colors.ink)
    } else {
        ChipRow {
            (1..available).forEach { d -> Chip("$d", length == d, { days = d }) }
        }
        val end = from.plusDays(length - 1L)
        Text(
            plural(R.plurals.respite_period, length, length, from.weekdayName(), from.dayMonth(), end.weekdayName(), end.dayMonth()),
            style = Meraki.type.bodyStrong, color = Meraki.colors.ink,
        )
    }
    Text(stringResource(R.string.respite_limit), style = Meraki.type.caption, color = Meraki.colors.ink3)

    PlanEditor(data, repo, today)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
        listOf(R.string.respite_rule_rest, R.string.respite_rule_plants, R.string.respite_rule_end).forEach {
            Text(stringResource(it), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
    PillButton(
        stringResource(R.string.respite_start), { repo.startRespite(from, length) },
        Modifier.fillMaxWidth(), enabled = available > 0 && !tooFar, icon = PixelIcons.Pause,
    )
}

@Composable
private fun CurrentRespite(data: MerakiData, repo: MerakiRepository, today: LocalDate, r: Respite) {
    val started = !r.from.isAfter(today)
    Text(respiteStatus(data, today).orEmpty(), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
    Text(stringResource(R.string.respite_range, r.from.dayMonth(), r.last.dayMonth()), style = Meraki.type.support, color = Meraki.colors.ink2)

    val practices = data.livePractices.mapNotNull { p -> r.practices.firstOrNull { it.id == p.id }?.let { p to it } }
    practices.forEach { (p, item) ->
        val status = Respites.minimumStatus(data, p, maxOf(today, r.from))
        val detail = when {
            item.mode == RespiteMode.Pause -> stringResource(R.string.respite_mode_pause)
            status != null -> stringResource(R.string.respite_minimum_progress, status.done, status.target)
            else -> stringResource(R.string.respite_mode_minimum)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(p.title, style = Meraki.type.body, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
            Text(detail, style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }
    val resting = data.liveProjects.filter { it.id in r.projects && it.isOpen }.map { it.name }
    Text(
        if (resting.isEmpty()) stringResource(R.string.respite_loose_only) else stringResource(R.string.respite_tasks_of, resting.joinToString(", ")),
        style = Meraki.type.caption, color = Meraki.colors.ink3,
    )

    // no último dia não há o que encerrar: ele termina sozinho
    if (!started || today.isBefore(r.last)) {
        PillButton(stringResource(if (started) R.string.respite_end else R.string.respite_cancel), { repo.endRespite(r.id) }, primary = false)
        if (started) Text(stringResource(R.string.respite_end_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
    }
}

/** O que fica em repouso, em rega mínima ou como sempre. Salvo ao tocar. */
@Composable
private fun PlanEditor(data: MerakiData, repo: MerakiRepository, today: LocalDate) {
    val plan = data.settings.respitePlan
    fun save(item: RespiteItem) = repo.updateSettings { s ->
        s.copy(respitePlan = s.respitePlan.copy(practices = s.respitePlan.practices.filter { it.id != item.id } + item))
    }
    val practices = data.livePractices.filter { data.isRunning(it, today) }.sortedBy { it.title.lowercase() }
    if (practices.isNotEmpty()) FieldLabel(stringResource(R.string.respite_practices))
    practices.forEach { p ->
        val item = plan.of(p.id)
        Text(p.title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
        ChipRow {
            Chip(stringResource(R.string.respite_mode_pause), item.mode == RespiteMode.Pause, { save(item.copy(mode = RespiteMode.Pause)) })
            Chip(stringResource(R.string.respite_mode_minimum), item.mode == RespiteMode.Minimum, { save(item.copy(mode = RespiteMode.Minimum)) })
            Chip(stringResource(R.string.respite_mode_keep), item.mode == RespiteMode.Keep, { save(item.copy(mode = RespiteMode.Keep)) })
        }
        if (item.mode == RespiteMode.Minimum) SubLevel {
            ChipRow {
                (1..Respites.MAX_MINIMUM_TIMES).forEach { n -> Chip("$n×", item.times == n, { save(item.copy(times = n)) }, level = 1) }
            }
            Text(stringResource(R.string.respite_minimum_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
        }
    }

    val projects = data.liveProjects.filter { project -> project.isOpen && data.liveTasks.any { it.projectId == project.id && !it.isDone } }
    if (projects.isNotEmpty()) {
        FieldLabel(stringResource(R.string.respite_projects))
        projects.forEach { project ->
            val rest = project.id !in plan.keepProjects
            Text(project.name, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            ChipRow {
                Chip(stringResource(R.string.respite_mode_pause), rest, {
                    repo.updateSettings { s -> s.copy(respitePlan = s.respitePlan.copy(keepProjects = s.respitePlan.keepProjects - project.id)) }
                })
                Chip(stringResource(R.string.respite_mode_keep), !rest, {
                    repo.updateSettings { s -> s.copy(respitePlan = s.respitePlan.copy(keepProjects = s.respitePlan.keepProjects + project.id)) }
                })
            }
        }
    }
}
