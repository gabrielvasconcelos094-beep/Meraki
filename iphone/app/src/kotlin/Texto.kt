package kotlin.text

import java.util.Locale

fun String.uppercase(l: Locale) = uppercase()
fun String.lowercase(l: Locale) = lowercase()

private val molde = Regex("%(?:(\\d+)\\$)?(0?)(\\d*)([sd%])")
/** Só `%s`, `%d`, `%02d` e `%%`, com ou sem posição; outra letra para em vez de sair errada na tela. */
fun String.format(vararg args: Any?): String {
    var i = 0
    val r = molde.replace(this) { m ->
        val (pos, zero, larg, tipo) = m.destructured
        if (tipo == "%") return@replace "%"
        val v = args[if (pos.isEmpty()) i++ else pos.toInt() - 1]
        if (tipo == "d") check(v is Int || v is Long) { "%d com ${v}" }
        v.toString().padStart(larg.toIntOrNull() ?: 0, if (zero.isEmpty()) ' ' else '0')
    }
    check('%' !in molde.replace(this, "")) { "formato desconhecido: $this" }
    return r
}
