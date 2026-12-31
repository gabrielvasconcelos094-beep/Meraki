package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * O "Voltar" do Android vira o gesto do iPhone: arrastar da borda esquerda para a direita. index.html o entrega ao Compose como
 * um Esc, e o Compose escolhe quem responde: a caixa ou folha de cima, se houver; senão, a tela. Toda tela também tem a saída à vista.
 */
@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled, onBackCompleted = onBack)
}
