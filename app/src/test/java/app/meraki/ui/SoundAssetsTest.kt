package app.meraki.ui

import androidx.test.core.app.ApplicationProvider
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.SoundLayer
import app.meraki.core.model.sound.SoundMixer
import app.meraki.core.model.sound.Synth
import app.meraki.focus.AmbienceSamples
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.sqrt

/** As gravações empacotadas existem, têm o formato esperado e tocam pela mistura (sem hardware de áudio). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SoundAssetsTest {
    private val samples = AmbienceSamples(ApplicationProvider.getApplicationContext())

    @Test fun everyRecordedSoundHasItsFileInTheExpectedFormat() {
        for (s in Sound.entries.filter { it.sampled }) {
            val data = samples.load(s)
            assertNotNull("${s.key}: arquivo ausente ou em formato inesperado", data)
            assertEquals("${s.key}: 13,2 s a 48 kHz", 633_600, data!!.size)
            assertTrue("${s.key}: amostras inválidas", data.all { it.isFinite() && abs(it) <= 1f })
            assertTrue("${s.key}: mudo", data.maxOf { abs(it) } > 0.05f)
        }
        assertNull(samples.load(Sound.Birds)) // sintetizado: não tem arquivo
    }

    @Test fun mixerPlaysRecordedSoundsAtComparableLevels() {
        val levels = Sound.entries.filter { it.sampled }.associateWith { s ->
            val m = SoundMixer(seed = 2, samples = samples); m.set(listOf(SoundLayer(s.key, 100)), 100); m.fadeTo(1f, 0f)
            val out = FloatArray(Synth.SAMPLE_RATE * 6); m.render(out)
            assertTrue("${s.key}: fora dos limites", out.all { it.isFinite() && abs(it) <= 1f })
            sqrt(out.drop(Synth.SAMPLE_RATE * 2).sumOf { it.toDouble() * it } / (out.size - Synth.SAMPLE_RATE * 2)).toFloat()
        }
        levels.forEach { (s, r) -> assertTrue("${s.key}: nível $r", r in 0.02f..0.3f) }
    }

    @Test fun parseWavRejectsOtherFormats() {
        assertNull(AmbienceSamples.parseWav(ByteArray(10)))
        assertNull(AmbienceSamples.parseWav("RIFF".toByteArray() + ByteArray(100)))
    }
}
