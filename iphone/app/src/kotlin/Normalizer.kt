@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package java.text

import kotlin.js.js

private fun nfd(s: String): String = js("s.normalize('NFD')")
object Normalizer { enum class Form { NFD }; fun normalize(s: String, f: Form) = nfd(s) }
