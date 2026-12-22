package app.meraki.ui.editors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
                Text(stringResource(R.string.respite_all_optional), style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
    }
}

/**
 * Pousio (D-055): uma semana, uma vez por mês, ou duas seguidas, uma vez por ano. Tudo fica opcional; por prática dá
 * para sugerir um ritmo leve, salvo para a próxima vez. Um período já ligado não muda.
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

    val nextOne = Respites.nextStart(data, Respites.ONE_WEEK, today)
    val nextTwo = Respites.nextStart(data, Respites.TWO_WEEKS, today)
    // abre no primeiro dia em que o de uma semana cabe, se estiver ao alcance
    var from by rememberSaveable { mutableStateOf(if (nextOne.isAfter(today.plusDays(Respites.MAX_LEAD_DAYS.toLong()))) today else nextOne) }
    var days by rememberSaveable { mutableIntStateOf(Respites.ONE_WEEK) }
    val tooFar = from.isBefore(today) || from.isAfter(today.plusDays(Respites.MAX_LEAD_DAYS.toLong()))
    val can = Respites.canStart(data, today, from, days)

    FieldLabel(stringResource(R.string.respite_length))
    ChipRow {
        Chip(stringResource(R.string.respite_one_week), days == Respites.ONE_WEEK, { days = Respites.ONE_WEEK })
        Chip(stringResource(R.string.respite_two_weeks), days == Respites.TWO_WEEKS, { days = Respites.TWO_WEEKS })
    }

    FieldLabel(stringResource(R.string.respite_from))
    DateChooser(from, { if (it != null) from = it }, today, null)
    val next = if (days == Respites.TWO_WEEKS) nextTwo else nextOne
    val end = from.plusDays(days - 1L)
    when {
        tooFar -> Text(stringResource(R.string.respite_out_of_range, Respites.MAX_LEAD_DAYS), style = Meraki.type.support, color = Meraki.colors.accent)
        from.isBefore(next) -> Text(
            stringResource(if (days == Respites.TWO_WEEKS) R.string.respite_two_weeks_next else R.string.respite_none_left, next.dayMonth()),
            style = Meraki.type.support, color = Meraki.colors.accent,
        )
        else -> Text(
            plural(R.plurals.respite_period, days, days, from.weekdayName(), from.dayMonth(), end.weekdayName(), end.dayMonth()),
            style = Meraki.type.bodyStrong, color = Meraki.colors.ink,
        )
    }
    PillButton(stringResource(R.string.respite_start), { repo.startRespite(from, days) }, Modifier.fillMaxWidth(), enabled = can, icon = PixelIcons.Pause)
    Text(stringResource(R.string.respite_limit), style = Meraki.type.caption, color = Meraki.colors.ink3)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        listOf(R.string.respite_rule_rest, R.string.respite_rule_plants, R.string.respite_rule_end).forEach {
            Text(stringResource(it), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }

    LightRhythms(data, repo, today)
}

@Composable
private fun CurrentRespite(data: MerakiData, repo: MerakiRepository, today: LocalDate, r: Respite) {
    val started = !r.from.isAfter(today)
    Text(respiteStatus(data, today).orEmpty(), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
    Text(stringResource(R.string.respite_range, r.from.dayMonth(), r.last.dayMonth()), style = Meraki.type.support, color = Meraki.colors.ink2)
    listOf(R.string.respite_rule_rest, R.string.respite_rule_plants).forEach {
        Text(stringResource(it), style = Meraki.type.support, color = Meraki.colors.ink2)
    }

    data.livePractices.forEach { p ->
        val light = Respites.minimumStatus(data, p, maxOf(today, r.from)) ?: return@forEach
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(p.title, style = Meraki.type.body, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.respite_minimum_progress, light.done, light.target), style = Meraki.type.support, color = Meraki.colors.ink2)
        }
    }

    // no último dia não há o que encerrar: ele termina sozinho
    if (!started || today.isBefore(r.last)) {
        PillButton(stringResource(if (started) R.string.respite_end else R.string.respite_cancel), { repo.endRespite(r.id) }, primary = false)
        if (started) Text(stringResource(R.string.respite_end_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
    }
}

/** Quantas vezes por semana a pessoa gostaria de manter cada prática, se der. Nunca é cobrado. Salvo ao tocar. */
@Composable
private fun LightRhythms(data: MerakiData, repo: MerakiRepository, today: LocalDate) {
    val plan = data.settings.respitePlan
    fun save(item: RespiteItem) = repo.updateSettings { s ->
        s.copy(respitePlan = s.respitePlan.copy(practices = s.respitePlan.practices.filter { it.id != item.id } + item))
    }
    val practices = data.livePractices.filter { data.isRunning(it, today) }.sortedBy { it.title.lowercase() }
    if (practices.isEmpty()) return
    FieldLabel(stringResource(R.string.respite_practices))
    Text(stringResource(R.string.respite_minimum_help), style = Meraki.type.support, color = Meraki.colors.ink2)
    practices.forEach { p ->
        val item = plan.of(p.id)
        val light = item.mode == RespiteMode.Minimum
        Text(p.title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
        WrapChips {
            Chip(stringResource(R.string.respite_mode_pause), !light, { save(item.copy(mode = RespiteMode.Pause)) })
            (1..7).forEach { n -> Chip("$n×", light && item.times == n, { save(RespiteItem(p.id, RespiteMode.Minimum, n)) }) }
        }
    }
}
