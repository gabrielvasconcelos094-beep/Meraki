package androidx.compose.ui.res

import androidx.compose.runtime.Composable
import app.meraki.Textos

internal fun texto(id: Int, args: Array<out Any>): String = Textos.de(id).let { if (args.isEmpty()) it else it.format(*args) }
@Composable fun stringResource(id: Int): String = Textos.de(id)
@Composable fun stringResource(id: Int, vararg args: Any): String = texto(id, args)
/** Português do Brasil: 0 e 1 no singular; quem quer o zero no plural já pede assim (ver `plural`, em Format.kt). */
@Composable fun pluralStringResource(id: Int, count: Int, vararg args: Any): String =
    Textos.plural(id, count == 0 || count == 1).let { if (args.isEmpty()) it else it.format(*args) }
