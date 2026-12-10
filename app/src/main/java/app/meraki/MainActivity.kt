package app.meraki

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
            MerakiTheme(style = data.settings.style.toUiStyle()) { MerakiApp(repository, open = open.value) }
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
