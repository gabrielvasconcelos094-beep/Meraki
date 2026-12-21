package app.meraki.ui.focus

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import app.meraki.core.model.CareAct
import app.meraki.core.model.Care
import app.meraki.core.model.MerakiData
import app.meraki.ui.focus.care.CareScene
import app.meraki.ui.focus.care.rememberCareClock
import app.meraki.ui.focus.care.rememberReducedMotion
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.*
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.SoundMix
import app.meraki.focus.Ambience
import app.meraki.focus.Focus
import app.meraki.focus.SoundPlan
import app.meraki.focus.FocusState
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.ui.common.*
import app.meraki.ui.garden.speciesName
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * A área da atividade focada: a da prática (pela sua área ou a do seu projeto) ou a do projeto.
 * Nulo se a atividade não pertence a nenhuma área (D-046: então não há planta, e nenhuma é inventada).
 */
internal fun focusAreaId(data: MerakiData, practiceId: String?, projectId: String?): String? =
    practiceId?.let { data.practice(it)?.let(data::areaIdOf) } ?: projectId?.let { data.project(it)?.areaId }

/** A planta real da área da atividade, exatamente como o Jardim a mostra; nula se não há. */
internal fun focusPlant(data: MerakiData, today: LocalDate, practiceId: String?, projectId: String?): app.meraki.core.model.AreaPlant? =
    focusAreaId(data, practiceId, projectId)?.let { data.areaPlants(today)[it] }

/** O que está sendo focado: uma prática ou um projeto (ou nada em especial). */
private data class Target(val practiceId: String?, val projectId: String?, val label: String, val areaId: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(data: MerakiData, repo: MerakiRepository, today: LocalDate, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val breakLabel = stringResource(R.string.focus_break_label)
    val focusTitle = stringResource(R.string.focus_title)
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
            data.livePractices.filter { data.isActive(it) }.forEach { add(Target(it.id, it.projectId, it.title, data.areaIdOf(it))) }
            data.liveProjects.filter { it.isOpen }.forEach { add(Target(null, it.id, it.name, it.areaId)) }
        }
    }
    var target by remember { mutableStateOf(targets.firstOrNull()) }
    var minutes by remember { mutableIntStateOf(data.settings.focusMinutes) }
    val running = state
    val plant = remember(data, today, running?.practiceId, running?.projectId, target) {
        if (running != null) focusPlant(data, today, running.practiceId, running.projectId) else focusPlant(data, today, target?.practiceId, target?.projectId)
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // ambiente sonoro (D-044): o rascunho vive na tela; grava ao soltar o controle
    val sound = remember { SoundDraft(data.settings.soundMix, data.settings.soundMaster, data.settings.soundFavorites, data.settings.soundOnBreak, data.settings.soundVolumes) }
    // vem do próprio Ambience (some sozinho quando a prévia acaba, o foco de áudio se perde etc.)
    val playing by Ambience.activeFlow.collectAsState()
    var soundSheet by remember { mutableStateOf(false) }
    fun soundChanged(commit: Boolean) {
        if (commit) repo.updateSettings { it.copy(soundMix = SoundMix.clean(sound.layers), soundMaster = sound.master, soundFavorites = sound.favorites, soundOnBreak = sound.onBreak, soundVolumes = sound.volumes) }
        if (Ambience.active) Ambience.update(sound.layers, sound.master)
    }
    fun startSound(until: Long?) {
        if (sound.layers.isNotEmpty()) Ambience.start(ctx, SoundPlan(sound.layers, sound.master, until))
        Focus.refreshNotification(ctx)
    }
    // a prévia não sobrevive à tela; o som de uma sessão em curso, sim
    DisposableEffect(Unit) { onDispose { if (Focus.state(ctx) == null) Ambience.stop(ctx) } }

    if (soundSheet) {
        // fechar a folha encerra a prévia (a sessão de foco, se já começou, segue com o som)
        val close = { soundSheet = false; if (Focus.state(ctx) == null) Ambience.stop(ctx) }
        ModalBottomSheet(
            onDismissRequest = close,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Meraki.colors.surface,
            contentColor = Meraki.colors.ink,
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.sound_section), style = Meraki.type.title, color = Meraki.colors.ink)
                SoundPanel(sound, playing, onPreview = {
                    if (Ambience.active) Ambience.stop(ctx) else startSound(null)
                }, audition = {
                    // escolher um som já o toca (prévia), sem precisar apertar "Ouvir"
                    if (state == null && sound.layers.isNotEmpty() && !Ambience.active) startSound(null)
                }, changed = ::soundChanged)
                PillButton(stringResource(R.string.sound_done), close, Modifier.fillMaxWidth())
            }
        }
    }

    ScreenColumn(bottomSpace = 48.dp) {
        TopBar(onBack, stringResource(R.string.action_back))
        ScreenTitle(stringResource(R.string.focus_title))

        // a planta da área, crescendo junto com o tempo
        Column(
            Modifier.fillMaxWidth().pixelPanel(if (Meraki.isPixel) Meraki.colors.sunken else Meraki.colors.surface, if (Meraki.isPixel) Meraki.colors.ink else Meraki.colors.line, Meraki.colors.shadow, radius = 16.dp, depth = 5.dp, borderWidth = if (Meraki.isPixel) 3.dp else 1.dp).padding(if (Meraki.isPixel) 16.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val total = (running?.totalMinutes ?: minutes) * 60_000L
            val left = running?.let { it.pausedLeft ?: (it.endsAt - now).coerceAtLeast(0) } ?: total
            val progress = if (running == null) 0f else 1f - left.toFloat() / total
            val health = plant?.health
            val resting = running == null || running.isBreak
            val step = if (resting) Care.resting() else Care.step(progress, health)
            val reduced = rememberReducedMotion()
            val live = !reduced && (running == null || running.pausedLeft == null)
            val clock = rememberCareClock(live, if (Meraki.isPixel) 140L else 50L)
            val look = plant?.look()
            val actLabel = stringResource(
                when (step.act) {
                    CareAct.Light -> R.string.care_light; CareAct.Water -> R.string.care_water; CareAct.Soil -> R.string.care_soil
                    CareAct.Leaves -> R.string.care_leaves; CareAct.Breeze -> R.string.care_breeze; CareAct.Rest -> R.string.care_rest
                },
            )
            val sceneText = if (plant != null) stringResource(R.string.care_scene_with_plant, plant.name, speciesName(plant.species), actLabel)
            else stringResource(R.string.care_scene_no_plant, actLabel)
            CareScene(look, step, { clock.value }, live, sceneText, if (Meraki.isPixel) Modifier.widthIn(max = 300.dp).fillMaxWidth() else Modifier.widthIn(max = 460.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)))
            if (plant != null) Text(plant.name + " · " + speciesName(plant.species), style = Meraki.type.support, color = Meraki.colors.ink2)
            else Text(stringResource(R.string.care_no_plant), style = Meraki.type.support, color = Meraki.colors.ink2, textAlign = TextAlign.Center)
            Text(actLabel, style = Meraki.type.caption, color = Meraki.colors.ink3)
            val minutesLeft = ((left + 59_999) / 60_000).toInt()
            val timerDescription = plural(R.plurals.care_minutes_left, minutesLeft, minutesLeft)
            Text(
                "%02d:%02d".format(left / 60_000, (left / 1000) % 60),
                style = Meraki.type.display.copy(fontSize = 64.sp, lineHeight = 68.sp),
                color = Meraki.colors.ink,
                modifier = Modifier.semantics { contentDescription = timerDescription },
            )
            ProgressBar(progress, ProjectPalette.byKey("salvia"), segments = 25)
            running?.let { Text(it.label, style = Meraki.type.bodyStrong, color = Meraki.colors.ink, textAlign = TextAlign.Center) }
            if (running?.silenced == true) Text(stringResource(R.string.focus_silenced), style = Meraki.type.caption, color = Meraki.colors.ink2)
        }

        justDone?.let { (label, m) ->
            SurfaceCard(padding = PaddingValues(16.dp)) {
                Text(plural(R.plurals.focus_done_body, m, m, label), style = Meraki.type.reading, color = Meraki.colors.ink)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(stringResource(R.string.focus_break, data.settings.breakMinutes), {
                        Focus.start(ctx, data.settings.breakMinutes, null, null, breakLabel, false, isBreak = true)
                        state = Focus.state(ctx); justDone = null
                        if (sound.onBreak) startSound(state?.endsAt)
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
            MinutesPicker(listOf(15, 25, 30, 45, 50, 60, 90), minutes, { minutes = it ?: minutes }, { "$it min" }, max = 240)

            SectionLabel(stringResource(R.string.sound_section), icon = PixelIcons.Note)
            // um botão só: o painel de sons é grande e empurrava o "Começar" para muito longe
            val chosen = sound.layers.mapNotNull { Sound.byKey(it.key) }.map { stringResource(Ambience.soundName(it)) }
            PillButton(stringResource(R.string.sound_configure), { soundSheet = true }, Modifier.fillMaxWidth(), primary = false, icon = PixelIcons.Note)
            Text(
                if (chosen.isEmpty()) stringResource(R.string.sound_none_chosen) else stringResource(R.string.sound_chosen, chosen.joinToString(" · ")),
                style = Meraki.type.support, color = Meraki.colors.ink2,
            )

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
                // o pedido de notificação só existe a partir do Android 13
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                val t = target
                Focus.start(ctx, minutes, t?.practiceId, t?.projectId, t?.label ?: focusTitle, data.settings.silenceOnFocus)
                repo.updateSettings { it.copy(focusMinutes = minutes) }
                state = Focus.state(ctx); justDone = null
                startSound(state?.endsAt)
            }, Modifier.fillMaxWidth(), icon = PixelIcons.Play)
        } else {
            if (sound.layers.isNotEmpty() && running.pausedLeft == null && (!running.isBreak || sound.onBreak)) {
                SurfaceCard(padding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            stringResource(R.string.sound_playing, sound.layers.mapNotNull { Sound.byKey(it.key) }.map { stringResource(Ambience.soundName(it)) }.joinToString(" · ")),
                            style = Meraki.type.support, color = Meraki.colors.ink2,
                        )
                        if (playing) VolumeBar(sound.master, stringResource(R.string.sound_master), onChange = { sound.master = it; soundChanged(false) }, onCommit = { soundChanged(true) })
                        PillButton(
                            stringResource(if (playing) R.string.sound_turn_off else R.string.sound_turn_on),
                            { if (playing) Ambience.stop(ctx) else startSound(running.endsAt) },
                            primary = false, icon = if (playing) PixelIcons.Stop else PixelIcons.Play,
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (running.pausedLeft == null) {
                    PillButton(stringResource(R.string.focus_pause), { Focus.pause(ctx); state = Focus.state(ctx) }, primary = false, icon = PixelIcons.Pause)
                } else {
                    PillButton(stringResource(R.string.focus_resume), {
                        Focus.resume(ctx); state = Focus.state(ctx)
                        if (state?.isBreak != true || sound.onBreak) startSound(state?.endsAt)
                    }, icon = PixelIcons.Play)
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
