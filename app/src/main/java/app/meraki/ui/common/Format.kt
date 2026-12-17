package app.meraki.ui.common

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.meraki.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val dayMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", PtBr)
private val shortDate = DateTimeFormatter.ofPattern("d MMM", PtBr)

/**
 * Plural para o português do Brasil. Pela regra do Android (CLDR), 0 cai no singular ("0 registro");
 * aqui o zero vai para o plural, como se fala: "0 registros", "0 de 0 devidos".
 */
@Composable
fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String = pluralStringResource(id, ptQuantity(count), *args)

/** A quantidade que escolhe a forma do plural: o zero conta como "vários". */
fun ptQuantity(count: Int): Int = if (count == 0) 2 else count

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
