package app.meraki.core.model

import app.meraki.core.model.sound.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.*

class SoundTest {
    private val sr = Synth.SAMPLE_RATE

    /** Gravações de mentira: ruído colorido com nível diferente por som, 2 s, que não fecha o laço de propósito. */
    private val fake = SampleProvider { s ->
        val rng = Rng(s.ordinal + 100L)
        val level = 0.02f + (s.ordinal % 5) * 0.08f
        FloatArray(sr * 2 + 123) { i -> (rng.noise() * 0.6f + sin(i * 0.05f * (1 + s.ordinal % 3))) * level }
    }

    private fun render(sound: Sound, seconds: Int, seed: Long = 7, provider: SampleProvider = fake): FloatArray {
        val m = SoundMixer(seed = seed, samples = provider)
        m.set(listOf(SoundLayer(sound.key, 100)), 100)
        m.fadeTo(1f, 0f)
        val out = FloatArray(sr * seconds)
        m.render(out)
        return out
    }

    private fun rms(a: FloatArray, from: Int = 0) = sqrt(a.drop(from).sumOf { it.toDouble() * it } / (a.size - from)).toFloat()

    @Test fun everySoundIsAudibleFiniteAndBounded() {
        for (s in Sound.entries) {
            val out = render(s, 14)
            assertTrue(out.all { it.isFinite() && abs(it) <= 1f }, "${s.key}: amostra inválida")
            val r = rms(out, sr * 3)
            assertTrue(r > 0.01f, "${s.key}: quase mudo (rms=$r)")
            assertTrue(r < 0.35f, "${s.key}: alto demais (rms=$r)")
            assertTrue(abs(out.average()) < 0.05, "${s.key}: deslocamento DC")
        }
    }

    @Test fun recordedSoundWithoutItsFileIsSilentInsteadOfCrashing() {
        val out = render(Sound.Rain, 2, provider = SampleProvider.None)
        assertTrue(out.all { it == 0f })
    }

    @Test fun deterministicForSameSeedAndDifferentForOthers() {
        val a = render(Sound.Rain, 2, 5); val b = render(Sound.Rain, 2, 5); val c = render(Sound.Rain, 2, 6)
        assertContentEquals(a, b)
        assertFalse(a.contentEquals(c))
    }

    @Test fun loopsAreLeveledToTheSameLoudnessWithinTheBoostLimit() {
        val rng = Rng(1)
        fun noise(level: Float) = FloatArray(sr * 2) { rng.noise() * level }
        fun rmsOf(a: FloatArray) = sqrt(a.sumOf { it.toDouble() * it } / a.size).toFloat()
        val loud = SampleLoop.prepare(noise(0.6f), sr); val mid = SampleLoop.prepare(noise(0.1f), sr); val quiet = SampleLoop.prepare(noise(0.004f), sr)
        assertEquals(SampleLoop.TARGET_RMS, rmsOf(loud), 0.02f)
        assertEquals(SampleLoop.TARGET_RMS, rmsOf(mid), 0.03f)
        assertTrue(rmsOf(quiet) < SampleLoop.TARGET_RMS, "sons muito baixos não são amplificados sem limite")
    }

    @Test fun sparseLoudDropsDoNotClipAndStayUnderTheCeiling() {
        // "chuva": ruído fraco com gotas ~20x mais fortes; antes, o ganho levava as gotas a mais de 2 e estourava
        val rng = Rng(5)
        val raw = FloatArray(sr * 3) { rng.noise() * 0.03f }
        for (k in 0 until 40) { val at = 2000 + k * 3500; for (j in 0 until 30) raw[at + j] += rng.noise() * 0.65f }
        val loop = SampleLoop.prepare(raw, sr)
        assertTrue(loop.maxOf { abs(it) } <= SampleLoop.CEILING + 1e-4f, "pico ${loop.maxOf { abs(it) }}")
        // e continua sendo chuva: as gotas aparecem bem acima do fundo
        val bed = rms(loop.copyOfRange(0, 1500))
        assertTrue(loop.maxOf { abs(it) } > bed * 6f)
    }

    @Test fun infrasoundDoesNotStealLoudness() {
        // 10 Hz muito forte + ruído audível fraco: o nível vem do ruído, e o infrassom sai
        val rng = Rng(3)
        val raw = FloatArray(sr * 3) { (sin(2.0 * PI * 10.0 * it / sr) * 0.3 + rng.noise() * 0.02).toFloat() }
        val loop = SampleLoop.prepare(raw, sr)
        val slow = sqrt(loop.drop(sr / 2).take(sr).map { it.toDouble() }.let { w -> val m = w.average(); w.sumOf { (it - m) * (it - m) } / w.size })
        // com infrassom removido, o RMS final é de ruído amplificado (>> 0,02) e não de seno de 0,3
        assertTrue(rms(loop, sr / 2) > 0.04f, "ruído amplificado, não atenuado: ${rms(loop, sr / 2)}")
        assertTrue(slow < 0.3, "sem o seno de 10 Hz")
    }

    @Test fun pickReplacesThePreviousSoundAndKeepsItsVolume() {
        var l = SoundMix.pick(emptyList(), Sound.Rain)
        assertEquals(listOf("rain"), l.map { it.key })
        l = SoundMix.setVolume(l, Sound.Rain, 35)
        l = SoundMix.pick(l, Sound.Forest)
        assertEquals(listOf("forest"), l.map { it.key }); assertEquals(35, l.single().volume)
        assertEquals(emptyList(), SoundMix.pick(l, Sound.Forest), "tocar no mesmo desliga")
        // vindo de uma mistura, escolher um som deixa só ele
        val mix = listOf(SoundLayer("rain", 50), SoundLayer("birds", 60))
        assertEquals(listOf("forest"), SoundMix.pick(mix, Sound.Forest).map { it.key })
        assertEquals(listOf("rain"), SoundMix.pick(mix, Sound.Rain).map { it.key })
    }

    @Test fun loopCacheLoadsEachSoundOnceEvenFromManyThreadsAndMixers() {
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val slow = SampleProvider { s -> calls.incrementAndGet(); Thread.sleep(80); fake.load(s) }
        val cache = LoopCache(slow, sr)
        val threads = (1..6).map { Thread { cache.get(Sound.Rain); SoundMixer(loops = cache).set(listOf(SoundLayer("rain", 70)), 80) } }
        threads.forEach { it.start() }; threads.forEach { it.join() }
        assertEquals(1, calls.get(), "a gravação é carregada uma vez só")
        assertNotNull(cache.peek(Sound.Rain)); assertNull(cache.peek(Sound.Forest), "peek não carrega")
        assertEquals(1, calls.get())
    }

    @Test fun loopCacheForgetsTheLeastRecentlyUsedAndDoesNotKeepFailures() {
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val cache = LoopCache({ s -> calls.incrementAndGet(); if (s == Sound.Cafe) null else fake.load(s) }, sr, budget = 2 * fake.load(Sound.Rain)!!.size + 1000)
        cache.get(Sound.Rain); cache.get(Sound.Forest); cache.get(Sound.Rain); cache.get(Sound.Wind)
        assertNotNull(cache.peek(Sound.Rain), "o mais usado ficou"); assertNull(cache.peek(Sound.Forest), "o menos usado saiu")
        val before = calls.get(); cache.get(Sound.Cafe); cache.get(Sound.Cafe)
        assertEquals(before + 2, calls.get(), "falha não é guardada: tenta de novo")
    }

    @Test fun addingASlowSoundNeverBlocksTheAudioThread() {
        val slow = SampleProvider { s -> Thread.sleep(600); fake.load(s) }
        val m = SoundMixer(samples = slow)
        m.prepare(listOf(SoundLayer("wind", 70)))
        m.set(listOf(SoundLayer("wind", 70)), 80); m.fadeTo(1f, 0f)           // já carregado: entra na hora
        val loading = Thread { m.set(listOf(SoundLayer("wind", 70), SoundLayer("rain", 70)), 80) }
        loading.start(); Thread.sleep(100) // a carga lenta está em andamento
        val t0 = System.nanoTime()
        m.render(FloatArray(2400))
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue(ms < 200, "render esperou $ms ms por uma carga que leva 600 ms")
        loading.join()
    }

    @Test fun rampIsShorterWhenAsked() {
        fun risingSamples(ramp: Float): Int {
            val m = SoundMixer(samples = fake); m.set(listOf(SoundLayer("rain", 100)), 100, ramp); m.fadeTo(1f, 0f)
            val out = FloatArray(sr * 2); m.render(out)
            return out.indexOfFirst { abs(it) > 0.05f }.let { if (it < 0) out.size else it }
        }
        assertTrue(risingSamples(0.3f) < risingSamples(1.5f), "rampa curta aparece antes")
    }

    @Test fun loopSeamHasNoClick() {
        // seno que não fecha o ciclo: sem tratamento, o pulo do fim para o começo seria grande
        val raw = FloatArray(sr + 1000) { sin(2.0 * PI * 220.0 * it / sr).toFloat() * 0.3f }
        val loop = SampleLoop.prepare(raw, sr)
        val seam = abs(loop[0] - loop[loop.size - 1])
        val typical = (1 until loop.size).maxOf { abs(loop[it] - loop[it - 1]) }
        assertTrue(seam <= typical * 1.5f, "emenda $seam, passo máximo $typical")
        assertTrue(loop.size < raw.size)
    }

    @Test fun silenceWhenNoLayersOrFadedOut() {
        val m = SoundMixer(samples = fake)
        m.set(emptyList(), 80); m.fadeTo(1f, 0f)
        val out = FloatArray(2000); m.render(out)
        assertTrue(out.all { it == 0f })

        m.set(listOf(SoundLayer("rain", 100)), 100); m.fadeTo(1f, 0f)
        m.render(FloatArray(sr * 2))
        m.fadeTo(0f, 0.5f)
        m.render(FloatArray(sr))
        assertTrue(m.silent)
        val after = FloatArray(500); m.render(after)
        assertTrue(after.all { abs(it) < 1e-3f })
    }

    @Test fun layerRemovedFadesOutAndDisappears() {
        val m = SoundMixer(samples = fake)
        m.set(listOf(SoundLayer("rain", 100), SoundLayer("wind", 100)), 100); m.fadeTo(1f, 0f)
        m.render(FloatArray(sr * 2))
        m.set(listOf(SoundLayer("wind", 100)), 100)
        val out = FloatArray(sr * 3); m.render(out)
        assertTrue(out.all { it.isFinite() })
    }

    @Test fun volumeActuallyScalesOutput() {
        fun level(vol: Int): Float {
            val m = SoundMixer(seed = 3, samples = fake); m.set(listOf(SoundLayer("stream", vol)), 100); m.fadeTo(1f, 0f)
            val out = FloatArray(sr * 4); m.render(out); return rms(out, sr * 2)
        }
        assertTrue(level(30) < level(60) && level(60) < level(100))
        assertEquals(0f, level(0), 0.002f)
    }

    @Test fun mixRules() {
        val eight = listOf(Sound.Rain, Sound.Birds, Sound.Firewood, Sound.Sea, Sound.Forest, Sound.Cafe, Sound.Harp, Sound.Clock)
        var l = emptyList<SoundLayer>()
        for (s in eight) l = SoundMix.toggle(l, s)
        assertEquals(8, SoundMix.MAX_LAYERS); assertEquals(8, l.size)
        assertEquals(l, SoundMix.toggle(l, Sound.Wind), "mistura cheia não muda")
        assertFalse(SoundMix.canAdd(l, Sound.Wind)); assertTrue(SoundMix.canAdd(l, Sound.Rain))
        assertEquals(7, SoundMix.toggle(l, Sound.Birds).size)
        assertEquals(40, SoundMix.setVolume(l, Sound.Rain, 40).first { it.key == "rain" }.volume)
        assertEquals(100, SoundMix.setVolume(l, Sound.Rain, 400).first { it.key == "rain" }.volume)
        assertEquals(8, SoundMix.clean(l + SoundLayer("rain") + SoundLayer("???")).size)
        assertEquals(8, SoundMix.clean(l + SoundLayer("wind")).size, "além do limite é cortado")
    }

    @Test fun eightLayersAtFullVolumeStayBoundedAndNotMuchLouderThanOne() {
        fun run(layers: List<SoundLayer>): FloatArray {
            val m = SoundMixer(seed = 4, samples = fake); m.set(layers, 100); m.fadeTo(1f, 0f)
            val out = FloatArray(sr * 6); m.render(out); return out
        }
        val eight = listOf("rain", "birds", "firewood", "sea", "forest", "cafe", "harp", "clock").map { SoundLayer(it, 100) }
        val many = run(eight); val one = run(eight.take(1))
        assertTrue(many.all { it.isFinite() && abs(it) <= 0.9f + 1e-4f })
        val ratio = rms(many, sr * 3) / rms(one, sr * 3)
        assertTrue(ratio < 1.8f, "oito camadas ficaram $ratio vezes mais altas que uma")
        assertTrue(ratio > 0.6f, "oito camadas ficaram baixas demais ($ratio)")
    }

    @Test fun keysOfRemovedSoundsAreIgnoredNotFatal() {
        // misturas guardadas por versões antigas (piano, caverna, masmorra…) perdem só o que saiu
        val old = listOf(SoundLayer("piano", 50), SoundLayer("rain", 60), SoundLayer("cave", 40), SoundLayer("dungeon", 30))
        assertEquals(listOf("rain"), SoundMix.clean(old).map { it.key })
        val m = SoundMixer(samples = fake); m.set(old, 80); m.fadeTo(1f, 0f); m.render(FloatArray(1000))
    }

    @Test fun favoritesRules() {
        val l = listOf(SoundLayer("rain", 60), SoundLayer("birds", 40))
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
        assertEquals(60, Sound.entries.size)
    }

    @Test fun heavyLowFrequencySoundsAreNotLouderThanTheRest() {
        // ruído marrom: quase tudo abaixo de 150 Hz; medir só o que passa disso o deixaria enorme
        val rng = Rng(11)
        var y = 0f
        val brown = FloatArray(sr * 3) { y = 0.995f * y + rng.noise() * 0.05f; y }
        val white = FloatArray(sr * 3) { rng.noise() * 0.1f }
        val a = rms(SampleLoop.prepare(brown, sr), sr / 2); val b = rms(SampleLoop.prepare(white, sr), sr / 2)
        assertTrue(a < b * 2.2f, "grave $a contra agudo $b")
    }

    @Test fun cacheStaysWithinBudgetButAlwaysKeepsTheNewest() {
        val big = SampleProvider { FloatArray(100_000) { 0.1f } }
        val cache = LoopCache(big, sr, budget = 250_000)
        for (s in listOf(Sound.Rain, Sound.Wind, Sound.Sea, Sound.Forest)) cache.get(s)
        assertTrue(cache.size <= 250_000, "memória ${cache.size}")
        assertNotNull(cache.peek(Sound.Forest))
        val one = LoopCache(big, sr, budget = 10)
        assertNotNull(one.get(Sound.Rain)); assertNotNull(one.peek(Sound.Rain), "um laço maior que o orçamento ainda toca")
    }

    @Test fun aSoundThatIsPlayingIsNotReloadedEvenIfTheCacheForgotIt() {
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val counting = SampleProvider { s -> if (s == Sound.Rain) calls.incrementAndGet(); fake.load(s) }
        val one = fake.load(Sound.Rain)!!.size
        val cache = LoopCache(counting, sr, budget = one * 2)
        val m = SoundMixer(loops = cache)
        val rain = listOf(SoundLayer("rain", 70))
        m.prepare(rain); m.set(rain, 80); m.fadeTo(1f, 0f)
        for (s in listOf(Sound.Wind, Sound.Sea, Sound.Forest)) cache.get(s) // passa do orçamento: a chuva sai do cache
        assertNull(cache.peek(Sound.Rain))
        m.prepare(rain + SoundLayer("wind", 50)); m.set(rain + SoundLayer("wind", 50), 80)
        assertEquals(1, calls.get(), "a chuva que já toca não é carregada de novo")
    }

    @Test fun warmingStopsWhenHalfTheBudgetIsUsed() {
        val big = SampleProvider { FloatArray(100_000) { 0.1f } }
        val cache = LoopCache(big, sr, budget = 250_000)
        cache.warm(listOf(Sound.Rain, Sound.Wind, Sound.Sea, Sound.Forest))
        assertTrue(cache.size <= 250_000 / 2 + 100_000, "aqueceu demais: ${cache.size}")
        assertFalse(cache.has(Sound.Forest))
    }
}
