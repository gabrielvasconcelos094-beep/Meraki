package app.meraki

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import app.meraki.core.model.ThemeMode
import app.meraki.core.model.VisualStyle
import app.meraki.designsystem.UiStyle
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.MerakiApp
import app.meraki.ui.OpenRequest

class MainActivity : ComponentActivity() {
    // A notificação do foco (e o widget) pedem uma tela; cada pedido é único.
    private val open = mutableStateOf<OpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = (application as MerakiApplication).repository
        if (savedInstanceState == null) open.value = request(intent)
        setContent {
            val data by repository.data.collectAsState()
            val dark = when (data.settings.themeMode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                ThemeMode.System -> isSystemInDarkTheme()
            }
            // os ícones das barras do sistema seguem o tema escolhido, não o do sistema
            DisposableEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
                onDispose {}
            }
            MerakiTheme(darkTheme = dark, style = data.settings.style.toUiStyle()) { MerakiApp(repository, open = open.value) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request(intent)?.let { open.value = it }
    }

    private fun request(intent: Intent?): OpenRequest? =
        intent?.getStringExtra(EXTRA_OPEN)?.let { OpenRequest(it, System.nanoTime()) }

    companion object {
        const val EXTRA_OPEN = "open"
    }
}

/** O estilo gravado nas configurações, no vocabulário do design system. */
fun VisualStyle.toUiStyle(): UiStyle = when (this) {
    VisualStyle.Pixel -> UiStyle.Pixel
    VisualStyle.Illustrated -> UiStyle.Illustrated
    VisualStyle.Organic -> UiStyle.Organic
}
