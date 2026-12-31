package android.graphics
class Bitmap(val px: IntArray, val w: Int, val h: Int) { object Config { val ARGB_8888 = 1 }
    companion object { fun createBitmap(px: IntArray, w: Int, h: Int, c: Int) = Bitmap(px, w, h) } }
