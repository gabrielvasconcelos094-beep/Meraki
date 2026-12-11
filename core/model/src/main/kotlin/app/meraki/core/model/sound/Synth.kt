package app.meraki.core.model.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Síntese dos ambientes sonoros (D-044): Kotlin puro, mono, amostra a amostra. Cada [Voice] é um
 * gerador com estado, determinístico a partir da semente (testável sem Android). O som não se
 * repete: o acaso conduz gotas, estalos, notas e passarinhos.
 */
object Synth {
    const val SAMPLE_RATE = 24_000

    /** Ganho de cada ambiente, calibrado para todos soarem no mesmo nível com o volume no máximo. */
    private val trim = mapOf(
        Sound.Rain to 0.4f, Sound.WindowRain to 0.45f, Sound.Waves to 0.65f, Sound.Wind to 0.9f, Sound.Stream to 0.85f,
        Sound.Fireplace to 0.85f, Sound.Pink to 0.55f, Sound.Brown to 0.7f, Sound.White to 0.8f, Sound.Forest to 1.6f,
        Sound.Birds to 2.2f, Sound.Clock to 1.6f, Sound.Piano to 2.5f, Sound.Ambient to 1.5f, Sound.Bowls to 3f,
    )

    fun create(sound: Sound, seed: Long, sr: Int = SAMPLE_RATE): Voice {
        val v = raw(sound, seed, sr)
        val k = trim[sound] ?: 1f
        return object : Voice() { override fun next() = v.next() * k }
    }

    private fun raw(sound: Sound, seed: Long, sr: Int): Voice = when (sound) {
        Sound.White -> WhiteVoice(Rng(seed))
        Sound.Pink -> PinkVoice(Rng(seed))
        Sound.Brown -> BrownVoice(Rng(seed))
        Sound.Rain -> RainVoice(sr, Rng(seed), muffled = false)
        Sound.WindowRain -> RainVoice(sr, Rng(seed), muffled = true)
        Sound.Wind -> WindVoice(sr, Rng(seed), 1f)
        Sound.Stream -> StreamVoice(sr, Rng(seed))
        Sound.Waves -> WavesVoice(sr, Rng(seed))
        Sound.Fireplace -> FireVoice(sr, Rng(seed))
        Sound.Clock -> ClockVoice(sr, Rng(seed))
        Sound.Birds -> BirdsVoice(sr, Rng(seed), birds = 3, sparse = 1f, air = 0.5f)
        Sound.Forest -> ForestVoice(sr, Rng(seed))
        Sound.Piano -> PianoVoice(sr, Rng(seed))
        Sound.Ambient -> PadVoice(sr, Rng(seed))
        Sound.Bowls -> BowlsVoice(sr, Rng(seed))
    }
}

/** Um gerador de som: [next] devolve a próxima amostra (pico por volta de 0,3 a 0,5). */
abstract class Voice { abstract fun next(): Float }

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

internal class OnePole(private val a: Float) {
    private var y = 0f
    fun low(x: Float): Float { y += a * (x - y); return y }
    fun high(x: Float): Float { y += a * (x - y); return x - y }
    companion object { fun cutoff(hz: Float, sr: Int) = OnePole(1f - exp(-2f * PI.toFloat() * hz / sr)) }
}

/** Filtro biquad (RBJ); passa-faixa, passa-baixa ou passa-alta. Os coeficientes podem mudar em voo. */
internal class Biquad(private val sr: Int) {
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f; private var a1 = 0f; private var a2 = 0f
    private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
    private fun set(nb0: Float, nb1: Float, nb2: Float, a0: Float, na1: Float, na2: Float) {
        b0 = nb0 / a0; b1 = nb1 / a0; b2 = nb2 / a0; a1 = na1 / a0; a2 = na2 / a0
    }
    fun bandpass(f: Float, q: Float): Biquad {
        val w = 2f * PI.toFloat() * f.coerceIn(20f, sr * 0.45f) / sr; val al = sin(w) / (2f * q)
        set(al, 0f, -al, 1f + al, -2f * cos(w), 1f - al); return this
    }
    fun lowpass(f: Float, q: Float = 0.707f): Biquad {
        val w = 2f * PI.toFloat() * f.coerceIn(20f, sr * 0.45f) / sr; val al = sin(w) / (2f * q); val c = cos(w)
        set((1f - c) / 2f, 1f - c, (1f - c) / 2f, 1f + al, -2f * c, 1f - al); return this
    }
    fun highpass(f: Float, q: Float = 0.707f): Biquad {
        val w = 2f * PI.toFloat() * f.coerceIn(20f, sr * 0.45f) / sr; val al = sin(w) / (2f * q); val c = cos(w)
        set((1f + c) / 2f, -(1f + c), (1f + c) / 2f, 1f + al, -2f * c, 1f - al); return this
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

internal class Brown(private val rng: Rng) {
    private var y = 0f
    fun next(): Float { y = (y + 0.02f * rng.noise()) / 1.02f; return y * 3.5f }
}

/** Senóides com decaimento exponencial (gotas, notas, pancadas); um conjunto fixo, reaproveitado. */
internal class Pings(private val sr: Int, size: Int = 32) {
    private val amp = FloatArray(size); private val dec = FloatArray(size); private val ph = FloatArray(size)
    private val inc = FloatArray(size); private val age = IntArray(size); private val atk = IntArray(size)
    private var cursor = 0
    fun trigger(a: Float, hz: Float, decaySec: Float, attackSec: Float = 0.002f) {
        var slot = -1
        for (i in amp.indices) if (amp[i] < 1e-4f) { slot = i; break }
        if (slot < 0) { slot = cursor; cursor = (cursor + 1) % amp.size }
        amp[slot] = a; dec[slot] = exp(-6.9f / (decaySec * sr)); ph[slot] = 0f
        inc[slot] = 2f * PI.toFloat() * hz / sr; age[slot] = 0; atk[slot] = maxOf(1, (attackSec * sr).toInt())
    }
    fun next(): Float {
        var out = 0f
        for (i in amp.indices) {
            val a = amp[i]
            if (a < 1e-4f) continue
            val env = if (age[i] < atk[i]) age[i].toFloat() / atk[i] else 1f
            out += sin(ph[i]) * a * env
            ph[i] += inc[i]; if (ph[i] > 6.2831855f) ph[i] -= 6.2831855f
            amp[i] = a * dec[i]; age[i]++
        }
        return out
    }
}

/** Reverberação simples (Schroeder) para dar corpo e cauda a piano, pad e tigelas. */
internal class Reverb(sr: Int, private val mix: Float) {
    private class Comb(val size: Int, val fb: Float) {
        val buf = FloatArray(size); var i = 0; var lp = 0f
        fun process(x: Float): Float {
            val y = buf[i]; lp += 0.35f * (y - lp)
            buf[i] = x + lp * fb; i = (i + 1) % size; return y
        }
    }
    private class AllPass(val size: Int) {
        val buf = FloatArray(size); var i = 0
        fun process(x: Float): Float { val b = buf[i]; val y = -x + b; buf[i] = x + b * 0.5f; i = (i + 1) % size; return y }
    }
    private val k = sr / 44100f
    private val combs = listOf(1557, 1617, 1491, 1422).map { Comb((it * k).toInt(), 0.86f) }
    private val allpass = listOf(AllPass((225 * k).toInt()), AllPass((556 * k).toInt()))
    fun process(x: Float): Float {
        var s = 0f
        for (c in combs) s += c.process(x)
        s *= 0.25f
        for (a in allpass) s = a.process(s)
        return x * (1f - mix * 0.5f) + s * mix
    }
}

// ---- Ruídos ------------------------------------------------------------------------------------

internal class WhiteVoice(private val rng: Rng) : Voice() { override fun next() = rng.noise() * 0.28f }
internal class PinkVoice(rng: Rng) : Voice() { private val p = Pink(rng); override fun next() = p.next() * 1.3f }
internal class BrownVoice(rng: Rng) : Voice() { private val b = Brown(rng); override fun next() = b.next() * 0.9f }

// ---- Natureza ----------------------------------------------------------------------------------

/** Chuva: leito de ruído filtrado, gotas aleatórias e um grave distante. [muffled]: vista de dentro, pela janela. */
internal class RainVoice(private val sr: Int, private val rng: Rng, private val muffled: Boolean) : Voice() {
    private val bed = Biquad(sr).bandpass(if (muffled) 1500f else 3200f, 0.55f)
    private val low = OnePole.cutoff(220f, sr)
    private val brown = Brown(rng)
    private val pings = Pings(sr, 24)
    private val thumps = Pings(sr, 6)
    private val swell = Drift(sr, rng, 0.75f, 1.1f, 6f)
    private val dropRate = if (muffled) 22f else 55f
    override fun next(): Float {
        val w = rng.noise()
        val g = swell.next()
        var s = bed.process(w) * 1.5f * g
        s += low.low(brown.next()) * 0.35f
        if (rng.float() < dropRate / sr) pings.trigger(rng.float().pow(2) * (if (muffled) 0.05f else 0.09f), rng.range(1800f, if (muffled) 3200f else 5800f), rng.range(0.004f, 0.012f))
        if (muffled && rng.float() < 3.2f / sr) thumps.trigger(rng.range(0.05f, 0.14f), rng.range(110f, 260f), rng.range(0.03f, 0.07f), 0.003f)
        return (s + pings.next() + thumps.next()) * 0.8f
    }
}

/** Vento: ruído rosa passado por um filtro cuja frequência e força oscilam em rajadas lentas. */
internal class WindVoice(private val sr: Int, private val rng: Rng, private val level: Float) : Voice() {
    private val pink = Pink(rng)
    private val bp = Biquad(sr)
    private val bp2 = Biquad(sr)
    private val freq = Drift(sr, rng, 260f, 820f, 5f)
    private val gust = Drift(sr, rng, 0.15f, 1f, 4f)
    private var tick = 0
    private var f = 400f
    override fun next(): Float {
        if (tick++ % 48 == 0) { f = freq.next(); bp.bandpass(f, 1.4f); bp2.bandpass(f * 1.9f, 2f) } else freq.next()
        val x = pink.next()
        val g = gust.next()
        return (bp.process(x) * 2.4f + bp2.process(x) * 1.1f) * g * level
    }
}

/** Riacho: três faixas de ruído com modulação rápida e bolhas que sobem de tom. */
internal class StreamVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val bands = arrayOf(Biquad(sr).bandpass(520f, 1.2f), Biquad(sr).bandpass(1250f, 1.6f), Biquad(sr).bandpass(2700f, 2f))
    private val mods = arrayOf(Drift(sr, rng, 0.35f, 1f, 0.12f), Drift(sr, rng, 0.3f, 1f, 0.07f), Drift(sr, rng, 0.2f, 1f, 0.05f))
    private val gains = floatArrayOf(1.25f, 0.9f, 0.5f)
    private val bubbles = Bubbles(sr, rng)
    private val low = OnePole.cutoff(180f, sr)
    private val brown = Brown(rng)
    override fun next(): Float {
        val w = rng.noise()
        var s = 0f
        for (i in bands.indices) s += bands[i].process(w) * mods[i].next() * gains[i]
        return s * 0.75f + low.low(brown.next()) * 0.2f + bubbles.next() * 0.8f
    }
}

/** Bolhas d'água: sinos curtos que sobem de tom, ao acaso. */
internal class Bubbles(private val sr: Int, private val rng: Rng) {
    private var active = false; private var ph = 0f; private var f = 0f; private var df = 0f; private var env = 0f; private var dec = 0f
    fun next(): Float {
        if (!active && rng.float() < 11f / sr) {
            active = true; f = rng.range(380f, 1400f); df = rng.range(1.00018f, 1.0006f); env = rng.range(0.05f, 0.14f)
            dec = exp(-6.9f / (rng.range(0.025f, 0.07f) * sr)); ph = 0f
        }
        if (!active) return 0f
        ph += 2f * PI.toFloat() * f / sr; if (ph > 6.2831855f) ph -= 6.2831855f
        f *= df; env *= dec
        if (env < 1e-4f) active = false
        return sin(ph) * env
    }
}

/** Ondas: marulho grave que vai e vem, com espuma (chiado) na crista. */
internal class WavesVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val pink = Pink(rng)
    private val low = Biquad(sr).lowpass(500f)
    private val foam = Biquad(sr).highpass(2200f)
    private var phase = rng.float()
    private var periodSec = 9f
    private val jitter = Drift(sr, rng, 7f, 12f, 9f)
    override fun next(): Float {
        phase += 1f / (sr * jitter.next()); if (phase >= 1f) phase -= 1f
        val swell = (0.5f - 0.5f * cos(2f * PI.toFloat() * phase))
        val body = swell * swell
        val crest = (swell - 0.7f).coerceAtLeast(0f) / 0.3f
        val x = pink.next()
        return low.process(x) * (0.15f + body * 1.6f) * 1.6f + foam.process(rng.noise()) * crest * crest * 0.22f
    }
}

/** Passarinhos: frases curtas (subidas, trinados, assobios) de uma a três aves, bem espaçadas. */
internal class BirdsVoice(private val sr: Int, private val rng: Rng, birds: Int, private val sparse: Float, private val air: Float) : Voice() {
    private val singers = List(birds) { Singer(sr, rng, rng.range(0.85f, 1.25f), sparse * rng.range(0.8f, 1.5f)) }
    private val wind = WindVoice(sr, rng, 0.07f * air)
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

/** Floresta: vento entre as árvores, folhas e pássaros distantes. */
internal class ForestVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val wind = WindVoice(sr, rng, 0.55f)
    private val birds = BirdsVoice(sr, rng, birds = 2, sparse = 1.8f, air = 0f)
    private val leaves = Biquad(sr).bandpass(4200f, 0.9f)
    private val rustle = Drift(sr, rng, 0f, 0.5f, 1.5f)
    override fun next(): Float {
        val r = rustle.next().let { it * it }
        return wind.next() + birds.next() * 0.85f + leaves.process(rng.noise()) * r * 0.5f
    }
}

// ---- Aconchego ---------------------------------------------------------------------------------

/** Lareira: grave de brasa, estalos de tamanhos variados e um chiado leve. */
internal class FireVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val brown = Brown(rng)
    private val low = Biquad(sr).lowpass(320f)
    private val hiss = Biquad(sr).highpass(3500f)
    private val pink = Pink(rng)
    private val glow = Drift(sr, rng, 0.55f, 1f, 1.6f)
    private val crackHp = Biquad(sr).highpass(1300f)
    private val thump = Pings(sr, 4)
    private var env = 0f
    private var dec = 0.99f
    override fun next(): Float {
        if (rng.float() < 10f / sr) {
            val big = rng.chance(0.07f)
            env = maxOf(env, rng.float().pow(2.2f) * (if (big) 1.1f else 0.55f) + 0.04f)
            dec = exp(-6.9f / (rng.range(0.0015f, if (big) 0.012f else 0.006f) * sr))
            if (big) thump.trigger(0.12f, rng.range(70f, 130f), 0.09f, 0.002f)
        }
        env *= dec
        val crack = crackHp.process(rng.noise()) * env * 0.9f
        val g = glow.next()
        return low.process(brown.next()) * 1.1f * g + hiss.process(pink.next()) * 0.4f * g * g + crack + thump.next()
    }
}

/** Relógio de parede: tique-taque suave a cada segundo, sobre um zumbido de sala. */
internal class ClockVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val room = Pink(rng); private val roomLp = OnePole.cutoff(380f, sr)
    private val click = Biquad(sr).bandpass(1700f, 3f)
    private val wood = Pings(sr, 4)
    private var n = (sr * 0.4f).toInt()
    private var tock = false
    private var env = 0f
    override fun next(): Float {
        if (n-- <= 0) {
            n = sr
            tock = !tock
            env = if (tock) 0.7f else 0.55f
            click.bandpass(if (tock) 1350f else 1750f, 3f)
            wood.trigger(0.11f, if (tock) 620f else 780f, 0.035f, 0.0006f)
        }
        env *= exp(-6.9f / (0.014f * sr))
        return click.process(rng.noise()) * env * 0.9f + wood.next() + roomLp.low(room.next()) * 0.35f
    }
}

// ---- Música (gerada, sem fim e sem repetir) --------------------------------------------------

private fun hz(midi: Float) = 440f * 2f.pow((midi - 69f) / 12f)

/** Piano suave: notas pentatônicas esparsas, sem compasso, com reverberação longa. */
internal class PianoVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val pings = Pings(sr, 40)
    private val reverb = Reverb(sr, 0.55f)
    private val soft = OnePole.cutoff(3200f, sr)
    private val scale = intArrayOf(0, 2, 4, 7, 9)
    private val roots = intArrayOf(0, 5, 7, -3, 2)
    private var root = 0
    private var wait = (sr * 0.8f).toInt()
    private var notesLeftForRoot = 14
    private var pending = 0
    override fun next(): Float {
        if (wait-- <= 0) {
            val octave = if (rng.chance(0.2f)) 3 else if (rng.chance(0.5f)) 4 else 5
            val midi = 12 * (octave + 1) + root + scale[rng.int(scale.size)]
            note(midi.toFloat(), rng.range(0.55f, 1f))
            if (pending == 0 && rng.chance(0.28f)) { pending = 1; wait = (sr * rng.range(0.35f, 0.7f)).toInt() }
            else { pending = 0; wait = (sr * rng.range(1.6f, 4.2f)).toInt() }
            if (--notesLeftForRoot <= 0) { root = roots[rng.int(roots.size)]; notesLeftForRoot = 10 + rng.int(10) }
        }
        return reverb.process(soft.low(pings.next())) * 0.8f
    }
    private fun note(midi: Float, vel: Float) {
        val f = hz(midi)
        val life = 4.8f * (262f / f).pow(0.3f)
        for (h in 1..5) {
            val fh = f * h * sqrt(1f + 0.0004f * h * h)
            if (fh > sr * 0.4f) break
            pings.trigger(0.16f * vel / h.toFloat().pow(1.25f), fh, life / (0.8f + 0.5f * h), 0.004f)
        }
    }
}

/** Ambiente: acordes lentos de cordas puras, trocados em fusão cruzada, sob uma reverberação ampla. */
internal class PadVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val chords = arrayOf(
        intArrayOf(48, 55, 59, 62, 64), intArrayOf(45, 52, 55, 59, 64), intArrayOf(41, 48, 52, 57, 64), intArrayOf(43, 50, 55, 57, 62),
    )
    private class Bank(val phases: FloatArray = FloatArray(12), val incs: FloatArray = FloatArray(12), var gain: Float = 0f)
    private val banks = arrayOf(Bank(), Bank())
    private var cur = 0
    private var chord = rng.int(chords.size)
    private var count = 0
    private val span = sr * 15
    private val fadeLen = sr * 6
    private val tremolo = Drift(sr, rng, 0.75f, 1f, 3f)
    private val reverb = Reverb(sr, 0.6f)
    private val soft = OnePole.cutoff(1900f, sr)
    init { load(banks[0], chords[chord]); banks[0].gain = 1f }
    private fun load(b: Bank, midi: IntArray) {
        var k = 0
        for (m in midi) {
            val f = hz(m.toFloat())
            b.incs[k++] = 2f * PI.toFloat() * f * 1.0012f / sr
            b.incs[k++] = 2f * PI.toFloat() * f * 0.9988f / sr
        }
        while (k < 12) { b.incs[k++] = 0f }
    }
    override fun next(): Float {
        count++
        if (count >= span) {
            count = 0; val other = 1 - cur
            chord = (chord + 1 + rng.int(2)) % chords.size
            load(banks[other], chords[chord]); cur = other
        }
        // fusão cruzada nos primeiros fadeLen amostras de cada acorde
        val t = (count.toFloat() / fadeLen).coerceIn(0f, 1f)
        banks[cur].gain = t; banks[1 - cur].gain = 1f - t
        var s = 0f
        for (b in banks) {
            if (b.gain <= 0.001f) continue
            var acc = 0f
            for (i in 0 until 12) {
                if (b.incs[i] == 0f) continue
                b.phases[i] += b.incs[i]; if (b.phases[i] > 6.2831855f) b.phases[i] -= 6.2831855f
                acc += sin(b.phases[i])
            }
            s += acc * b.gain * 0.045f
        }
        return reverb.process(soft.low(s * tremolo.next())) * 0.9f
    }
}

/** Tigelas: batidas raras de tigela tibetana, com parciais inarmônicos e batimento lento. */
internal class BowlsVoice(private val sr: Int, private val rng: Rng) : Voice() {
    private val pings = Pings(sr, 24)
    private val reverb = Reverb(sr, 0.5f)
    private val tones = intArrayOf(55, 57, 60, 62, 65, 67)
    private var wait = (sr * 1.0f).toInt()
    override fun next(): Float {
        if (wait-- <= 0) {
            val f = hz(tones[rng.int(tones.size)].toFloat() + 12f)
            val v = rng.range(0.6f, 1f)
            val ratios = floatArrayOf(1f, 2.71f, 5.12f, 8.1f)
            val amps = floatArrayOf(0.10f, 0.055f, 0.028f, 0.012f)
            val lives = floatArrayOf(10f, 6.5f, 4f, 2.4f)
            for (i in ratios.indices) {
                val fi = f * ratios[i]
                if (fi > sr * 0.4f) continue
                pings.trigger(amps[i] * v, fi, lives[i], 0.012f)
                pings.trigger(amps[i] * v * 0.8f, fi + 0.7f + i * 0.35f, lives[i] * 0.9f, 0.012f)
            }
            wait = (sr * rng.range(9f, 19f)).toInt()
        }
        return reverb.process(pings.next())
    }
}

// ---- Mistura -----------------------------------------------------------------------------------

/**
 * A mistura de camadas que vai para o alto-falante: cada camada com o seu volume, um volume geral
 * e um "fade" global (para ligar, pausar e parar sem estalo). As camadas mudam em voo, com
 * transição de ~1,5 s no volume.
 */
class SoundMixer(private val sr: Int = Synth.SAMPLE_RATE, private val seed: Long = 1L) {
    private class Active(val sound: Sound, val voice: Voice, var gain: Float, var target: Float)

    private val active = ArrayList<Active>()
    private var master = 0.8f
    private var fade = 0f
    private var fadeTarget = 0f
    private var fadeStep = 0f
    private var salt = 0L
    private val layerStep = 1f / (sr * 1.5f)

    /** Define as camadas e o volume geral (0–100). Sons novos entram do silêncio; os que saem se apagam. */
    @Synchronized
    fun set(layers: List<SoundLayer>, masterVolume: Int) {
        master = SoundMix.gain(masterVolume).coerceAtLeast(0.02f) * 1.3f
        val wanted = SoundMix.clean(layers)
        for (a in active) a.target = 0f
        for (l in wanted) {
            val sound = Sound.byKey(l.key) ?: continue
            val g = SoundMix.gain(l.volume)
            val existing = active.firstOrNull { it.sound == sound }
            if (existing != null) existing.target = g
            else active += Active(sound, Synth.create(sound, seed * 31 + sound.ordinal + (salt++) * 977, sr), 0f, g)
        }
    }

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
}
