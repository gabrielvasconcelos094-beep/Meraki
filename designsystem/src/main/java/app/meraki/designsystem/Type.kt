package app.meraki.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Pixelify Sans: títulos e números, no espírito de pixel art do app. */
val Pixelify = FontFamily(
    Font(R.font.pixelify_500, FontWeight.Medium),
    Font(R.font.pixelify_700, FontWeight.Bold),
)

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
    display = TextStyle(fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp),
    title = TextStyle(fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp),
    reading = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyStrong = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    label = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
    support = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    caption = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
)

/** Estilo pixelado para números e rótulos curtos. */
val PixelLabel = TextStyle(fontFamily = Pixelify, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 18.sp)
