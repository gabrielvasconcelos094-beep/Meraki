package app.meraki.core.model.sound

import kotlinx.serialization.Serializable

/** Grupos do catálogo de ambientes sonoros (D-044), na ordem em que aparecem na tela. */
enum class SoundGroup { Rain, Water, Outdoors, Animals, Noise, City, Home, Music }

/**
 * Ambientes sonoros do foco: **gravações em laço** fornecidas pelo usuário e guardadas no app
 * (`docs/sons.md`). Tudo funciona sem internet. Chaves antigas, de sons que saíram do catálogo, são
 * ignoradas por [SoundMix.clean].
 */
enum class Sound(val key: String, val group: SoundGroup) {
    Rain("rain", SoundGroup.Rain),
    HeavyRain("heavy_rain", SoundGroup.Rain),
    RainRoof("rain_roof", SoundGroup.Rain),
    RainWindow("rain_window", SoundGroup.Rain),
    RainTent("rain_tent", SoundGroup.Rain),
    RainUmbrella("rain_umbrella", SoundGroup.Rain),
    RainPuddle("rain_puddle", SoundGroup.Rain),
    Thunder("thunder", SoundGroup.Rain),
    Sea("sea", SoundGroup.Water),
    Ocean("ocean", SoundGroup.Water),
    Waterfall("waterfall", SoundGroup.Water),
    Stream("stream", SoundGroup.Water),
    Drips("drips", SoundGroup.Water),
    Underwater("underwater", SoundGroup.Water),
    Wind("wind", SoundGroup.Outdoors),
    Leaves("leaves", SoundGroup.Outdoors),
    Chimes("chimes", SoundGroup.Outdoors),
    Snow("snow", SoundGroup.Outdoors),
    Forest("forest", SoundGroup.Outdoors),
    Grassland("grassland", SoundGroup.Outdoors),
    Farm("farm", SoundGroup.Outdoors),
    Firewood("firewood", SoundGroup.Outdoors),
    Birds("birds", SoundGroup.Animals),
    Birds2("birds_2", SoundGroup.Animals),
    Birds3("birds_3", SoundGroup.Animals),
    Owl("owl", SoundGroup.Animals),
    Crickets("crickets", SoundGroup.Animals),
    Frogs("frogs", SoundGroup.Animals),
    Cicadas("cicadas", SoundGroup.Animals),
    Loon("loon", SoundGroup.Animals),
    Seagulls("seagulls", SoundGroup.Animals),
    Whale("whale", SoundGroup.Animals),
    Wolves("wolves", SoundGroup.Animals),
    Purring("purring", SoundGroup.Animals),
    WhiteNoise("white_noise", SoundGroup.Noise),
    PinkNoise("pink_noise", SoundGroup.Noise),
    BrownNoise("brown_noise", SoundGroup.Noise),
    Heartbeat("heartbeat", SoundGroup.Noise),
    Cafe("cafe", SoundGroup.City),
    Crowd("crowd", SoundGroup.City),
    Traffic("traffic", SoundGroup.City),
    Construction("construction", SoundGroup.City),
    Train("train", SoundGroup.City),
    Airplane("airplane", SoundGroup.City),
    Car("car", SoundGroup.City),
    Wipers("wipers", SoundGroup.City),
    Clock("clock", SoundGroup.Home),
    Fan("fan", SoundGroup.Home),
    Typing("typing", SoundGroup.Home),
    Dryer("dryer", SoundGroup.Home),
    HairDryer("hair_dryer", SoundGroup.Home),
    Vacuum("vacuum", SoundGroup.Home),
    Guzheng("guzheng", SoundGroup.Music),
    Harp("harp", SoundGroup.Music),
    Violin("violin", SoundGroup.Music),
    Harmony("harmony", SoundGroup.Music),
    Hope("hope", SoundGroup.Music),
    Within("within", SoundGroup.Music),
    SleepTight("sleep_tight", SoundGroup.Music),
    Bell("bell", SoundGroup.Music);

    companion object {
        fun byKey(key: String): Sound? = entries.firstOrNull { it.key == key }
    }
}

/** Uma camada da mistura: o som e o seu volume (0–100). */
@Serializable
data class SoundLayer(val key: String, val volume: Int = 70)

/** Combinação com nome, guardada nas preferências (vai no backup). */
@Serializable
data class SoundFavorite(val name: String, val layers: List<SoundLayer>)

/** Regras da mistura (puras, para a tela e os testes). */
object SoundMix {
    const val MAX_LAYERS = 8
    const val MAX_FAVORITES = 12

    /** Camadas conhecidas, sem repetição, no máximo [MAX_LAYERS]. */
    fun clean(layers: List<SoundLayer>): List<SoundLayer> =
        layers.filter { Sound.byKey(it.key) != null }.distinctBy { it.key }.take(MAX_LAYERS)
            .map { it.copy(volume = it.volume.coerceIn(0, 100)) }

    fun has(layers: List<SoundLayer>, sound: Sound) = layers.any { it.key == sound.key }

    fun canAdd(layers: List<SoundLayer>, sound: Sound) = has(layers, sound) || layers.size < MAX_LAYERS

    /** Liga ou desliga um som. Se a mistura está cheia, não muda. */
    fun toggle(layers: List<SoundLayer>, sound: Sound, remembered: Map<String, Int> = emptyMap()): List<SoundLayer> = when {
        has(layers, sound) -> layers.filterNot { it.key == sound.key }
        layers.size < MAX_LAYERS -> layers + SoundLayer(sound.key, remembered[sound.key]?.coerceIn(0, 100) ?: SoundLayer(sound.key).volume)
        else -> layers
    }

    /**
     * Modo de um som por vez: escolher outro **troca** o som atual (herdando o volume dele); escolher
     * o que já está ligado desliga. Sobra sempre no máximo uma camada.
     */
    fun pick(layers: List<SoundLayer>, sound: Sound, remembered: Map<String, Int> = emptyMap()): List<SoundLayer> = when {
        layers.size == 1 && has(layers, sound) -> emptyList()
        else -> listOf(SoundLayer(sound.key, layers.firstOrNull { it.key == sound.key }?.volume ?: remembered[sound.key]?.coerceIn(0, 100) ?: layers.firstOrNull()?.volume ?: SoundLayer(sound.key).volume))
    }

    /** Guarda o último volume de cada som que está na mistura, para que ele volte como estava depois de sair e entrar de novo. */
    fun remember(remembered: Map<String, Int>, layers: List<SoundLayer>): Map<String, Int> =
        (remembered + layers.associate { it.key to it.volume.coerceIn(0, 100) }).filterKeys { Sound.byKey(it) != null }

    fun setVolume(layers: List<SoundLayer>, sound: Sound, volume: Int): List<SoundLayer> =
        layers.map { if (it.key == sound.key) it.copy(volume = volume.coerceIn(0, 100)) else it }

    /** Guarda (ou substitui, pelo nome) uma favorita; vazia ou sem nome não vale. */
    fun saveFavorite(favs: List<SoundFavorite>, name: String, layers: List<SoundLayer>): List<SoundFavorite> {
        val n = name.trim().take(30)
        val l = clean(layers)
        if (n.isEmpty() || l.isEmpty()) return favs
        val without = favs.filterNot { it.name.equals(n, ignoreCase = true) }
        return (without + SoundFavorite(n, l)).takeLast(MAX_FAVORITES)
    }

    /** Curva de volume: perceptiva (o ouvido responde ao quadrado aproximadamente). */
    fun gain(volume: Int): Float { val v = volume.coerceIn(0, 100) / 100f; return v * v }
}
