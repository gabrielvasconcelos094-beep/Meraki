package app.meraki.data

import android.util.AtomicFile
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Migrations
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId

val MerakiJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** O que aconteceu ao abrir um arquivo de dados ilegível; fica gravado até a pessoa ler o aviso. */
sealed interface LoadNotice {
    /** O conteúdo voltou de uma cópia automática feita em [from]. */
    data class Recovered(val from: Instant) : LoadNotice
    /** Não havia cópia legível: o app abriu vazio, e o arquivo original foi preservado. */
    data object Lost : LoadNotice
}

/** Uma cópia automática guardada no aparelho. */
data class LocalCopy(val file: File, val at: Instant)

/**
 * Guarda todo o conteúdo num único JSON (decisão D-013), com escrita atômica: ou o arquivo novo
 * fica completo, ou o anterior continua intacto.
 *
 * Antes da primeira gravação de cada dia, e depois no máximo de hora em hora, o arquivo em uso é copiado para [copies]
 * (D-061): as cópias de [DAILY_COPIES] dias e a mais recente. Um arquivo ilegível nunca é sobrescrito em silêncio: ele é
 * posto de lado, o conteúdo volta da cópia legível mais nova e o app avisa ([notice]).
 *
 * [copies] fica fora do Auto Backup do Android, cujo limite de 25 MB é do arquivo principal.
 */
class MerakiStore(
    private val dir: File,
    private val copies: File = File(dir, "copias"),
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val file = AtomicFile(File(dir, "meraki.json"))
    private val noticeFile = File(dir, "aviso-dados")
    private val recent get() = File(copies, "recente.json")

    private fun read(f: File): MerakiData = decode(f.readBytes())
    private fun decode(bytes: ByteArray): MerakiData = Migrations.upgrade(MerakiJson.decodeFromString(MerakiData.serializer(), bytes.decodeToString()))

    @Synchronized
    fun load(): MerakiData {
        val base = file.baseFile
        // Sem arquivo e sem cópias, é a primeira vez. Sem arquivo mas com cópias, uma recuperação foi interrompida no meio.
        if (!base.exists() && localCopies().isEmpty()) return MerakiData()
        if (base.exists()) try {
            return decode(file.readFully())
        } catch (e: Exception) {
            // Renomear não pede espaço em disco; assim nada do que vier depois escreve por cima do original.
            val aside = File(dir, "meraki-ilegivel-${now().toEpochMilli()}.json")
            if (!base.renameTo(aside)) base.copyTo(aside, overwrite = true)
        }
        for (copy in localCopies()) {
            val data = runCatching { read(copy.file) }.getOrNull() ?: continue
            runCatching { noticeFile.writeText(copy.at.toEpochMilli().toString()) }
            runCatching { write(data) }
            return data
        }
        runCatching { noticeFile.writeText("") }
        return MerakiData()
    }

    @Synchronized
    fun save(data: MerakiData) {
        runCatching { keepCopy() } // a cópia é um extra: sem espaço para ela, o conteúdo ainda tenta ser gravado
        write(data)
    }

    private fun write(data: MerakiData) {
        val out = file.startWrite()
        try {
            out.write(MerakiJson.encodeToString(MerakiData.serializer(), data).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    /** O arquivo em uso, como estava antes da gravação que vem aí. */
    private fun keepCopy() {
        val base = file.baseFile
        if (!base.exists()) return
        val at = now()
        val day = File(copies, "dia-${at.atZone(zone()).toLocalDate()}.json")
        if (!day.exists()) copyWhole(base, day)
        val age = at.toEpochMilli() - recent.lastModified()
        if (!recent.exists() || age !in 0..RECENT_MILLIS) copyWhole(base, recent)
        copies.listFiles { f -> f.name.startsWith("dia-") }.orEmpty().sortedByDescending { it.name }.drop(DAILY_COPIES).forEach { it.delete() }
    }

    /** Copia para um nome provisório e só então troca: uma cópia pela metade nunca toma o lugar de uma boa. */
    private fun copyWhole(from: File, to: File) {
        copies.mkdirs()
        val part = File(copies, to.name + ".parte")
        try {
            from.copyTo(part, overwrite = true)
            part.setLastModified(now().toEpochMilli())
            if (!part.renameTo(to)) throw IOException("rename")
        } finally {
            part.delete()
        }
    }

    /** As cópias guardadas, da mais nova para a mais antiga. */
    fun localCopies(): List<LocalCopy> =
        copies.listFiles { f -> f.name == recent.name || f.name.startsWith("dia-") && f.name.endsWith(".json") }.orEmpty()
            .map { LocalCopy(it, Instant.ofEpochMilli(it.lastModified())) }
            .sortedByDescending { it.at }

    /** O conteúdo de uma cópia; nulo se ela não puder ser lida. */
    fun readCopy(copy: LocalCopy): MerakiData? = runCatching { read(copy.file) }.getOrNull()

    fun notice(): LoadNotice? {
        if (!noticeFile.exists()) return null
        val at = runCatching { noticeFile.readText().trim().toLongOrNull() }.getOrNull()
        return if (at != null) LoadNotice.Recovered(Instant.ofEpochMilli(at)) else LoadNotice.Lost
    }

    fun dismissNotice() { noticeFile.delete() }

    /** Cópia feita antes de uma restauração substituir tudo; ficam as [SNAPSHOTS] últimas. */
    @Synchronized
    fun snapshot(data: MerakiData, name: String) {
        val part = File(dir, "$name.parte")
        try {
            part.writeText(MerakiJson.encodeToString(MerakiData.serializer(), data))
            if (!part.renameTo(File(dir, name))) throw IOException("rename")
        } finally {
            part.delete()
        }
        dir.listFiles { f -> f.name.startsWith("antes-da-restauracao-") && f.name.endsWith(".json") }.orEmpty()
            .sortedByDescending { it.name }.drop(SNAPSHOTS).forEach { it.delete() }
    }

    companion object {
        const val DAILY_COPIES = 7
        const val SNAPSHOTS = 3
        private const val RECENT_MILLIS = 60 * 60 * 1000L
    }
}
