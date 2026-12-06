package app.meraki

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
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
        setContent { MerakiTheme { MerakiApp(repository, open = open.value) } }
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
