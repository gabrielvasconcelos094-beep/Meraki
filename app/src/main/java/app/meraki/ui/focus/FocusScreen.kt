package app.meraki.ui.focus

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.*
import app.meraki.focus.Focus
import app.meraki.focus.FocusState
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.ui.common.*
import app.meraki.ui.garden.speciesName
import kotlinx.coroutines.delay
import java.time.LocalDate

/** O que está sendo focado: uma prática ou um projeto (ou nada em especial). */
private data class Target(val practiceId: String?, val projectId: String?, val label: String, val areaId: String?)

@Composable
fun FocusScreen(data: MerakiData, repo: MerakiRepository, today: LocalDate, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(Focus.state(ctx)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var justDone by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var canSilence by remember { mutableStateOf(Focus.canSilence(ctx)) }

    LifecycleResumeEffect(Unit) {
        state = Focus.state(ctx)
        canSilence = Focus.canSilence(ctx)
        Focus.takeLastDone(ctx)?.let { justDone = it }
        onPauseOrDispose { }
    }
    // relógio
    LaunchedEffect(state) {
        while (state != null && state?.pausedLeft == null) {
            now = System.currentTimeMillis()
            val s = state!!
            if (now >= s.endsAt) {
                val done = Focus.complete(ctx)
                if (done != null && !done.isBreak) repo.logFocus(done.practiceId, done.projectId, done.totalMinutes, done.label)
                // Se o alarme chegou antes e já concluiu, o resultado está guardado para a tela.
                Focus.takeLastDone(ctx)?.let { justDone = it }
                state = Focus.state(ctx)
                break
            }
            delay(250)
        }
    }

    val targets = remember(data) {
        buildList {
            data.livePractices.filter { !it.paused }.forEach { add(Target(it.id, it.projectId, it.title, data.areaIdOf(it))) }
            data.liveProjects.filter { it.isOpen }.forEach { add(Target(null, it.id, it.name, it.areaId)) }
        }
    }
    var target by remember { mutableStateOf(targets.firstOrNull()) }
    var minutes by remember { mutableIntStateOf(data.settings.focusMinutes) }
    val running = state
    val areaId = running?.let { r -> r.practiceId?.let { data.practice(it)?.let(data::areaIdOf) } ?: data.project(r.projectId)?.areaId } ?: target?.areaId
    val plant = remember(data, today, areaId) { areaId?.let { data.areaPlants(today)[it] } }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    ScreenColumn(bottomSpace = 48.dp) {
        TopBar(onBack, stringResource(R.string.action_back))
        ScreenTitle(stringResource(R.string.focus_title))

        // a planta da área, crescendo junto com o tempo
        Column(
            Modifier.fillMaxWidth().pixelPanel(Meraki.colors.sunken, Meraki.colors.ink, Meraki.colors.shadow, radius = 16.dp, depth = 5.dp, borderWidth = 3.dp).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val total = (running?.totalMinutes ?: minutes) * 60_000L
            val left = running?.let { it.pausedLeft ?: (it.endsAt - now).coerceAtLeast(0) } ?: total
            val progress = if (running == null) 0f else 1f - left.toFloat() / total
            Box(contentAlignment = Alignment.BottomCenter) {
                if (plant != null) {
                    val look = plant.look()
                    val t = rememberInfiniteTransition(label = "breath")
                    val breath by t.animateFloat(0.96f, 1.02f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
                    PixelArt(look, SpeciesArt.W, SpeciesArt.H, Modifier.size(width = 150.dp, height = 175.dp).alpha(if (running != null && running.pausedLeft == null) breath.coerceAtMost(1f) else 1f), alignBottom = true) {
                        SpeciesArt.draw(this, 0, SpeciesArt.H, look)
                    }
                } else {
                    PixelArt("focus-seed", SpeciesArt.W, SpeciesArt.H, Modifier.size(width = 150.dp, height = 175.dp), alignBottom = true) {
                        SpeciesArt.draw(this, 0, SpeciesArt.H, SpeciesLook("margarida", 2, 0, 4))
                    }
                }
            }
            if (plant != null) Text(plant.name + " · " + speciesName(plant.species), style = Meraki.type.support, color = Meraki.colors.ink2)
            Text(
                "%02d:%02d".format(left / 60_000, (left / 1000) % 60),
                style = Meraki.type.display.copy(fontSize = 64.sp, lineHeight = 68.sp),
                color = Meraki.colors.ink,
            )
            ProgressBar(progress, ProjectPalette.byKey("salvia"), segments = 25)
            running?.let { Text(it.label, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, textAlign = TextAlign.Center) }
            if (running?.silenced == true) Text(stringResource(R.string.focus_silenced), style = Meraki.type.caption, color = Meraki.colors.ink2)
        }

        justDone?.let { (label, m) ->
            SurfaceCard(padding = PaddingValues(16.dp)) {
                Text(stringResource(R.string.focus_done_body, m, label), style = Meraki.type.reading, color = Meraki.colors.ink)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(stringResource(R.string.focus_break, data.settings.breakMinutes), {
                        Focus.start(ctx, data.settings.breakMinutes, null, null, ctx.getString(R.string.focus_break_label), false, isBreak = true)
                        state = Focus.state(ctx); justDone = null
                    }, primary = false)
                    PillButton(stringResource(R.string.focus_finish), { justDone = null; onDone() })
                }
            }
        }

        if (running == null) {
            SectionLabel(stringResource(R.string.focus_on_what), icon = PixelIcons.Flower)
            if (targets.isEmpty()) {
                Text(stringResource(R.string.focus_no_targets), style = Meraki.type.support, color = Meraki.colors.ink2)
            } else {
                ChipRow { targets.forEach { t -> Chip(t.label, t == target, { target = t }) } }
            }
            SectionLabel(stringResource(R.string.focus_how_long), icon = PixelIcons.Timer)
            ChipRow { listOf(15, 25, 45, 50, 60, 90).forEach { m -> Chip("$m min", minutes == m, { minutes = m }) } }

            SectionLabel(stringResource(R.string.focus_silence_title), icon = PixelIcons.Bell)
            SurfaceCard(padding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleRow(stringResource(R.string.focus_silence_toggle), stringResource(R.string.focus_silence_help), data.settings.silenceOnFocus) { on ->
                        repo.updateSettings { it.copy(silenceOnFocus = on) }
                    }
                    if (data.settings.silenceOnFocus) {
                        if (!canSilence) {
                            Text(stringResource(R.string.focus_need_permission), style = Meraki.type.support, color = Meraki.colors.ink2)
                            PillButton(stringResource(R.string.focus_allow), { runCatching { ctx.startActivity(Focus.permissionIntent()) } }, primary = false)
                        } else {
                            PillButton(stringResource(R.string.focus_choose_apps), { Focus.openAppsSettings(ctx) }, primary = false, icon = PixelIcons.Settings)
                            Text(stringResource(R.string.focus_choose_apps_help), style = Meraki.type.caption, color = Meraki.colors.ink3)
                        }
                    }
                }
            }
            PillButton(stringResource(R.string.focus_start), {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                val t = target
                Focus.start(ctx, minutes, t?.practiceId, t?.projectId, t?.label ?: ctx.getString(R.string.focus_title), data.settings.silenceOnFocus)
                repo.updateSettings { it.copy(focusMinutes = minutes) }
                state = Focus.state(ctx); justDone = null
            }, Modifier.fillMaxWidth(), icon = PixelIcons.Play)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (running.pausedLeft == null) {
                    PillButton(stringResource(R.string.focus_pause), { Focus.pause(ctx); state = Focus.state(ctx) }, primary = false, icon = PixelIcons.Pause)
                } else {
                    PillButton(stringResource(R.string.focus_resume), { Focus.resume(ctx); state = Focus.state(ctx) }, icon = PixelIcons.Play)
                }
                PillButton(stringResource(R.string.focus_stop), {
                    val s = state
                    Focus.stop(ctx)
                    // tempo parcial também conta, se passou de um minuto
                    if (s != null) {
                        val spent = ((s.totalMinutes * 60_000L - (s.pausedLeft ?: (s.endsAt - System.currentTimeMillis()).coerceAtLeast(0))) / 60_000).toInt()
                        if (spent >= 1 && !s.isBreak) repo.logFocus(s.practiceId, s.projectId, spent, s.label)
                    }
                    state = null
                }, primary = false, danger = true, icon = PixelIcons.Stop)
            }
        }
    }
}

/** Linha com um interruptor em pixels. */
@Composable
fun ToggleRow(title: String, body: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
            if (body != null) Text(body, style = Meraki.type.support, color = Meraki.colors.ink2)
        }
        Spacer(Modifier.width(12.dp))
        PixelSwitch(checked, onChange, title)
    }
}

@Composable
fun PixelSwitch(checked: Boolean, onChange: (Boolean) -> Unit, description: String) {
    val c = Meraki.colors
    Box(
        Modifier
            .size(width = 54.dp, height = 34.dp)
            .pixelPanel(if (checked) c.brand else c.sunken, if (checked) darken(c.brand, 0.3f) else c.line, c.shadow, radius = 10.dp, depth = 3.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = description },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.padding(horizontal = 5.dp).size(20.dp).pixelPanel(c.surface, if (checked) darken(c.brand, 0.3f) else c.ink3, Color.Transparent, radius = 6.dp, depth = 0.dp))
    }
}
