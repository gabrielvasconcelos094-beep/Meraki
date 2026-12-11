package app.meraki.core.model.sound

import kotlinx.serialization.Serializable

/** Grupos do catálogo de ambientes sonoros (D-044). */
enum class SoundGroup { Nature, Animals, Cozy, Places }

/**
 * Ambientes sonoros do foco. Quase todos são **gravações em laço** fornecidas pelo usuário e
 * guardadas no app ([sampled]); só os pássaros são sintetizados no aparelho (ver [Synth]).
 * Tudo funciona sem internet. Chaves antigas, de sons que saíram do catálogo, são ignoradas
 * por [SoundMix.clean].
 */
enum class Sound(val key: String, val group: SoundGroup, val sampled: Boolean = true) {
    Rain("rain", SoundGroup.Nature),
    Forest("forest", SoundGroup.Nature),
    Thunder("thunder", SoundGroup.Nature),
    Wind("wind", SoundGroup.Nature),
    River("river", SoundGroup.Nature),
    Ocean("ocean", SoundGroup.Nature),
    DesertWind("desert_wind", SoundGroup.Nature),
    Birds("birds", SoundGroup.Animals, sampled = false),
    Wolves("wolves", SoundGroup.Animals),
    Owls("owls", SoundGroup.Animals),
    Ravens("ravens", SoundGroup.Animals),
    Crickets("crickets", SoundGroup.Animals),
    Campfire("campfire", SoundGroup.Cozy),
    RainRoof("rain_roof", SoundGroup.Cozy),
    Night("night", SoundGroup.Cozy),
    CityNight("city_night", SoundGroup.Places),
    Cave("cave", SoundGroup.Places),
    Dungeon("dungeon", SoundGroup.Places);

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
    const val MAX_LAYERS = 3
    const val MAX_FAVORITES = 12

    /** Camadas conhecidas, sem repetição, no máximo [MAX_LAYERS]. */
    fun clean(layers: List<SoundLayer>): List<SoundLayer> =
        layers.filter { Sound.byKey(it.key) != null }.distinctBy { it.key }.take(MAX_LAYERS)
            .map { it.copy(volume = it.volume.coerceIn(0, 100)) }

    fun has(layers: List<SoundLayer>, sound: Sound) = layers.any { it.key == sound.key }

    fun canAdd(layers: List<SoundLayer>, sound: Sound) = has(layers, sound) || layers.size < MAX_LAYERS

    /** Liga ou desliga um som. Se a mistura está cheia, não muda. */
    fun toggle(layers: List<SoundLayer>, sound: Sound): List<SoundLayer> = when {
        has(layers, sound) -> layers.filterNot { it.key == sound.key }
        layers.size < MAX_LAYERS -> layers + SoundLayer(sound.key)
        else -> layers
    }

    /**
     * Modo de um som por vez: escolher outro **troca** o som atual (herdando o volume dele); escolher
     * o que já está ligado desliga. Sobra sempre no máximo uma camada.
     */
    fun pick(layers: List<SoundLayer>, sound: Sound): List<SoundLayer> = when {
        layers.size == 1 && has(layers, sound) -> emptyList()
        else -> listOf(SoundLayer(sound.key, layers.firstOrNull { it.key == sound.key }?.volume ?: layers.firstOrNull()?.volume ?: SoundLayer(sound.key).volume))
    }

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
