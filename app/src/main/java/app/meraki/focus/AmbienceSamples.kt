package app.meraki.focus

import android.content.Context
import app.meraki.R
import app.meraki.core.model.sound.SampleProvider
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.Synth
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Gravações em laço dos ambientes (WAV mono, 16 bits, 48 kHz, em `res/raw`). Lê o arquivo uma vez e
 * guarda em memória (~1,3 MB por som, só dos que foram usados).
 */
class AmbienceSamples(context: Context) : SampleProvider {
    private val res = context.applicationContext.resources
    private val cache = HashMap<Sound, FloatArray?>()

    @Synchronized
    override fun load(sound: Sound): FloatArray? = cache.getOrPut(sound) {
        val id = rawId(sound) ?: return@getOrPut null
        runCatching { res.openRawResource(id).use { parseWav(it.readBytes()) } }.getOrNull()
    }

    companion object {
        fun rawId(s: Sound): Int? = when (s) {
            Sound.Rain -> R.raw.amb_rain
            Sound.Forest -> R.raw.amb_forest
            Sound.Wind -> R.raw.amb_wind
            Sound.River -> R.raw.amb_river
            Sound.Ocean -> R.raw.amb_ocean
            Sound.DesertWind -> R.raw.amb_desert_wind
            Sound.Campfire -> R.raw.amb_campfire
            Sound.RainRoof -> R.raw.amb_rain_roof
            Sound.Night -> R.raw.amb_night
            Sound.CityNight -> R.raw.amb_city_night
            Sound.Cave -> R.raw.amb_cave
            Sound.Dungeon -> R.raw.amb_dungeon
            Sound.Birds -> null
        }

        /** WAV PCM de 16 bits, mono, na taxa da cadeia de áudio; qualquer outra coisa devolve nulo. */
        fun parseWav(bytes: ByteArray): FloatArray? {
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            if (bytes.size < 44 || String(bytes, 0, 4) != "RIFF" || String(bytes, 8, 4) != "WAVE") return null
            var pos = 12
            var ok = false
            while (pos + 8 <= bytes.size) {
                val tag = String(bytes, pos, 4); val size = b.getInt(pos + 4)
                val body = pos + 8
                if (tag == "fmt ") {
                    val format = b.getShort(body).toInt(); val channels = b.getShort(body + 2).toInt()
                    val rate = b.getInt(body + 4); val bits = b.getShort(body + 14).toInt()
                    ok = format == 1 && channels == 1 && bits == 16 && rate == Synth.SAMPLE_RATE
                } else if (tag == "data") {
                    if (!ok) return null
                    val n = minOf(size, bytes.size - body) / 2
                    return FloatArray(n) { b.getShort(body + it * 2) / 32768f }
                }
                pos = body + size + (size and 1)
            }
            return null
        }
    }
}
