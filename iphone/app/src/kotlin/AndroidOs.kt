@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package android.os

import kotlin.js.js

private fun relogio(): Double = js("performance.now()")
object SystemClock { fun uptimeMillis(): Long = relogio().toLong() }
