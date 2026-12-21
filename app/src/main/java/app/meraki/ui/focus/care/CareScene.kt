package app.meraki.ui.focus.care

import app.meraki.ui.art.cachedScene
import app.meraki.designsystem.OrganicScenes
import androidx.compose.ui.geometry.Offset
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.meraki.core.model.CareAct
import app.meraki.core.model.CareStep
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelImage
import app.meraki.designsystem.SpeciesLook
import app.meraki.designsystem.SpeciesPlant
import kotlinx.coroutines.delay
import kotlin.math.sin

/** O usuário desligou as animações do sistema? Então a cena mostra um quadro parado de cada ato. */
@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember(ctx) { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
}

/**
 * Relógio da cena: só corre com [active] e com o app visível (parado no `onStop`, sem custo com a tela
 * apagada). [intervalMs] é o ritmo dos quadros (vetor ≈ 50 ms; pixel ≈ 140 ms).
 */
@Composable
fun rememberCareClock(active: Boolean, intervalMs: Long): State<Long> {
    val clock = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(active, intervalMs) {
        if (!active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { clock.longValue = SystemClock.uptimeMillis(); delay(intervalMs) }
        }
    }
    return clock
}

/**
 * A cena de cuidado da planta durante o foco (D-046). [look] é **exatamente** o desenho da planta da
 * área (nunca alterado pela sessão); nulo = atividade sem planta (canteiro vazio). [time] gira os
 * movimentos; os testes passam um valor fixo. Cada estilo tem a sua linguagem.
 */
@Composable
fun CareScene(look: SpeciesLook?, step: CareStep, time: () -> Long, moving: Boolean, description: String, modifier: Modifier = Modifier) {
    val night = Meraki.colors.isDark
    Box(modifier.clearAndSetSemantics { contentDescription = description }) {
        if (Meraki.isPixel) PixelScene(look, step, time, moving, night) else VectorScene(look, step, time, moving, night, Meraki.isIllustrated)
    }
}

// ---------- vetorial: Orgânico e Jardim ilustrado ----------

@Composable
private fun VectorScene(look: SpeciesLook?, step: CareStep, time: () -> Long, moving: Boolean, night: Boolean, tropical: Boolean) {
    val pal = when {
        tropical && night -> VPals.tropicalNight; tropical -> VPals.tropicalDay; night -> VPals.organicNight; else -> VPals.organicDay
    }
    val crown = remember(look) { Crown.of(look) }
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(CareGrid.W / CareGrid.H).clipToBounds()) {
        Box(
            Modifier.fillMaxSize().cachedScene(night, tropical) {
                val u = size.width / CareGrid.W
                if (tropical) OrganicScenes.focusYard(this, night, Offset(CareGrid.CX * u, CareGrid.GROUND * u), 30f * u)
                else CareVector.backdrop(this, pal, night)
            },
        )
        if (look == null) {
            Canvas(Modifier.fillMaxSize()) { CareVector.emptyBed(this, pal) }
        } else {
            val swayAmp = when (step.act) { CareAct.Breeze -> 1.6f; CareAct.Rest -> 0.35f; else -> 0.6f }
            SpeciesPlant(
                look,
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = maxHeight * (CareGrid.PLANT_BOTTOM_MARGIN / CareGrid.H))
                    .size(maxWidth * (CareGrid.PLANT_W / CareGrid.W), maxHeight * (CareGrid.PLANT_H / CareGrid.H))
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0.98f)
                        if (moving) rotationZ = sin(time() * 0.0011f) * swayAmp
                    },
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            CareVector.overlay(this, pal, step, crown, if (moving) time() else 0L, night, tropical, look != null, moving)
        }
    }
}

// ---------- pixel ----------

private object PixelCache {
    private val map = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 120
    }
    @Synchronized fun get(key: String, make: () -> ImageBitmap): ImageBitmap = map.getOrPut(key, make)
}

@Composable
private fun PixelScene(look: SpeciesLook?, step: CareStep, time: () -> Long, moving: Boolean, night: Boolean) {
    val frame by remember { derivedStateOf { if (moving) (time() / 140L).toInt() else 0 } }
    val crown = remember(look) { CarePixel.crown(Crown.of(look)) }
    val tq = (step.fraction * 40).toInt()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val s = with(density) { (maxWidth.toPx() / CarePixel.W).toInt().coerceAtLeast(1) }
        val w = with(density) { (CarePixel.W * s).toDp() }
        val h = with(density) { (CarePixel.H * s).toDp() }
        val stageKey = "${look?.species}${look?.stage}"
        Box(Modifier.size(w, h).align(Alignment.TopCenter)) {
            PixelImage(PixelCache.get("bg$night") { CarePixel.backdrop(night).toImageBitmap() }, Modifier.fillMaxSize())
            if (look == null) PixelImage(PixelCache.get("bed") { CarePixel.emptyBed().toImageBitmap() }, Modifier.fillMaxSize())
            if (look != null && step.act == CareAct.Light) {
                val behind = remember(night, stageKey, frame) { CarePixel.behind(step, frame, crown, night).toImageBitmap() }
                PixelImage(behind, Modifier.fillMaxSize())
            }
            if (look != null) {
                SpeciesPlant(look, Modifier.offset(with(density) { (16 * s).toDp() }, with(density) { (CarePixel.PLANT_TOP * s).toDp() }).size(with(density) { (CarePixel.PLANT_W * s).toDp() }, with(density) { (CarePixel.PLANT_H * s).toDp() }))
            }
            val front = remember(step.act, night, stageKey, moving, frame, tq) { CarePixel.front(step, frame, crown, night, moving).toImageBitmap() }
            PixelImage(front, Modifier.fillMaxSize())
        }
    }
}
