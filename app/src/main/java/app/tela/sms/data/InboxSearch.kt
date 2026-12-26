package app.tela.sms.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Inbox search refinement chips. Pure, on-device filters over the loaded inbox. */
enum class InboxSearchFlag(val label: String) {
    HAS_LINK("Has link"),
    HAS_OTP("Has OTP"),
    HAS_MONEY("Has money"),
}

/** Date-range options for the inbox search. [days] null means no range limit. */
enum class InboxDateRange(val label: String, val days: Int?) {
    ANY_TIME("Any time", null),
    TODAY("Today", 0),
    LAST_7_DAYS("Last 7 days", 7),
    LAST_30_DAYS("Last 30 days", 30),
}

/**
 * Filters the already-loaded inbox by text, message-content flags and date range.
 * Everything runs on the phone over [Conversation] data Tela already reads from
 * Android's Telephony provider; nothing is uploaded and no new permissions are used.
 */
object InboxSearch {

    private val linkRegex = Regex("""(?:https?://|www\.)[^\s]+""", RegexOption.IGNORE_CASE)
    private val moneyRegex = Regex("""(?:₹|rs\.?|inr)\s?\d""", RegexOption.IGNORE_CASE)

    fun hasLink(conversation: Conversation): Boolean =
        conversation.messages.any { message -> linkRegex.containsMatchIn(message.body) }

    fun hasOtp(conversation: Conversation): Boolean =
        conversation.messages.any { message -> OtpExtractor.codeFrom(message.body) != null }

    fun hasMoney(conversation: Conversation): Boolean =
        conversation.messages.any { message -> moneyRegex.containsMatchIn(message.body) }

    fun matchesFlag(conversation: Conversation, flag: InboxSearchFlag): Boolean = when (flag) {
        InboxSearchFlag.HAS_LINK -> hasLink(conversation)
        InboxSearchFlag.HAS_OTP -> hasOtp(conversation)
        InboxSearchFlag.HAS_MONEY -> hasMoney(conversation)
    }

    fun matchesQuery(conversation: Conversation, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return conversation.name.contains(trimmed, ignoreCase = true) ||
            conversation.address.contains(trimmed, ignoreCase = true) ||
            conversation.messages.any { it.body.contains(trimmed, ignoreCase = true) }
    }

    /**
     * True when at least one message falls inside the range. [InboxDateRange.TODAY]
     * means "since local midnight"; the others are rolling windows.
     */
    fun inDateRange(
        conversation: Conversation,
        range: InboxDateRange,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val days = range.days ?: return true
        val cutoff = if (days == 0) {
            Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
                .atStartOfDay(zone).toInstant().toEpochMilli()
        } else {
            nowMs - ChronoUnit.DAYS.getDuration().toMillis() * days
        }
        return conversation.messages.any { it.timestamp >= cutoff }
    }

    fun filter(
        conversations: List<Conversation>,
        query: String = "",
        flags: Set<InboxSearchFlag> = emptySet(),
        dateRange: InboxDateRange = InboxDateRange.ANY_TIME,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Conversation> = conversations.filter { conversation ->
        matchesQuery(conversation, query) &&
            flags.all { flag -> matchesFlag(conversation, flag) } &&
            inDateRange(conversation, dateRange, nowMs, zone)
    }
}