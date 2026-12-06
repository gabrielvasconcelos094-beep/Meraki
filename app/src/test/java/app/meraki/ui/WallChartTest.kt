package app.meraki.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import app.meraki.export.WeekPdf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Desenha o quadro semanal (o mesmo do PDF) numa imagem, para conferir o visual. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WallChartTest {
    @Test fun drawWeekChart() {
        val scale = 2f
        val bmp = Bitmap.createBitmap((WeekPdf.W * scale).toInt(), (WeekPdf.H * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp).apply { scale(scale, scale) }
        WeekPdf.draw(ApplicationProvider.getApplicationContext(), canvas, SampleData.data, SampleData.today, SampleData.today)
        File("screenshots").mkdirs()
        File("screenshots/quadro-semanal.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
