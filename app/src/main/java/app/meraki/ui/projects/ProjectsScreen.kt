package app.meraki.ui.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Project
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiIcons
import app.meraki.designsystem.Pebble
import app.meraki.designsystem.ProjectPalette
import app.meraki.ui.common.*
import app.meraki.ui.rows.ProjectRow

@Composable
fun ProjectsScreen(
    data: MerakiData,
    onOpenProject: (String) -> Unit,
    onOpenInbox: () -> Unit,
    onEditArea: (String?) -> Unit,
    onNewProject: (String?) -> Unit,
) {
    val open = data.liveProjects.filter { it.isOpen }.sortedWith(compareBy({ it.state.ordinal != 1 }, { it.name.lowercase() }))
    val closed = data.liveProjects.filter { !it.isOpen }.sortedByDescending { it.updatedAt }
    val inboxCount = data.liveTasks.count { it.projectId == null && !it.isDone }
    var showClosed by rememberSaveable { mutableStateOf(false) }

    ScreenColumn {
        ScreenTitle(stringResource(R.string.projects_title))

        SurfaceCard {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenInbox).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(MerakiIcons.Inbox, null, tint = Meraki.colors.ink2, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.inbox_title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                    Text(
                        if (inboxCount == 0) stringResource(R.string.inbox_empty_short) else pluralStringResource(R.plurals.inbox_count, inboxCount, inboxCount),
                        style = Meraki.type.support, color = Meraki.colors.ink2,
                    )
                }
                Icon(MerakiIcons.ChevronRight, null, tint = Meraki.colors.ink3, modifier = Modifier.size(18.dp))
            }
        }

        if (data.liveAreas.isEmpty() && data.liveProjects.isEmpty()) {
            EmptyCard(stringResource(R.string.projects_empty_title), stringResource(R.string.projects_empty_body))
        }

        data.liveAreas.forEach { area ->
            val projects = open.filter { it.areaId == area.id }
            AreaHeader(area.name, area.id, area.colorKey, onEdit = { onEditArea(area.id) })
            ProjectList(projects, data, onOpenProject) { onNewProject(area.id) }
        }

        val loose = open.filter { p -> data.area(p.areaId) == null }
        if (loose.isNotEmpty()) {
            if (data.liveAreas.isNotEmpty()) SectionLabel(stringResource(R.string.area_none))
            ProjectList(loose, data, onOpenProject) { onNewProject(null) }
        }

        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.action_new_area), { onEditArea(null) }, primary = false, icon = MerakiIcons.Add)
            PillButton(stringResource(R.string.action_new_project), { onNewProject(null) }, primary = false, icon = MerakiIcons.Add)
        }

        if (closed.isNotEmpty()) {
            SectionLabel(stringResource(R.string.projects_closed, closed.size), trailing = {
                Chip(stringResource(if (showClosed) R.string.action_hide else R.string.action_show), false, { showClosed = !showClosed })
            })
            if (showClosed) ProjectList(closed, data, onOpenProject, null)
        }
    }
}

@Composable
private fun AreaHeader(name: String, id: String, colorKey: String, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Pebble(id, ProjectPalette.byKey(colorKey), size = 14.dp)
        Spacer(Modifier.width(10.dp))
        Text(name, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
        RoundIconButton(MerakiIcons.Edit, stringResource(R.string.sheet_edit_area), onEdit, Modifier.size(36.dp), background = Meraki.colors.ground, tint = Meraki.colors.ink3)
    }
}

@Composable
private fun ProjectList(projects: List<Project>, data: MerakiData, onOpen: (String) -> Unit, onAdd: (() -> Unit)?) {
    SurfaceCard {
        projects.forEachIndexed { i, p ->
            if (i > 0) Divider()
            ProjectRow(p, data) { onOpen(p.id) }
        }
        if (onAdd != null) {
            if (projects.isNotEmpty()) Divider()
            AddRow(stringResource(R.string.action_new_project), onAdd)
        }
    }
}
