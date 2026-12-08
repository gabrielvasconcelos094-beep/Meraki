package app.meraki.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * O "dia lógico" (docs/dominio.md, 4.4): o dia a que um momento pertence.
 *
 * O dia vira na hora de início configurada: à meia-noite por padrão (D-017) ou mais tarde, para
 * quem dorme tarde. Com início às 4h, algo feito à 1h30 de terça conta para segunda.
 */
object LogicalDay {

    val DEFAULT_DAY_START: LocalTime = LocalTime.MIDNIGHT

    /** Hora de virada a partir das preferências (0 a 6 h). */
    fun startAt(hour: Int): LocalTime = LocalTime.of(hour.coerceIn(0, 6), 0)

    /** Quando começa o próximo dia lógico depois de [instant]. */
    fun nextStart(instant: Instant, zone: ZoneId, dayStart: LocalTime = DEFAULT_DAY_START): Instant =
        of(instant, zone, dayStart).plusDays(1).atTime(dayStart).atZone(zone).toInstant()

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
