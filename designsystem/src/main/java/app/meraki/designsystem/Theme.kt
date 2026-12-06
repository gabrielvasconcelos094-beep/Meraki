package app.meraki.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** Cantos e espaçamentos (docs/design.md, "Forma"). */
object MerakiShapes {
    val small = RoundedCornerShape(14.dp)
    val row = RoundedCornerShape(20.dp)
    val card = RoundedCornerShape(24.dp)
    val pill = RoundedCornerShape(percent = 50)
}

object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val screen = 20.dp
}

private val LocalMerakiColors = staticCompositionLocalOf { LightColors }
private val LocalMerakiTypography = staticCompositionLocalOf { DefaultTypography }

object Meraki {
    val colors: MerakiColors
        @Composable get() = LocalMerakiColors.current
    val type: MerakiTypography
        @Composable get() = LocalMerakiTypography.current
}

@Composable
fun MerakiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    // O Material 3 fica por baixo, só para comportamento e acessibilidade dos componentes;
    // a aparência vem dos tokens do Meraki.
    val scheme = if (darkTheme) {
        darkColorScheme(
            background = colors.ground, surface = colors.surface, onBackground = colors.ink,
            onSurface = colors.ink, primary = colors.ink, onPrimary = colors.ground,
        )
    } else {
        lightColorScheme(
            background = colors.ground, surface = colors.surface, onBackground = colors.ink,
            onSurface = colors.ink, primary = colors.ink, onPrimary = colors.ground,
        )
    }
    CompositionLocalProvider(
        LocalMerakiColors provides colors,
        LocalMerakiTypography provides DefaultTypography,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
