package androidx.activity.compose

import androidx.compose.runtime.Composable

/** No iPhone não há botão Voltar: toda tela tem a sua saída à vista, no alto. */
@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {}
