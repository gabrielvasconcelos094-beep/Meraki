@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package app.meraki.focus

import android.content.Context
import app.meraki.data.MerakiJson
import app.meraki.data.MerakiRepository
import java.time.Instant
import kotlin.js.js
import kotlinx.serialization.Serializable

/** Estado de uma sessão de foco, guardado para sobreviver ao app fechado. */
@Serializable
data class FocusState(
    val endsAt: Long,
    val totalMinutes: Int,
    val practiceId: String?,
    val projectId: String?,
    val label: String,
    /** Restante em ms quando pausado; nulo se correndo. */
    val pausedLeft: Long?,
    /** Pausa entre focos: não vira registro no diário. */
    val isBreak: Boolean = false,
)

private fun lerNota(k: String): String = js("window.MerakiApp.nota(k)")
private fun guardarNota(k: String, v: String): Unit = js("window.MerakiApp.guardarNota(k, v)")

/**
 * O foco no iPhone conta pela hora de término, e não por um alarme: a web não toca com a tela bloqueada. Quem fecha uma
 * sessão que acabou com o app fechado é [settle], ao abrir ou voltar, com a hora em que ela acabou.
 */
object Focus {
    private const val SESSAO = "foco"
    private const val FEITO = "foco-feito"
    private inline fun <reified T> ler(k: String): T? = lerNota(k).takeIf { it.isNotEmpty() }?.let { runCatching { MerakiJson.decodeFromString<T>(it) }.getOrNull() }
    private fun guardar(s: FocusState?) = guardarNota(SESSAO, s?.let { MerakiJson.encodeToString(FocusState.serializer(), it) } ?: "")

    fun state(ctx: Context): FocusState? = ler(SESSAO)

    fun start(ctx: Context, minutes: Int, practiceId: String?, projectId: String?, label: String, silence: Boolean, isBreak: Boolean = false) =
        guardar(FocusState(System.currentTimeMillis() + minutes * 60_000L, minutes, practiceId, projectId, label, null, isBreak))

    fun pause(ctx: Context) { state(ctx)?.takeIf { it.pausedLeft == null }?.let { guardar(it.copy(pausedLeft = (it.endsAt - System.currentTimeMillis()).coerceAtLeast(0))) } }

    fun resume(ctx: Context) { val s = state(ctx) ?: return; val left = s.pausedLeft ?: return; guardar(s.copy(endsAt = System.currentTimeMillis() + left, pausedLeft = null)) }

    /** Conclui a sessão que chegou ao fim, uma vez só. */
    fun complete(ctx: Context): FocusState? {
        val s = state(ctx) ?: return null
        if (s.pausedLeft != null || System.currentTimeMillis() < s.endsAt) return null
        stop(ctx)
        if (!s.isBreak) guardarNota(FEITO, s.totalMinutes.toString() + "\n" + s.label)
        return s
    }

    fun takeLastDone(ctx: Context): Pair<String, Int>? {
        val t = lerNota(FEITO).takeIf { it.isNotEmpty() } ?: return null
        guardarNota(FEITO, "")
        return t.substringAfter('\n') to (t.substringBefore('\n').toIntOrNull() ?: return null)
    }

    fun stop(ctx: Context) = guardar(null)

    fun settle(repo: MerakiRepository) {
        val s = complete(Context) ?: return
        if (!s.isBreak) repo.logFocus(s.practiceId, s.projectId, s.totalMinutes, s.label, Instant.ofEpochMilli(s.endsAt))
    }
}
