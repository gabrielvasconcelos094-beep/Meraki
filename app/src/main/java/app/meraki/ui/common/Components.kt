package app.meraki.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import app.meraki.R
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.meraki.designsystem.*

/**
 * Painel do app. No estilo pixel: cantos pouco arredondados, borda de 2 dp e sombra dura deslocada
 * para baixo. No orgânico (padrão): cantos mais macios, borda fina e uma sombra difusa e baixa.
 */
fun Modifier.pixelPanel(background: Color, border: Color, shadow: Color, radius: Dp = 14.dp, depth: Dp = 4.dp, borderWidth: Dp = 2.dp): Modifier = composed {
    if (LocalUiStyle.current == UiStyle.Pixel) {
        hardPanel(background, border, shadow, radius, depth, borderWidth)
    } else if (LocalUiStyle.current == UiStyle.Illustrated) {
        inkedPanel(background, Meraki.colors.ink, styledRadius(radius), if (shadow.alpha == 0f || depth == 0.dp) 0.dp else depth, Meraki.colors.isDark)
    } else {
        softPanel(background, border, if (shadow.alpha == 0f || depth == 0.dp) null else Meraki.colors.shadow, styledRadius(radius), depth, borderWidth, Meraki.colors.isDark)
    }
}

private fun Modifier.hardPanel(background: Color, border: Color, shadow: Color, radius: Dp, depth: Dp, borderWidth: Dp): Modifier =
    this
        .padding(bottom = depth)
        .drawBehind {
            val r = CornerRadius(radius.toPx())
            drawRoundRect(shadow, topLeft = Offset(0f, depth.toPx()), size = size, cornerRadius = r)
            drawRoundRect(background, cornerRadius = r)
            val bw = borderWidth.toPx()
            if (bw > 0f) drawRoundRect(border, topLeft = Offset(bw / 2, bw / 2), size = Size(size.width - bw, size.height - bw), cornerRadius = CornerRadius(radius.toPx() - bw / 2), style = Stroke(bw))
        }

/** Jardim ilustrado: contorno de tinta e uma sombra recortada logo abaixo, como numa gravura. */
private fun Modifier.inkedPanel(background: Color, ink: Color, radius: Dp, depth: Dp, dark: Boolean): Modifier =
    this
        .padding(bottom = depth / 2)
        .drawBehind {
            val r = radius.toPx()
            val d = (depth / 2).toPx().coerceAtLeast(0f)
            if (d > 0f) drawRoundRect(if (dark) Color.Black.copy(alpha = 0.5f) else ink.copy(alpha = 0.16f), topLeft = Offset(0f, d), size = size, cornerRadius = CornerRadius(r))
            drawRoundRect(background, cornerRadius = CornerRadius(r))
            val bw = 1.5.dp.toPx()
            drawRoundRect(ink.copy(alpha = if (dark) 0.32f else 0.5f), topLeft = Offset(bw / 2, bw / 2), size = Size(size.width - bw, size.height - bw), cornerRadius = CornerRadius(r - bw / 2), style = Stroke(bw))
        }

private fun Modifier.softPanel(background: Color, border: Color, shadow: Color?, radius: Dp, depth: Dp, borderWidth: Dp, dark: Boolean): Modifier =
    this
        .padding(bottom = depth / 2)
        .drawBehind {
            val r = radius.toPx()
            if (shadow != null) {
                // Três camadas translúcidas fazem as vezes de um desfoque, sem custo de renderização.
                val d = depth.toPx() / 2
                val a = if (dark) 0.22f else 0.07f
                for (i in 1..3) {
                    val g = i * 1.2f
                    drawRoundRect(shadow.copy(alpha = a / i), topLeft = Offset(-g / 2, d * i / 2f), size = Size(size.width + g, size.height + g / 2), cornerRadius = CornerRadius(r + g))
                }
            }
            drawRoundRect(background, cornerRadius = CornerRadius(r))
            val bw = minOf(borderWidth.toPx(), 1.dp.toPx())
            if (bw > 0f && border.alpha > 0f) drawRoundRect(border, topLeft = Offset(bw / 2, bw / 2), size = Size(size.width - bw, size.height - bw), cornerRadius = CornerRadius(r - bw / 2), style = Stroke(bw))
        }

/** Raio de canto no estilo em uso: o orgânico arredonda mais. */
@Composable
fun styledRadius(radius: Dp): Dp = if (LocalUiStyle.current == UiStyle.Pixel) radius else if (LocalUiStyle.current == UiStyle.Illustrated) radius + 8.dp else if (radius >= 20.dp) radius else radius + 5.dp

/** Forma de recorte que acompanha [pixelPanel], para o toque não vazar dos cantos. */
@Composable
fun panelShape(radius: Dp): RoundedCornerShape = RoundedCornerShape(styledRadius(radius))

@Composable
fun Modifier.panel(background: Color = Meraki.colors.surface, radius: Dp = 16.dp): Modifier =
    pixelPanel(background, Meraki.colors.line, Meraki.colors.shadow, radius)

/** Coluna rolável padrão das telas, com margens e espaço livre para a barra flutuante. */
@Composable
fun ScreenColumn(bottomSpace: Dp = 130.dp, scroll: androidx.compose.foundation.ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(scroll)
            .padding(horizontal = Spacing.screen)
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        content()
        Spacer(Modifier.height(bottomSpace))
    }
}

/** Como [ScreenColumn], para listas que crescem com os anos: só o que está à vista é montado. */
@Composable
fun ScreenList(bottomSpace: Dp = 130.dp, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.lazy.LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = 16.dp, bottom = bottomSpace + 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Meraki.type.display, color = Meraki.colors.ink, modifier = modifier.semantics { heading() })
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, icon: PixelIconData? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            PixelIcon(icon, Meraki.colors.accent, size = 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
        trailing?.invoke()
    }
}

/** Cartão padrão do app. */
@Composable
fun SurfaceCard(modifier: Modifier = Modifier, background: Color = Meraki.colors.surface, padding: PaddingValues = PaddingValues(vertical = 6.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().panel(background).padding(padding), content = content)
}

/** Estado vazio com uma ilustração em pixels (um vaso com semente). */
@Composable
fun EmptyCard(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    SurfaceCard(padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            app.meraki.ui.art.EmptyPotArt(Modifier.size(width = 56.dp, height = 78.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = Meraki.type.bodyStrong.copy(fontFamily = Meraki.type.accent, fontSize = Meraki.type.reading.fontSize), color = Meraki.colors.ink)
                Text(body, style = Meraki.type.support, color = Meraki.colors.ink2)
            }
        }
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            action()
        }
    }
}

/** Botão quadrado com ícone de pixels. */
@Composable
fun IconTile(icon: PixelIconData, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, background: Color = Meraki.colors.surface, tint: Color = Meraki.colors.ink, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size + 4.dp, size + 4.dp)
            .pixelPanel(background, Meraki.colors.line, Meraki.colors.shadow, radius = 12.dp, depth = 4.dp)
            .clip(panelShape(12.dp))
            .tapFeel(Role.Button, true, onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PixelIcon(icon, tint, size = 20.dp)
    }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, icon: PixelIconData? = null, danger: Boolean = false) {
    val c = Meraki.colors
    val bg = when {
        !enabled -> c.sunken
        primary -> c.brand
        danger -> Color(0xFFF6D6CC)
        else -> c.surface
    }
    val fg = when {
        !enabled -> c.ink3
        primary -> c.onBrand
        danger -> Color(0xFF9A3A22)
        else -> c.ink
    }
    val border = when {
        primary && enabled -> darken(c.brand)
        danger -> Color(0xFFD99A86)
        else -> c.line
    }
    val shadow = if (primary && enabled) darken(c.brand, 0.35f) else c.shadow
    Row(
        modifier
            .heightIn(min = 52.dp)
            .pixelPanel(bg, border, shadow, radius = if (Meraki.isPixel) 12.dp else 26.dp, depth = 4.dp)
            .clip(panelShape(if (Meraki.isPixel) 12.dp else 26.dp))
            .tapFeel(Role.Button, enabled, onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            PixelIcon(icon, fg, size = 16.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Meraki.type.label.copy(fontFamily = if (Meraki.isPixel) Pixelify else Figtree, fontSize = if (Meraki.isPixel) Meraki.type.body.fontSize * 1.25f else Meraki.type.body.fontSize), color = fg)
    }
}

/**
 * Toque com sensação física: o elemento afunda um pouco enquanto o dedo está sobre ele, volta com
 * uma mola leve e dá um estalinho tátil ao confirmar. Substitui `clickable` nos botões e chips.
 */
fun Modifier.tapFeel(role: Role, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.95f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press")
    val haptic = LocalHapticFeedback.current
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled, role = role) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

fun darken(c: Color, t: Float = 0.22f): Color = Color(mix(c.px(), 0xFF1E1410.toInt(), t))

/** Uma ação secundária em texto, no meio do conteúdo. */
@Composable
fun TextLink(text: String, onClick: () -> Unit) {
    Text(
        text, style = Meraki.type.label, color = Meraki.colors.brand,
        modifier = Modifier.clip(panelShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
    )
}

/** Linha de ação discreta dentro de cartões ("Adicionar atividade"). */
@Composable
fun AddRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(if (Meraki.isPixel) RoundedCornerShape(6.dp) else RoundedCornerShape(50)).background(Meraki.colors.sunken), contentAlignment = Alignment.Center) {
            PixelIcon(PixelIcons.Add, Meraki.colors.ink2, size = 14.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = Meraki.type.body, color = Meraki.colors.ink2)
    }
}

/**
 * Botão de escolha. [level] diz a que nível da tela ele pertence, para abas e sub-abas não parecerem iguais:
 * 0 = principal (pílula cheia quando escolhido); 1 = sub-opção (retângulo menor, só contorno e tom suave
 * quando escolhido); 2 = filtro (sem contorno, texto menor, só um tom suave quando escolhido).
 * Os níveis 1 e 2 ficam dentro de um [SubLevel], que os recua e liga ao nível de cima.
 */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, level: Int = 0) {
    val c = Meraki.colors
    val tint = androidx.compose.ui.graphics.lerp(c.surface, c.brand, if (level == 1) 0.2f else 0.14f)
    val strong = if (c.isDark) c.brand else darken(c.brand, 0.3f)
    val h = when (level) { 0 -> 44.dp; 1 -> 38.dp; else -> 34.dp }
    val radius = when (level) { 0 -> if (Meraki.isPixel) 10.dp else 22.dp; 1 -> 10.dp; else -> if (Meraki.isPixel) 8.dp else 17.dp }
    val fill = when { level == 0 -> if (selected) c.brand else c.surface; selected -> tint; else -> Color.Transparent }
    val border = when {
        level == 0 -> if (selected) darken(c.brand) else c.line
        level == 1 -> if (selected) c.brand else c.line
        else -> Color.Transparent
    }
    val shadow = if (level == 0 && selected) darken(c.brand, 0.35f) else if (level == 0) c.shadow else Color.Transparent
    val textColor = when { level == 0 -> if (selected) c.onBrand else c.ink; selected -> strong; level == 1 -> c.ink2 else -> c.ink3 }
    Row(
        modifier
            .heightIn(min = h)
            .pixelPanel(fill, border, shadow, radius = radius, depth = if (level == 0 && Meraki.isPixel) 3.dp else 0.dp, borderWidth = if (level == 1 && selected) 2.dp else if (level == 0) 2.dp else 1.5.dp)
            .clip(panelShape(radius))
            .tapFeel(Role.RadioButton, true, onClick)
            .padding(horizontal = if (level == 0) 14.dp else 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        val style = if (level == 0) Meraki.type.label else Meraki.type.support
        Text(text, style = if (selected && level > 0) style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) else style, color = textColor)
    }
}

/**
 * Limita o aumento da letra onde a largura é fixa (menu de baixo, sete dias lado a lado, grade de horas): acima disso as
 * palavras se quebram ou se cortam. O resto da tela segue o tamanho escolhido no Android.
 */
@Composable
fun CapFontScale(max: Float, content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    if (d.fontScale <= max) content()
    else androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, max), content = content)
}

/**
 * Agrupa os botões de um nível abaixo (sub-abas, filtros): recuados, com um fio de cor à esquerda que os liga
 * ao botão ou aba de cima. [depth] 1 = sub-abas; 2 = filtros dentro de sub-abas (fio mais claro e mais recuado).
 */
@Composable
fun SubLevel(depth: Int = 1, content: @Composable ColumnScope.() -> Unit) {
    val c = Meraki.colors
    val bar = c.brand.copy(alpha = if (depth == 1) 0.7f else 0.4f)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 8.dp)
            .drawBehind {
                drawRoundRect(bar, topLeft = Offset(0f, 2.dp.toPx()), size = Size(3.dp.toPx(), size.height - 4.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()))
            }
            .padding(start = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/**
 * Minutos com opções prontas e a escolha de um valor exato ("Outro"). [value] nulo = nenhum;
 * com [allowClear], tocar de novo na opção escolhida a desmarca.
 */
@Composable
fun MinutesPicker(presets: List<Int>, value: Int?, onChange: (Int?) -> Unit, format: (Int) -> String, max: Int = 999, allowClear: Boolean = false) {
    var custom by rememberSaveable { mutableStateOf(value != null && value !in presets) }
    var text by rememberSaveable { mutableStateOf(if (value != null && value !in presets) value.toString() else "") }
    // quebra de linha, não rolagem: o "Outro" tem de estar sempre à vista
    WrapChips {
        presets.forEach { m ->
            Chip(format(m), value == m && !custom, { custom = false; text = ""; onChange(if (allowClear && value == m) null else m) })
        }
        Chip(stringResource(R.string.minutes_other), custom, { custom = true; if (text.isBlank() && value != null) text = value.toString() })
    }
    if (custom) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(120.dp)) {
                MerakiTextField(text, { t ->
                    val d = t.filter { it.isDigit() }.take(max.toString().length)
                    text = d
                    d.toIntOrNull()?.takeIf { it > 0 }?.let { onChange(it.coerceAtMost(max)) }
                }, stringResource(R.string.minutes_exact_hint), singleLine = true, number = true)
            }
            Text(stringResource(R.string.minutes_unit), style = Meraki.type.label, color = Meraki.colors.ink2)
        }
    }
}

/** Chips que quebram de linha (para listas longas, como os sons de um grupo). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WrapChips(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
fun FieldLabel(text: String) {
    val style = if (Meraki.isPixel) Meraki.type.caption.copy(fontFamily = Pixelify, fontSize = 16.sp, lineHeight = 18.sp) else Meraki.type.caption.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.9f, androidx.compose.ui.unit.TextUnitType.Sp))
    Text(text.uppercase(PtBr), style = style, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 2.dp, top = 8.dp))
}

/** Campo de texto: fundo rebaixado com borda, sem sublinhado. */
@Composable
fun MerakiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Meraki.type.body,
    singleLine: Boolean = false,
    minLines: Int = 1,
    number: Boolean = false,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions? = null,
) {
    val c = Meraki.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style.copy(color = c.ink),
        singleLine = singleLine,
        minLines = minLines,
        cursorBrush = SolidColor(c.ink),
        keyboardOptions = KeyboardOptions(
            capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            keyboardType = if (number) KeyboardType.Number else KeyboardType.Text,
            imeAction = if (keyboardActions != null) androidx.compose.ui.text.input.ImeAction.Done else androidx.compose.ui.text.input.ImeAction.Unspecified,
        ),
        keyboardActions = keyboardActions ?: androidx.compose.foundation.text.KeyboardActions.Default,
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .pixelPanel(c.sunken, c.line, Color.Transparent, radius = 12.dp, depth = 0.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = style, color = c.ink3)
                inner()
            }
        },
    )
}

@Composable
fun ColorSwatch(color: ProjectColor, size: Dp = 12.dp) {
    Box(Modifier.size(size).clip(if (Meraki.isPixel) RoundedCornerShape(size / 4) else RoundedCornerShape(50)).background(color.accentColor()))
}

@Composable
fun ColorPicker(selected: String, onSelect: (String) -> Unit) {
    ChipRow {
        ProjectPalette.all.forEach { color ->
            val isSel = color.key == selected
            Box(
                Modifier
                    .size(46.dp)
                    .pixelPanel(if (isSel) Meraki.colors.surface else Color.Transparent, if (isSel) Meraki.colors.ink else Color.Transparent, Color.Transparent, radius = 10.dp, depth = 0.dp)
                    .clip(panelShape(10.dp))
                    .clickable(role = Role.RadioButton, onClickLabel = color.label) { onSelect(color.key) }
                    .semantics { contentDescription = color.label },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(28.dp).pixelPanel(color.accentColor(), darken(color.accentColor(), 0.3f), darken(color.accentColor(), 0.45f), radius = if (Meraki.isPixel) 6.dp else 14.dp, depth = 3.dp))
            }
        }
    }
}

/** Barra de progresso em blocos, como numa barra de vida de jogo. */
@Composable
fun ProgressBar(fraction: Float, color: ProjectColor, modifier: Modifier = Modifier, segments: Int = 12) {
    val accent = color.accentColor()
    // o trilho é a própria cor do projeto, clara: assenta em qualquer cartão
    val empty = if (Meraki.isPixel) Meraki.colors.sunken else accent.copy(alpha = 0.22f)
    if (!Meraki.isPixel) {
        // Orgânico: uma barra contínua e macia, sem blocos.
        val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(450), label = "progress")
        Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(empty)) {
            if (f > 0f) Box(Modifier.fillMaxWidth(maxOf(f, 0.04f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(accent))
        }
        return
    }
    val filled = (fraction.coerceIn(0f, 1f) * segments).let { if (fraction > 0f && it < 1f) 1 else it.toInt() }
    Row(modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(segments) { i ->
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(if (i < filled) accent else empty))
        }
    }
}

/**
 * Botão de registro: vazio, feito (✓ verde), não feito (✗ vermelho) ou neutro (— cinza).
 * O toque abre a folha de registro com os três estados lado a lado.
 */
@Composable
fun CheckMark(mark: app.meraki.core.model.Mark?, description: String, onClick: () -> Unit, size: Dp = 26.dp, enabled: Boolean = true) {
    val state = stringResource(
        when (mark) {
            app.meraki.core.model.Mark.Done -> app.meraki.R.string.mark_done
            app.meraki.core.model.Mark.Missed -> app.meraki.R.string.mark_missed
            app.meraki.core.model.Mark.Neutral -> app.meraki.R.string.mark_neutral
            null -> app.meraki.R.string.mark_open
        },
    )
    val fill = markColor(mark)
    val animatedFill by animateColorAsState(fill ?: Meraki.colors.surface, tween(180), label = "markFill")
    // quando o registro muda para um estado, o círculo "pula" um pouquinho
    val pop = remember { Animatable(1f) }
    LaunchedEffect(mark) {
        if (mark != null) { pop.snapTo(0.78f); pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
    }
    Box(
        Modifier
            .size(48.dp)
            .then(if (enabled) Modifier.tapFeel(Role.Button, true, onClick) else Modifier)
            .semantics { contentDescription = description; stateDescription = state; if (!enabled) disabled() },
        contentAlignment = Alignment.Center,
    ) {
        val round = LocalUiStyle.current != UiStyle.Pixel
        Box(
            Modifier
                .size(size + 3.dp)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .alpha(if (enabled) 1f else 0.4f)
                .pixelPanel(if (fill != null) animatedFill else Meraki.colors.surface, fill?.let { darken(it, 0.25f) } ?: Meraki.colors.ink3, fill?.let { darken(it, 0.45f) } ?: Meraki.colors.line, radius = if (round) (size + 3.dp) / 2 else 7.dp, depth = if (round) 0.dp else 3.dp, borderWidth = if (round) 1.75.dp else 2.5.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (mark) {
                app.meraki.core.model.Mark.Done -> PixelIcon(PixelIcons.Check, Color.White, size = size * 0.7f)
                app.meraki.core.model.Mark.Missed -> PixelIcon(PixelIcons.Close, Color.White, size = size * 0.6f)
                app.meraki.core.model.Mark.Neutral -> PixelIcon(PixelIcons.Dash, Color.White, size = size * 0.6f)
                null -> {}
            }
        }
    }
}

fun markColor(mark: app.meraki.core.model.Mark?): Color? = when (mark) {
    app.meraki.core.model.Mark.Done -> MarkColors.Done
    app.meraki.core.model.Mark.Missed -> MarkColors.Missed
    app.meraki.core.model.Mark.Neutral -> MarkColors.Neutral
    null -> null
}

@Composable
fun TopBar(onBack: () -> Unit, backLabel: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconTile(PixelIcons.Back, backLabel, onBack)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

@Composable
fun ProjectColor.accentColor(): Color = if (Meraki.colors.isDark && Meraki.isPixel) tint else accent

/** Divisória pontilhada, em pixels. */
@Composable
fun Divider() {
    val color = Meraki.colors.lineInCard
    if (!Meraki.isPixel) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(color))
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(2.dp)
            .drawBehind {
                val step = 6.dp.toPx(); val dot = 3.dp.toPx()
                var x = 0f
                while (x < size.width) { drawRect(color, Offset(x, 0f), Size(dot, size.height)); x += step }
            },
    )
}

/**
 * Barra em três partes: feito (verde), em aberto (vazio) e perdido (vermelho, à direita). O que
 * está em aberto fica no meio, entre o que já aconteceu e o que já se perdeu.
 */
@Composable
fun ShareBar(done: Double, lost: Double, height: androidx.compose.ui.unit.Dp = 10.dp) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(height / 2)
    Row(
        Modifier.fillMaxWidth().height(height).clip(shape).background(Meraki.colors.sunken)
            .semantics { contentDescription = "${(done * 100).toInt()}%" },
    ) {
        val d = done.toFloat().coerceIn(0f, 1f); val l = lost.toFloat().coerceIn(0f, 1f - d); val o = (1f - d - l).coerceAtLeast(0f)
        if (d > 0f) Box(Modifier.weight(d).fillMaxHeight().background(MarkColors.Done))
        if (o > 0f) Box(Modifier.weight(o).fillMaxHeight())
        if (l > 0f) Box(Modifier.weight(l).fillMaxHeight().background(MarkColors.Missed.copy(alpha = 0.85f)))
    }
}
