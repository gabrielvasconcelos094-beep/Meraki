package app.meraki.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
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
import app.meraki.designsystem.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import java.time.LocalDate
import app.meraki.ui.common.*
import app.meraki.ui.rows.ProjectCard

@Composable
fun ProjectsScreen(
    data: MerakiData,
    today: LocalDate,
    onOpenProject: (String) -> Unit,
    onOpenInbox: () -> Unit,
    onEditArea: (String?) -> Unit,
    onNewProject: (String?) -> Unit,
    onOpenGuide: () -> Unit = {},
) {
    val open = data.liveProjects.filter { it.isOpen }.sortedWith(compareBy({ it.state.ordinal != 1 }, { it.name.lowercase() }))
    val closed = data.liveProjects.filter { !it.isOpen }.sortedByDescending { it.updatedAt }
    val inboxCount = data.liveTasks.count { it.projectId == null && !it.isDone }
    var showClosed by rememberSaveable { mutableStateOf(false) }

    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(R.string.projects_title), Modifier.weight(1f))
            Chip(stringResource(R.string.guide_open), false, onOpenGuide)
        }

        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.action_new_area), { onEditArea(null) }, primary = false, icon = PixelIcons.Add)
            PillButton(stringResource(R.string.action_new_project), { onNewProject(null) }, primary = false, icon = PixelIcons.Add)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .panel()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenInbox)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).pixelPanel(Meraki.colors.sunken, Meraki.colors.line, Meraki.colors.shadow.copy(alpha = 0f), radius = 10.dp, depth = 0.dp), contentAlignment = Alignment.Center) {
                PixelIcon(PixelIcons.Inbox, Meraki.colors.ink2, size = 22.dp, fill = Meraki.colors.accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.inbox_title), style = Meraki.type.bodyStrong, color = Meraki.colors.ink)
                Text(
                    if (inboxCount == 0) stringResource(R.string.inbox_empty_short) else pluralStringResource(R.plurals.inbox_count, inboxCount, inboxCount),
                    style = Meraki.type.support, color = Meraki.colors.ink2,
                )
            }
            PixelIcon(PixelIcons.Next, Meraki.colors.ink3, size = 16.dp)
        }

        if (data.liveAreas.isEmpty() && data.liveProjects.isEmpty()) {
            EmptyCard(stringResource(R.string.projects_empty_title), stringResource(R.string.projects_empty_body))
        }

        data.liveAreas.forEach { area ->
            val projects = open.filter { it.areaId == area.id }
            AreaHeader(area.name, area.colorKey, onEdit = { onEditArea(area.id) }, onAdd = { onNewProject(area.id) })
            ProjectList(projects, data, today, onOpenProject) { onNewProject(area.id) }
        }

        val loose = open.filter { p -> data.area(p.areaId) == null }
        if (loose.isNotEmpty()) {
            if (data.liveAreas.isNotEmpty()) SectionLabel(stringResource(R.string.area_none), icon = PixelIcons.Projects)
            ProjectList(loose, data, today, onOpenProject, null)
        }

        if (closed.isNotEmpty()) {
            SectionLabel(stringResource(R.string.projects_closed, closed.size), trailing = {
                Chip(stringResource(if (showClosed) R.string.action_hide else R.string.action_show), false, { showClosed = !showClosed })
            })
            if (showClosed) ProjectList(closed, data, today, onOpenProject, null)
        }
    }
}

/** Cabeçalho de área: uma placa de madeira com o nome, o botão de editar e o de criar projeto nela. */
@Composable
private fun AreaHeader(name: String, colorKey: String, onEdit: () -> Unit, onAdd: () -> Unit) {
    val color = ProjectPalette.byKey(colorKey)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Row(
            Modifier
                .pixelPanel(Meraki.colors.navBackground, darken(Meraki.colors.navBackground, 0.35f), darken(Meraki.colors.navBackground, 0.45f), radius = 10.dp, depth = 4.dp, borderWidth = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onEdit)
                .padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(color.accent))
            Spacer(Modifier.width(10.dp))
            Text(name, style = Meraki.type.title.copy(fontSize = Meraki.type.title.fontSize * 0.9f), color = Meraki.colors.navContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } }
        Spacer(Modifier.width(10.dp))
        IconTile(PixelIcons.Edit, stringResource(R.string.sheet_edit_area), onEdit, size = 38.dp, tint = Meraki.colors.ink2)
        Spacer(Modifier.width(8.dp))
        IconTile(PixelIcons.Add, stringResource(R.string.action_new_project_in, name), onAdd, size = 38.dp, background = Meraki.colors.brand, tint = Meraki.colors.onBrand)
    }
}

@Composable
private fun ProjectList(projects: List<Project>, data: MerakiData, today: LocalDate, onOpen: (String) -> Unit, onAdd: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        projects.forEach { p -> ProjectCard(p, data, today) { onOpen(p.id) } }
        if (onAdd != null) {
            if (projects.isEmpty()) {
                EmptySlot(stringResource(R.string.area_empty_add), onAdd)
            } else {
                AddRow(stringResource(R.string.action_new_project), onAdd)
            }
        }
    }
}

/** Canteiro vazio, tracejado: tocar cria um projeto nesta área. */
@Composable
private fun EmptySlot(text: String, onClick: () -> Unit) {
    val line = Meraki.colors.line
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                val dash = 8.dp.toPx(); val sw = 2.dp.toPx()
                drawRoundRect(line, cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.7f))))
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        PixelIcon(PixelIcons.Add, Meraki.colors.ink2, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = Meraki.type.bodyStrong, color = Meraki.colors.ink2)
    }
}
