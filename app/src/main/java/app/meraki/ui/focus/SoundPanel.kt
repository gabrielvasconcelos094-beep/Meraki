package app.meraki.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.sound.*
import app.meraki.designsystem.*
import app.meraki.focus.Ambience
import app.meraki.ui.common.*

/** Estado editável do ambiente sonoro na tela (a tela grava nas preferências ao soltar o controle). */
@Stable
class SoundDraft(layers: List<SoundLayer>, master: Int, favorites: List<SoundFavorite>, onBreak: Boolean, remembered: Map<String, Int> = emptyMap()) {
    /** Último volume de cada som, mesmo depois de ele sair da mistura. */
    var volumes by mutableStateOf(SoundMix.remember(remembered, layers))
    var layers by mutableStateOf(layers)
    var master by mutableIntStateOf(master)
    var favorites by mutableStateOf(favorites)
    var onBreak by mutableStateOf(onBreak)
    /** Um som por vez (padrão): escolher outro troca o anterior. Ligado, mistura até 8. */
    var mixing by mutableStateOf(layers.size > 1)
}

@Composable
private fun groupName(g: SoundGroup) = stringResource(
    when (g) {
        SoundGroup.Rain -> R.string.sound_group_rain
        SoundGroup.Water -> R.string.sound_group_water
        SoundGroup.Outdoors -> R.string.sound_group_outdoors
        SoundGroup.Animals -> R.string.sound_group_animals
        SoundGroup.Noise -> R.string.sound_group_noise
        SoundGroup.City -> R.string.sound_group_city
        SoundGroup.Home -> R.string.sound_group_home
        SoundGroup.Music -> R.string.sound_group_music
    },
)

/**
 * Painel "Ambiente sonoro": grupos, sons (até 8 ao mesmo tempo), volume de cada um e geral,
 * combinações favoritas e prévia. [changed] avisa a tela para gravar e atualizar o som que toca.
 */
@Composable
fun SoundPanel(draft: SoundDraft, previewing: Boolean, onPreview: () -> Unit, audition: () -> Unit, changed: (commit: Boolean) -> Unit) {
    val c = Meraki.colors
    var group by remember { mutableStateOf(draft.layers.firstOrNull()?.let { Sound.byKey(it.key)?.group } ?: SoundGroup.Rain) }
    var full by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // deixa prontos, em segundo plano, os sons do grupo à vista: escolher um já toca sem espera
    LaunchedEffect(group) { Ambience.warm(ctx, Sound.entries.filter { it.group == group }.take(4)) }
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    SurfaceCard(padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.sound_help), style = Meraki.type.support, color = c.ink2)

            // combinações guardadas com sons que saíram do catálogo perdem só esses sons
            val favorites = draft.favorites.map { it to SoundMix.clean(it.layers) }.filter { it.second.isNotEmpty() }
            if (favorites.isNotEmpty()) {
                FieldLabel(stringResource(R.string.sound_favorites))
                ChipRow {
                    favorites.forEach { (fav, layers) ->
                        Chip(fav.name, draft.layers == layers, { draft.layers = layers; draft.mixing = layers.size > 1; full = false; changed(true); audition() })
                    }
                }
            }

            WrapChips {
                Chip(stringResource(R.string.sound_none), draft.layers.isEmpty(), { draft.layers = emptyList(); full = false; changed(true) })
                SoundGroup.entries.forEach { g -> Chip(groupName(g), g == group, { group = g }) }
            }
            SubLevel(1) { WrapChips {
                Sound.entries.filter { it.group == group }.forEach { s ->
                    val on = SoundMix.has(draft.layers, s)
                    val label = stringResource(Ambience.soundName(s))
                    Chip(label, on, {
                        if (draft.mixing) {
                            if (!SoundMix.canAdd(draft.layers, s)) full = true
                            else { full = false; draft.layers = SoundMix.toggle(draft.layers, s, draft.volumes); changed(true); audition() }
                        } else {
                            // um som por vez: o novo toma o lugar do anterior e já toca; tocar no mesmo desliga
                            full = false
                            draft.layers = SoundMix.pick(draft.layers, s, draft.volumes)
                            changed(true); audition()
                        }
                    }, level = 1)
                }
            } }
            ToggleRow(stringResource(R.string.sound_mix), stringResource(R.string.sound_mix_help), draft.mixing) { on ->
                draft.mixing = on
                if (!on && draft.layers.size > 1) { draft.layers = draft.layers.take(1); changed(true) }
                full = false
            }
            if (full) Text(stringResource(R.string.sound_full), style = Meraki.type.caption, color = c.ink2)

            draft.layers.forEach { layer -> Sound.byKey(layer.key)?.let { s -> key(layer.key) {
                val label = stringResource(Ambience.soundName(s))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(label, style = Meraki.type.label, color = c.ink, modifier = Modifier.width(112.dp), maxLines = 2)
                    VolumeBar(layer.volume, stringResource(R.string.sound_volume_of, label), Modifier.weight(1f),
                        onChange = { v -> draft.layers = SoundMix.setVolume(draft.layers, s, v); draft.volumes = SoundMix.remember(draft.volumes, draft.layers); changed(false) }, onCommit = { changed(true) })
                }
            } } }
            if (draft.layers.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.sound_master), style = Meraki.type.label, color = c.ink2, modifier = Modifier.width(112.dp), maxLines = 2)
                    VolumeBar(draft.master, stringResource(R.string.sound_master), Modifier.weight(1f),
                        onChange = { v -> draft.master = v; changed(false) }, onCommit = { changed(true) })
                }
                ToggleRow(stringResource(R.string.sound_on_break), null, draft.onBreak) { draft.onBreak = it; changed(true) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        stringResource(if (previewing) R.string.sound_stop_listen else R.string.sound_listen), onPreview,
                        primary = false, icon = if (previewing) PixelIcons.Stop else PixelIcons.Play,
                    )
                    if (draft.favorites.size < SoundMix.MAX_FAVORITES) PillButton(stringResource(R.string.sound_save_favorite), { naming = !naming }, primary = false, icon = PixelIcons.Add)
                }
                if (naming) {
                    MerakiTextField(name, { name = it.take(30) }, stringResource(R.string.sound_favorite_name), singleLine = true)
                    PillButton(stringResource(R.string.sound_favorite_save), {
                        draft.favorites = SoundMix.saveFavorite(draft.favorites, name, draft.layers)
                        name = ""; naming = false; changed(true)
                    }, enabled = name.isNotBlank())
                }
            }
            val applied = draft.favorites.firstOrNull { SoundMix.clean(it.layers) == draft.layers }
            if (applied != null) {
                PillButton(stringResource(R.string.sound_favorite_remove, applied.name), {
                    draft.favorites = draft.favorites - applied; changed(true)
                }, primary = false, danger = true, icon = PixelIcons.Delete)
            }
        }
    }
}

/** Controle de volume: barra tocável e arrastável (0–100), com passos de 5; acessível por ações de ajuste. */
@Composable
fun VolumeBar(value: Int, description: String, modifier: Modifier = Modifier, onChange: (Int) -> Unit, onCommit: () -> Unit) {
    val c = Meraki.colors
    var width by remember { mutableIntStateOf(1) }
    // Os gestos rodam numa corrotina que guarda a primeira versão dos callbacks; estas leituras pegam sempre a atual,
    // senão a barra poderia continuar mexendo no som que ocupava a linha antes (e parecer travada).
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    fun at(x: Float) = ((x / width * 100f) / 5f).toInt().times(5).coerceIn(0, 100)
    val shape = if (Meraki.isPixel) RoundedCornerShape(4.dp) else RoundedCornerShape(50)
    Box(
        modifier
            .height(40.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(value / 100f, 0f..1f, 19)
                stateDescription = "$value%"
                setProgress { target -> onChange((target * 100).toInt().coerceIn(0, 100)); onCommit(); true }
            }
            .pointerInput(Unit) { detectTapGestures { p -> change(at(p.x)); commit() } }
            .pointerInput(Unit) { detectDragGestures(onDragEnd = { commit() }, onDragCancel = { commit() }) { ev, _ -> ev.consume(); change(at(ev.position.x)) } }
            .onSizeChanged { width = it.width.coerceAtLeast(1) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(12.dp).clip(shape).background(c.sunken)) {
            Box(Modifier.fillMaxWidth(value / 100f).fillMaxHeight().background(c.brand))
        }
    }
}
