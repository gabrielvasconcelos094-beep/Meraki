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
 * Geração do som dos ambientes (D-044): cada som é uma gravação em laço ([SampleVoice]). Kotlin puro,
 * determinístico a partir da semente, testável sem Android.
 */
object Synth {
    /** Taxa das gravações fornecidas (48 kHz); toda a cadeia de áudio usa a mesma. */
    const val SAMPLE_RATE = 48_000

    /** Pode bloquear (carregar e decodificar a gravação, se ainda não está no [loops]): nunca chamar na tela. */
    fun create(sound: Sound, seed: Long, sr: Int = SAMPLE_RATE, loops: LoopCache = LoopCache(SampleProvider.None, sr)): Voice {
        val data = loops.get(sound)
        return if (data == null || data.isEmpty()) SilentVoice else SampleVoice(data, Rng(seed))
    }
}

/**
 * Laços já preparados ([SampleLoop.prepare]) em memória, até um orçamento de amostras ([budget]; o menos usado sai, o mais recente fica).
 * Carregar uma gravação (decodificar + preparar) leva centenas de milissegundos: [get] faz isso uma
 * vez por som, mesmo com vários pedidos ao mesmo tempo, e **só deve ser chamado fora da tela e do
 * áudio**; [peek] nunca bloqueia. Falha ao carregar não é guardada (vale tentar de novo).
 */
class LoopCache(private val source: SampleProvider, private val sr: Int = Synth.SAMPLE_RATE, private val budget: Int = DEFAULT_BUDGET) {
    private val loops = LinkedHashMap<Sound, FloatArray?>(16, 0.75f, true)
    private val locks = Sound.entries.associateWith { Any() }

    /** O laço pronto, ou nulo se ainda não foi carregado (ou se não existe). */
    fun peek(sound: Sound): FloatArray? = synchronized(loops) { loops[sound] }

    fun has(sound: Sound): Boolean = synchronized(loops) { loops.containsKey(sound) }

    /** Amostras guardadas agora (para teste). */
    val size: Int get() = synchronized(loops) { loops.values.sumOf { it?.size ?: 0 } }

    /** O laço pronto; carrega se preciso. Nulo se a gravação não existe ou falhou. */
    fun get(sound: Sound): FloatArray? {
        synchronized(loops) { if (loops.containsKey(sound)) return loops[sound] }
        synchronized(locks.getValue(sound)) {
            synchronized(loops) { if (loops.containsKey(sound)) return loops[sound] }
            val data = runCatching { source.load(sound) }.getOrNull()
            val loop = if (data == null || data.isEmpty()) null else SampleLoop.prepare(data, sr)
            if (loop != null) synchronized(loops) { loops[sound] = loop; trim() } // falha não fica guardada: da próxima vez tenta de novo
            return loop
        }
    }

    /** Tira os menos usados até caber no orçamento de memória; o mais recente nunca sai. */
    private fun trim() {
        var total = loops.values.sumOf { it?.size ?: 0 }
        val it = loops.entries.iterator()
        while (total > budget && loops.size > 1 && it.hasNext()) {
            val e = it.next(); total -= e.value?.size ?: 0; it.remove()
        }
    }

    /** Deixa os [sounds] prontos (para quando o usuário escolher um deles). */
    fun warm(sounds: Collection<Sound>) {
        for (s in sounds) { if (size > budget / 2) break; get(s) } // laços longos: não expulsa o que já está pronto
    }

    companion object {
        /** Orçamento em amostras float: 10 milhões = 40 MB, o bastante para 3 camadas de 60 s com folga. */
        const val DEFAULT_BUDGET = 10_000_000
    }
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
    /** Gravações muito baixas (folhas ao vento) precisam de muito ganho; o pico limita. */
    private const val MAX_BOOST = 24f
    private const val MIN_GAIN = 0.3f
    /** Abaixo disso não há som útil (infrassom): sai do sinal, para não gastar volume nem alto-falante. */
    private const val RUMBLE_HZ = 30f
    /** Metade do nível medido vem só do que passa disso: é o que um alto-falante de celular reproduz. */
    private const val LOUDNESS_HZ = 150f

    /**
     * 1) tira o infrassom; 2) mede o nível (total e acima de 150 Hz, em média); 3) ajusta o ganho, limitado
     * pelo pico (a chuva tem gotas 18× mais fortes que a média); 4) limitador suave nos picos que
     * sobram; 5) emenda o fim no começo com uma fusão curta, para o laço não estalar.
     */
    fun prepare(raw: FloatArray, sr: Int): FloatArray {
        if (raw.isEmpty()) return raw
        // trabalha no próprio [raw] (que o chamador não usa mais): um laço de 56 s tem 11 MB, e cópias demais estouram a memória
        highPassInPlace(raw, RUMBLE_HZ, sr); highPassInPlace(raw, RUMBLE_HZ, sr)
        // média quadrática do nível total e do nível acima de 150 Hz: sons graves (ruído marrom, ronronar)
        // não ficam altos demais nem somem, e os agudos (chuva fina) não ficam baixos
        val total = rms(raw); val high = highPassRms(raw, LOUDNESS_HZ, sr)
        val rms = sqrt((high * high + total * total) / 2f)
        var peak = 0f
        for (x in raw) peak = maxOf(peak, abs(x))
        var gain = if (rms < 1e-5f) 1f else (TARGET_RMS / rms).coerceIn(MIN_GAIN, MAX_BOOST)
        if (peak > 1e-5f) gain = minOf(gain, PEAK_IN / peak)
        val fade = minOf((sr * 0.05f).toInt(), raw.size / 4)
        val m = raw.size - fade
        // o começo recebe a fusão com o trecho que sobrou no fim: em i = 0 sai o que viria depois de raw[m - 1]
        for (i in 0 until fade) {
            val w = i.toFloat() / fade
            val a = sin(w * PI.toFloat() / 2f); val b = cos(w * PI.toFloat() / 2f)
            raw[i] = soft((raw[i] * a + raw[m + i] * b) * gain)
        }
        for (i in fade until m) raw[i] = soft(raw[i] * gain)
        return raw.copyOf(m)
    }

    private fun soft(x: Float): Float = CEILING * tanh(x / CEILING)

    private fun rms(x: FloatArray): Float { var sum = 0.0; for (v in x) sum += v.toDouble() * v; return sqrt(sum / x.size).toFloat() }

    /**
     * Passa-altas de um polo, no próprio vetor. Como o som é um laço, passa duas voltas e guarda a segunda,
     * para o começo e o fim do arquivo não terem transiente do filtro.
     */
    internal fun highPassInPlace(x: FloatArray, hz: Float, sr: Int) {
        val a = exp(-2.0 * PI * hz / sr).toFloat()
        var y = 0f; var px = 0f
        for (pass in 0 until 2) for (i in x.indices) {
            val xi = x[i]
            y = a * (y + xi - px); px = xi
            if (pass == 1) x[i] = y
        }
    }

    /** Nível (RMS) do sinal depois de dois passa-altas em cascata, sem criar vetores (duas voltas, conta a segunda). */
    internal fun highPassRms(x: FloatArray, hz: Float, sr: Int): Float {
        val a = exp(-2.0 * PI * hz / sr).toFloat()
        var y1 = 0f; var p1 = 0f; var y2 = 0f; var p2 = 0f
        var sum = 0.0
        for (pass in 0 until 2) for (v in x) {
            y1 = a * (y1 + v - p1); p1 = v
            y2 = a * (y2 + y1 - p2); p2 = y1
            if (pass == 1) sum += y2.toDouble() * y2
        }
        return sqrt(sum / x.size).toFloat()
    }
}

// ---- Base: acaso -----------------------------------------------------------------------------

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
    fun prepare(layers: List<SoundLayer>) {
        // o que já toca não precisa ser recarregado (o laço pode até ter saído do cache, a voz guarda o seu)
        val playing = synchronized(this) { active.map { it.sound }.toSet() }
        loops.warm(SoundMix.clean(layers).mapNotNull { Sound.byKey(it.key) }.filter { it !in playing })
    }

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
            var voices = 0f
            var j = 0
            while (j < active.size) {
                val a = active[j]
                if (a.gain != a.target) a.gain += if (a.target > a.gain) minOf(layerStep, a.target - a.gain) else -minOf(layerStep, a.gain - a.target)
                if (a.gain <= 0f && a.target <= 0f) { active.removeAt(j); continue }
                s += a.voice.next() * a.gain
                voices += minOf(1f, a.gain * VOICE_WEIGHT_SLOPE)   // uma voz conta por inteiro a partir de ~5% de volume (ganho 0,0025)
                j++
            }
            // Com muitas camadas a soma estoura e o limitador distorce, então o conjunto abaixa conforme o NÚMERO de
            // camadas audíveis, e não conforme os volumes delas: mexer no volume de um som não altera o dos outros
            // (antes, a norma por potência fazia o resto subir quando um som baixava, e o som parecia não baixar).
            val norm = headroom(voices)
            out[i] = tanh(s * norm * master * fade * 1.4f) * 0.9f
        }
    }

    companion object {
        const val DEFAULT_RAMP = 1.5f
        /** Acima de ~2 vozes audíveis o conjunto abaixa em 1/√(n/2). */
        private const val VOICES_FREE = 2f
        private const val VOICE_WEIGHT_SLOPE = 400f

        /** Redução do conjunto para [voices] vozes (suave: uma voz que entra ou sai muda o valor aos poucos). */
        fun headroom(voices: Float): Float = if (voices > VOICES_FREE) 1f / sqrt(voices / VOICES_FREE) else 1f
    }
}
