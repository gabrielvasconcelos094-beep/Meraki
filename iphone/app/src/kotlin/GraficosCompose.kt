package androidx.compose.ui.graphics

fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap = b.asComposeImageBitmap()
fun Canvas(c: android.graphics.Canvas): Canvas = c.c.asComposeCanvas()
