package app.meraki.focus

import android.content.Context
import app.meraki.R
import app.meraki.core.model.sound.SampleProvider
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.Synth
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.floor

/**
 * Gravações em laço dos ambientes (OGG Vorbis mono, 32 kHz, em `res/raw`, de 10 a 60 s, ~100 KB cada).
 * O arquivo é decodificado pelo decodificador do próprio Android e passado a 48 kHz; o laço pronto fica
 * em memória (de 2 a 11 MB por som) no `LoopCache` da [Ambience]. Arquivo ausente ou que não decodifica vira silêncio.
 */
class AmbienceSamples(context: Context) : SampleProvider {
    private val res = context.applicationContext.resources

    /** Decodifica o arquivo (centenas de ms): o chamador guarda o resultado, ver `LoopCache`. */
    override fun load(sound: Sound): FloatArray? {
        val id = rawId(sound) ?: return null
        return runCatching { res.openRawResource(id).use { OggDecoder.decode(it.readBytes(), Synth.SAMPLE_RATE) } }.getOrNull()
    }

    companion object {
        fun rawId(s: Sound): Int? = when (s) {
            Sound.Rain -> R.raw.amb_rain
            Sound.HeavyRain -> R.raw.amb_heavy_rain
            Sound.RainRoof -> R.raw.amb_rain_roof
            Sound.RainWindow -> R.raw.amb_rain_window
            Sound.RainTent -> R.raw.amb_rain_tent
            Sound.RainUmbrella -> R.raw.amb_rain_umbrella
            Sound.RainPuddle -> R.raw.amb_rain_puddle
            Sound.Thunder -> R.raw.amb_thunder
            Sound.Sea -> R.raw.amb_sea
            Sound.Ocean -> R.raw.amb_ocean
            Sound.Waterfall -> R.raw.amb_waterfall
            Sound.Stream -> R.raw.amb_stream
            Sound.Drips -> R.raw.amb_drips
            Sound.Underwater -> R.raw.amb_underwater
            Sound.Wind -> R.raw.amb_wind
            Sound.Leaves -> R.raw.amb_leaves
            Sound.Chimes -> R.raw.amb_chimes
            Sound.Snow -> R.raw.amb_snow
            Sound.Forest -> R.raw.amb_forest
            Sound.Grassland -> R.raw.amb_grassland
            Sound.Farm -> R.raw.amb_farm
            Sound.Firewood -> R.raw.amb_firewood
            Sound.Birds -> R.raw.amb_birds
            Sound.Birds2 -> R.raw.amb_birds_2
            Sound.Birds3 -> R.raw.amb_birds_3
            Sound.Owl -> R.raw.amb_owl
            Sound.Crickets -> R.raw.amb_crickets
            Sound.Frogs -> R.raw.amb_frogs
            Sound.Cicadas -> R.raw.amb_cicadas
            Sound.Loon -> R.raw.amb_loon
            Sound.Seagulls -> R.raw.amb_seagulls
            Sound.Whale -> R.raw.amb_whale
            Sound.Wolves -> R.raw.amb_wolves
            Sound.Purring -> R.raw.amb_purring
            Sound.WhiteNoise -> R.raw.amb_white_noise
            Sound.PinkNoise -> R.raw.amb_pink_noise
            Sound.BrownNoise -> R.raw.amb_brown_noise
            Sound.Heartbeat -> R.raw.amb_heartbeat
            Sound.Cafe -> R.raw.amb_cafe
            Sound.Crowd -> R.raw.amb_crowd
            Sound.Traffic -> R.raw.amb_traffic
            Sound.Construction -> R.raw.amb_construction
            Sound.Train -> R.raw.amb_train
            Sound.Airplane -> R.raw.amb_airplane
            Sound.Car -> R.raw.amb_car
            Sound.Wipers -> R.raw.amb_wipers
            Sound.Clock -> R.raw.amb_clock
            Sound.Fan -> R.raw.amb_fan
            Sound.Typing -> R.raw.amb_typing
            Sound.Dryer -> R.raw.amb_dryer
            Sound.HairDryer -> R.raw.amb_hair_dryer
            Sound.Vacuum -> R.raw.amb_vacuum
            Sound.Guzheng -> R.raw.amb_guzheng
            Sound.Harp -> R.raw.amb_harp
            Sound.Violin -> R.raw.amb_violin
            Sound.Harmony -> R.raw.amb_harmony
            Sound.Hope -> R.raw.amb_hope
            Sound.Within -> R.raw.amb_within
            Sound.SleepTight -> R.raw.amb_sleep_tight
            Sound.Bell -> R.raw.amb_bell
        }
    }
}

/** Cabeçalho de um OGG Vorbis: canais, taxa e total de amostras (lido sem decodificar). */
data class OggInfo(val channels: Int, val rate: Int, val samples: Long) {
    companion object {
        /** Lê o cabeçalho e a posição final; devolve nulo se não for um OGG Vorbis válido. */
        fun read(b: ByteArray): OggInfo? {
            if (b.size < 64 || String(b, 0, 4, Charsets.ISO_8859_1) != "OggS") return null
            val id = indexOf(b, byteArrayOf(1, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte()), 0)
            if (id < 0 || id + 16 > b.size) return null
            val channels = b[id + 11].toInt() and 0xFF
            val rate = le32(b, id + 12)
            var last = -1; var from = 0
            while (true) { val i = indexOf(b, "OggS".toByteArray(Charsets.ISO_8859_1), from); if (i < 0) break; last = i; from = i + 4 }
            if (last < 0 || last + 14 > b.size) return null
            var granule = 0L
            for (k in 7 downTo 0) granule = (granule shl 8) or (b[last + 6 + k].toLong() and 0xFF)
            return OggInfo(channels, rate, granule)
        }
        private fun le32(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)
        private fun indexOf(b: ByteArray, pat: ByteArray, from: Int): Int {
            var i = from
            while (i <= b.size - pat.size) { var ok = true; for (j in pat.indices) if (b[i + j] != pat[j]) { ok = false; break }; if (ok) return i; i++ }
            return -1
        }
    }
}

/** Decodifica áudio comprimido (OGG) para PCM mono em float, na taxa pedida, com MediaExtractor + MediaCodec. */
object OggDecoder {
    private const val TIMEOUT_US = 10_000L
    private const val MAX_MS = 8_000L

    /** Devolve nulo se o arquivo não decodifica (o som então fica em silêncio). */
    fun decode(bytes: ByteArray, targetRate: Int): FloatArray? = runCatching { run(bytes, targetRate) }.getOrNull()

    private fun run(bytes: ByteArray, targetRate: Int): FloatArray? {
        val source = object : MediaDataSource() {
            override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                if (position >= bytes.size) return -1
                val n = minOf(size, bytes.size - position.toInt())
                System.arraycopy(bytes, position.toInt(), buffer, offset, n)
                return n
            }
            override fun getSize(): Long = bytes.size.toLong()
            override fun close() {}
        }
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(source)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(track)
            val format = ex.getTrackFormat(track)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            val c = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = c
            c.configure(format, null, null, 0); c.start()

            // com a duração do arquivo o vetor já nasce do tamanho certo (crescer por dobra gastaria o dobro de memória)
            val guess = if (format.containsKey(MediaFormat.KEY_DURATION)) (format.getLong(MediaFormat.KEY_DURATION) * rate / 1_000_000L).toInt() + 4096 else 1 shl 18
            var out = FloatArray(guess.coerceIn(1 shl 16, 1 shl 24)); var n = 0
            val info = MediaCodec.BufferInfo()
            var inDone = false; var outDone = false
            val deadline = System.currentTimeMillis() + MAX_MS
            while (!outDone) {
                if (System.currentTimeMillis() > deadline) return null
                if (!inDone) {
                    val i = c.dequeueInputBuffer(TIMEOUT_US)
                    if (i >= 0) {
                        val buf = c.getInputBuffer(i)!!
                        val size = ex.readSampleData(buf, 0)
                        if (size < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else { c.queueInputBuffer(i, 0, size, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = c.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    o >= 0 -> {
                        val ob = c.getOutputBuffer(o)!!
                        ob.position(info.offset); ob.limit(info.offset + info.size); ob.order(ByteOrder.nativeOrder())
                        val frames = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) info.size / 4 / channels else info.size / 2 / channels
                        if (n + frames > out.size) out = out.copyOf(maxOf(out.size * 2, n + frames))
                        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            val fb = ob.asFloatBuffer()
                            for (f in 0 until frames) { var s = 0f; for (ch in 0 until channels) s += fb.get(); out[n++] = s / channels }
                        } else {
                            val sb = ob.asShortBuffer()
                            for (f in 0 until frames) { var s = 0f; for (ch in 0 until channels) s += sb.get() / 32768f; out[n++] = s / channels }
                        }
                        c.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                    }
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = c.outputFormat
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT); rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        encoding = if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) f.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                    }
                }
            }
            if (n == 0) return null
            return resample(out, rate, targetRate, n)
        } finally {
            runCatching { codec?.stop() }; runCatching { codec?.release() }; runCatching { ex.release() }; runCatching { source.close() }
        }
    }

    /** Interpolação linear das primeiras [n] amostras (só entra em ação se o arquivo não vier na taxa da cadeia de áudio). */
    internal fun resample(x: FloatArray, from: Int, to: Int, n: Int = x.size): FloatArray {
        if (n == 0) return FloatArray(0)
        if (from == to) return if (n == x.size) x else x.copyOf(n)
        val m = (n.toLong() * to / from).toInt()
        return FloatArray(m) { i ->
            val p = i.toDouble() * from / to; val i0 = floor(p).toInt().coerceIn(0, n - 1); val i1 = minOf(i0 + 1, n - 1)
            val t = (p - i0).toFloat(); x[i0] * (1 - t) + x[i1] * t
        }
    }
}
