@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package android.provider

import kotlin.js.js

private fun menosMovimento(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")
object Settings { object Global {
    const val ANIMATOR_DURATION_SCALE = "animator_duration_scale"
    /** "Reduzir movimento" do iPhone vale como as animações desligadas do Android. */
    fun getFloat(r: Unit, nome: String, padrao: Float) = if (menosMovimento()) 0f else padrao
} }
