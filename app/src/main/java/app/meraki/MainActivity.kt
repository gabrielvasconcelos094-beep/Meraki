package app.meraki

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.MerakiApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = (application as MerakiApplication).repository
        setContent { MerakiTheme { MerakiApp(repository) } }
    }
}
