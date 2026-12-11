package app.meraki.ui.focus.care

import app.meraki.core.model.Species
import app.meraki.designsystem.SpeciesLook

/** Grade lógica da cena de cuidados (vetorial): 160 × 150; a planta ocupa 100 × 116 dela, a 8 unidades do fundo. */
internal object CareGrid {
    const val W = 160f
    const val H = 150f
    const val CX = 80f
    /** Chão da planta (o `GROUND = 108` do PlantPainter, deslocado para dentro da cena). */
    const val GROUND = 134f
    const val PLANT_W = 100f
    const val PLANT_H = 116f
    const val PLANT_BOTTOM_MARGIN = 8f
}

/** Onde fica a copa da planta, para os cuidados saberem onde agir (valores aproximados por estágio, em unidades da grade). */
internal class Crown(val top: Float, val half: Float, val height: Float) {
    val mid get() = top + height * 0.4f
    companion object {
        private val heightsShrub = floatArrayOf(4f, 20f, 38f, 56f, 66f)
        private val heightsTree = floatArrayOf(4f, 22f, 48f, 74f, 90f)
        private val halfShrub = floatArrayOf(3f, 10f, 16f, 20f, 22f)
        private val halfTree = floatArrayOf(4f, 12f, 24f, 32f, 38f)
        fun of(look: SpeciesLook?): Crown {
            if (look == null) return Crown(CareGrid.GROUND - 4f, 4f, 4f)
            val tree = Species.entries.firstOrNull { it.key == look.species }?.tree ?: false
            val s = look.stage.coerceIn(0, 4)
            val h = (if (tree) heightsTree else heightsShrub)[s]
            val half = (if (tree) halfTree else halfShrub)[s]
            return Crown(CareGrid.GROUND - h, half, h)
        }
    }
}

internal fun smooth(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

/** Entra nos primeiros ~14% do ato e sai nos últimos ~14%. */
internal fun envelope(t: Float): Float = smooth(minOf(t / 0.14f, (1f - t) / 0.14f))

internal fun frac(x: Float): Float = x - kotlin.math.floor(x)
