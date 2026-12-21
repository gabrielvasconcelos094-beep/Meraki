package app.meraki.ui.art

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Uma cena parada, pintada uma vez numa imagem do tamanho exato. As cenas têm milhares de folhas e
 * lâminas de grama; sem isto, qualquer animação por cima faria tudo ser desenhado de novo a cada quadro.
 * [keys] é tudo de que o desenho depende.
 */
@Composable
fun Modifier.cachedScene(vararg keys: Any?, draw: DrawScope.() -> Unit): Modifier = then(
    // o modificador é lembrado: recompor (o relógio do Foco, a cada segundo) não repinta a cena
    remember(*keys) {
        Modifier.drawWithCache {
            val w = size.width.toInt(); val h = size.height.toInt()
            if (w <= 0 || h <= 0) return@drawWithCache onDrawBehind { }
            val image = paint(w, h, draw)
            onDrawBehind { drawImage(image) }
        }
    },
)

private fun CacheDrawScope.paint(w: Int, h: Int, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(w, h)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(image), size, draw)
    return image
}
