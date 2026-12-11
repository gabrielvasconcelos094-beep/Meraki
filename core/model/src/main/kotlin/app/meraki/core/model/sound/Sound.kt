package app.meraki.core.model.sound

import kotlinx.serialization.Serializable

/** Grupos do catálogo de ambientes sonoros (D-044). */
enum class SoundGroup { Nature, Cozy, Noise, Music }

/**
 * Ambientes sonoros do foco. Todos são **sintetizados no aparelho** (ver [Synth]): sem arquivos de
 * áudio, sem licenças, sem internet. Café, biblioteca e música clássica ficam de fora por exigirem
 * gravações reais (D-044).
 */
enum class Sound(val key: String, val group: SoundGroup) {
    Rain("rain", SoundGroup.Nature),
    Forest("forest", SoundGroup.Nature),
    Birds("birds", SoundGroup.Nature),
    Wind("wind", SoundGroup.Nature),
    Stream("stream", SoundGroup.Nature),
    Waves("waves", SoundGroup.Nature),
    Fireplace("fireplace", SoundGroup.Cozy),
    WindowRain("window_rain", SoundGroup.Cozy),
    Clock("clock", SoundGroup.Cozy),
    White("white", SoundGroup.Noise),
    Pink("pink", SoundGroup.Noise),
    Brown("brown", SoundGroup.Noise),
    Piano("piano", SoundGroup.Music),
    Ambient("ambient", SoundGroup.Music),
    Bowls("bowls", SoundGroup.Music);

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
