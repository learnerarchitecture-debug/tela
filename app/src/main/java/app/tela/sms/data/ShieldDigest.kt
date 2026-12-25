package app.tela.sms.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

/** Count-only summary of the last [days] on this phone. No bodies, no sender names. */
data class ShieldDigestStats(
    val scanned: Int,
    val flaggedThreads: Int,
    val fraudThreads: Int,
    val spamThreads: Int,
    val otpCodes: Int,
    val transactions: Int,
    val days: Int = ShieldDigest.WINDOW_DAYS,
) {
    val hasActivity: Boolean get() = scanned > 0 || flaggedThreads > 0
}

/**
 * On-device Shield weekly digest. It only counts messages already loaded from
 * Android's Telephony store; it never reads network data and never includes a
 * message body or sender name in the summary.
 */
object ShieldDigest {
    const val WINDOW_DAYS = 7
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /** ISO week key such as "2026-W52" used to avoid posting twice in a week. */
    fun weekKey(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val fields = WeekFields.ISO
        val week = date.get(fields.weekOfWeekBasedYear())
        val year = date.get(fields.weekBasedYear())
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun stats(
        conversations: List<Conversation>,
        nowMs: Long = System.currentTimeMillis(),
        windowDays: Int = WINDOW_DAYS,
    ): ShieldDigestStats {
        val days = windowDays.coerceAtLeast(1)
        val cutoff = nowMs - days * DAY_MS
        val windowEnd = nowMs + 60_000L
        var scanned = 0
        var otp = 0
        var transactions = 0
        var fraud = 0
        var spam = 0
        conversations.forEach { conversation ->
            val incoming = conversation.messages.filter { message ->
                !message.isOutgoing && message.timestamp in cutoff..windowEnd
            }
            scanned += incoming.size
            otp += incoming.count { it.category == TelaCategory.OTP }
            transactions += incoming.count { it.category == TelaCategory.TRANSACTIONS }
            if (incoming.isNotEmpty()) {
                when (conversation.category) {
                    TelaCategory.FRAUD -> fraud++
                    TelaCategory.SPAM -> spam++
                    else -> Unit
                }
            }
        }
        return ShieldDigestStats(
            scanned = scanned,
            flaggedThreads = fraud + spam,
            fraudThreads = fraud,
            spamThreads = spam,
            otpCodes = otp,
            transactions = transactions,
            days = days,
        )
    }

    fun summaryText(stats: ShieldDigestStats): String {
        if (!stats.hasActivity) return "No messages scanned in the last ${stats.days} days."
        val parts = mutableListOf<String>()
        parts += "${stats.scanned} message${if (stats.scanned == 1) "" else "s"} scanned"
        if (stats.fraudThreads > 0) {
            parts += "${stats.fraudThreads} fraud thread${if (stats.fraudThreads == 1) "" else "s"}"
        }
        if (stats.spamThreads > 0) {
            parts += "${stats.spamThreads} spam thread${if (stats.spamThreads == 1) "" else "s"}"
        }
        if (stats.otpCodes > 0) {
            parts += "${stats.otpCodes} OTP${if (stats.otpCodes == 1) "" else "s"}"
        }
        if (stats.transactions > 0) {
            parts += "${stats.transactions} transaction alert${if (stats.transactions == 1) "" else "s"}"
        }
        return parts.joinToString(" · ") + " · 0 sent to cloud"
    }
}
