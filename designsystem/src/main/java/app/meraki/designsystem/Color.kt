package app.meraki.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Cores neutras do sistema Jardim (docs/design.md). */
@Immutable
data class MerakiColors(
    val ground: Color,
    val surface: Color,
    val sunken: Color,
    val line: Color,
    val lineInCard: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val brand: Color,
    val onBrand: Color,
    val navBackground: Color,
    val navContent: Color,
    val navActiveBackground: Color,
    val navActiveContent: Color,
    val isDark: Boolean,
)

val LightColors = MerakiColors(
    ground = Color(0xFFF4F2EC),
    surface = Color(0xFFFFFFFF),
    sunken = Color(0xFFECEAE2),
    line = Color(0xFFE6E3DA),
    lineInCard = Color(0xFFEEEBE3),
    ink = Color(0xFF1E2721),
    ink2 = Color(0xFF4D574F),
    ink3 = Color(0xFF626B63),
    brand = Color(0xFFCFDFC6),
    onBrand = Color(0xFF1E2721),
    navBackground = Color(0xFF1E2721),
    navContent = Color(0xFFC9D0C6),
    navActiveBackground = Color(0xFFF4F2EC),
    navActiveContent = Color(0xFF1E2721),
    isDark = false,
)

val DarkColors = MerakiColors(
    ground = Color(0xFF141916),
    surface = Color(0xFF1D231F),
    sunken = Color(0xFF272E29),
    line = Color(0xFF2B332D),
    lineInCard = Color(0xFF2B332D),
    ink = Color(0xFFECEEE7),
    ink2 = Color(0xFFB9C0B6),
    ink3 = Color(0xFF9AA298),
    brand = Color(0xFFCFDFC6),
    onBrand = Color(0xFF1E2721),
    navBackground = Color(0xFF272E29),
    navContent = Color(0xFFB9C0B6),
    navActiveBackground = Color(0xFFECEEE7),
    navActiveContent = Color(0xFF141916),
    isDark = true,
)

/** Uma cor de projeto, com seus quatro tons. */
@Immutable
data class ProjectColor(
    val key: String,
    val label: String,
    val tint: Color,
    val accent: Color,
    val deep: Color,
    val darkSurface: Color,
)

/** Paleta curada: 12 cores (docs/design.md). A ordem é estável; `key` é o que se grava no banco. */
object ProjectPalette {
    val all: List<ProjectColor> = listOf(
        ProjectColor("damasco", "Damasco", Color(0xFFF1D2B6), Color(0xFFC98F62), Color(0xFF4A3423), Color(0xFF4A3526)),
        ProjectColor("salvia", "Sálvia", Color(0xFFCFDFC6), Color(0xFF7FA36F), Color(0xFF2E3F28), Color(0xFF33402E)),
        ProjectColor("lavanda", "Lavanda", Color(0xFFD9D4EE), Color(0xFF8C82C4), Color(0xFF332C57), Color(0xFF36324F)),
        ProjectColor("rosa", "Rosa", Color(0xFFF2CED5), Color(0xFFC98393), Color(0xFF4F2731), Color(0xFF4C3138)),
        ProjectColor("nevoa", "Névoa", Color(0xFFCBE1E7), Color(0xFF6FA2B0), Color(0xFF1F3C44), Color(0xFF2D4147)),
        ProjectColor("mostarda", "Mostarda", Color(0xFFEEDDA6), Color(0xFFC2A245), Color(0xFF4A3D12), Color(0xFF4A4128)),
        ProjectColor("argila", "Argila", Color(0xFFE7C7BC), Color(0xFFB57C6A), Color(0xFF4A2A20), Color(0xFF47322B)),
        ProjectColor("menta", "Menta", Color(0xFFC6E4D6), Color(0xFF62A88A), Color(0xFF1D4031), Color(0xFF2B4238)),
        ProjectColor("ceu", "Céu", Color(0xFFCFDAF2), Color(0xFF7390CF), Color(0xFF1F2F57), Color(0xFF2E3750)),
        ProjectColor("malva", "Malva", Color(0xFFE0D3E3), Color(0xFFA383AB), Color(0xFF3F2A45), Color(0xFF3F3343)),
        ProjectColor("areia", "Areia", Color(0xFFE6DFCF), Color(0xFFA8987A), Color(0xFF3E3626), Color(0xFF3D3830)),
        ProjectColor("pedra", "Pedra", Color(0xFFD6D9D4), Color(0xFF868D84), Color(0xFF2C302B), Color(0xFF353833)),
    )

    fun byKey(key: String): ProjectColor = all.firstOrNull { it.key == key } ?: all.first()
}
