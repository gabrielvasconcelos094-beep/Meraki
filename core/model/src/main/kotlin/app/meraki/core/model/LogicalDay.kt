package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * O "dia lógico" (docs/dominio.md, 4.4): o dia a que um momento pertence.
 *
 * O dia vira na hora de início configurada, e não à meia-noite. Com início às 4h,
 * algo feito à 1h30 de terça conta para segunda.
 */
object LogicalDay {

    val DEFAULT_DAY_START: LocalTime = LocalTime.of(4, 0)

    fun of(
        instant: Instant,
        zone: ZoneId,
        dayStart: LocalTime = DEFAULT_DAY_START,
    ): LocalDate {
        val local = instant.atZone(zone).toLocalDateTime()
        return if (local.toLocalTime() < dayStart) {
            local.toLocalDate().minusDays(1)
        } else {
            local.toLocalDate()
        }
    }
}
