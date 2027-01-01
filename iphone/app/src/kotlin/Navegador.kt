@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package app.meraki.web

import kotlin.js.js

private fun entregarJs(nome: String, tipo: String, tamanho: Int, ler: (Int) -> Int, fim: (String) -> Unit): Unit = js("window.MerakiApp.entregar(nome, tipo, tamanho, ler, fim)")
private fun escolherJs(fim: (String) -> Unit): Unit = js("window.MerakiApp.escolher(fim)")
private fun baixarJs(nome: String, pronto: (Int, (Int) -> Int) -> Unit, falhou: () -> Unit): Unit =
    js("fetch(nome).then(function (r) { if (!r.ok) throw 0; return r.arrayBuffer(); }).then(function (b) { var a = new Int8Array(b); return function () { pronto(a.length, function (i) { return a[i]; }); }; }).then(function (f) { f(); }, function () { falhou(); })")
private fun pintouJs(): Boolean = js("window.MerakiApp.pintou()")
private fun fundoJs(cor: String): Unit = js("window.MerakiApp.fundo(cor)")

/** A ponte com a página (index.html). */
object Navegador {
    /** Entrega um arquivo pela folha de compartilhamento. [fim] recebe "ok", "cancelado" ou "erro". */
    fun entregar(nome: String, tipo: String, bytes: ByteArray, fim: (String) -> Unit) =
        // de quatro em quatro bytes, para atravessar mais depressa
        entregarJs(nome, tipo, bytes.size, { i ->
            fun b(k: Int) = if (i + k < bytes.size) bytes[i + k].toInt() and 0xFF else 0
            b(0) or (b(1) shl 8) or (b(2) shl 16) or (b(3) shl 24)
        }, fim)
    fun escolherArquivo(fim: (String) -> Unit) = escolherJs(fim)
    /** Um arquivo do próprio pacote. */
    fun baixar(nome: String, falhou: () -> Unit = {}, pronto: (ByteArray) -> Unit) = baixarJs(nome, { n, ler -> pronto(ByteArray(n) { ler(it).toByte() }) }, falhou)
    /** Chamar dentro de um quadro: a página confere se algo foi desenhado e só então tira o aviso de abertura. Sim = já abriu. */
    fun pintou(): Boolean = pintouJs()
    fun fundo(cor: String) = fundoJs(cor)
}
