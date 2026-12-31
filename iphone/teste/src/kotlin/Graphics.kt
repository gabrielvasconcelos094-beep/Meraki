package androidx.compose.ui.graphics
import org.jetbrains.skia.*
fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap {
    val b = ByteArray(w * h * 4); for (i in px.indices) { val c = px[i]; b[i * 4] = c.toByte(); b[i * 4 + 1] = (c shr 8).toByte(); b[i * 4 + 2] = (c shr 16).toByte(); b[i * 4 + 3] = (c ushr 24).toByte() }
    val s = org.jetbrains.skia.Bitmap(); s.installPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL), b, w * 4); return s.asComposeImageBitmap()
}
