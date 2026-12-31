@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package android.widget

import android.content.Context
import kotlin.js.js

private fun aviso(t: String): Unit = js("window.MerakiApp.aviso(t)")
class Toast private constructor(private val t: String) {
    fun show() = aviso(t)
    companion object { const val LENGTH_SHORT = 0; const val LENGTH_LONG = 1
        fun makeText(c: Context, t: String, d: Int) = Toast(t); fun makeText(c: Context, id: Int, d: Int) = Toast(c.getString(id)) }
}
