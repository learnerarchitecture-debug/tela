package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A user-editable quick-reply phrase offered in the conversation menu. */
data class QuickReply(
    val id: String,
    val text: String,
)

/** Pure JSON encoding for quick replies. */
object QuickReplyJson {
    fun encode(replies: List<QuickReply>): String {
        val array = JSONArray()
        replies.forEach { reply ->
            array.put(
                JSONObject()
                    .put("id", reply.id)
                    .put("text", reply.text),
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<QuickReply> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val text = obj.optString("text").trim()
                    if (id.isEmpty() || text.isEmpty()) continue
                    add(QuickReply(id = id, text = text.take(QuickReplyStore.MAX_TEXT_LENGTH)))
                }
            }
        }.getOrDefault(emptyList())
    }
}

/** Encrypted store for custom quick replies (max [QuickReplyStore.MAX_REPLIES]). */
object QuickReplyStore {
    private const val KEY = "quick_replies_v1"
    const val MAX_REPLIES = 20
    const val MAX_TEXT_LENGTH = 240

    fun all(context: Context): List<QuickReply> =
        QuickReplyJson.decode(SecureStore.getString(context, KEY))

    /** Returns the updated list. Blank or over-long text is trimmed; the cap is enforced. */
    @Synchronized
    fun add(context: Context, text: String): List<QuickReply> {
        val trimmed = text.trim().take(MAX_TEXT_LENGTH)
        if (trimmed.isEmpty()) return all(context)
        val current = all(context).toMutableList()
        // Replacing an identical phrase keeps the list tidy instead of duplicating it.
        current.removeAll { it.text.equals(trimmed, ignoreCase = true) }
        current.add(QuickReply(id = UUID.randomUUID().toString(), text = trimmed))
        val updated = if (current.size > MAX_REPLIES) {
            current.takeLast(MAX_REPLIES)
        } else {
            current
        }
        SecureStore.putString(context, KEY, QuickReplyJson.encode(updated))
        return updated
    }

    @Synchronized
    fun remove(context: Context, id: String) {
        val current = all(context).filterNot { it.id == id }
        SecureStore.putString(context, KEY, QuickReplyJson.encode(current))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}