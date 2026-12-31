@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package app.meraki.data

import app.meraki.core.model.MerakiData
import app.meraki.core.model.Migrations
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.js.js
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

val MerakiJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** O que o app encontrou ao abrir, quando o arquivo de dados não pôde ser lido. */
sealed interface LoadNotice {
    data class Recovered(val from: Instant) : LoadNotice
    data object Lost : LoadNotice
}

/** Uma cópia automática guardada no aparelho. */
data class LocalCopy(val file: String, val at: Instant)

// O cofre é o IndexedDB, aberto e lido pela página antes de o app começar. Um lote é gravado inteiro ou não é.
private fun nomes(): String = js("window.MerakiApp.nomes()")
private fun tem(k: String): Boolean = js("window.MerakiApp.tem(k)")
private fun ler(k: String): String = js("window.MerakiApp.ler(k)")
private fun em(k: String): Double = js("window.MerakiApp.em(k)")
private fun por(k: String, v: String, em: Double): Unit = js("window.MerakiApp.por(k, v, em)")
private fun copiar(de: String, para: String, em: Double): Unit = js("window.MerakiApp.copiar(de, para, em)")
private fun tirar(k: String): Unit = js("window.MerakiApp.tirar(k)")
private fun fechar(fim: (String) -> Unit): Unit = js("window.MerakiApp.fechar(fim)")

/**
 * A versão web do arquivo de dados do Android, com as mesmas garantias: gravação inteira ou nenhuma, cópias dos últimos
 * [DAILY_COPIES] dias e da última hora, e um conteúdo ilegível nunca é sobrescrito em silêncio (D-061).
 *
 * O que [load], [snapshot] e [dismissNotice] deixam por fazer vai junto na próxima gravação, no mesmo lote: assim uma
 * restauração só substitui os dados se a cópia de segurança também couber.
 */
class MerakiStore(
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val fazer = mutableListOf<() -> Unit>()
    private val vez = Mutex()
    private var avisoVisto = false

    private fun decode(t: String): MerakiData = Migrations.upgrade(MerakiJson.decodeFromString(MerakiData.serializer(), t))
    private fun encode(d: MerakiData) = MerakiJson.encodeToString(MerakiData.serializer(), d)
    private fun chaves(prefixo: String) = nomes().split('\n').filter { it.startsWith(prefixo) }

    fun load(): MerakiData {
        if (!tem(DADOS) && localCopies().isEmpty()) return MerakiData()
        if (tem(DADOS)) try {
            return decode(ler(DADOS))
        } catch (e: Exception) {
            val t = now().toEpochMilli()
            fazer += { copiar(DADOS, "ilegivel:$t", t.toDouble()) }
        }
        for (copy in localCopies()) {
            val data = readCopy(copy) ?: continue
            fazer += { por(AVISO, copy.at.toEpochMilli().toString(), 0.0); por(DADOS, encode(data), 0.0) }
            aviso = LoadNotice.Recovered(copy.at)
            despejar()
            return data
        }
        fazer += { por(AVISO, "", 0.0); tirar(DADOS) }
        aviso = LoadNotice.Lost
        despejar()
        return MerakiData()
    }
    private var aviso: LoadNotice? = null

    /** Grava já o que ficou por fazer; se falhar, a próxima gravação tenta de novo. */
    private fun despejar() { scope.launch { runCatching { lote {} } } }

    private suspend fun lote(mais: () -> Unit) = vez.withLock {
        val agora = fazer.toList()
        agora.forEach { it() }
        mais()
        val erro = suspendCoroutine { c -> fechar { c.resume(it) } }
        if (erro.isNotEmpty()) throw IllegalStateException(erro)
        fazer.subList(0, agora.size).clear()
    }

    suspend fun save(data: MerakiData) {
        val texto = encode(data)
        lote { keepCopy(); por(DADOS, texto, 0.0) }
    }

    /** Os dados em uso, como estavam antes da gravação que vem aí. */
    private fun keepCopy() {
        if (!tem(DADOS)) return
        val at = now(); val ms = at.toEpochMilli().toDouble()
        val dia = DIA + at.atZone(zone()).toLocalDate()
        if (!tem(dia)) copiar(DADOS, dia, ms)
        if (!tem(RECENTE) || ms - em(RECENTE) !in 0.0..RECENT_MILLIS) copiar(DADOS, RECENTE, ms)
        (chaves(DIA) + dia).distinct().sortedDescending().drop(DAILY_COPIES).forEach { tirar(it) }
    }

    /** As cópias guardadas, da mais nova para a mais antiga. */
    fun localCopies(): List<LocalCopy> = chaves("copia:").map { LocalCopy(it, Instant.ofEpochMilli(em(it).toLong())) }.sortedByDescending { it.at }

    fun readCopy(copy: LocalCopy): MerakiData? = runCatching { decode(ler(copy.file)) }.getOrNull()

    fun notice(): LoadNotice? {
        aviso?.let { return it }
        if (avisoVisto || !tem(AVISO)) return null
        return ler(AVISO).trim().toLongOrNull()?.let { LoadNotice.Recovered(Instant.ofEpochMilli(it)) } ?: LoadNotice.Lost
    }

    fun dismissNotice() { avisoVisto = true; aviso = null; fazer += { tirar(AVISO) }; despejar() }

    /** Cópia feita antes de uma restauração substituir tudo; vai no mesmo lote que ela. Ficam as [SNAPSHOTS] últimas. */
    fun snapshot(data: MerakiData, name: String) {
        val texto = encode(data); val ms = now().toEpochMilli().toDouble()
        fazer += {
            por(name, texto, ms)
            (chaves(ANTES) + name).distinct().sortedDescending().drop(SNAPSHOTS).forEach { tirar(it) }
        }
    }

    companion object {
        const val DAILY_COPIES = 7
        const val SNAPSHOTS = 3
        private const val RECENT_MILLIS = 60 * 60 * 1000.0
        private const val DADOS = "dados"
        private const val AVISO = "aviso"
        private const val DIA = "copia:dia-"
        private const val RECENTE = "copia:recente"
        private const val ANTES = "antes-da-restauracao-"
    }
}
