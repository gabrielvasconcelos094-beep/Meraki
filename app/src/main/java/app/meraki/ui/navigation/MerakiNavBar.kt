package app.meraki.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiIcons
import app.meraki.designsystem.MerakiShapes

enum class Destination(@StringRes val label: Int, val icon: ImageVector) {
    Today(R.string.nav_today, MerakiIcons.Today),
    Projects(R.string.nav_projects, MerakiIcons.Projects),
    Journal(R.string.nav_journal, MerakiIcons.Journal),
}

/** Barra flutuante em pílula (docs/design.md, "Navegação"). O destino ativo vira uma cápsula com rótulo. */
@Composable
fun MerakiNavBar(
    current: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Meraki.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(MerakiShapes.pill)
            .background(colors.navBackground)
            .padding(6.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Destination.entries.forEach { destination ->
            val selected = destination == current
            val label = stringResource(destination.label)
            Row(
                modifier = Modifier
                    .then(if (selected) Modifier else Modifier.weight(1f))
                    .height(48.dp)
                    .clip(MerakiShapes.pill)
                    .background(if (selected) colors.navActiveBackground else colors.navBackground)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(destination) })
                    .padding(horizontal = 18.dp)
                    .animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = if (selected) null else label,
                    tint = if (selected) colors.navActiveContent else colors.navContent,
                    modifier = Modifier.size(20.dp),
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = Meraki.type.label, color = colors.navActiveContent)
                }
            }
        }
    }
}
