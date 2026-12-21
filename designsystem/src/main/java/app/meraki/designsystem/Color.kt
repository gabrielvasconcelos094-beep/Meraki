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

/**
 * Estilo orgânico (padrão desde a 0.4): papel marfim, oliva da logo como marca, terracota como
 * acento. Textos secundários mantêm contraste AA sobre a superfície.
 */
val OrganicLightColors = MerakiColors(
    ground = Color(0xFFF5EFE4),
    surface = Color(0xFFFFFCF6),
    sunken = Color(0xFFEFE8DA),
    line = Color(0xFFE2D9C7),
    lineInCard = Color(0xFFEEE7DA),
    ink = Color(0xFF2E3226),
    ink2 = Color(0xFF575A49),
    ink3 = Color(0xFF6E6E5B),
    brand = Color(0xFF66743A),
    onBrand = Color(0xFFFFFCF6),
    navBackground = Color(0xFFFFFCF6),
    navContent = Color(0xFF6E6E5B),
    navActiveBackground = Color(0xFFE6EAD6),
    navActiveContent = Color(0xFF3C4720),
    shadow = Color(0xFF8A7F62),
    accent = Color(0xFFA85E3E),
    isDark = false,
)

val OrganicDarkColors = MerakiColors(
    ground = Color(0xFF1B1E17),
    surface = Color(0xFF24281F),
    sunken = Color(0xFF2D3227),
    line = Color(0xFF3A4033),
    lineInCard = Color(0xFF31362A),
    ink = Color(0xFFF2EBDC),
    ink2 = Color(0xFFCAC3B0),
    ink3 = Color(0xFFA19B88),
    brand = Color(0xFFB0BC78),
    onBrand = Color(0xFF1B1E17),
    navBackground = Color(0xFF2A2F24),
    navContent = Color(0xFFB2AC98),
    navActiveBackground = Color(0xFF3D4630),
    navActiveContent = Color(0xFFF2EBDC),
    shadow = Color(0xFF000000),
    accent = Color(0xFFE3A784),
    isDark = true,
)

/**
 * Estilo "Jardim ilustrado": um jardim tropical à guache. Papel cor de manga madura, tinta de
 * ameixa-escura, esmeralda de folha de bananeira como marca e hibisco como acento; contornos de
 * tinta nos painéis.
 */
val IllustratedLightColors = MerakiColors(
    ground = Color(0xFFFFEFD6),
    surface = Color(0xFFFFFAEE),
    sunken = Color(0xFFF9E3C0),
    line = Color(0xFFE6B988),
    lineInCard = Color(0xFFF6E1C0),
    ink = Color(0xFF2B1B27),
    ink2 = Color(0xFF5A3F4B),
    ink3 = Color(0xFF6E5560),
    brand = Color(0xFF0B7A5C),
    onBrand = Color(0xFFFFFAEE),
    navBackground = Color(0xFFFFFAEE),
    navContent = Color(0xFF6E5560),
    navActiveBackground = Color(0xFFFFC857),
    navActiveContent = Color(0xFF2B1B27),
    shadow = Color(0xFF2B1B27),
    accent = Color(0xFFD72A5A),
    isDark = false,
)

val IllustratedDarkColors = MerakiColors(
    ground = Color(0xFF1C1020),
    surface = Color(0xFF2A1A2E),
    sunken = Color(0xFF44304B),
    line = Color(0xFF5A3A55),
    lineInCard = Color(0xFF3F2A44),
    ink = Color(0xFFFFEFD6),
    ink2 = Color(0xFFE2C9C0),
    ink3 = Color(0xFFB99AA0),
    brand = Color(0xFF4FD3A2),
    onBrand = Color(0xFF1C1020),
    navBackground = Color(0xFF301D35),
    navContent = Color(0xFFC9AFA8),
    navActiveBackground = Color(0xFF7A4A1E),
    navActiveContent = Color(0xFFFFE9B0),
    shadow = Color(0xFF000000),
    accent = Color(0xFFFF7A9A),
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

/**
 * Paleta curada: 19 cores (12 originais e 7 intensas, desde a 0.5). A ordem é estável; `key` é o que se grava no banco.
 * Cada estilo visual tem seus tons: vivos no pixel, pastéis e naturais no orgânico.
 */
object ProjectPalette {
    /** Estilo em uso; o tema o atualiza antes de desenhar (o widget e o PDF também o leem). */
    @Volatile var style: UiStyle = UiStyle.Illustrated

    val all: List<ProjectColor> get() = when (style) { UiStyle.Pixel -> pixel; UiStyle.Illustrated -> tropical; else -> organic }

    private val organic: List<ProjectColor> = listOf(
        ProjectColor("damasco", "Damasco", Color(0xFFF6E2D2), Color(0xFFD39568), Color(0xFF74452A), Color(0xFF3F3128)),
        ProjectColor("salvia", "Sálvia", Color(0xFFE2E8D3), Color(0xFF8D9F68), Color(0xFF3D4F2C), Color(0xFF2D3528)),
        ProjectColor("lavanda", "Lavanda", Color(0xFFE7E2EF), Color(0xFF9C90C0), Color(0xFF473F6C), Color(0xFF312E3D)),
        ProjectColor("rosa", "Rosa", Color(0xFFF4DFE0), Color(0xFFD0909A), Color(0xFF763843), Color(0xFF3F2E31)),
        ProjectColor("nevoa", "Névoa", Color(0xFFDFE6EC), Color(0xFF86A0B4), Color(0xFF334858), Color(0xFF2B3238)),
        ProjectColor("mostarda", "Manteiga", Color(0xFFF5EAC6), Color(0xFFD1B25A), Color(0xFF665217), Color(0xFF3D3723)),
        ProjectColor("argila", "Terracota", Color(0xFFF1DBCE), Color(0xFFC27A58), Color(0xFF6C341F), Color(0xFF3E2C24)),
        ProjectColor("menta", "Menta", Color(0xFFDCEBE3), Color(0xFF7BAD98), Color(0xFF2D5545), Color(0xFF27362F)),
        ProjectColor("ceu", "Céu", Color(0xFFDCE8F0), Color(0xFF7DA5C1), Color(0xFF294E66), Color(0xFF26333B)),
        ProjectColor("malva", "Malva", Color(0xFFECDEED), Color(0xFFB28AB5), Color(0xFF5A345E), Color(0xFF372C39)),
        ProjectColor("areia", "Areia", Color(0xFFEFE6D4), Color(0xFFBBA078), Color(0xFF614829), Color(0xFF393227)),
        ProjectColor("pedra", "Pedra", Color(0xFFE6E4DD), Color(0xFF97958B), Color(0xFF3F3E38), Color(0xFF31302D)),
        // 0.5: famílias mais intensas, para que áreas e projetos não se confundam
        ProjectColor("carmim", "Carmim", Color(0xFFF5D9DA), Color(0xFFB8323F), Color(0xFF6E1620), Color(0xFF402427)),
        ProjectColor("coral", "Coral", Color(0xFFF9DDD3), Color(0xFFE0674A), Color(0xFF7A2E1C), Color(0xFF41291F)),
        ProjectColor("ouro", "Ouro", Color(0xFFF7EAC0), Color(0xFFD49B12), Color(0xFF684B06), Color(0xFF3F3519)),
        ProjectColor("folha", "Folha", Color(0xFFDCEBD2), Color(0xFF4C8C36), Color(0xFF214816), Color(0xFF24331F)),
        ProjectColor("petroleo", "Petróleo", Color(0xFFD3E6E6), Color(0xFF2B7C84), Color(0xFF134146), Color(0xFF1F3335)),
        ProjectColor("indigo", "Índigo", Color(0xFFDDE0F2), Color(0xFF4A58A8), Color(0xFF222B5E), Color(0xFF26293D)),
        ProjectColor("ameixa", "Ameixa", Color(0xFFEDD8E7), Color(0xFF8E3C7A), Color(0xFF4C1B42), Color(0xFF37263A)),
    )

    /** Jardim ilustrado: tons quentes e vivos de flor e fruta tropical, mesmas chaves e ordem. */
    private val tropical: List<ProjectColor> = listOf(
        ProjectColor("damasco", "Papaia", Color(0xFFFADDBA), Color(0xFFF08A3C), Color(0xFF7A3A0A), Color(0xFF4A3020)),
        ProjectColor("salvia", "Bananeira", Color(0xFFD4EDC6), Color(0xFF2FA36B), Color(0xFF12583A), Color(0xFF1F3D2D)),
        ProjectColor("lavanda", "Orquídea", Color(0xFFEBD9F5), Color(0xFFA55BD0), Color(0xFF4D1E70), Color(0xFF36274A)),
        ProjectColor("rosa", "Hibisco", Color(0xFFFAD3DE), Color(0xFFE5436F), Color(0xFF7C1636), Color(0xFF4A2531)),
        ProjectColor("nevoa", "Lagoa", Color(0xFFCFEBF0), Color(0xFF2FA3B8), Color(0xFF0C4F5E), Color(0xFF1F3840)),
        ProjectColor("mostarda", "Manga", Color(0xFFFBE6A8), Color(0xFFF2B01E), Color(0xFF6B4A00), Color(0xFF453A1A)),
        ProjectColor("argila", "Telha", Color(0xFFF5D2BC), Color(0xFFD2582E), Color(0xFF6E2610), Color(0xFF47291D)),
        ProjectColor("menta", "Água-marinha", Color(0xFFCCF0E2), Color(0xFF1FB58E), Color(0xFF0A5A44), Color(0xFF1B3D34)),
        ProjectColor("ceu", "Caribe", Color(0xFFC9E7F7), Color(0xFF1E94D6), Color(0xFF0E4C7A), Color(0xFF1F3747)),
        ProjectColor("malva", "Maracujá", Color(0xFFF0D3F0), Color(0xFFC0489E), Color(0xFF641B55), Color(0xFF40253D)),
        ProjectColor("areia", "Coco", Color(0xFFF3E4C8), Color(0xFFC9A064), Color(0xFF5E4220), Color(0xFF3E3424)),
        ProjectColor("pedra", "Seixo", Color(0xFFE6E0D6), Color(0xFF8F8578), Color(0xFF3E382F), Color(0xFF32302B)),
        ProjectColor("carmim", "Carmim", Color(0xFFF8CED3), Color(0xFFD01F3A), Color(0xFF6A0C1C), Color(0xFF461F25)),
        ProjectColor("coral", "Coral", Color(0xFFFFD6C6), Color(0xFFFF6B45), Color(0xFF83250C), Color(0xFF47271C)),
        ProjectColor("ouro", "Ouro", Color(0xFFFFE9A8), Color(0xFFEDA10A), Color(0xFF6B4500), Color(0xFF453817)),
        ProjectColor("folha", "Palmeira", Color(0xFFC9EDC2), Color(0xFF1E9E3A), Color(0xFF0C4D18), Color(0xFF213A1B)),
        ProjectColor("petroleo", "Petróleo", Color(0xFFBDE8E6), Color(0xFF0B8A8C), Color(0xFF053E44), Color(0xFF1B3739)),
        ProjectColor("indigo", "Jenipapo", Color(0xFFD9DDF7), Color(0xFF3C4DC0), Color(0xFF1A2370), Color(0xFF232843)),
        ProjectColor("ameixa", "Açaí", Color(0xFFECCDE3), Color(0xFF8A2A74), Color(0xFF47103C), Color(0xFF3C223D)),
    )

    private val pixel: List<ProjectColor> = listOf(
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
        ProjectColor("carmim", "Carmim", Color(0xFFF7CFD2), Color(0xFFC8283A), Color(0xFF6E0F1C), Color(0xFF461F25)),
        ProjectColor("coral", "Coral", Color(0xFFFBD5C9), Color(0xFFF0603F), Color(0xFF7E2710), Color(0xFF47271C)),
        ProjectColor("ouro", "Ouro", Color(0xFFFAE7B0), Color(0xFFE8A60C), Color(0xFF6E4C00), Color(0xFF453817)),
        ProjectColor("folha", "Folha", Color(0xFFD3EFC4), Color(0xFF3F9A2A), Color(0xFF1B4E10), Color(0xFF213A1B)),
        ProjectColor("petroleo", "Petróleo", Color(0xFFC9EAEA), Color(0xFF1F8A93), Color(0xFF0D4449), Color(0xFF1B3739)),
        ProjectColor("indigo", "Índigo", Color(0xFFD8DCF7), Color(0xFF4253B8), Color(0xFF1C2563), Color(0xFF232843)),
        ProjectColor("ameixa", "Ameixa", Color(0xFFF0D2E8), Color(0xFF9C3186), Color(0xFF531447), Color(0xFF3C223D)),
    )

    fun byKey(key: String): ProjectColor = all.let { l -> l.firstOrNull { it.key == key } ?: l.first() }
}

/** Cor neutra para o que não tem projeto (atividades "A organizar"). */
val NeutralColor: ProjectColor
    get() = if (ProjectPalette.style == UiStyle.Pixel) PixelNeutral else OrganicNeutral

private val PixelNeutral = ProjectColor("neutro", "Neutro", Color(0xFFEFE3C6), Color(0xFFB59A78), Color(0xFF5B4130), Color(0xFF33302A))
private val OrganicNeutral = ProjectColor("neutro", "Neutro", Color(0xFFECE6D8), Color(0xFFA99C80), Color(0xFF4F4734), Color(0xFF32302A))

/** Cores dos três estados de um registro: verde (feito), vermelho (não feito), cinza (neutro). */
object MarkColors {
    private val organic get() = ProjectPalette.style != UiStyle.Pixel
    val Done: Color get() = if (organic) Color(0xFF5F8442) else Color(0xFF5E8A3E)
    val Missed: Color get() = if (organic) Color(0xFFB8503D) else Color(0xFFC4473A)
    val Neutral: Color get() = if (organic) Color(0xFF959181) else Color(0xFF8F8D80)
}
