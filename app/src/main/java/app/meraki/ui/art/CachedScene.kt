package app.meraki.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Onde as cenas são pintadas. Os testes de tela trocam por um que pinta na hora. */
val LocalScenePainter = staticCompositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }

/** As últimas cenas pintadas: voltar a uma aba não pinta de novo. Só um punhado, para não pesar na memória. */
private object SceneCache {
    private val map = object : LinkedHashMap<List<Any?>, ImageBitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any?>, ImageBitmap>?) = size > 4
    }
    @Synchronized fun get(key: List<Any?>): ImageBitmap? = map[key]
    @Synchronized fun put(key: List<Any?>, image: ImageBitmap) { map[key] = image }
}

/**
 * Uma cena parada, pintada uma vez numa imagem do tamanho exato e fora da linha principal: são
 * milhares de folhas e lâminas de grama, o que travaria a abertura da tela e, com algo animado por
 * cima, cada quadro. Enquanto a nova não fica pronta, a anterior continua à vista.
 * [keys] é tudo de que o desenho depende (com o nome da cena primeiro).
 */
@Composable
fun CachedScene(vararg keys: Any?, modifier: Modifier = Modifier, draw: DrawScope.() -> Unit) {
    val painter = LocalScenePainter.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val key = keys.toList() + size
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    val ready = SceneCache.get(key)
    LaunchedEffect(key) {
        if (size.width <= 0 || size.height <= 0) return@LaunchedEffect
        // é só enfeite: num aparelho sem memória para a imagem, a tela segue sem ela em vez de fechar
        image = SceneCache.get(key)
            ?: withContext(painter) { try { paint(size, draw) } catch (_: OutOfMemoryError) { null } }?.also { SceneCache.put(key, it) }
    }
    Canvas(modifier.onSizeChanged { size = it }) {
        (ready ?: image)?.let { drawImage(it, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt())) }
    }
}

private fun paint(size: IntSize, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(size.width, size.height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(size.width.toFloat(), size.height.toFloat()), draw)
    return image
}
