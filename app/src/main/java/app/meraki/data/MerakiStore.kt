package app.meraki.data

import android.util.AtomicFile
import app.meraki.core.model.MerakiData
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

val MerakiJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Guarda todo o conteúdo num único JSON (decisão D-013), com escrita atômica: ou o arquivo novo
 * fica completo, ou o anterior continua intacto. Um arquivo ilegível é preservado ao lado,
 * nunca sobrescrito em silêncio.
 */
class MerakiStore(private val dir: File) {
    private val file = AtomicFile(File(dir, "meraki.json"))

    fun load(): MerakiData {
        val base = file.baseFile
        if (!base.exists()) return MerakiData()
        return try {
            app.meraki.core.model.Migrations.upgrade(MerakiJson.decodeFromString(MerakiData.serializer(), file.readFully().decodeToString()))
        } catch (e: Exception) {
            base.copyTo(File(dir, "meraki-ilegivel-${System.currentTimeMillis()}.json"), overwrite = false)
            MerakiData()
        }
    }

    @Synchronized
    fun save(data: MerakiData) {
        val out = file.startWrite()
        try {
            out.write(MerakiJson.encodeToString(MerakiData.serializer(), data).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    /** Cópia de segurança feita antes de uma restauração substituir tudo. */
    fun snapshot(data: MerakiData, name: String) {
        File(dir, name).writeText(MerakiJson.encodeToString(MerakiData.serializer(), data))
    }
}
