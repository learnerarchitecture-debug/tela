package app.tela.sms.telephony

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LedgerSummaryAutomationTest {

    private val utc = ZoneId.of("UTC")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, utc).toInstant().toEpochMilli()

    @Test
    fun `month key formats as year-month`() {
        assertEquals("2026-12", LedgerSummaryAutomation.monthKey(at(2026, 12, 25), utc))
        assertEquals("2027-01", LedgerSummaryAutomation.monthKey(at(2027, 1, 1), utc))
    }

    @Test
    fun `previous month wraps across the year boundary`() {
        assertEquals("2026-11", LedgerSummaryAutomation.previousMonthKey("2026-12"))
        assertEquals("2026-12", LedgerSummaryAutomation.previousMonthKey("2027-01"))
        assertEquals("2025-12", LedgerSummaryAutomation.previousMonthKey("2026-01"))
    }

    @Test
    fun `month label is human readable`() {
        assertEquals("December 2026", LedgerSummaryAutomation.monthLabel("2026-12"))
        assertEquals("January 2027", LedgerSummaryAutomation.monthLabel("2027-01"))
    }

    @Test
    fun `next month start is the first instant of the following month`() {
        val next = LedgerSummaryAutomation.nextMonthStartEpochMs("2026-12", utc)
        assertEquals(at(2027, 1, 1, 0), next)
        val nextYear = LedgerSummaryAutomation.nextMonthStartEpochMs("2026-12", utc)
        assertEquals(next, nextYear)
    }
}