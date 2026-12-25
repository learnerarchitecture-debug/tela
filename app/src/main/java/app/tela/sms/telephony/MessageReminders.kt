package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONArray
import org.json.JSONObject

/** A user-created reminder tied to a message/thread. Local only — no cloud. */
data class MessageReminder(
    val id: String,
    val threadId: Long,
    val label: String,
    val remindAtEpochMs: Long,
    val snoozedUntilEpochMs: Long? = null,
    val notifiedAtEpochMs: Long? = null,
) {
    val isSnoozed: Boolean get() = snoozedUntilEpochMs != null && snoozedUntilEpochMs > System.currentTimeMillis()
    val isNotified: Boolean get() = notifiedAtEpochMs != null
    val isPending: Boolean get() = notifiedAtEpochMs == null
    val isDue: Boolean get() = notifiedAtEpochMs == null && remindAtEpochMs <= System.currentTimeMillis()
}

/** Pure JSON encoding for message reminders. */
object MessageReminderJson {
    fun encode(reminders: List<MessageReminder>): String {
        val array = JSONArray()
        reminders.forEach { reminder ->
            array.put(
                JSONObject()
                    .put("id", reminder.id)
                    .put("threadId", reminder.threadId)
                    .put("label", reminder.label)
                    .put("remindAt", reminder.remindAtEpochMs)
                    .put("snoozedUntil", reminder.snoozedUntilEpochMs ?: JSONObject.NULL)
                    .put("notifiedAt", reminder.notifiedAtEpochMs ?: JSONObject.NULL),
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<MessageReminder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    val snoozed = if (obj.isNull("snoozedUntil")) null else obj.optLong("snoozedUntil", 0L).takeIf { it > 0L }
                    val notified = if (obj.isNull("notifiedAt")) null else obj.optLong("notifiedAt", 0L).takeIf { it > 0L }
                    add(
                        MessageReminder(
                            id = id,
                            threadId = obj.optLong("threadId", 0L),
                            label = obj.optString("label").ifBlank { "Message reminder" },
                            remindAtEpochMs = obj.optLong("remindAt", 0L),
                            snoozedUntilEpochMs = snoozed,
                            notifiedAtEpochMs = notified,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/** Encrypted store for message reminders. */
object MessageReminderStore {
    private const val KEY = "message_reminders_v1"
    const val MAX_REMINDERS = 100

    fun all(context: Context): List<MessageReminder> =
        MessageReminderJson.decode(SecureStore.getString(context, KEY))

    fun forThread(context: Context, threadId: Long): List<MessageReminder> =
        all(context).filter { it.threadId == threadId }

    @Synchronized
    fun add(context: Context, reminder: MessageReminder): List<MessageReminder> {
        if (reminder.id.isBlank() || reminder.remindAtEpochMs <= 0L) return all(context)
        val current = all(context).toMutableList()
        current.removeAll { it.id == reminder.id }
        current.add(reminder)
        var updated: List<MessageReminder> = current
        if (updated.size > MAX_REMINDERS) {
            updated = updated.sortedBy { it.remindAtEpochMs }.take(MAX_REMINDERS)
        }
        SecureStore.putString(context, KEY, MessageReminderJson.encode(updated))
        return updated
    }

    @Synchronized
    fun remove(context: Context, id: String) {
        val current = all(context).filterNot { it.id == id }
        SecureStore.putString(context, KEY, MessageReminderJson.encode(current))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}
