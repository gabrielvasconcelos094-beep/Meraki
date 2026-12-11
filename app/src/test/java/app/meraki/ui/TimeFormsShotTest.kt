package app.meraki.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.meraki.core.model.*
import app.meraki.designsystem.MerakiTheme
import app.meraki.ui.editors.PracticeForm
import app.meraki.ui.editors.TaskForm
import app.meraki.ui.common.MinutesPicker
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Formulários com horário (início e término) e minutos exatos, em tela estreita. Vai para build/preview. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1400dp-xxhdpi")
class TimeFormsShotTest {
    @get:Rule val compose = createComposeRule()

    @Test fun practiceWithDailySlots() {
        val p = SampleData.data.practices.first().copy(rhythm = Rhythm(RhythmKind.Daily, 1, emptySet()), slots = (1..7).map { Slot(it, if (it == 5) 23 * 60 + 30 else 11 * 60 + 15, if (it == 5) 60 else 30) })
        compose.setContent { MerakiTheme(darkTheme = false) { Column(Modifier.background(app.meraki.designsystem.LightColors.surface).padding(16.dp)) { PracticeForm(SampleData.data, p, null, {}, null) } } }
        compose.onRoot().captureRoboImage("build/preview/forms-pratica-horarios.png")
    }

    @Test fun taskWithTimeAndMinutes() {
        val t = SampleData.data.tasks.first().copy(plannedDate = SampleData.today, startMinute = 9 * 60, durationMinutes = 90)
        compose.setContent {
            MerakiTheme(darkTheme = false) {
                Column(Modifier.background(app.meraki.designsystem.LightColors.surface).padding(16.dp)) {
                    TaskForm(SampleData.data, t, null, null, SampleData.today, {}, null)
                    MinutesPicker(listOf(15, 30, 45, 60, 90, 120), 37, {}, { "$it min" }, allowClear = true)
                }
            }
        }
        compose.onRoot().captureRoboImage("build/preview/forms-atividade-horario.png")
    }
}
