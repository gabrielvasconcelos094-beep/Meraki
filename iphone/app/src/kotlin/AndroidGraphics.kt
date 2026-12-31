package android.graphics

import app.meraki.designsystem.Letras
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.TextLine

// O pedaço de android.graphics que a imagem do jardim e o cronograma usam, sobre o mesmo motor de desenho (Skia).

object Color {
    const val TRANSPARENT = 0
    fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
    fun rgb(r: Int, g: Int, b: Int) = argb(255, r, g, b)
}

class RectF(var left: Float, var top: Float, var right: Float, var bottom: Float) {
    fun width() = right - left; fun height() = bottom - top
    fun centerX() = (left + right) / 2; fun centerY() = (top + bottom) / 2
}

class Typeface internal constructor(internal val t: org.jetbrains.skia.Typeface) {
    companion object {
        fun deBytes(b: ByteArray) = Typeface(FontMgr.default.makeFromData(Data.makeFromBytes(b))!!)
        private val feitas = HashMap<Int, Typeface>()
        fun daLetra(id: Int) = feitas.getOrPut(id) { deBytes(Letras.bytes.getValue(id)) }
        val DEFAULT by lazy { daLetra(3) }
        val DEFAULT_BOLD by lazy { daLetra(5) }
        val SANS_SERIF get() = DEFAULT
        val SERIF by lazy { daLetra(7) }
        /** Para o que as letras do app não têm (emojis, símbolos); carregada só quando preciso. */
        var reservas: List<Typeface> = emptyList()
    }
}

class Paint(flags: Int = 0) {
    enum class Style { FILL, STROKE }
    enum class Align { LEFT, CENTER, RIGHT }
    internal val p = org.jetbrains.skia.Paint().apply { isAntiAlias = flags and ANTI_ALIAS_FLAG != 0 }
    var isFilterBitmap = flags and FILTER_BITMAP_FLAG != 0
    var color: Int get() = p.color; set(v) { p.color = v }
    var alpha: Int get() = p.alpha; set(v) { p.alpha = v }
    var strokeWidth: Float get() = p.strokeWidth; set(v) { p.strokeWidth = v }
    var style = Style.FILL; set(v) { field = v; p.mode = if (v == Style.STROKE) PaintMode.STROKE else PaintMode.FILL }
    var typeface: Typeface = Typeface.DEFAULT; set(v) { field = v; f = null }
    var textSize = 12f; set(v) { field = v; f = null }
    var textAlign = Align.LEFT
    private var f: org.jetbrains.skia.Font? = null
    private fun letra(t: Typeface) = org.jetbrains.skia.Font(t.t, textSize).apply { isSubpixel = true }

    /** O texto em pedaços, cada um com a letra que o tem: a escolhida, ou uma das reservas. */
    internal fun linhas(s: String): List<TextLine> {
        val base = f ?: letra(typeface).also { f = it }
        val r = mutableListOf<TextLine>()
        val pedaco = StringBuilder(); var atual: org.jetbrains.skia.Font = base
        fun fechar() { if (pedaco.isNotEmpty()) r += TextLine.make(pedaco.toString(), atual); pedaco.clear() }
        var i = 0
        while (i < s.length) {
            val dois = s[i].isHighSurrogate() && i + 1 < s.length
            val cp = if (dois) 0x10000 + ((s[i].code - 0xD800) shl 10) + (s[i + 1].code - 0xDC00) else s[i].code
            val quer = when {
                cp == 0x200D || cp == 0xFE0F -> atual // juntam-se ao emoji anterior
                typeface.t.getUTF32Glyph(cp).toInt() != 0 -> base
                else -> Typeface.reservas.firstOrNull { it.t.getUTF32Glyph(cp).toInt() != 0 }?.let { letra(it) } ?: base
            }
            if (quer.typeface != atual.typeface) { fechar(); atual = quer }
            pedaco.append(s[i]); if (dois) pedaco.append(s[i + 1])
            i += if (dois) 2 else 1
        }
        fechar()
        return r
    }
    fun measureText(s: String): Float = linhas(s).sumOf { it.width.toDouble() }.toFloat()

    companion object { const val ANTI_ALIAS_FLAG = 1; const val FILTER_BITMAP_FLAG = 2 }
}

class Path {
    enum class Direction { CW }
    internal var r: RRect? = null
    fun addRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, d: Direction) { this.r = RRect.makeLTRB(l, t, r, b, rx, ry) }
    fun addRoundRect(q: RectF, rx: Float, ry: Float, d: Direction) = addRoundRect(q.left, q.top, q.right, q.bottom, rx, ry, d)
}

class Bitmap internal constructor(internal val b: org.jetbrains.skia.Bitmap) {
    enum class Config { ARGB_8888 }
    val width get() = b.width; val height get() = b.height
    internal fun imagem() = Image.makeFromBitmap(b)
    fun png(): ByteArray = imagem().encodeToData(EncodedImageFormat.PNG)!!.bytes
    fun jpeg(q: Int): ByteArray = imagem().encodeToData(EncodedImageFormat.JPEG, q)!!.bytes
    companion object {
        fun createBitmap(w: Int, h: Int, c: Config) = Bitmap(org.jetbrains.skia.Bitmap().apply { check(allocN32Pixels(w, h)) { "sem memória para a imagem" }; erase(0) })
        fun createBitmap(px: IntArray, w: Int, h: Int, c: Config): Bitmap {
            val d = ByteArray(w * h * 4)
            for (i in px.indices) { val v = px[i]; d[i * 4] = v.toByte(); d[i * 4 + 1] = (v shr 8).toByte(); d[i * 4 + 2] = (v shr 16).toByte(); d[i * 4 + 3] = (v ushr 24).toByte() }
            return Bitmap(org.jetbrains.skia.Bitmap().apply { installPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL), d, w * 4) })
        }
        fun createScaledBitmap(de: Bitmap, w: Int, h: Int, filter: Boolean): Bitmap {
            val para = createBitmap(w, h, Config.ARGB_8888)
            Canvas(para).c.drawImageRect(de.imagem(), Rect.makeWH(de.width.toFloat(), de.height.toFloat()), Rect.makeWH(w.toFloat(), h.toFloat()), amostra(filter), null, true)
            return para
        }
    }
}
internal fun amostra(suave: Boolean): SamplingMode = if (suave) FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR) else SamplingMode.DEFAULT

class Canvas(b: Bitmap) {
    val c = org.jetbrains.skia.Canvas(b.b)
    fun drawColor(cor: Int) { c.drawPaint(org.jetbrains.skia.Paint().apply { color = cor }) }
    fun scale(x: Float, y: Float) { c.scale(x, y) }
    fun save(): Int = c.save()
    fun restore() { c.restore() }
    fun restoreToCount(n: Int) { c.restoreToCount(n) }
    fun clipPath(p: Path) { p.r?.let { c.clipRRect(it, true) } }
    fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) { c.drawRect(Rect.makeLTRB(l, t, r, b), p.p) }
    fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, p: Paint) { if (r > l && b > t) c.drawRRect(RRect.makeLTRB(l, t, r, b, rx, ry), p.p) }
    fun drawRoundRect(q: RectF, rx: Float, ry: Float, p: Paint) = drawRoundRect(q.left, q.top, q.right, q.bottom, rx, ry, p)
    fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, p: Paint) { c.drawLine(x0, y0, x1, y1, p.p) }
    fun drawText(s: String, x: Float, y: Float, p: Paint) {
        val l = p.linhas(s); val w = l.sumOf { it.width.toDouble() }.toFloat()
        var em = when (p.textAlign) { Paint.Align.LEFT -> x; Paint.Align.CENTER -> x - w / 2; Paint.Align.RIGHT -> x - w }
        l.forEach { c.drawTextLine(it, em, y, p.p); em += it.width }
    }
    fun drawBitmap(b: Bitmap, x: Float, y: Float, p: Paint?) = drawBitmap(b, null, RectF(x, y, x + b.width, y + b.height), p)
    fun drawBitmap(b: Bitmap, src: RectF?, d: RectF, p: Paint?) {
        c.drawImageRect(b.imagem(), Rect.makeWH(b.width.toFloat(), b.height.toFloat()), Rect.makeLTRB(d.left, d.top, d.right, d.bottom), amostra(p?.isFilterBitmap == true), p?.p, true)
    }
}
