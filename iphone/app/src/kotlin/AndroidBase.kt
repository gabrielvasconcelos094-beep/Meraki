@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package android.content

import kotlin.js.js

/** Só o que o código copiado pede: um texto pelo número e as preferências do sistema. */
object Context {
    val contentResolver = Unit
    fun getString(id: Int, vararg args: Any): String = androidx.compose.ui.res.texto(id, args)
}
