package app.tela.sms.telephony

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Date and time labels used by the real SMS inbox and conversation bubbles. */
object TelephonyFormatting {

    private val timeOnly = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.US)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.US)
    private val dayMonthYearShort = DateTimeFormatter.ofPattern("d MMM yy", Locale.US)
    private val dayMonthTime = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.US)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

    fun formatThreadTime(
        timestamp: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (timestamp <= 0L) return ""
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val time = Instant.ofEpochMilli(timestamp).atZone(zone).format(timeOnly)
        return when {
            date == today -> time
            date == today.minusDays(1) -> "Yesterday"
            date.isAfter(today.minusDays(7)) -> date.format(weekday)
            date.year == today.year -> date.format(dayMonth)
            else -> date.format(dayMonthYearShort)
        }
    }

    fun formatMessageTime(
        timestamp: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (timestamp <= 0L) return ""
        val zoned = Instant.ofEpochMilli(timestamp).atZone(zone)
        val date = zoned.toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val time = zoned.format(timeOnly)
        return when {
            date == today -> time
            date == today.minusDays(1) -> "Yesterday, $time"
            date.year == today.year -> zoned.format(dayMonthTime)
            else -> zoned.format(dayMonthYearShort) + ", " + time
        }
    }

    fun formatDateHeader(
        timestamp: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (timestamp <= 0L) return "MESSAGES"
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when {
            date == today -> "TODAY"
            date == today.minusDays(1) -> "YESTERDAY"
            else -> date.format(dayMonthYear).uppercase(Locale.US)
        }
    }
}
