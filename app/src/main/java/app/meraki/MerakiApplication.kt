package app.meraki

import android.app.Application
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Contêiner de dependências manual (decisão D-010). */
class MerakiApplication : Application() {
    lateinit var repository: MerakiRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = MerakiRepository(MerakiStore(filesDir), CoroutineScope(SupervisorJob()))
    }
}
