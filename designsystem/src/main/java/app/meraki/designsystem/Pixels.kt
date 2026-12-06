package app.meraki.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Uma pequena tela de pixels em memória. Tudo o que é ilustração no Meraki (plantas, vasos,
 * canteiros, o jardim, os ícones) é desenhado aqui em baixa resolução e depois ampliado sem
 * suavização, para manter o aspecto de pixel art.
 */
class PixelCanvas(val width: Int, val height: Int) {
    val pixels = IntArray(width * height)

    fun inside(x: Int, y: Int) = x in 0 until width && y in 0 until height
    operator fun get(x: Int, y: Int): Int = if (inside(x, y)) pixels[y * width + x] else 0
    operator fun set(x: Int, y: Int, c: Int) {
        if (inside(x, y)) pixels[y * width + x] = c
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
        for (j in y until y + h) for (i in x until x + w) this[i, j] = c
    }

    fun hline(x0: Int, x1: Int, y: Int, c: Int) { for (i in minOf(x0, x1)..maxOf(x0, x1)) this[i, y] = c }
    fun vline(x: Int, y0: Int, y1: Int, c: Int) { for (j in minOf(y0, y1)..maxOf(y0, y1)) this[x, j] = c }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
        var x = x0; var y = y0
        val dx = abs(x1 - x0); val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        while (true) {
            this[x, y] = c
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) { err += dy; x += sx }
            if (e2 <= dx) { err += dx; y += sy }
        }
    }

    /** Elipse cheia centrada em (cx, cy) com raios em pixels (aceita meios pixels). */
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, c: Int) {
        val x0 = floor(cx - rx).toInt(); val x1 = floor(cx + rx).toInt()
        val y0 = floor(cy - ry).toInt(); val y1 = floor(cy + ry).toInt()
        for (j in y0..y1) for (i in x0..x1) {
            val nx = (i + 0.5f - cx) / rx; val ny = (j + 0.5f - cy) / ry
            if (nx * nx + ny * ny <= 1f) this[i, j] = c
        }
    }

    /** Desenha um sprite em texto: cada caractere é uma cor da paleta; '.' é transparente. */
    fun sprite(x: Int, y: Int, rows: List<String>, palette: Map<Char, Int>, flip: Boolean = false) {
        rows.forEachIndexed { j, row ->
            row.forEachIndexed { i, ch ->
                val c = palette[ch] ?: return@forEachIndexed
                this[if (flip) x + row.length - 1 - i else x + i, y + j] = c
            }
        }
    }

    /** Copia outra camada por cima, com contorno de 1 pixel na cor [outline] (se houver). */
    fun draw(layer: PixelCanvas, outline: Int? = null, dx: Int = 0, dy: Int = 0) {
        if (outline != null) {
            for (j in -1..layer.height) for (i in -1..layer.width) {
                if (layer[i, j] != 0) continue
                if (layer[i - 1, j] != 0 || layer[i + 1, j] != 0 || layer[i, j - 1] != 0 || layer[i, j + 1] != 0) this[i + dx, j + dy] = outline
            }
        }
        for (j in 0 until layer.height) for (i in 0 until layer.width) {
            val c = layer[i, j]
            if (c != 0) this[i + dx, j + dy] = c
        }
    }

    fun toImageBitmap(): ImageBitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

fun Color.px(): Int = toArgb()
fun px(hex: Long): Int = (hex or 0xFF000000).toInt()

/** Mistura duas cores ARGB. */
fun mix(a: Int, b: Int, t: Float): Int {
    fun ch(s: Int) = (((a shr s) and 0xFF) * (1 - t) + ((b shr s) and 0xFF) * t).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

fun darker(c: Int, t: Float = 0.25f) = mix(c, 0xFF1E1410.toInt(), t)
fun lighter(c: Int, t: Float = 0.3f) = mix(c, 0xFFFFFBEF.toInt(), t)

/**
 * Mostra uma imagem de pixels ampliada por um fator inteiro, centrada e sem suavização.
 * [align] 0 = topo, 1 = base (vertical).
 */
@Composable
fun PixelImage(image: ImageBitmap, modifier: Modifier = Modifier, alignBottom: Boolean = false) {
    Canvas(modifier) {
        val scale = maxOf(1, minOf(size.width / image.width, size.height / image.height).toInt())
        val w = image.width * scale
        val h = image.height * scale
        val left = ((size.width - w) / 2).toInt()
        val top = if (alignBottom) (size.height - h).toInt() else ((size.height - h) / 2).toInt()
        drawImage(image, dstOffset = IntOffset(left, top), dstSize = IntSize(w, h), filterQuality = FilterQuality.None)
    }
}

/** Desenha uma ilustração de pixels gerada sob demanda (memorizada pela chave). */
@Composable
fun PixelArt(key: Any, width: Int, height: Int, modifier: Modifier = Modifier, alignBottom: Boolean = false, draw: PixelCanvas.() -> Unit) {
    val image = remember(key) { PixelCanvas(width, height).apply(draw).toImageBitmap() }
    PixelImage(image, modifier, alignBottom)
}
