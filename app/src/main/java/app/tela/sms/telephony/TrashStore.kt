package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.data.TelaCategory
import app.tela.sms.security.SecureStore
import org.json.JSONArray
import org.json.JSONObject

/** One message moved to Tela's local Trash. */
data class TrashEntry(
    val messageId: String,
    val conversationId: String,
    val threadId: Long?,
    val address: String,
    val contactName: String,
    val body: String,
    val timeLabel: String,
    val timestamp: Long,
    val isOutgoing: Boolean,
    val isMms: Boolean,
    val category: TelaCategory,
    val attachmentCount: Int,
    val trashedAtMs: Long,
)

/**
 * Tela's local Trash: an encrypted, on-device list of message ids hidden from the
 * inbox. The real SMS/MMS rows stay in Android's Telephony provider until the user
 * empties Trash or deletes one item forever, at which point the provider row, MMS
 * parts, addresses and stars are removed. Nothing is uploaded.
 */
object TrashStore {

    private const val KEY_TRASH = "trash_messages_v1"

    fun all(context: Context): List<TrashEntry> = decode(
        runCatching { SecureStore.getString(context, KEY_TRASH) }.getOrNull(),
    )

    @Synchronized
    fun add(context: Context, entries: List<TrashEntry>): List<TrashEntry> {
        val merged = (all(context) + entries)
            .distinctBy { it.messageId }
            .sortedByDescending { it.trashedAtMs }
        save(context, merged)
        return merged
    }

    @Synchronized
    fun remove(context: Context, messageIds: Collection<String>): List<TrashEntry> {
        val ids = messageIds.toSet()
        val remaining = all(context).filter { it.messageId !in ids }
        save(context, remaining)
        return remaining
    }

    @Synchronized
    fun clear(context: Context) {
        runCatching { SecureStore.remove(context, KEY_TRASH) }
    }

    fun encode(entries: List<TrashEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("messageId", entry.messageId)
                    put("conversationId", entry.conversationId)
                    put("threadId", entry.threadId ?: -1L)
                    put("address", entry.address)
                    put("contactName", entry.contactName)
                    put("body", entry.body)
                    put("timeLabel", entry.timeLabel)
                    put("timestamp", entry.timestamp)
                    put("isOutgoing", entry.isOutgoing)
                    put("isMms", entry.isMms)
                    put("category", entry.category.name)
                    put("attachmentCount", entry.attachmentCount)
                    put("trashedAtMs", entry.trashedAtMs)
                },
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<TrashEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("messageId")
                    if (id.isBlank()) continue
                    val thread = item.optLong("threadId", -1L).takeIf { it > 0L }
                    val categoryName = item.optString("category")
                    add(
                        TrashEntry(
                            messageId = id,
                            conversationId = item.optString("conversationId"),
                            threadId = thread,
                            address = item.optString("address"),
                            contactName = item.optString("contactName"),
                            body = item.optString("body"),
                            timeLabel = item.optString("timeLabel"),
                            timestamp = item.optLong("timestamp", 0L),
                            isOutgoing = item.optBoolean("isOutgoing", false),
                            isMms = item.optBoolean("isMms", false),
                            category = TelaCategory.entries.firstOrNull { it.name == categoryName }
                                ?: TelaCategory.PERSONAL,
                            attachmentCount = item.optInt("attachmentCount", 0),
                            trashedAtMs = item.optLong("trashedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun save(context: Context, entries: List<TrashEntry>) {
        if (entries.isEmpty()) {
            SecureStore.remove(context, KEY_TRASH)
        } else {
            SecureStore.putString(context, KEY_TRASH, encode(entries))
        }
    }
}
