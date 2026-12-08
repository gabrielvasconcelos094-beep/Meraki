package app.meraki.core.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class LogicalDayTest {

    private val saoPaulo = ZoneId.of("America/Sao_Paulo")

    private fun at(text: String) = LocalDateTime.parse(text).atZone(saoPaulo).toInstant()

    @Test
    fun `antes da hora de inicio conta para o dia anterior`() {
        assertEquals(LocalDate.of(2026, 12, 7), LogicalDay.of(at("2026-12-08T01:30"), saoPaulo, LocalTime.of(4, 0)))
    }

    @Test
    fun `na hora de inicio ja e o novo dia`() {
        assertEquals(LocalDate.of(2026, 12, 8), LogicalDay.of(at("2026-12-08T04:00"), saoPaulo, LocalTime.of(4, 0)))
    }

    @Test
    fun `por padrao o dia vira a meia-noite`() {
        assertEquals(LocalDate.of(2026, 12, 8), LogicalDay.of(at("2026-12-08T00:01"), saoPaulo))
        assertEquals(LocalDate.of(2026, 12, 7), LogicalDay.of(at("2026-12-07T23:59"), saoPaulo))
    }

    @Test
    fun `o proximo dia comeca na hora de virada`() {
        assertEquals(at("2026-12-09T00:00"), LogicalDay.nextStart(at("2026-12-08T15:00"), saoPaulo))
        assertEquals(at("2026-12-08T04:00"), LogicalDay.nextStart(at("2026-12-08T01:00"), saoPaulo, LocalTime.of(4, 0)))
    }

    @Test
    fun `durante o dia e o proprio dia`() {
        assertEquals(LocalDate.of(2026, 12, 8), LogicalDay.of(at("2026-12-08T23:59"), saoPaulo))
    }

    @Test
    fun `inicio a meia-noite equivale ao calendario`() {
        val result = LogicalDay.of(at("2026-12-08T00:10"), saoPaulo, LocalTime.MIDNIGHT)
        assertEquals(LocalDate.of(2026, 12, 8), result)
    }

    @Test
    fun `o mesmo instante pertence a dias diferentes em fusos diferentes`() {
        val instant = at("2026-12-08T10:00")
        assertEquals(LocalDate.of(2026, 12, 8), LogicalDay.of(instant, saoPaulo, LocalTime.of(4, 0)))
        assertEquals(LocalDate.of(2026, 12, 7), LogicalDay.of(instant, ZoneId.of("Pacific/Honolulu"), LocalTime.of(4, 0)))
    }
}
