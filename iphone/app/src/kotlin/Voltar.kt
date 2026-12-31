package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/**
 * O "Voltar" do Android vira o gesto do iPhone: arrastar da borda esquerda para a direita (reconhecido em index.html).
 * Toda tela também tem a sua saída à vista, no alto.
 */
object Voltar {
    internal class Passo(var ligado: Boolean, var fazer: () -> Unit)
    internal val passos = mutableListOf<Passo>()
    /** Faz o passo ligado mais recente. */
    fun voltar() { passos.lastOrNull { it.ligado }?.fazer?.invoke() }
}

@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val passo = remember { Voltar.Passo(enabled, onBack) }
    SideEffect { passo.ligado = enabled; passo.fazer = onBack }
    DisposableEffect(passo) { Voltar.passos += passo; onDispose { Voltar.passos -= passo } }
}
