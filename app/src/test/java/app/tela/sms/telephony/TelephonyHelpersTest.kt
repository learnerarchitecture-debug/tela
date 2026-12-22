package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TelephonyHelpersTest {

    private val utc = ZoneId.of("UTC")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, utc).toInstant().toEpochMilli()

    @Test
    fun senderKeyNormalizesIndianNumbersAndHeaders() {
        assertEquals("9876543210", SenderOverrides.normalizeKey("+91 98765 43210"))
        assertEquals("9876543210", SenderOverrides.normalizeKey("098765-43210"))
        assertEquals("9876543210", SenderOverrides.normalizeKey("9876543210"))
        assertEquals("VM-HDFCBK", SenderOverrides.normalizeKey(" vm-hdfcbk "))
        assertEquals("", SenderOverrides.normalizeKey("   "))
    }

    @Test
    fun messageTimeFormatsTodayAndYesterday() {
        val now = epoch(2026, 12, 19, 12, 0)
        val today = epoch(2026, 12, 19, 9, 5)
        val yesterday = epoch(2026, 12, 18, 21, 40)
        val older = epoch(2026, 12, 10, 8, 15)
        val lastYear = epoch(2025, 1, 3, 18, 30)

        assertEquals("9:05 AM", TelephonyFormatting.formatMessageTime(today, now, utc))
        assertEquals("Yesterday, 9:40 PM", TelephonyFormatting.formatMessageTime(yesterday, now, utc))
        assertEquals("10 Dec, 8:15 AM", TelephonyFormatting.formatMessageTime(older, now, utc))
        assertEquals("3 Jan 25, 6:30 PM", TelephonyFormatting.formatMessageTime(lastYear, now, utc))
    }

    @Test
    fun threadTimeUsesWeekdayDayOrShortDate() {
        val now = epoch(2026, 12, 19, 12, 0)
        val today = epoch(2026, 12, 19, 7, 30)
        val yesterday = epoch(2026, 12, 18, 7, 30)
        val earlierThisWeek = epoch(2026, 12, 15, 7, 30)
        val earlierThisYear = epoch(2026, 2, 4, 7, 30)
        val lastYear = epoch(2025, 11, 4, 7, 30)

        assertEquals("7:30 AM", TelephonyFormatting.formatThreadTime(today, now, utc))
        assertEquals("Yesterday", TelephonyFormatting.formatThreadTime(yesterday, now, utc))
        assertEquals("Tue", TelephonyFormatting.formatThreadTime(earlierThisWeek, now, utc))
        assertEquals("4 Feb", TelephonyFormatting.formatThreadTime(earlierThisYear, now, utc))
        assertEquals("4 Nov 25", TelephonyFormatting.formatThreadTime(lastYear, now, utc))
    }

    @Test
    fun dateHeaderLabelsTodayYesterdayAndDate() {
        val now = epoch(2026, 12, 19, 12, 0)
        assertEquals("TODAY", TelephonyFormatting.formatDateHeader(epoch(2026, 12, 19, 0, 5), now, utc))
        assertEquals("YESTERDAY", TelephonyFormatting.formatDateHeader(epoch(2026, 12, 18, 23, 55), now, utc))
        assertEquals("4 FEB 2026", TelephonyFormatting.formatDateHeader(epoch(2026, 2, 4, 8, 0), now, utc))
    }

    @Test
    fun multipartDeliveryStateMovesThroughSentAndDelivered() {
        val rowId = 9_000_001L
        SmsDeliveryTracker.register(rowId, 2)
        assertEquals(DeliveryState.SENDING, SmsDeliveryTracker.stateFor(rowId))

        assertEquals(DeliveryState.SENDING, SmsDeliveryTracker.markSentPart(rowId, 0, true))
        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.markSentPart(rowId, 1, true))
        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true))
        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.markDeliveredPart(rowId, 1, true))
        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.stateFor(rowId))
    }

    @Test
    fun partialSendFailureAndExplicitFailureAreReported() {
        val rowId = 9_000_002L
        SmsDeliveryTracker.register(rowId, 2)
        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.markSentPart(rowId, 0, false))
        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.markSentPart(rowId, 1, true))
        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.stateFor(rowId))

        val second = 9_000_003L
        SmsDeliveryTracker.register(second, 1)
        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.markFailed(second))
        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.stateFor(second))
    }

    @Test
    fun unknownReceiptsCreateSinglePartRecords() {
        val rowId = 9_000_004L
        assertNull(SmsDeliveryTracker.stateFor(rowId))
        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.markSentPart(rowId, 0, true))
        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.stateFor(rowId))
        SmsDeliveryTracker.clearRow(rowId)

        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.markSentPart(rowId, 0, false))
        assertEquals(DeliveryState.FAILED, SmsDeliveryTracker.stateFor(rowId))
        SmsDeliveryTracker.clearRow(rowId)

        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true))
        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.stateFor(rowId))
        SmsDeliveryTracker.clearRow(rowId)

        assertEquals(DeliveryState.NOT_DELIVERED, SmsDeliveryTracker.markDeliveredPart(rowId, 0, false))
        assertEquals(DeliveryState.NOT_DELIVERED, SmsDeliveryTracker.stateFor(rowId))
        SmsDeliveryTracker.clearRow(rowId)
    }
}
