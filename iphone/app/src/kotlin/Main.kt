@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.window.ComposeViewport
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.meraki.core.model.ThemeMode
import app.meraki.core.model.VisualStyle
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.designsystem.Letras
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiTheme
import app.meraki.designsystem.ProjectPalette
import app.meraki.designsystem.UiStyle
import app.meraki.focus.Focus
import app.meraki.ui.MerakiApp
import app.meraki.web.Navegador
import app.meraki.web.Reservas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay

private fun VisualStyle.toUiStyle(): UiStyle = when (this) {
    VisualStyle.Pixel -> UiStyle.Pixel
    VisualStyle.Illustrated -> UiStyle.Illustrated
    VisualStyle.Organic -> UiStyle.Organic
}

/** A página (index.html) já abriu o cofre, conseguiu a vez de gravar e escolheu a variante antes de chegar aqui. */
fun main() {
    var faltam = Letras.nomes.size
    Letras.nomes.forEachIndexed { i, n -> Navegador.baixar("letras/$n.ttf") { b -> Letras.bytes[i + 1] = b; if (--faltam == 0) abrir() } }
}

private fun abrir() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo = MerakiRepository(MerakiStore(scope), scope)
    ProjectPalette.style = repo.data.value.settings.style.toUiStyle()
    Focus.settle(repo)
    repo.closeDays()
    ComposeViewport("app", { enableBrowserWindowInsets = true; fontFallbackUrl = "letras/reserva/" }) {
        val data by repo.data.collectAsState()
        val dark = when (data.settings.themeMode) { ThemeMode.Light -> false; ThemeMode.Dark -> true; ThemeMode.System -> isSystemInDarkTheme() }
        LaunchedEffect(Unit) { while (!withFrameNanos { Navegador.pintou() }) Unit }
        LaunchedEffect(data) { delay(1_500); Reservas.conferir(data) }
        // antes do MerakiApp, para o foco que acabou com o app fechado ser registrado antes de o dia se encerrar
        LifecycleResumeEffect(Unit) { Focus.settle(repo); onPauseOrDispose {} }
        MerakiTheme(darkTheme = dark, style = data.settings.style.toUiStyle()) {
            val fundo = Meraki.colors.ground.toArgb() and 0xFFFFFF
            SideEffect { Navegador.fundo("#" + fundo.toString(16).padStart(6, '0')) }
            MerakiApp(repo)
        }
    }
}
