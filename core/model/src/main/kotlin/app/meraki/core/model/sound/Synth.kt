package app.meraki.core.model.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** Fonte das gravações (laços de áudio mono a [Synth.SAMPLE_RATE], amostras entre -1 e 1). Vem do app. */
fun interface SampleProvider {
    fun load(sound: Sound): FloatArray?

    companion object { val None = SampleProvider { null } }
}

/**
 * Geração do som dos ambientes (D-044): os laços gravados viram [SampleVoice]; os pássaros são
 * sintetizados amostra a amostra, ao acaso (nunca se repetem). Kotlin puro, determinístico a
 * partir da semente, testável sem Android.
 */
object Synth {
    /** Taxa das gravações fornecidas (48 kHz); toda a cadeia de áudio usa a mesma. */
    const val SAMPLE_RATE = 48_000

    /** Pode bloquear (carregar e decodificar a gravação, se ainda não está no [loops]): nunca chamar na tela. */
    fun create(sound: Sound, seed: Long, sr: Int = SAMPLE_RATE, loops: LoopCache = LoopCache(SampleProvider.None, sr)): Voice {
        if (sound.sampled) {
            val data = loops.get(sound)
            return if (data == null || data.isEmpty()) SilentVoice else SampleVoice(data, Rng(seed))
        }
        return when (sound) {
            Sound.Birds -> object : Voice() {
                val v = BirdsVoice(sr, Rng(seed), birds = 3, sparse = 1f, air = 0.5f)
                override fun next() = v.next() * 2.2f
            }
            else -> SilentVoice
        }
    }
}

/**
 * Laços já preparados ([SampleLoop.prepare]) em memória, no máximo [capacity] (o menos usado sai).
 * Carregar uma gravação (decodificar + preparar) leva centenas de milissegundos: [get] faz isso uma
 * vez por som, mesmo com vários pedidos ao mesmo tempo, e **só deve ser chamado fora da tela e do
 * áudio**; [peek] nunca bloqueia. Falha ao carregar não é guardada (vale tentar de novo).
 */
class LoopCache(private val source: SampleProvider, private val sr: Int = Synth.SAMPLE_RATE, private val capacity: Int = 6) {
    private val loops = object : LinkedHashMap<Sound, FloatArray?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Sound, FloatArray?>?) = size > capacity
    }
    private val locks = Sound.entries.associateWith { Any() }

    /** O laço pronto, ou nulo se ainda não foi carregado (ou se não existe). */
    fun peek(sound: Sound): FloatArray? = synchronized(loops) { loops[sound] }

    fun has(sound: Sound): Boolean = synchronized(loops) { loops.containsKey(sound) }

    /** O laço pronto; carrega se preciso. Nulo se a gravação não existe ou falhou. */
    fun get(sound: Sound): FloatArray? {
        synchronized(loops) { if (loops.containsKey(sound)) return loops[sound] }
        synchronized(locks.getValue(sound)) {
            synchronized(loops) { if (loops.containsKey(sound)) return loops[sound] }
            val data = runCatching { source.load(sound) }.getOrNull()
            val loop = if (data == null || data.isEmpty()) null else SampleLoop.prepare(data, sr)
            if (loop != null) synchronized(loops) { loops[sound] = loop } // falha não fica guardada: da próxima vez tenta de novo
            return loop
        }
    }

    /** Deixa os [sounds] prontos (para quando o usuário escolher um deles). */
    fun warm(sounds: Collection<Sound>) { sounds.filter { it.sampled }.forEach { get(it) } }
}

/** Um gerador de som: [next] devolve a próxima amostra. */
abstract class Voice { abstract fun next(): Float }

object SilentVoice : Voice() { override fun next() = 0f }

/** Toca um laço preparado ([SampleLoop.prepare]) em círculo, começando num ponto qualquer. */
internal class SampleVoice(private val loop: FloatArray, rng: Rng) : Voice() {
    private var pos = rng.int(loop.size)
    override fun next(): Float { val v = loop[pos]; if (++pos == loop.size) pos = 0; return v }
}

/** Preparo de uma gravação para tocar em laço, no mesmo nível de todas as outras. */
object SampleLoop {
    /** Nível-alvo (RMS da parte audível) de cada gravação. */
    const val TARGET_RMS = 0.12f
    /** Pico máximo antes do limitador suave: gravações esparsas (gotas de chuva) não estouram. */
    const val PEAK_IN = 1.6f
    /** Teto do sinal depois do limitador suave. */
    const val CEILING = 0.9f
    private const val MAX_BOOST = 4f
    private const val MIN_GAIN = 0.3f
    /** Abaixo disso não há som útil (infrassom): sai do sinal, para não gastar volume nem alto-falante. */
    private const val RUMBLE_HZ = 30f
    /** O nível é medido acima disso: é o que um alto-falante de celular reproduz. */
    private const val LOUDNESS_HZ = 150f

    /**
     * 1) tira o infrassom; 2) mede o nível só da parte audível (o RMS bruto de sons cheios de grave
     * inaudível, como o do deserto, faria o resto ficar baixo demais); 3) ajusta o ganho, limitado
     * pelo pico (a chuva tem gotas 18× mais fortes que a média); 4) limitador suave nos picos que
     * sobram; 5) emenda o fim no começo com uma fusão curta, para o laço não estalar.
     */
    fun prepare(raw: FloatArray, sr: Int): FloatArray {
        if (raw.isEmpty()) return raw
        val clean = highPass(highPass(raw, RUMBLE_HZ, sr), RUMBLE_HZ, sr)
        val audible = highPass(highPass(clean, LOUDNESS_HZ, sr), LOUDNESS_HZ, sr)
        val rms = rms(audible)
        var peak = 0f
        for (x in clean) peak = maxOf(peak, abs(x))
        var gain = if (rms < 1e-5f) 1f else (TARGET_RMS / rms).coerceIn(MIN_GAIN, MAX_BOOST)
        if (peak > 1e-5f) gain = minOf(gain, PEAK_IN / peak)
        val fade = minOf((sr * 0.05f).toInt(), clean.size / 4)
        val m = clean.size - fade
        val out = FloatArray(m)
        for (i in 0 until m) out[i] = soft(clean[i] * gain)
        // o começo recebe a fusão com o trecho que sobrou no fim: em i = 0 sai o que viria depois de raw[m - 1]
        for (i in 0 until fade) {
            val w = i.toFloat() / fade
            val a = sin(w * PI.toFloat() / 2f); val b = cos(w * PI.toFloat() / 2f)
            out[i] = soft((clean[i] * a + clean[m + i] * b) * gain)
        }
        return out
    }

    private fun soft(x: Float): Float = CEILING * tanh(x / CEILING)

    private fun rms(x: FloatArray): Float { var sum = 0.0; for (v in x) sum += v.toDouble() * v; return sqrt(sum / x.size).toFloat() }

    /**
     * Passa-altas de um polo. Como o som é um laço, passa duas voltas e guarda a segunda, para o
     * começo e o fim do arquivo não terem transiente do filtro.
     */
    internal fun highPass(x: FloatArray, hz: Float, sr: Int): FloatArray {
        val a = exp(-2.0 * PI * hz / sr).toFloat()
        val out = FloatArray(x.size)
        var y = 0f; var px = 0f
        for (pass in 0 until 2) for (i in x.indices) {
            y = a * (y + x[i] - px); px = x[i]
            if (pass == 1) out[i] = y
        }
        return out
    }
}

// ---- Base: acaso e filtros -------------------------------------------------------------------

class Rng(seed: Long) {
    private var s = (seed * -7046029254386353131L) xor 0x2545F4914F6CDD1DL
    init { if (s == 0L) s = 88172645463325252L; repeat(4) { bits() } }
    private fun bits(): Long { s = s xor (s shl 13); s = s xor (s ushr 7); s = s xor (s shl 17); return s }
    /** [0, 1) */
    fun float(): Float = ((bits() ushr 40).toInt()) / 16777216f
    /** [-1, 1) */
    fun noise(): Float = float() * 2f - 1f
    fun range(a: Float, b: Float): Float = a + (b - a) * float()
    fun int(n: Int): Int = (float() * n).toInt().coerceIn(0, n - 1)
    fun chance(p: Float): Boolean = float() < p
}

/** Filtro biquad (RBJ) passa-faixa. Os coeficientes podem mudar em voo. */
internal class Biquad(private val sr: Int) {
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f; private var a1 = 0f; private var a2 = 0f
    private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
    fun bandpass(f: Float, q: Float): Biquad {
        val w = 2f * PI.toFloat() * f.coerceIn(20f, sr * 0.45f) / sr; val al = sin(w) / (2f * q)
        val a0 = 1f + al
        b0 = al / a0; b1 = 0f; b2 = -al / a0; a1 = -2f * cos(w) / a0; a2 = (1f - al) / a0
        return this
    }
    fun process(x: Float): Float {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y
    }
}

/** Valor que muda ao acaso a cada [period] segundos, com transição suave. */
internal class Drift(private val sr: Int, private val rng: Rng, private val lo: Float, private val hi: Float, private val period: Float) {
    private var value = rng.range(lo, hi)
    private var target = value
    private var left = 0
    private val k = 1f - exp(-1f / (sr * period * 0.35f))
    fun next(): Float {
        if (left-- <= 0) { target = rng.range(lo, hi); left = (sr * period * rng.range(0.6f, 1.4f)).toInt() }
        value += k * (target - value)
        return value
    }
}

internal class Pink(private val rng: Rng) {
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f; private var b3 = 0f; private var b4 = 0f; private var b5 = 0f; private var b6 = 0f
    fun next(): Float {
        val w = rng.noise()
        b0 = 0.99886f * b0 + w * 0.0555179f; b1 = 0.99332f * b1 + w * 0.0750759f
        b2 = 0.96900f * b2 + w * 0.1538520f; b3 = 0.86650f * b3 + w * 0.3104856f
        b4 = 0.55000f * b4 + w * 0.5329522f; b5 = -0.7616f * b5 - w * 0.0168980f
        val out = b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362f
        b6 = w * 0.115926f
        return out * 0.11f
    }
}

// ---- Pássaros (sintetizados) -----------------------------------------------------------------

/** Vento leve de fundo dos pássaros: ruído rosa em faixa que oscila em rajadas lentas. */
internal class AirVoice(sr: Int, private val rng: Rng, private val level: Float) : Voice() {
    private val pink = Pink(rng)
    private val bp = Biquad(sr)
    private val bp2 = Biquad(sr)
    private val freq = Drift(sr, rng, 260f, 820f, 5f)
    private val gust = Drift(sr, rng, 0.15f, 1f, 4f)
    private var tick = 0
    override fun next(): Float {
        if (tick++ % 96 == 0) { val f = freq.next(); bp.bandpass(f, 1.4f); bp2.bandpass(f * 1.9f, 2f) } else freq.next()
        val x = pink.next()
        return (bp.process(x) * 2.4f + bp2.process(x) * 1.1f) * gust.next() * level
    }
}

/** Passarinhos: frases curtas (subidas, trinados, assobios) de uma a três aves, bem espaçadas. */
internal class BirdsVoice(private val sr: Int, private val rng: Rng, birds: Int, private val sparse: Float, private val air: Float) : Voice() {
    private val singers = List(birds) { Singer(sr, rng, rng.range(0.85f, 1.25f), sparse * rng.range(0.8f, 1.5f)) }
    private val wind = AirVoice(sr, rng, 0.07f * air)
    override fun next(): Float { var s = wind.next(); for (b in singers) s += b.next(); return s }

    private class Singer(val sr: Int, val rng: Rng, val pitch: Float, val gapScale: Float) {
        private var wait = (sr * rng.range(0.5f, 3f)).toInt()
        private val f0 = FloatArray(8); private val f1 = FloatArray(8); private val len = IntArray(8); private val gap = IntArray(8)
        private var n = 0; private var idx = 0; private var t = 0; private var inGap = 0
        private var ph = 0f; private var vib = 0f; private var amp = 0.2f; private var trill = false
        fun next(): Float {
            if (n == 0) {
                if (wait-- <= 0) compose()
                return 0f
            }
            if (inGap > 0) {
                inGap--
                if (inGap == 0 && idx >= n) { n = 0; wait = (sr * rng.range(2.5f, 9f) * gapScale).toInt() }
                return 0f
            }
            val p = t.toFloat() / len[idx]
            val f = (f0[idx] + (f1[idx] - f0[idx]) * p) * (1f + (if (trill) 0.04f else 0.012f) * sin(vib))
            vib += 2f * PI.toFloat() * (if (trill) 38f else 22f) / sr
            ph += 2f * PI.toFloat() * f / sr; if (ph > 6.2831855f) ph -= 6.2831855f
            val e = sin(PI.toFloat() * p); val env = e * e
            val out = (sin(ph) + 0.18f * sin(2f * ph)) * env * amp
            if (++t >= len[idx]) { t = 0; inGap = maxOf(1, gap[idx]); idx++ }
            return out
        }
        private fun compose() {
            idx = 0; t = 0; inGap = 0
            amp = rng.range(0.1f, 0.22f)
            when (rng.int(4)) {
                0 -> { n = 2 + rng.int(3); trill = false; for (i in 0 until n) set(i, 2900f, 4300f, 0.075f, 0.07f) }
                1 -> { n = 7 + rng.int(2); trill = true; for (i in 0 until n) set(i, 3600f + (i % 2) * 260f, 3500f + (i % 2) * 200f, 0.034f, 0.026f) }
                2 -> { n = 2; trill = false; set(0, 3300f, 2800f, 0.26f, 0.09f); set(1, 3000f, 2300f, 0.22f, 0.05f) }
                else -> { n = 2 + rng.int(2); trill = false; for (i in 0 until n) set(i, 5200f, 3000f, 0.085f, 0.11f) }
            }
        }
        private fun set(i: Int, a: Float, b: Float, dur: Float, g: Float) {
            f0[i] = a * pitch; f1[i] = b * pitch; len[i] = (dur * sr).toInt(); gap[i] = (g * sr).toInt()
        }
    }
}

// ---- Mistura -----------------------------------------------------------------------------------

/**
 * A mistura de camadas que vai para o alto-falante: cada camada com o seu volume, um volume geral
 * e um "fade" global (para ligar, pausar e parar sem estalo). As camadas mudam em voo, com
 * transição de ~1,5 s no volume. Protegida por trava: a tela muda a mistura enquanto a linha de
 * áudio a toca.
 */
class SoundMixer(
    private val sr: Int = Synth.SAMPLE_RATE,
    private val seed: Long = 1L,
    samples: SampleProvider = SampleProvider.None,
    private val loops: LoopCache = LoopCache(samples, sr),
) {
    private class Active(val sound: Sound, val voice: Voice, var gain: Float, var target: Float)

    private val active = ArrayList<Active>()
    private var master = 0.8f
    private var fade = 0f
    private var fadeTarget = 0f
    private var fadeStep = 0f
    private var salt = 0L
    @Volatile private var layerStep = 1f / (sr * DEFAULT_RAMP)

    /**
     * Define as camadas e o volume geral (0–100). Sons novos entram do silêncio e os que saem se apagam,
     * em [ramp] segundos. As gravações são carregadas **antes** de pegar a trava, para que o áudio
     * (que usa a mesma trava em [render]) nunca espere uma decodificação; quem chama na tela deve
     * ter aquecido o [loops] antes (ver [prepare]).
     */
    fun set(layers: List<SoundLayer>, masterVolume: Int, ramp: Float = DEFAULT_RAMP) {
        val wanted = SoundMix.clean(layers)
        val have = synchronized(this) { active.map { it.sound }.toSet() }
        val fresh = HashMap<Sound, Voice>()
        for (l in wanted) {
            val sound = Sound.byKey(l.key) ?: continue
            if (sound !in have) fresh[sound] = Synth.create(sound, seed * 31 + sound.ordinal + (nextSalt()) * 977, sr, loops)
        }
        synchronized(this) {
            master = SoundMix.gain(masterVolume).coerceAtLeast(0.02f) * 1.3f
            layerStep = 1f / (sr * ramp.coerceAtLeast(0.02f))
            for (a in active) a.target = 0f
            for (l in wanted) {
                val sound = Sound.byKey(l.key) ?: continue
                val g = SoundMix.gain(l.volume)
                val existing = active.firstOrNull { it.sound == sound }
                if (existing != null) existing.target = g
                else active += Active(sound, fresh[sound] ?: Synth.create(sound, seed * 31 + sound.ordinal + nextSalt() * 977, sr, loops), 0f, g)
            }
        }
    }

    /** Carrega, sem tocar, os sons das [layers]. Pode demorar: chamar fora da tela. */
    fun prepare(layers: List<SoundLayer>) { loops.warm(SoundMix.clean(layers).mapNotNull { Sound.byKey(it.key) }) }

    @Synchronized private fun nextSalt() = salt++

    /** Leva o fade global a [target] (0 = mudo, 1 = pleno) em [seconds]. */
    @Synchronized
    fun fadeTo(target: Float, seconds: Float) {
        fadeTarget = target
        fadeStep = if (seconds <= 0f) 1f else abs(target - fade) / (seconds * sr).coerceAtLeast(1f)
        if (seconds <= 0f) fade = target
    }

    /** Verdadeiro quando o fade chegou a zero (o motor pode parar). */
    val silent: Boolean @Synchronized get() = fade <= 0.0005f && fadeTarget <= 0f

    @Synchronized
    fun render(out: FloatArray, count: Int = out.size) {
        for (i in 0 until count) {
            if (fade != fadeTarget) {
                fade += if (fadeTarget > fade) minOf(fadeStep, fadeTarget - fade) else -minOf(fadeStep, fade - fadeTarget)
            }
            var s = 0f
            var j = 0
            while (j < active.size) {
                val a = active[j]
                if (a.gain != a.target) a.gain += if (a.target > a.gain) minOf(layerStep, a.target - a.gain) else -minOf(layerStep, a.gain - a.target)
                if (a.gain <= 0f && a.target <= 0f) { active.removeAt(j); continue }
                s += a.voice.next() * a.gain
                j++
            }
            out[i] = tanh(s * master * fade * 1.4f) * 0.9f
        }
    }

    companion object { const val DEFAULT_RAMP = 1.5f }
}
