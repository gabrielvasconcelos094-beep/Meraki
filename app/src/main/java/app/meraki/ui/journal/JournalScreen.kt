package app.meraki.ui.journal

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.meraki.R
import app.meraki.ui.common.EmptyCard
import app.meraki.ui.common.ScreenColumn
import app.meraki.ui.common.ScreenTitle

@Composable
fun JournalScreen() {
    ScreenColumn {
        ScreenTitle(stringResource(R.string.journal_title))
        EmptyCard(stringResource(R.string.journal_empty_title), stringResource(R.string.journal_empty_body))
    }
}
