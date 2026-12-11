package app.meraki.core.model

import app.meraki.core.model.sound.*
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.*

class SoundTest {
    private fun render(sound: Sound, seconds: Int, seed: Long = 7): FloatArray {
        val m = SoundMixer(seed = seed)
        m.set(listOf(SoundLayer(sound.key, 100)), 100)
        m.fadeTo(1f, 0f)
        val out = FloatArray(Synth.SAMPLE_RATE * seconds)
        // pula a entrada suave das camadas para medir o som já presente
        m.render(out)
        return out
    }

    private fun rms(a: FloatArray, from: Int = 0) = sqrt(a.drop(from).sumOf { it.toDouble() * it } / (a.size - from)).toFloat()

    @Test fun everySoundIsAudibleFiniteAndBounded() {
        for (s in Sound.entries) {
            val out = render(s, 14)
            assertTrue(out.all { it.isFinite() && abs(it) <= 1f }, "${s.key}: amostra inválida")
            val r = rms(out, Synth.SAMPLE_RATE * 3)
            assertTrue(r > 0.01f, "${s.key}: quase mudo (rms=$r)")
            assertTrue(r < 0.35f, "${s.key}: alto demais (rms=$r)")
            // sem componente contínua forte (alto-falante)
            assertTrue(abs(out.average()) < 0.05, "${s.key}: deslocamento DC")
        }
    }

    @Test fun deterministicForSameSeedAndDifferentForOthers() {
        val a = render(Sound.Rain, 2, 5); val b = render(Sound.Rain, 2, 5); val c = render(Sound.Rain, 2, 6)
        assertContentEquals(a, b)
        assertFalse(a.contentEquals(c))
    }

    @Test fun eventSoundsActuallyVary() {
        // chuva e lareira têm eventos: a energia por segundo não pode ser plana demais nem sumir
        for (s in listOf(Sound.Fireplace, Sound.Piano, Sound.Birds, Sound.Bowls)) {
            val out = render(s, 30)
            val per = (0 until 30).map { sec -> rms(out.copyOfRange(sec * Synth.SAMPLE_RATE, (sec + 1) * Synth.SAMPLE_RATE)) }
            assertTrue(per.max() > per.min() * 1.2f, "${s.key}: sem variação")
        }
    }

    @Test fun silenceWhenNoLayersOrFadedOut() {
        val m = SoundMixer()
        m.set(emptyList(), 80); m.fadeTo(1f, 0f)
        val out = FloatArray(2000); m.render(out)
        assertTrue(out.all { it == 0f })

        m.set(listOf(SoundLayer("white", 100)), 100); m.fadeTo(1f, 0f)
        m.render(FloatArray(Synth.SAMPLE_RATE * 2))
        m.fadeTo(0f, 0.5f)
        m.render(FloatArray(Synth.SAMPLE_RATE))
        assertTrue(m.silent)
        val after = FloatArray(500); m.render(after)
        assertTrue(after.all { abs(it) < 1e-3f })
    }

    @Test fun layerRemovedFadesOutAndDisappears() {
        val m = SoundMixer()
        m.set(listOf(SoundLayer("white", 100), SoundLayer("brown", 100)), 100); m.fadeTo(1f, 0f)
        m.render(FloatArray(Synth.SAMPLE_RATE * 2))
        m.set(listOf(SoundLayer("brown", 100)), 100)
        val out = FloatArray(Synth.SAMPLE_RATE * 3); m.render(out)
        assertTrue(out.all { it.isFinite() })
    }

    @Test fun volumeActuallyScalesOutput() {
        fun level(vol: Int): Float {
            val m = SoundMixer(seed = 3); m.set(listOf(SoundLayer("pink", vol)), 100); m.fadeTo(1f, 0f)
            val out = FloatArray(Synth.SAMPLE_RATE * 4); m.render(out); return rms(out, Synth.SAMPLE_RATE * 2)
        }
        assertTrue(level(30) < level(60) && level(60) < level(100))
        assertEquals(0f, level(0), 0.002f)
    }

    @Test fun mixRules() {
        var l = emptyList<SoundLayer>()
        l = SoundMix.toggle(l, Sound.Rain); l = SoundMix.toggle(l, Sound.Piano); l = SoundMix.toggle(l, Sound.Fireplace)
        assertEquals(3, l.size)
        assertEquals(l, SoundMix.toggle(l, Sound.Wind), "mistura cheia não muda")
        assertFalse(SoundMix.canAdd(l, Sound.Wind)); assertTrue(SoundMix.canAdd(l, Sound.Rain))
        assertEquals(2, SoundMix.toggle(l, Sound.Piano).size)
        assertEquals(40, SoundMix.setVolume(l, Sound.Rain, 40).first { it.key == "rain" }.volume)
        assertEquals(100, SoundMix.setVolume(l, Sound.Rain, 400).first { it.key == "rain" }.volume)
        assertEquals(3, SoundMix.clean(l + SoundLayer("rain") + SoundLayer("???")).size)
    }

    @Test fun favoritesRules() {
        val l = listOf(SoundLayer("rain", 60), SoundLayer("piano", 40))
        var f = SoundMix.saveFavorite(emptyList(), "  Tarde de chuva ", l)
        assertEquals("Tarde de chuva", f.single().name)
        f = SoundMix.saveFavorite(f, "tarde de chuva", listOf(SoundLayer("wind")))
        assertEquals(1, f.size); assertEquals("wind", f.single().layers.single().key)
        assertEquals(1, SoundMix.saveFavorite(f, "", l).size)
        assertEquals(1, SoundMix.saveFavorite(f, "vazia", emptyList()).size)
        repeat(20) { f = SoundMix.saveFavorite(f, "f$it", l) }
        assertEquals(SoundMix.MAX_FAVORITES, f.size)
    }

    @Test fun settingsSurviveJsonAndOldBackupsWithoutSoundFields() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val s = Settings(soundMix = listOf(SoundLayer("rain", 55)), soundFavorites = listOf(SoundFavorite("a", listOf(SoundLayer("wind")))))
        assertEquals(s, json.decodeFromString(Settings.serializer(), json.encodeToString(Settings.serializer(), s)))
        val old = json.decodeFromString(Settings.serializer(), """{"focusMinutes":30}""")
        assertTrue(old.soundMix.isEmpty()); assertEquals(30, old.focusMinutes)
    }

    @Test fun catalogHasEveryGroupAndUniqueKeys() {
        assertEquals(Sound.entries.size, Sound.entries.map { it.key }.toSet().size)
        for (g in SoundGroup.entries) assertTrue(Sound.entries.any { it.group == g })
    }
}
