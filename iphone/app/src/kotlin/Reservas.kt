package app.meraki.web

import android.graphics.Typeface
import app.meraki.core.model.MerakiData

/**
 * Letras de reserva (emojis e símbolos) para o PDF e a imagem do jardim. A tela cuida das suas sozinha; aqui elas só são
 * carregadas se algum nome tem um caractere que as letras do app não têm. Vêm do próprio pacote, nunca de fora.
 */
object Reservas {
    private var pedidas = false
    fun conferir(d: MerakiData) {
        if (pedidas) return
        val nomes = d.areas.map { it.name } + d.projects.map { it.name } + d.practices.flatMap { listOf(it.title, it.abbr) }
        if (nomes.none { n -> n.any { it.code >= 0x2190 } }) return
        pedidas = true
        val lista = app.meraki.LETRAS_RESERVA; val prontas = arrayOfNulls<Typeface>(lista.size); var faltam = lista.size
        fun fim() { if (--faltam == 0) Typeface.reservas = prontas.filterNotNull() }
        lista.forEachIndexed { i, n -> Navegador.baixar("letras/reserva/$n", { fim() }) { b -> prontas[i] = runCatching { Typeface.deBytes(b) }.getOrNull(); fim() } }
    }
}
