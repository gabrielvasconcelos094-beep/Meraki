package app.meraki.core.model

import app.meraki.core.model.sound.*
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/** Cada degrau de volume de um som tem de ser audível (≥ 0,5 dB), mesmo com outros sons na mistura e com o volume geral alto. */
class VolumeCurveTest {
    private val sr = Synth.SAMPLE_RATE
    private val loud = SampleProvider { s ->
        val rng = Rng(s.ordinal + 5L)
        FloatArray(sr * 2 + 77) { rng.noise() * 0.5f }      // gravação cheia: depois da nivelação fica no alvo de RMS
    }
    private fun rms(a: FloatArray, from: Int) = sqrt(a.drop(from).sumOf { it.toDouble() * it } / (a.size - from)).toFloat()

    private fun level(layers: List<SoundLayer>, master: Int): Float {
        val m = SoundMixer(seed = 3, samples = loud); m.set(layers, master); m.fadeTo(1f, 0f)
        val out = FloatArray(sr * 4); m.render(out); return rms(out, sr * 2)
    }
    private fun db(a: Float, b: Float) = 20 * log10(a / b)

    private fun steps(others: List<SoundLayer>, master: Int, target: String = "frogs"): List<Pair<Int, Double>> {
        val vols = listOf(100, 90, 80, 70, 60, 50, 40, 30, 20, 10)
        val lv = vols.map { v -> level(others + SoundLayer(target, v), master) }
        return vols.zipWithNext().mapIndexed { i, (a, b) -> a to db(lv[i], lv[i + 1]).toDouble() }
    }

    /** Baixar um som nunca pode fazer o conjunto subir, nem subir um som fazê-lo descer: cada degrau vai no sentido certo. */
    @Test fun loweringOneSoundNeverRaisesTheMixAndEachStepIsAudibleAlone() {
        val mixes = listOf(
            emptyList(), listOf(SoundLayer("rain", 70)), listOf(SoundLayer("rain", 70), SoundLayer("birds", 70)),
            listOf(SoundLayer("rain", 80), SoundLayer("birds", 80), SoundLayer("wind", 80), SoundLayer("stream", 80)),
            listOf("rain", "birds", "wind", "stream", "sea", "cafe", "harp").map { SoundLayer(it, 100) },
        )
        for (others in mixes) for (master in listOf(50, 100)) {
            val st = steps(others, master)
            st.forEach { (v, d) -> assertTrue(d >= -0.05, "${others.size} outros, geral $master: baixar de $v subiu o conjunto ($d dB)") }
            if (others.isEmpty()) st.forEach { (v, d) -> assertTrue(d >= 0.5, "sozinho: o degrau de $v mal se ouve ($d dB)") }
        }
    }

    @Test fun soundThatLeavesAndComesBackKeepsItsVolume() {
        val frogs = Sound.Frogs; val rain = Sound.Rain
        var layers = listOf(SoundLayer("rain", 40), SoundLayer("frogs", 85))
        var memory = SoundMix.remember(emptyMap(), layers)
        layers = SoundMix.toggle(layers, frogs, memory)                       // sai
        layers = SoundMix.setVolume(layers, rain, 55); memory = SoundMix.remember(memory, layers)   // mexe em outro
        layers = SoundMix.toggle(layers, frogs, memory)                       // volta
        assertTrue(layers.first { it.key == "frogs" }.volume == 85 && layers.first { it.key == "rain" }.volume == 55)
        // um som por vez: escolher o que já teve volume próprio devolve esse volume
        assertTrue(SoundMix.pick(listOf(SoundLayer("rain", 55)), frogs, memory).single().volume == 85)
    }

    @Test fun headroomDependsOnVoiceCountNotOnVolumes() {
        assertTrue(SoundMixer.headroom(1f) == 1f && SoundMixer.headroom(2f) == 1f)
        assertTrue(SoundMixer.headroom(4f) < SoundMixer.headroom(3f) && SoundMixer.headroom(8f) > 0.4f)
    }

    @Test fun printCurves() {
        for ((name, others, master) in listOf(
            Triple("sapos sozinho, geral 80", emptyList<SoundLayer>(), 80),
            Triple("sapos sozinho, geral 100", emptyList(), 100),
            Triple("sapos + chuva + pássaros, geral 80", listOf(SoundLayer("rain", 70), SoundLayer("birds", 70)), 80),
            Triple("sapos + 4 sons, geral 100", listOf(SoundLayer("rain", 80), SoundLayer("birds", 80), SoundLayer("wind", 80), SoundLayer("stream", 80)), 100),
        )) println("$name: " + steps(others, master).filter { it.first >= 10 }.joinToString { "${it.first}→${"%.1f".format(it.second)}dB" })
    }
}
