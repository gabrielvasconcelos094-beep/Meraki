package java.time.format

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale

enum class TextStyle(internal val curto: Boolean) { FULL(false), FULL_STANDALONE(false), SHORT(true), SHORT_STANDALONE(true) }

internal object Nomes {
    val dias = listOf("segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado", "domingo")
    val meses = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")
}

/** Só português do Brasil, e só as letras que o Meraki usa; uma letra desconhecida para em vez de inventar. */
class DateTimeFormatter private constructor(padrao: String) {
    private val partes: List<Pair<Char?, String>> = buildList {
        var i = 0
        while (i < padrao.length) {
            val c = padrao[i]
            when {
                c == '\'' -> { val f = padrao.indexOf('\'', i + 1); add(null to padrao.substring(i + 1, f)); i = f + 1 }
                c.isLetter() -> { var j = i; while (j < padrao.length && padrao[j] == c) j++; add(c to padrao.substring(i, j)); i = j }
                else -> { add(null to c.toString()); i++ }
            }
        }
    }
    private fun n(v: Int, largura: Int) = v.toString().padStart(largura, '0')
    private fun montar(d: LocalDate?, t: LocalTime?): String = partes.joinToString("") { (c, s) ->
        when (c) {
            null -> s
            'd' -> n(d!!.dayOfMonth, s.length)
            'M' -> when (s.length) { 1, 2 -> n(d!!.monthValue, s.length); 3 -> Nomes.meses[d!!.monthValue - 1].take(3) + "."; else -> Nomes.meses[d!!.monthValue - 1] }
            'y' -> if (s.length == 2) n(d!!.year % 100, 2) else n(d!!.year, s.length)
            'E' -> if (s.length < 4) Nomes.dias[d!!.dayOfWeek.ordinal].take(3) + "." else Nomes.dias[d!!.dayOfWeek.ordinal]
            'H' -> n(t!!.hour, s.length)
            'm' -> n(t!!.minute, s.length)
            else -> error("letra de data desconhecida: $c")
        }
    }
    fun format(d: LocalDate) = montar(d, null)
    fun format(t: LocalTime) = montar(null, t)
    fun format(l: LocalDateTime) = montar(l.toLocalDate(), l.toLocalTime())
    fun format(z: ZonedDateTime) = format(z.toLocalDateTime())
    companion object {
        val ISO_LOCAL_DATE = DateTimeFormatter("yyyy-MM-dd")
        fun ofPattern(p: String, l: Locale? = null) = DateTimeFormatter(p)
    }
}
