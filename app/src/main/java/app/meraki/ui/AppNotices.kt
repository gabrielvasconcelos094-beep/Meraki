package app.meraki.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.meraki.R
import app.meraki.data.Deleted
import app.meraki.data.LoadNotice
import app.meraki.data.MerakiRepository
import app.meraki.designsystem.Meraki
import app.meraki.ui.common.Chip
import app.meraki.ui.common.dayMonth
import app.meraki.ui.common.pixelPanel
import kotlinx.coroutines.delay
import java.time.ZoneId

private const val UNDO_MILLIS = 8_000L

/** Avisos que valem em qualquer tela: mudanças que não chegam ao disco, dados recuperados e "Desfazer". */
@Composable
internal fun AppNotices(repo: MerakiRepository, modifier: Modifier = Modifier) {
    val failed by repo.saveFailed.collectAsStateWithLifecycle()
    val notice by repo.loadNotice.collectAsStateWithLifecycle()
    val undo by repo.undo.collectAsStateWithLifecycle()

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (failed) NoticeBar(stringResource(R.string.save_failed))
        undo?.let { u ->
            LaunchedEffect(u) { delay(UNDO_MILLIS); repo.forgetUndo(u) }
            NoticeBar(stringResource(u.what.message())) { Chip(stringResource(R.string.action_undo), false, { repo.undoDelete() }) }
        }
    }

    notice?.let { n ->
        AlertDialog(
            onDismissRequest = {},
            containerColor = Meraki.colors.surface,
            title = { Text(stringResource(if (n is LoadNotice.Recovered) R.string.load_recovered_title else R.string.load_lost_title), style = Meraki.type.title, color = Meraki.colors.ink) },
            text = {
                val body = when (n) {
                    is LoadNotice.Recovered -> n.from.atZone(ZoneId.systemDefault()).let { stringResource(R.string.load_recovered_body, it.toLocalDate().dayMonth(), "%02d:%02d".format(it.hour, it.minute)) }
                    LoadNotice.Lost -> stringResource(R.string.load_lost_body)
                }
                Text(body, style = Meraki.type.support, color = Meraki.colors.ink2)
            },
            confirmButton = { TextButton(onClick = { repo.dismissLoadNotice() }) { Text(stringResource(R.string.action_understood), color = Meraki.colors.ink) } },
        )
    }
}

private fun Deleted.message(): Int = when (this) {
    Deleted.Area -> R.string.deleted_area
    Deleted.Project -> R.string.deleted_project
    Deleted.Section -> R.string.deleted_section
    Deleted.Goal -> R.string.deleted_goal
    Deleted.Task -> R.string.deleted_task
    Deleted.Practice -> R.string.deleted_practice
    Deleted.Entry -> R.string.deleted_entry
    Deleted.Tag -> R.string.deleted_tag
}

@Composable
private fun NoticeBar(text: String, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().pixelPanel(Meraki.colors.surface, Meraki.colors.ink3, Meraki.colors.shadow, radius = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text, style = Meraki.type.support, color = Meraki.colors.ink, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
