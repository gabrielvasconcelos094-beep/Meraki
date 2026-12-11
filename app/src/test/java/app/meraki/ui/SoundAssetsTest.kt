package app.meraki.ui

import androidx.test.core.app.ApplicationProvider
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.Synth
import app.meraki.focus.AmbienceSamples
import app.meraki.focus.OggDecoder
import app.meraki.focus.OggInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * As gravações empacotadas existem e têm o formato esperado. A decodificação em si (MediaCodec) não roda
 * no Robolectric: ela só pode ser conferida num aparelho.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SoundAssetsTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun everyRecordedSoundHasItsOggInTheExpectedFormat() {
        var total = 0L
        for (s in Sound.entries) {
            val id = AmbienceSamples.rawId(s)
            assertNotNull("${s.key}: sem arquivo mapeado", id)
            val bytes = ctx.resources.openRawResource(id!!).use { it.readBytes() }
            val info = OggInfo.read(bytes)
            assertNotNull("${s.key}: não é OGG Vorbis", info)
            assertEquals("${s.key}: mono", 1, info!!.channels)
            assertTrue("${s.key}: taxa ${info.rate}", info.rate in listOf(32_000, 44_100, 48_000))
            val sec = info.samples / info.rate.toDouble()
            assertTrue("${s.key}: duração $sec s fora de 8–61 s", sec in 8.0..61.0)
            total += bytes.size
        }
        assertTrue("sons empacotados: ${total / 1024} KB", total < 7_000_000)
    }

    @Test fun oggHeaderReaderRejectsOtherData() {
        assertNull(OggInfo.read(ByteArray(10)))
        assertNull(OggInfo.read("OggS".toByteArray() + ByteArray(100)))
        assertNull(OggInfo.read(ByteArray(200) { 7 }))
    }

    @Test fun decoderReturnsNullInsteadOfCrashingOnGarbage() {
        assertNull(OggDecoder.decode(ByteArray(500) { it.toByte() }, Synth.SAMPLE_RATE))
    }

    @Test fun resampleChangesLengthByTheRateRatio() {
        val x = FloatArray(4410) { it / 4410f }
        assertEquals(4800, OggDecoder.resample(x, 44100, 48000).size)
        assertSame(x, OggDecoder.resample(x, 48000, 48000))
    }
}
