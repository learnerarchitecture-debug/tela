package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.data.Conversation
import app.tela.sms.data.TelaCategory
import app.tela.sms.security.SecureStore
import org.json.JSONObject

/**
 * User-chosen category tags for conversations, stored encrypted in [SecureStore].
 * A tag overrides Shield's automatic label for that sender in the inbox, filters
 * and Shield screens. Clearing the tag returns the conversation to automatic
 * classification. Nothing leaves the phone.
 */
object CategoryTagStore {

    private const val KEY_TAGS = "category_tags_v1"

    fun all(context: Context): Map<String, TelaCategory> {
        val raw = runCatching { SecureStore.getString(context, KEY_TAGS) }.getOrNull() ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val name = json.optString(key).orEmpty()
                    TelaCategory.entries.firstOrNull { it.name == name }?.let { put(key, it) }
                }
            }
        }.getOrDefault(emptyMap())
    }

    /** Returns the updated tag map after tagging every address; a null tag clears it. */
    @Synchronized
    fun setTags(
        context: Context,
        addresses: Collection<String>,
        category: TelaCategory?,
    ): Map<String, TelaCategory> {
        val updated = all(context).toMutableMap()
        addresses.forEach { address ->
            val key = SenderOverrides.normalizeKey(address)
            if (key.isEmpty()) return@forEach
            if (category == null) updated.remove(key) else updated[key] = category
        }
        val json = JSONObject()
        updated.forEach { (key, value) -> json.put(key, value.name) }
        SecureStore.putString(context, KEY_TAGS, json.toString())
        return updated
    }

    fun tagFor(tags: Map<String, TelaCategory>, address: String): TelaCategory? =
        tags[SenderOverrides.normalizeKey(address)]

    fun applyTag(conversation: Conversation, tags: Map<String, TelaCategory>): Conversation {
        val tag = tagFor(tags, conversation.address) ?: return conversation
        if (conversation.category == tag) return conversation
        return conversation.copy(category = tag, categoryReason = "Tagged by you.")
    }
}
