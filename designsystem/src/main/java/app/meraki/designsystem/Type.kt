package app.meraki.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// As instâncias de Fraunces já vêm com o eixo de suavidade (SOFT) em 100 e o tamanho óptico
// fixado para cada uso; por isso são três famílias e não uma.
private val FrauncesDisplay = FontFamily(Font(R.font.fraunces_display, FontWeight.Medium))
private val FrauncesTitle = FontFamily(Font(R.font.fraunces_title, FontWeight.Medium))
private val FrauncesReading = FontFamily(Font(R.font.fraunces_reading, FontWeight.Normal))

val Figtree = FontFamily(
    Font(R.font.figtree_400, FontWeight.Normal),
    Font(R.font.figtree_500, FontWeight.Medium),
    Font(R.font.figtree_600, FontWeight.SemiBold),
    Font(R.font.figtree_700, FontWeight.Bold),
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
)

val DefaultTypography = MerakiTypography(
    display = TextStyle(fontFamily = FrauncesDisplay, fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 38.sp, letterSpacing = (-0.01).em),
    title = TextStyle(fontFamily = FrauncesTitle, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 26.sp),
    reading = TextStyle(fontFamily = FrauncesReading, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp),
    body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyStrong = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    label = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
    support = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    caption = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
)
