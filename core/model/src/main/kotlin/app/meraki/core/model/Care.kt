package app.meraki.core.model

/** Cuidados mostrados durante o foco (D-046). São só símbolos: não mudam a planta nem o Jardim. */
enum class CareAct { Light, Water, Soil, Leaves, Breeze, Rest }

/** Em que ponto da sequência está a sessão: o ato e a fração dele (0–1). */
data class CareStep(val act: CareAct, val fraction: Float, val index: Int, val count: Int)

object Care {
    /**
     * Ordem dos cuidados, conforme a saúde da planta: com sede, a rega vem primeiro; doente, as folhas;
     * morta só recebe luz e brisa (regar uma planta morta sugeriria ressurreição). Sem planta: descanso.
     */
    fun order(health: Health?): List<CareAct> = when (health) {
        null -> listOf(CareAct.Rest)
        Health.Healthy -> listOf(CareAct.Light, CareAct.Water, CareAct.Soil, CareAct.Leaves, CareAct.Breeze)
        Health.Thirsty -> listOf(CareAct.Water, CareAct.Light, CareAct.Soil, CareAct.Leaves, CareAct.Breeze)
        Health.Sick, Health.VerySick -> listOf(CareAct.Leaves, CareAct.Water, CareAct.Soil, CareAct.Light, CareAct.Breeze)
        Health.Dead -> listOf(CareAct.Light, CareAct.Breeze)
    }

    /** O ato do momento, pela fração decorrida da sessão (0–1); atos de mesma duração. */
    fun step(progress: Float, health: Health?): CareStep {
        val acts = order(health)
        val p = progress.coerceIn(0f, 1f)
        val scaled = p * acts.size
        val i = scaled.toInt().coerceAtMost(acts.size - 1)
        return CareStep(acts[i], (scaled - i).coerceIn(0f, 1f), i, acts.size)
    }

    /** Sem sessão correndo (ou na pausa entre focos): a planta só descansa ao sol. */
    fun resting() = CareStep(CareAct.Rest, 0.5f, 0, 1)
}
