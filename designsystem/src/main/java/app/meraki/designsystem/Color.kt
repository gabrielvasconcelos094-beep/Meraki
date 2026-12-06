package app.meraki.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Cores neutras: papel creme de dia, jardim noturno no tema escuro. */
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
    val shadow: Color,
    val accent: Color,
    val isDark: Boolean,
)

val LightColors = MerakiColors(
    ground = Color(0xFFFBF3DC),
    surface = Color(0xFFFFFBEF),
    sunken = Color(0xFFF3E8C8),
    line = Color(0xFFE2D1A6),
    lineInCard = Color(0xFFF0E5C6),
    ink = Color(0xFF3A2E26),
    ink2 = Color(0xFF6B5A4B),
    ink3 = Color(0xFF8E7B68),
    brand = Color(0xFF6FAE4F),
    onBrand = Color(0xFFFFFBEF),
    navBackground = Color(0xFF5B4130),
    navContent = Color(0xFFEBD9BC),
    navActiveBackground = Color(0xFFFFF4D6),
    navActiveContent = Color(0xFF3A2E26),
    shadow = Color(0xFFE6D3A3),
    accent = Color(0xFFE08A4F),
    isDark = false,
)

val DarkColors = MerakiColors(
    ground = Color(0xFF151E1D),
    surface = Color(0xFF1F2A28),
    sunken = Color(0xFF283533),
    line = Color(0xFF33433F),
    lineInCard = Color(0xFF2B3936),
    ink = Color(0xFFF6EDD6),
    ink2 = Color(0xFFCBBFA6),
    ink3 = Color(0xFF9E947F),
    brand = Color(0xFF8CC96A),
    onBrand = Color(0xFF15201B),
    navBackground = Color(0xFF2A3834),
    navContent = Color(0xFFCBBFA6),
    navActiveBackground = Color(0xFFF6EDD6),
    navActiveContent = Color(0xFF151E1D),
    shadow = Color(0xFF0B1110),
    accent = Color(0xFFF0A86E),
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
        ProjectColor("damasco", "Damasco", Color(0xFFF9D9BF), Color(0xFFE08A4F), Color(0xFF7A3E17), Color(0xFF4A3020)),
        ProjectColor("salvia", "Sálvia", Color(0xFFD6EDC5), Color(0xFF6FAE4F), Color(0xFF2F5E22), Color(0xFF27402A)),
        ProjectColor("lavanda", "Lavanda", Color(0xFFE2DBF7), Color(0xFF8E7CD6), Color(0xFF3E2F82), Color(0xFF2F2A4A)),
        ProjectColor("rosa", "Rosa", Color(0xFFF9D3DF), Color(0xFFE06C8F), Color(0xFF7E2443), Color(0xFF4A2633)),
        ProjectColor("nevoa", "Névoa", Color(0xFFD6E3F0), Color(0xFF6E93B8), Color(0xFF2C4A6B), Color(0xFF26323F)),
        ProjectColor("mostarda", "Mostarda", Color(0xFFF8E7B5), Color(0xFFE0B23C), Color(0xFF6E5210), Color(0xFF433A1F)),
        ProjectColor("argila", "Argila", Color(0xFFF3D0BF), Color(0xFFC9693F), Color(0xFF6B2E14), Color(0xFF47291E)),
        ProjectColor("menta", "Menta", Color(0xFFCDEFE3), Color(0xFF4FB89A), Color(0xFF1D5E4B), Color(0xFF1F3D35)),
        ProjectColor("ceu", "Céu", Color(0xFFCFE8F7), Color(0xFF4FA3D9), Color(0xFF1A5579), Color(0xFF1F3747)),
        ProjectColor("malva", "Malva", Color(0xFFEED6F2), Color(0xFFB66CC0), Color(0xFF5E2468), Color(0xFF3C2742)),
        ProjectColor("areia", "Areia", Color(0xFFF1E3CB), Color(0xFFC9A36B), Color(0xFF6A4E25), Color(0xFF3E3424)),
        ProjectColor("pedra", "Pedra", Color(0xFFE4E2DA), Color(0xFF8C8C84), Color(0xFF3E3E38), Color(0xFF32322F)),
    )

    fun byKey(key: String): ProjectColor = all.firstOrNull { it.key == key } ?: all.first()
}

/** Cor neutra para o que não tem projeto (atividades "A organizar"). */
val NeutralColor = ProjectColor("neutro", "Neutro", Color(0xFFEFE3C6), Color(0xFFB59A78), Color(0xFF5B4130), Color(0xFF33302A))
