package app.meraki.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.meraki.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val dayMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", PtBr)
private val shortDate = DateTimeFormatter.ofPattern("d MMM", PtBr)

fun LocalDate.weekdayName(): String = dayOfWeek.getDisplayName(TextStyle.FULL, PtBr).removeSuffix("-feira")
fun LocalDate.weekdayShort(): String = dayOfWeek.getDisplayName(TextStyle.SHORT, PtBr).removeSuffix(".")
fun LocalDate.dayMonth(): String = format(dayMonth)
fun LocalDate.short(): String = format(shortDate).replace(".", "")

/** "hoje", "amanhã", "ontem", "sex", ou "12 dez". */
@Composable
fun LocalDate.relative(today: LocalDate): String = when (this) {
    today -> stringResource(R.string.day_today)
    today.plusDays(1) -> stringResource(R.string.day_tomorrow)
    today.minusDays(1) -> stringResource(R.string.day_yesterday)
    else -> if (this.isAfter(today) && this.isBefore(today.plusDays(7))) weekdayShort() else short()
}
