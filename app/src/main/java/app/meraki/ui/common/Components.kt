package app.meraki.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import app.meraki.designsystem.*

/**
 * Painel em estilo pixel art: cantos pouco arredondados, borda de 2 dp e uma sombra dura
 * deslocada para baixo, sem desfoque.
 */
fun Modifier.pixelPanel(background: Color, border: Color, shadow: Color, radius: Dp = 14.dp, depth: Dp = 4.dp, borderWidth: Dp = 2.dp): Modifier =
    this
        .padding(bottom = depth)
        .drawBehind {
            val r = CornerRadius(radius.toPx())
            drawRoundRect(shadow, topLeft = Offset(0f, depth.toPx()), size = size, cornerRadius = r)
            drawRoundRect(background, cornerRadius = r)
            val bw = borderWidth.toPx()
            if (bw > 0f) drawRoundRect(border, topLeft = Offset(bw / 2, bw / 2), size = Size(size.width - bw, size.height - bw), cornerRadius = CornerRadius(radius.toPx() - bw / 2), style = Stroke(bw))
        }

@Composable
fun Modifier.panel(background: Color = Meraki.colors.surface, radius: Dp = 16.dp): Modifier =
    pixelPanel(background, Meraki.colors.line, Meraki.colors.shadow, radius)

/** Coluna rolável padrão das telas, com margens e espaço livre para a barra flutuante. */
@Composable
fun ScreenColumn(bottomSpace: Dp = 130.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screen)
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        content()
        Spacer(Modifier.height(bottomSpace))
    }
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
            PixelArt("empty-pot", PlantArt.W, PlantArt.H, Modifier.size(width = 56.dp, height = 78.dp)) {
                PlantArt.draw(this, 0, PlantArt.H, PlantLook(seed = 3, stage = 1, blossoms = 1, open = 0, resting = false, flower = px(0xE06C8F), pot = px(0xC9693F)))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = Meraki.type.bodyStrong.copy(fontFamily = Pixelify, fontSize = Meraki.type.reading.fontSize), color = Meraki.colors.ink)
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
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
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
            .pixelPanel(bg, border, shadow, radius = 12.dp, depth = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            PixelIcon(icon, fg, size = 16.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Meraki.type.label.copy(fontFamily = Pixelify, fontSize = Meraki.type.body.fontSize), color = fg)
    }
}

fun darken(c: Color, t: Float = 0.22f): Color = Color(mix(c.px(), 0xFF1E1410.toInt(), t))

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
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Meraki.colors.sunken), contentAlignment = Alignment.Center) {
            PixelIcon(PixelIcons.Add, Meraki.colors.ink2, size = 14.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = Meraki.type.body, color = Meraki.colors.ink2)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val c = Meraki.colors
    Row(
        modifier
            .height(44.dp)
            .pixelPanel(if (selected) c.brand else c.surface, if (selected) darken(c.brand) else c.line, if (selected) darken(c.brand, 0.35f) else c.shadow, radius = 10.dp, depth = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Meraki.type.label, color = if (selected) c.onBrand else c.ink)
    }
}

@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun FieldLabel(text: String) {
    Text(text.uppercase(PtBr), style = Meraki.type.caption.copy(fontFamily = Pixelify, letterSpacing = Meraki.type.caption.letterSpacing), color = Meraki.colors.ink2, modifier = Modifier.padding(start = 2.dp, top = 8.dp))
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
        ),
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
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(color.accentColor()))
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
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.RadioButton, onClickLabel = color.label) { onSelect(color.key) }
                    .semantics { contentDescription = color.label },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(28.dp).pixelPanel(color.accentColor(), darken(color.accentColor(), 0.3f), darken(color.accentColor(), 0.45f), radius = 6.dp, depth = 3.dp))
            }
        }
    }
}

/** Barra de progresso em blocos, como numa barra de vida de jogo. */
@Composable
fun ProgressBar(fraction: Float, color: ProjectColor, modifier: Modifier = Modifier, segments: Int = 12) {
    val accent = color.accentColor()
    val empty = Meraki.colors.sunken
    val filled = (fraction.coerceIn(0f, 1f) * segments).let { if (fraction > 0f && it < 1f) 1 else it.toInt() }
    Row(modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(segments) { i ->
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(if (i < filled) accent else empty))
        }
    }
}

/**
 * Caixa de marcar em pixels, com três estados: vazia, feito (✓) e não feito (✗, vermelho).
 * Cada toque avança: vazio → feito → não feito → vazio.
 */
@Composable
fun CheckMark(done: Boolean, color: ProjectColor, description: String, onClick: () -> Unit, size: Dp = 26.dp, missed: Boolean = false, enabled: Boolean = true) {
    val accent = color.accentColor()
    val red = androidx.compose.ui.graphics.Color(0xFFD9534A)
    val state = stringResource(
        when {
            done -> app.meraki.R.string.mark_done
            missed -> app.meraki.R.string.mark_missed
            else -> app.meraki.R.string.mark_open
        },
    )
    val (bg, border, shade) = when {
        done -> Triple(accent, darken(accent, 0.3f), darken(accent, 0.45f))
        missed -> Triple(red, darken(red, 0.3f), darken(red, 0.45f))
        else -> Triple(Meraki.colors.surface, Meraki.colors.ink3, Meraki.colors.line)
    }
    Box(
        Modifier
            .size(48.dp)
            .then(if (enabled) Modifier.clickable(role = Role.Checkbox, onClick = onClick) else Modifier)
            .semantics { contentDescription = description; stateDescription = state; if (!enabled) disabled() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size + 3.dp)
                .alpha(if (enabled) 1f else 0.4f)
                .pixelPanel(bg, border, shade, radius = 7.dp, depth = 3.dp, borderWidth = 2.5.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (done) PixelIcon(PixelIcons.Check, Color.White, size = size * 0.7f)
            else if (missed) PixelIcon(PixelIcons.Close, Color.White, size = size * 0.6f)
        }
    }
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
fun ProjectColor.accentColor(): Color = if (Meraki.colors.isDark) tint else accent

/** Divisória pontilhada, em pixels. */
@Composable
fun Divider() {
    val color = Meraki.colors.lineInCard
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
