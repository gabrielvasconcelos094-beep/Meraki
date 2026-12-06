package app.meraki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.meraki.core.model.LogicalDay
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.Spacing
import app.meraki.ui.journal.JournalScreen
import app.meraki.ui.navigation.Destination
import app.meraki.ui.navigation.MerakiNavBar
import app.meraki.ui.projects.ProjectsScreen
import app.meraki.ui.today.TodayScreen
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun MerakiApp(
    today: LocalDate = LogicalDay.of(Instant.now(), ZoneId.systemDefault()),
    initial: Destination = Destination.Today,
) {
    var current by rememberSaveable { mutableStateOf(initial) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Meraki.colors.ground),
    ) {
        when (current) {
            Destination.Today -> TodayScreen(today)
            Destination.Projects -> ProjectsScreen()
            Destination.Journal -> JournalScreen()
        }
        MerakiNavBar(
            current = current,
            onSelect = { current = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xl),
        )
    }
}
