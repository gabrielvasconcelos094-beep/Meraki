package app.meraki.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiIcons
import app.meraki.designsystem.MerakiShapes
import app.meraki.designsystem.ProjectColor
import app.meraki.designsystem.ProjectPalette
import app.meraki.designsystem.Spacing
import app.meraki.designsystem.PebbleShape

/** Coluna rolável padrão das telas, com margens e espaço livre para a barra flutuante. */
@Composable
fun ScreenColumn(bottomSpace: Dp = 120.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screen)
            .padding(top = 20.dp),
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
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
        trailing?.invoke()
    }
}

/** Cartão neutro, sem sombra. */
@Composable
fun SurfaceCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(vertical = 6.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MerakiShapes.card)
            .background(Meraki.colors.surface)
            .padding(padding),
        content = content,
    )
}

/** Cartão de estado vazio: frase em Fraunces e uma linha de apoio. */
@Composable
fun EmptyCard(title: String, body: String) {
    SurfaceCard(padding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)) {
        Text(title, style = Meraki.type.reading, color = Meraki.colors.ink)
        Spacer(Modifier.height(6.dp))
        Text(body, style = Meraki.type.support, color = Meraki.colors.ink2)
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, background: Color = Meraki.colors.surface, tint: Color = Meraki.colors.ink) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, icon: ImageVector? = null, danger: Boolean = false) {
    val c = Meraki.colors
    val bg = when {
        !enabled -> c.sunken
        primary -> c.ink
        else -> c.sunken
    }
    val fg = when {
        !enabled -> c.ink3
        primary -> c.ground
        danger -> Color(0xFFB4553F)
        else -> c.ink
    }
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(MerakiShapes.pill)
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Meraki.type.label, color = fg)
    }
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
        Icon(MerakiIcons.Add, null, tint = Meraki.colors.ink3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = Meraki.type.body, color = Meraki.colors.ink2)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val c = Meraki.colors
    Row(
        modifier
            .height(40.dp)
            .clip(MerakiShapes.pill)
            .background(if (selected) c.ink else c.surface)
            .border(BorderStroke(1.dp, if (selected) c.ink else c.line), MerakiShapes.pill)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Meraki.type.label, color = if (selected) c.ground else c.ink)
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
    Text(text, style = Meraki.type.caption, color = Meraki.colors.ink2, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
}

/** Campo de texto do Meraki: fundo rebaixado, sem sublinhado. */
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
                    .clip(MerakiShapes.small)
                    .background(c.sunken)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = style, color = c.ink3)
                inner()
            }
        },
    )
}

@Composable
fun ColorPicker(selected: String, onSelect: (String) -> Unit) {
    ChipRow {
        ProjectPalette.all.forEach { color ->
            val isSel = color.key == selected
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isSel) Meraki.colors.sunken else Color.Transparent)
                    .clickable(role = Role.RadioButton, onClickLabel = color.label) { onSelect(color.key) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(if (isSel) 30.dp else 26.dp)
                        .clip(PebbleShape.forId(color.key))
                        .background(if (Meraki.colors.isDark) color.tint else color.accent),
                )
            }
        }
    }
}

@Composable
fun ProgressBar(fraction: Float, color: ProjectColor, modifier: Modifier = Modifier) {
    val accent = color.accentColor()
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(MerakiShapes.pill)
            .background(Meraki.colors.sunken),
    ) {
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0.04f, 1f)).fillMaxHeight().clip(MerakiShapes.pill).background(accent))
        }
    }
}

/** Círculo de conclusão de uma atividade ou sessão. */
@Composable
fun CheckMark(done: Boolean, color: ProjectColor, description: String, onClick: () -> Unit, size: Dp = 28.dp) {
    val accent = color.accentColor()
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(if (done) accent else Color.Transparent)
                .border(2.dp, if (done) accent else Meraki.colors.ink3.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(MerakiIcons.Check, null, tint = if (Meraki.colors.isDark) color.deep else Color.White, modifier = Modifier.size(size * 0.58f))
        }
    }
}

@Composable
fun TopBar(onBack: () -> Unit, backLabel: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(MerakiIcons.Back, backLabel, onBack)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable
fun ProjectColor.accentColor(): Color = if (Meraki.colors.isDark) tint else accent

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Meraki.colors.lineInCard))
}
