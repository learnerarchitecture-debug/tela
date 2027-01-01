package app.tela.sms.telephony.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduledRecurrenceTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun plusDays(from: Long, days: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = from
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

    private fun plusWeeks(from: Long, weeks: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = from
            add(Calendar.WEEK_OF_YEAR, weeks)
        }.timeInMillis

    @Test
    fun `non-repeating messages never advance`() {
        val message = ScheduledMessage(
            id = "s",
            address = "1",
            body = "b",
            sendAtEpochMs = at(2026, 6, 10, 9, 0),
        )
        assertNull(ScheduledRecurrence.nextSendAfter(message, System.currentTimeMillis()))
    }

    @Test
    fun `daily repeats land on the next day at the same time`() {
        val sendAt = at(2026, 6, 10, 9, 0)
        val message = ScheduledMessage(
            id = "s",
            address = "1",
            body = "b",
            sendAtEpochMs = sendAt,
            repeat = ScheduledRepeat.DAILY,
        )
        val next = ScheduledRecurrence.nextSendAfter(message, sendAt + 60_000L)
        assertEquals(plusDays(sendAt, 1), next)
    }

    @Test
    fun `weekly repeats land seven days later on the same weekday`() {
        val sendAt = at(2026, 6, 10, 9, 0)
        val message = ScheduledMessage(
            id = "s",
            address = "1",
            body = "b",
            sendAtEpochMs = sendAt,
            repeat = ScheduledRepeat.WEEKLY,
        )
        val next = ScheduledRecurrence.nextSendAfter(message, sendAt + 60_000L)
        assertEquals(plusWeeks(sendAt, 1), next)
        assertEquals(
            Calendar.getInstance().apply { timeInMillis = next!! }.get(Calendar.DAY_OF_WEEK),
            Calendar.getInstance().apply { timeInMillis = sendAt }.get(Calendar.DAY_OF_WEEK),
        )
    }

    @Test
    fun `missed occurrences advance to the first future send only`() {
        val now = System.currentTimeMillis()
        val sendAt = now - 8L * 24 * 60 * 60 * 1000
        val daily = ScheduledMessage(
            id = "d",
            address = "1",
            body = "b",
            sendAtEpochMs = sendAt,
            repeat = ScheduledRepeat.DAILY,
        )
        val nextDaily = ScheduledRecurrence.nextSendAfter(daily, now)
        assertTrue("next daily send must be in the future", nextDaily != null && nextDaily > now)
        assertTrue(
            "next daily send must be within two days",
            nextDaily!! <= now + 2L * 24 * 60 * 60 * 1000,
        )

        val weekly = daily.copy(repeat = ScheduledRepeat.WEEKLY)
        val nextWeekly = ScheduledRecurrence.nextSendAfter(weekly, now)
        assertTrue("next weekly send must be in the future", nextWeekly != null && nextWeekly > now)
        assertTrue(
            "next weekly send must be within a week",
            nextWeekly!! <= now + 7L * 24 * 60 * 60 * 1000,
        )
    }

    @Test
    fun `invalid send times never advance`() {
        val message = ScheduledMessage(
            id = "s",
            address = "1",
            body = "b",
            sendAtEpochMs = 0L,
            repeat = ScheduledRepeat.DAILY,
        )
        assertNull(ScheduledRecurrence.nextSendAfter(message, System.currentTimeMillis()))
    }

    @Test
    fun `a send exactly at the anchor advances past it`() {
        val sendAt = at(2026, 6, 10, 9, 0)
        val message = ScheduledMessage(
            id = "s",
            address = "1",
            body = "b",
            sendAtEpochMs = sendAt,
            repeat = ScheduledRepeat.DAILY,
        )
        // from == sendAt: the occurrence at the anchor already happened, so the
        // next one is the following day.
        assertEquals(plusDays(sendAt, 1), ScheduledRecurrence.nextSendAfter(message, sendAt))
    }
}