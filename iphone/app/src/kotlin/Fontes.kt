package androidx.compose.ui.text.font

import app.meraki.designsystem.Letras

fun Font(resId: Int, weight: FontWeight = FontWeight.Normal): Font =
    androidx.compose.ui.text.platform.Font(Letras.nomes[resId - 1] + weight.weight, Letras.bytes.getValue(resId), weight)
