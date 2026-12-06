package app.meraki.ui.editors

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.Meraki
import app.meraki.ui.common.Chip
import app.meraki.ui.common.ChipRow
import java.time.LocalDate

/** O que está aberto na folha inferior. */
sealed interface Sheet {
    data class Capture(val tab: CaptureTab = CaptureTab.Task, val projectId: String? = null, val date: LocalDate? = null, val areaId: String? = null) : Sheet
    data class EditTask(val id: String) : Sheet
    data class EditProject(val id: String) : Sheet
    data class EditPractice(val id: String) : Sheet
    data class EditEntry(val id: String) : Sheet
    data class Area(val id: String?) : Sheet
}

enum class CaptureTab { Task, Practice, Note, Project }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheet(sheet: Sheet, data: MerakiData, repo: MerakiRepository, today: LocalDate, onClose: () -> Unit, onProjectCreated: (String) -> Unit = {}) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = state,
        containerColor = Meraki.colors.surface,
        contentColor = Meraki.colors.ink,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (sheet) {
                is Sheet.Capture -> CaptureContent(sheet, data, repo, today, onClose, onProjectCreated)
                is Sheet.EditTask -> data.liveTasks.firstOrNull { it.id == sheet.id }?.let { task ->
                    Heading(stringResource(R.string.sheet_edit_task))
                    TaskForm(data, task, null, null, today, { v ->
                        repo.saveTask(task) { it.copy(title = v.title, projectId = v.projectId, notes = v.notes, plannedDate = v.plannedDate, deadline = v.deadline) }
                        onClose()
                    }, { repo.deleteTask(task.id); onClose() })
                }
                is Sheet.EditProject -> data.liveProjects.firstOrNull { it.id == sheet.id }?.let { project ->
                    Heading(stringResource(R.string.sheet_edit_project))
                    ProjectForm(data, project, null, { v ->
                        repo.saveProject(project) { it.copy(name = v.name, areaId = v.areaId, colorKey = v.colorKey, state = v.state, description = v.description) }
                        onClose()
                    }, { repo.deleteProject(project.id); onClose() })
                }
                is Sheet.EditPractice -> data.livePractices.firstOrNull { it.id == sheet.id }?.let { practice ->
                    Heading(stringResource(R.string.sheet_edit_practice))
                    PracticeForm(data, practice, null, { v ->
                        repo.savePractice(practice) { it.copy(title = v.title, projectId = v.projectId, colorKey = v.colorKey, rhythm = v.rhythm, paused = v.paused) }
                        onClose()
                    }, { repo.deletePractice(practice.id); onClose() })
                }
                is Sheet.EditEntry -> data.liveEntries.firstOrNull { it.id == sheet.id }?.let { entry ->
                    Heading(stringResource(R.string.sheet_edit_entry))
                    NoteForm(data, entry, null, today, { v ->
                        repo.saveNote(entry, v.day, v.text, v.projectId, v.minutes)
                        onClose()
                    }, { repo.deleteEntry(entry.id); onClose() })
                }
                is Sheet.Area -> {
                    val area = sheet.id?.let { id -> data.liveAreas.firstOrNull { it.id == id } }
                    Heading(stringResource(if (area == null) R.string.sheet_new_area else R.string.sheet_edit_area))
                    AreaForm(area, { name, color -> repo.saveArea(area?.id, name, color); onClose() }, area?.let { a -> { repo.deleteArea(a.id); onClose() } })
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
}

@Composable
private fun CaptureContent(sheet: Sheet.Capture, data: MerakiData, repo: MerakiRepository, today: LocalDate, onClose: () -> Unit, onProjectCreated: (String) -> Unit) {
    var tab by remember { mutableStateOf(sheet.tab) }
    ChipRow {
        Chip(stringResource(R.string.capture_task), tab == CaptureTab.Task, { tab = CaptureTab.Task })
        Chip(stringResource(R.string.capture_practice), tab == CaptureTab.Practice, { tab = CaptureTab.Practice })
        Chip(stringResource(R.string.capture_note), tab == CaptureTab.Note, { tab = CaptureTab.Note })
        Chip(stringResource(R.string.capture_project), tab == CaptureTab.Project, { tab = CaptureTab.Project })
    }
    Spacer(Modifier.height(4.dp))
    when (tab) {
        CaptureTab.Task -> key("task") {
            TaskForm(data, null, sheet.projectId, sheet.date ?: today, today, { v ->
                repo.saveTask(null) { it.copy(title = v.title, projectId = v.projectId, notes = v.notes, plannedDate = v.plannedDate, deadline = v.deadline) }
                onClose()
            }, null)
        }
        CaptureTab.Practice -> key("practice") {
            PracticeForm(data, null, sheet.projectId, { v ->
                repo.savePractice(null) { it.copy(title = v.title, projectId = v.projectId, colorKey = v.colorKey, rhythm = v.rhythm) }
                onClose()
            }, null)
        }
        CaptureTab.Note -> key("note") {
            NoteForm(data, null, sheet.projectId, sheet.date ?: today, { v ->
                repo.saveNote(null, v.day, v.text, v.projectId, v.minutes)
                onClose()
            }, null)
        }
        CaptureTab.Project -> key("project") {
            ProjectForm(data, null, sheet.areaId, { v ->
                val id = repo.saveProject(null) { it.copy(name = v.name, areaId = v.areaId, colorKey = v.colorKey, state = v.state, description = v.description) }
                onClose()
                onProjectCreated(id)
            }, null)
        }
    }
}
