package app.meraki.widget

import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import app.meraki.ui.SampleData
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.Assert.assertTrue

/**
 * O widget é desenhado fora do app (pelo launcher), que só aceita alguns tipos de componente.
 * Aplicar as RemoteViews aqui falha do mesmo jeito que no celular se o layout usar algo proibido.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class TodayWidgetTest {
    @Test fun widgetAndRowsInflateAsRemoteViews() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val parent = FrameLayout(ctx)
        TodayWidget.build(ctx, SampleData.data, SampleData.today).apply(ctx, parent)
        val rows = TodayWidget.rows(ctx, SampleData.data, SampleData.today)
        assertTrue(rows.isNotEmpty())
        rows.forEach { it.apply(ctx, parent) }
    }
}
