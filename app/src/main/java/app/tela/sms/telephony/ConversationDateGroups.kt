package app.tela.sms.telephony

import app.tela.sms.data.Message
import java.time.Instant
import java.time.ZoneId

/** One calendar-day group of messages for sticky date separators in a conversation. */
data class MessageDateGroup(
    val dayKey: Long,
    val label: String,
    val messages: List<Message>,
)

/**
 * Groups a conversation's messages by calendar day in the order they appear, with
 * Today / Yesterday / date labels. Pure so it can be unit-tested without Android.
 */
object ConversationDateGroups {

    fun group(
        messages: List<Message>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MessageDateGroup> {
        if (messages.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<Long, MutableList<Message>>()
        messages.forEach { message ->
            val dayKey = if (message.timestamp <= 0L) {
                0L
            } else {
                Instant.ofEpochMilli(message.timestamp).atZone(zone).toLocalDate().toEpochDay()
            }
            buckets.getOrPut(dayKey) { mutableListOf() }.add(message)
        }
        return buckets.map { (dayKey, dayMessages) ->
            val first = dayMessages.first().timestamp
            val label = if (first <= 0L) "MESSAGES" else TelephonyFormatting.formatDateHeader(first, now, zone)
            MessageDateGroup(dayKey = dayKey, label = label, messages = dayMessages)
        }
    }
}
