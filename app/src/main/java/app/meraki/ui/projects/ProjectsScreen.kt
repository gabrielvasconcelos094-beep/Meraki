package app.meraki.ui.projects

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.meraki.R
import app.meraki.ui.common.EmptyCard
import app.meraki.ui.common.ScreenColumn
import app.meraki.ui.common.ScreenTitle

@Composable
fun ProjectsScreen() {
    ScreenColumn {
        ScreenTitle(stringResource(R.string.projects_title))
        EmptyCard(stringResource(R.string.projects_empty_title), stringResource(R.string.projects_empty_body))
    }
}
