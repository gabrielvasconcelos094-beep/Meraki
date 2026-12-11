package app.meraki.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Jersey 15 (OFL): fonte pixel de formas limpas para títulos, rótulos e números. Substituiu a Pixelify Sans
 * (0.9.2), cujos "e", "z", "1" e "7" eram difíceis de ler. Só tem um peso; o mesmo arquivo serve a todos,
 * para o Compose não fabricar negrito. É menor que a Figtree no mesmo tamanho: por isso os tamanhos
 * do estilo pixel são ~25% maiores.
 */
val Pixelify = FontFamily(
    Font(R.font.jersey15, FontWeight.Normal),
    Font(R.font.jersey15, FontWeight.Medium),
    Font(R.font.jersey15, FontWeight.Bold),
)

val Figtree = FontFamily(
    Font(R.font.figtree_400, FontWeight.Normal),
    Font(R.font.figtree_500, FontWeight.Medium),
    Font(R.font.figtree_600, FontWeight.SemiBold),
    Font(R.font.figtree_700, FontWeight.Bold),
)

/** Fraunces suave (eixo SOFT no máximo): títulos do estilo orgânico, com curvas de folha. */
val Fraunces = FontFamily(
    Font(R.font.fraunces_500, FontWeight.Medium),
    Font(R.font.fraunces_600, FontWeight.SemiBold),
    Font(R.font.fraunces_600, FontWeight.Bold),
)

@Immutable
data class MerakiTypography(
    val display: TextStyle,
    val title: TextStyle,
    val reading: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val label: TextStyle,
    val support: TextStyle,
    val caption: TextStyle,
    /** Família dos títulos e rótulos curtos: pixelada no estilo pixel, serifada no orgânico. */
    val accent: FontFamily,
    /** Números e rótulos curtos em destaque (antes `PixelLabel`). */
    val tag: TextStyle,
)

val DefaultTypography = MerakiTypography(
    display = TextStyle(fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = 42.sp, lineHeight = 44.sp),
    title = TextStyle(fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 30.sp),
    reading = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyStrong = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    label = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
    support = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    caption = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    accent = Pixelify,
    tag = TextStyle(fontFamily = Pixelify, fontWeight = FontWeight.Medium, fontSize = 19.sp, lineHeight = 21.sp),
)

/**
 * Estilo orgânico: serifa suave nos títulos, Figtree no corpo; rótulos curtos em versalete
 * espaçado, sem peso excessivo, como etiquetas de um caderno de campo.
 */
val OrganicTypography = MerakiTypography(
    display = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 31.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp),
    title = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    reading = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 25.sp),
    body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyStrong = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    label = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    support = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    caption = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    accent = Fraunces,
    tag = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.8.sp),
)

/** Jardim ilustrado: títulos maiores e mais firmes, como de capítulo de livro; rótulos sem versalete. */
val IllustratedTypography = OrganicTypography.copy(
    display = OrganicTypography.display.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    title = OrganicTypography.title.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    tag = OrganicTypography.tag.copy(letterSpacing = 0.2.sp),
)

/** Números e rótulos curtos, no estilo visual em uso. */
val PixelLabel: TextStyle
    @Composable get() = Meraki.type.tag

/** [PixelLabel] reduzido; no estilo orgânico nunca abaixo de 11 sp, para continuar legível. */
@Composable
fun pixelLabel(scale: Float): TextStyle {
    val t = Meraki.type.tag
    if (Meraki.isPixel) return t.copy(fontSize = t.fontSize * scale, lineHeight = t.lineHeight * scale)
    val size = maxOf(t.fontSize.value * scale, 11f)
    return t.copy(fontSize = size.sp, lineHeight = (size * 1.3f).sp)
}
