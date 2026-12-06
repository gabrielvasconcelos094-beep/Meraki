package app.meraki.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.meraki.BuildConfig
import app.meraki.R
import app.meraki.core.model.LogicalDay
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiShapes
import app.meraki.ui.common.EmptyCard
import app.meraki.ui.common.ScreenColumn
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")

@Composable
fun TodayScreen() {
    val today = remember { LogicalDay.of(Instant.now(), ZoneId.systemDefault()) }
    ScreenColumn {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                today.dayOfWeek.getDisplayName(TextStyle.FULL, ptBR).removeSuffix("-feira"),
                style = Meraki.type.label.copy(fontWeight = FontWeight.SemiBold),
                color = Meraki.colors.ink2,
            )
            Text(
                today.format(DateTimeFormatter.ofPattern("d 'de' MMMM", ptBR)),
                style = Meraki.type.display,
                color = Meraki.colors.ink,
            )
        }
        WeekStrip(today)
        Text(stringResource(R.string.today_plan), style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.padding(horizontal = 4.dp))
        EmptyCard(stringResource(R.string.today_empty_title), stringResource(R.string.today_empty_body))
        Text(
            stringResource(R.string.build_info, BuildConfig.VERSION_NAME),
            style = Meraki.type.caption,
            color = Meraki.colors.ink3,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** A semana corrente, de segunda a domingo, com o dia lógico de hoje destacado. */
@Composable
private fun WeekStrip(today: LocalDate) {
    val monday = today.with(DayOfWeek.MONDAY)
    val label = stringResource(R.string.today_week_label, monday.format(DateTimeFormatter.ofPattern("d 'de' MMMM", ptBR)))
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        for (offset in 0L..6L) {
            val day = monday.plusDays(offset)
            val isToday = day == today
            Column(
                Modifier
                    .width(40.dp)
                    .clip(MerakiShapes.row)
                    .background(if (isToday) Meraki.colors.ink else Meraki.colors.ground)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ink = if (isToday) Meraki.colors.ground else Meraki.colors.ink
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, ptBR).uppercase(ptBR),
                    style = Meraki.type.caption,
                    color = ink.copy(alpha = 0.8f),
                )
                Text(day.dayOfMonth.toString(), style = Meraki.type.label.copy(fontSize = Meraki.type.bodyStrong.fontSize), color = ink)
            }
        }
    }
}
