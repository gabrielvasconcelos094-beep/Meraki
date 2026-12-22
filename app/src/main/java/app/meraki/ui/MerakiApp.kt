package app.meraki.ui

import androidx.compose.ui.graphics.Brush
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import app.meraki.R
import app.meraki.core.model.GardenBuilder
import app.meraki.core.model.Task
import app.meraki.core.model.Week
import app.meraki.core.model.Respites
import app.meraki.export.WeekPdf
import app.meraki.ui.art.garden
import app.meraki.ui.focus.FocusScreen
import app.meraki.ui.garden.ShameOverlay
import app.meraki.ui.week.WeekActions
import app.meraki.ui.week.WeekScreen
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.PixelIcon
import app.meraki.designsystem.PixelIcons
import app.meraki.ui.common.darken
import app.meraki.ui.common.pixelPanel
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.meraki.designsystem.Spacing
import app.meraki.ui.editors.CaptureTab
import app.meraki.ui.editors.EditorSheet
import app.meraki.ui.editors.Sheet
import app.meraki.ui.garden.GardenScreen
import app.meraki.ui.journal.JournalScreen
import app.meraki.ui.navigation.Destination
import app.meraki.ui.navigation.MerakiNavBar
import app.meraki.ui.projects.ProjectActions
import app.meraki.ui.projects.ProjectScreen
import app.meraki.ui.projects.ProjectsScreen
import app.meraki.ui.schedule.ScheduleScreen
import app.meraki.ui.settings.SettingsPage
import app.meraki.ui.settings.SettingsScreen
import app.meraki.ui.today.TodayActions
import app.meraki.ui.today.TodayScreen
import java.time.LocalDate

/** Telas fora das abas, guardadas como texto para sobreviver à rotação. */
private const val ROUTE_TABS = "tabs"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_SETTINGS_PAGE = "settings:"
private const val ROUTE_INBOX = "inbox"
private const val ROUTE_SCHEDULE = "schedule"
private const val ROUTE_PROJECT = "project:"
const val ROUTE_FOCUS = "focus"

private val SheetSaver = androidx.compose.runtime.saveable.Saver<Sheet?, String>(
    save = { s -> s?.let { app.meraki.data.MerakiJson.encodeToString(Sheet.serializer(), it) } ?: "" },
    restore = { t -> if (t.isEmpty()) null else runCatching { app.meraki.data.MerakiJson.decodeFromString(Sheet.serializer(), t) }.getOrNull() },
)

/** Pedido externo para abrir uma tela (notificação, widget); o `nonce` torna cada pedido único. */
data class OpenRequest(val route: String, val nonce: Long)

@SuppressLint("StateFlowValueCalledInComposition") // de propósito: ver o comentário sobre `data` abaixo
@Composable
fun MerakiApp(repo: MerakiRepository, fixedToday: LocalDate? = null, initial: Destination = Destination.Today, open: OpenRequest? = null) {
    val observed by repo.data.collectAsStateWithLifecycle()
    // O estado coletado chega um quadro depois; lendo o valor atual, um projeto recém-criado
    // já existe na mesma composição em que a rota muda para ele.
    val data = observed.let { repo.data.value }
    var today by remember { mutableStateOf(fixedToday ?: repo.today()) }
    fun clock() = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    var nowMinute by remember { mutableIntStateOf(if (fixedToday != null) 10 * 60 else clock()) }
    if (fixedToday == null) {
        // Ao voltar para o app: a data de agora e o encerramento dos dias que terminaram.
        LifecycleResumeEffect(Unit) {
            repo.closeDays()
            today = repo.today()
            nowMinute = clock()
            onPauseOrDispose { }
        }
        // Com o app aberto, o dia vira sozinho: espera até a próxima virada (revendo a cada
        // minuto, por causa de mudanças de fuso ou de relógio) e atualiza a tela.
        LaunchedEffect(Unit) {
            while (true) {
                val wait = java.time.Duration.between(java.time.Instant.now(), repo.nextDayStart()).toMillis()
                kotlinx.coroutines.delay(wait.coerceIn(1_000, 60_000))
                nowMinute = clock() // o céu da faixa e a linha do tempo acompanham a hora
                val now = repo.today()
                if (now != today) {
                    repo.closeDays()
                    today = now
                }
            }
        }
    }
    var tab by rememberSaveable { mutableStateOf(initial) }
    var route by rememberSaveable { mutableStateOf(ROUTE_TABS) }
    LaunchedEffect(open) {
        when (open?.route) {
            ROUTE_FOCUS -> route = ROUTE_FOCUS
            ROUTE_SCHEDULE -> route = ROUTE_SCHEDULE
            "today" -> { route = ROUTE_TABS; tab = Destination.Today }
        }
    }
    var weekStart by rememberSaveable(today, data.settings.weekStartsOn) { mutableStateOf(data.weekStart(today)) }
    val ctx = LocalContext.current
    val pdfFailed = stringResource(R.string.pdf_failed)
    val pdfFileName = stringResource(R.string.pdf_file_name)
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val result = runCatching { WeekPdf.write(ctx, uri, repo.data.value, repo.today()) }
            if (result.isSuccess) {
                Toast.makeText(ctx, R.string.pdf_done, Toast.LENGTH_SHORT).show()
                // Abre o PDF recém-salvo, se houver um leitor instalado.
                runCatching {
                    ctx.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    )
                }
            } else {
                Toast.makeText(ctx, pdfFailed + " " + (result.exceptionOrNull()?.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
    var selectedDay by rememberSaveable(today) { mutableStateOf(today) }
    var sheet by rememberSaveable(stateSaver = SheetSaver) { mutableStateOf<Sheet?>(null) }
    // Ao concluir algo, abre a caixinha do diário (se a pessoa quiser).
    val describe: (String?) -> Unit = { id -> if (id != null && repo.data.value.settings.askOnDone) sheet = Sheet.Describe(id) }
    val exportPdf: () -> Unit = { pdfLauncher.launch(pdfFileName) }

    // Voltar desfaz um passo: da página para o índice dos Ajustes, do cronograma para a tela que o abriu.
    var scheduleFrom by rememberSaveable { mutableStateOf(ROUTE_TABS) }
    val openSchedule: () -> Unit = { scheduleFrom = route; route = ROUTE_SCHEDULE }
    val back: () -> Unit = {
        route = when {
            route.startsWith(ROUTE_SETTINGS_PAGE) -> ROUTE_SETTINGS
            route == ROUTE_SCHEDULE -> scheduleFrom
            else -> ROUTE_TABS
        }
        scheduleFrom = ROUTE_TABS
    }
    BackHandler(enabled = route != ROUTE_TABS) { back() }
    BackHandler(enabled = route == ROUTE_TABS && tab != Destination.Today) { tab = Destination.Today }

    val todayActions = object : TodayActions {
        override fun markTask(id: String) { sheet = Sheet.Mark(taskId = id) }
        override fun openTask(id: String) { sheet = Sheet.EditTask(id) }
        override fun moveTaskTo(task: Task, day: LocalDate) = repo.saveTask(task) { it.copy(plannedDate = day) }
        override fun markPractice(id: String, day: LocalDate) { sheet = Sheet.Mark(practiceId = id, day = day) }
        override fun openPractice(id: String) { sheet = Sheet.EditPractice(id) }
        override fun openSettings() { route = ROUTE_SETTINGS }
        override fun openBackup() { route = ROUTE_SETTINGS_PAGE + SettingsPage.Backup.name }
        override fun setTimeline(on: Boolean) = repo.updateSettings { it.copy(todayTimeline = on) }
        override fun snoozeBackup() = repo.updateSettings { it.copy(backupSnoozedUntil = today.plusDays(app.meraki.core.model.BackupReminder.SNOOZE_DAYS)) }
        override fun addTask(day: LocalDate) { sheet = Sheet.Capture(CaptureTab.Task, date = day) }
        override fun resolveMiss(id: String) = describe(repo.resolveMiss(id))
        override fun openMiss(id: String) { sheet = Sheet.MissInfo(id) }
        override fun openFocus() { route = ROUTE_FOCUS }
        override fun openRespite() { sheet = Sheet.Respite }
    }
    val weekActions = object : WeekActions {
        override fun markPractice(id: String, day: LocalDate) { sheet = Sheet.Mark(practiceId = id, day = day) }
        override fun openPractice(id: String) { sheet = Sheet.EditPractice(id) }
        override fun markTask(id: String) { sheet = Sheet.Mark(taskId = id) }
        override fun openTask(id: String) { sheet = Sheet.EditTask(id) }
        override fun resolveMiss(id: String) = describe(repo.resolveMiss(id))
        override fun openMiss(id: String) { sheet = Sheet.MissInfo(id) }
        override fun openSchedule() = openSchedule()
        override fun toggleMakeUpDay(day: Int) = repo.updateSettings { s ->
            s.copy(makeUpDays = if (day in s.makeUpDays) s.makeUpDays - day else s.makeUpDays + day)
        }
    }
    val projectActions = object : ProjectActions {
        override fun back() { route = ROUTE_TABS }
        override fun editProject(id: String) { sheet = Sheet.EditProject(id) }
        override fun markTask(id: String) { sheet = Sheet.Mark(taskId = id) }
        override fun openTask(id: String) { sheet = Sheet.EditTask(id) }
        override fun markPractice(id: String, day: LocalDate) { sheet = Sheet.Mark(practiceId = id, day = day) }
        override fun openPractice(id: String) { sheet = Sheet.EditPractice(id) }
        override fun openEntry(id: String) { sheet = Sheet.EditEntry(id) }
        override fun addTask(projectId: String?, sectionId: String?) { sheet = Sheet.Capture(CaptureTab.Task, projectId = projectId, date = null, sectionId = sectionId) }
        override fun openSection(projectId: String, sectionId: String?) { sheet = Sheet.Section(projectId, sectionId) }
        override fun finishSection(projectId: String, section: app.meraki.core.model.Section, today: LocalDate) = repo.saveSection(projectId, section.id, section.name, today)
        override fun addPractice(projectId: String) { sheet = Sheet.Capture(CaptureTab.Practice, projectId = projectId) }
        override fun addNote(projectId: String) { sheet = Sheet.Capture(CaptureTab.Note, projectId = projectId) }
        override fun openGoal(projectId: String, goalId: String?) { sheet = Sheet.Goal(projectId, goalId) }
        override fun updateGoal(projectId: String, goalId: String, change: (app.meraki.core.model.Goal) -> app.meraki.core.model.Goal) = repo.updateGoal(projectId, goalId, change)
        override fun repeatGoal(projectId: String, goalId: String) = repo.repeatGoal(projectId, goalId, today)
    }

    Box(Modifier.fillMaxSize().background(Meraki.colors.ground)) {
        when {
            route == ROUTE_SETTINGS || route.startsWith(ROUTE_SETTINGS_PAGE) -> SettingsScreen(
                data, repo,
                page = SettingsPage.entries.firstOrNull { ROUTE_SETTINGS_PAGE + it.name == route },
                onPage = { route = ROUTE_SETTINGS_PAGE + it.name },
                onOpenSchedule = openSchedule, onOpenGuide = { sheet = Sheet.Guide }, onOpenPercent = { sheet = Sheet.Percent }, onOpenRespite = { sheet = Sheet.Respite },
                today = today, onBack = back,
            )
            route == ROUTE_SCHEDULE -> ScheduleScreen(
                data, today,
                onBack = back,
                onExport = exportPdf,
                onOpenPractice = { sheet = Sheet.EditPractice(it) },
                onAddPractice = { sheet = Sheet.Capture(CaptureTab.Practice) },
                onEdit = { id, change ->
                    // sobre a prática como está agora; só dias e horários mudam
                    repo.data.value.practice(id)?.let { p ->
                        change(p)?.takeIf { it != p }?.let { n -> repo.savePractice(p) { it.copy(rhythm = n.rhythm, slots = n.slots) } }
                    }
                },
            )
            route == ROUTE_FOCUS -> FocusScreen(data, repo, today, onBack = { route = ROUTE_TABS }, onDone = { route = ROUTE_TABS })
            route == ROUTE_INBOX -> ProjectScreen(data, null, today, projectActions)
            route.startsWith(ROUTE_PROJECT) -> ProjectScreen(data, route.removePrefix(ROUTE_PROJECT), today, projectActions)
            else -> when (tab) {
                Destination.Today -> TodayScreen(data, today, selectedDay, { selectedDay = it }, todayActions, nowMinute)
                Destination.Projects -> ProjectsScreen(
                    data, today,
                    onOpenProject = { route = ROUTE_PROJECT + it },
                    onOpenInbox = { route = ROUTE_INBOX },
                    onEditArea = { sheet = Sheet.Area(it) },
                    onNewProject = { sheet = Sheet.Capture(CaptureTab.Project, areaId = it) },
                    onOpenGuide = { sheet = Sheet.Guide },
                )
                Destination.Week -> WeekScreen(data, today, weekStart, { weekStart = it }, weekActions)
                Destination.Garden -> GardenScreen(
                    data, today,
                    onOpenPlant = { sheet = Sheet.Plant(it) },
                    onNewArea = { sheet = Sheet.Area(null) },
                    onOpenRespite = { sheet = Sheet.Respite },
                )
                Destination.Journal -> JournalScreen(data, today) { sheet = Sheet.EditEntry(it) }
            }
        }

        if (route == ROUTE_TABS) {
            // o conteúdo se desfaz no fundo antes de passar por trás da barra
            val ground = Meraki.colors.ground
            if (!Meraki.isPixel) Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(0f to ground.copy(alpha = 0f), 0.45f to ground.copy(alpha = 0.88f), 1f to ground))
                    .navigationBarsPadding().height(124.dp),
            )
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { app.meraki.ui.common.CapFontScale(1.1f) { MerakiNavBar(tab, { tab = it }, Modifier.fillMaxWidth()) } }
                Spacer(Modifier.width(10.dp))
                val addLabel = stringResource(R.string.action_add)
                val brand = Meraki.colors.brand
                Box(
                    Modifier
                        .size(66.dp)
                        .pixelPanel(brand, darken(brand, 0.4f), darken(brand, 0.5f), radius = if (Meraki.isPixel) 16.dp else 40.dp, depth = 5.dp, borderWidth = if (Meraki.isPixel) 3.dp else 0.dp)
                        .clip(if (Meraki.isPixel) RoundedCornerShape(16.dp) else RoundedCornerShape(50))
                        .clickable(role = Role.Button) {
                            sheet = when (tab) {
                                Destination.Journal -> Sheet.Capture(CaptureTab.Note)
                                Destination.Garden -> Sheet.Area(null)
                                Destination.Week -> Sheet.Capture(CaptureTab.Practice)
                                Destination.Projects -> Sheet.Capture(CaptureTab.Project)
                                Destination.Today -> Sheet.Capture(CaptureTab.Task, date = selectedDay)
                            }
                        }
                        .semantics { contentDescription = addLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    PixelIcon(PixelIcons.Add, Meraki.colors.onBrand, size = 26.dp)
                }
            }
        }
        AppNotices(repo, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = Spacing.screen).padding(bottom = if (route == ROUTE_TABS) 98.dp else 16.dp))
    }

    sheet?.let { s ->
        EditorSheet(
            s, data, repo, today,
            onClose = { sheet = null },
            onProjectCreated = { id -> route = ROUTE_PROJECT + id },
            onDescribe = { id -> sheet = if (repo.data.value.settings.askOnDone) Sheet.Describe(id) else null },
            onOpen = { sheet = it },
        )
    }

    // Uma planta morreu: o sino toca uma vez (se as provocações estiverem ligadas).
    if (data.settings.teasing && sheet == null && Respites.active(data, today) == null) {
        val dead = remember(data, today) { GardenBuilder.newlyDead(data, data.garden(today)).firstOrNull() }
        dead?.let { plant ->
            val key = GardenBuilder.shameKey(plant)
            ShameOverlay(
                plant,
                onReplant = { repo.updateSettings { it.copy(shamed = it.shamed + key) }; repo.replant(plant.areaId) },
                onDismiss = { repo.updateSettings { it.copy(shamed = it.shamed + key) } },
            )
        }
    }
}
