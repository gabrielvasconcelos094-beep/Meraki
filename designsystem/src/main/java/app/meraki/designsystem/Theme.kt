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

/**
 * Linguagem visual do app. Orgânico (minimalista escandinavo) é o padrão; pixel art é o estilo
 * das versões 0.1–0.3, preservado como opção.
 */
enum class UiStyle { Organic, Pixel }

val LocalUiStyle = staticCompositionLocalOf { UiStyle.Organic }

private val LocalMerakiColors = staticCompositionLocalOf { OrganicLightColors }
private val LocalMerakiTypography = staticCompositionLocalOf { OrganicTypography }

object Meraki {
    val colors: MerakiColors
        @Composable get() = LocalMerakiColors.current
    val type: MerakiTypography
        @Composable get() = LocalMerakiTypography.current
    val style: UiStyle
        @Composable get() = LocalUiStyle.current
    val isPixel: Boolean
        @Composable get() = LocalUiStyle.current == UiStyle.Pixel
}

@Composable
fun MerakiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    style: UiStyle = UiStyle.Organic,
    content: @Composable () -> Unit,
) {
    // A paleta dos projetos é lida também fora da composição (PDF, widget): fica num campo global.
    ProjectPalette.style = style
    val organic = style == UiStyle.Organic
    val colors = when {
        organic && darkTheme -> OrganicDarkColors
        organic -> OrganicLightColors
        darkTheme -> DarkColors
        else -> LightColors
    }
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
        LocalMerakiTypography provides if (organic) OrganicTypography else DefaultTypography,
        LocalUiStyle provides style,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
