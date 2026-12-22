package app.meraki

import android.app.Application
import app.meraki.data.MerakiRepository
import app.meraki.data.MerakiStore
import app.meraki.remind.ReminderScheduler
import app.meraki.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** Contêiner de dependências manual (decisão D-010). */
class MerakiApplication : Application() {
    lateinit var repository: MerakiRepository
        private set

    private val scope = CoroutineScope(SupervisorJob())

    /** Só os testes chamam isto (num aparelho o processo some inteiro): sem isto, o app de um teste mexeria no do seguinte. */
    override fun onTerminate() {
        scope.cancel()
        super.onTerminate()
    }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        repository = MerakiRepository(MerakiStore(filesDir, copies = java.io.File(noBackupFilesDir, "copias")), scope)
        app.meraki.designsystem.ProjectPalette.style = repository.data.value.settings.style.toUiStyle()
        repository.closeDays()
        // O widget acompanha os dados: cada mudança (já assentada) redesenha a lista do dia.
        scope.launch {
            repository.data.debounce(600).collect { data ->
                app.meraki.designsystem.ProjectPalette.style = data.settings.style.toUiStyle()
                runCatching { ReminderScheduler.refresh(this@MerakiApplication, data) }
                runCatching { TodayWidget.updateAll(this@MerakiApplication, data, repository.today()) }
            }
        }
    }
}
