package app.meraki.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.designsystem.*
import app.meraki.ui.common.darken
import app.meraki.ui.common.pixelPanel

enum class Destination(@StringRes val label: Int, val icon: PixelIconData) {
    Today(R.string.nav_today, PixelIcons.Today),
    Week(R.string.nav_week, PixelIcons.Week),
    Projects(R.string.nav_projects, PixelIcons.Projects),
    Garden(R.string.nav_garden, PixelIcons.Garden),
    Journal(R.string.nav_journal, PixelIcons.Journal),
}

/** Barra de madeira flutuante: cada destino é um ícone de pixels; o ativo vira uma plaquinha clara. */
@Composable
fun MerakiNavBar(current: Destination, onSelect: (Destination) -> Unit, modifier: Modifier = Modifier) {
    val colors = Meraki.colors
    Row(
        modifier = modifier
            .height(66.dp)
            .pixelPanel(colors.navBackground, darken(colors.navBackground, 0.35f), darken(colors.navBackground, 0.45f), radius = 16.dp, depth = 5.dp, borderWidth = 3.dp)
            .padding(5.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Destination.entries.forEach { destination ->
            val selected = destination == current
            val label = stringResource(destination.label)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (selected) Modifier.pixelPanel(colors.navActiveBackground, darken(colors.navActiveBackground, 0.3f), darken(colors.navBackground, 0.3f), radius = 11.dp, depth = 3.dp) else Modifier.padding(bottom = 3.dp))
                    .clip(RoundedCornerShape(11.dp))
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(destination) })
                    .semantics { contentDescription = label },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PixelIcon(destination.icon, if (selected) colors.navActiveContent else colors.navContent, size = 20.dp, fill = if (selected) colors.accent else null)
                Text(label, style = PixelLabel.copy(fontSize = PixelLabel.fontSize * 0.68f, lineHeight = PixelLabel.lineHeight * 0.7f), color = if (selected) colors.navActiveContent else colors.navContent, maxLines = 1)
            }
        }
    }
}
