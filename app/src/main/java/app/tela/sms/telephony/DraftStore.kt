package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONObject

/**
 * Encrypted per-sender drafts so a half-written SMS survives process death,
 * rotation and app restarts. Draft text is stored only in [SecureStore].
 */
object DraftStore {

    private const val KEY_DRAFTS = "drafts_v1"
    private const val MAX_DRAFTS = 100

    @Synchronized
    fun save(context: Context, address: String, draft: String) {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return
        val current = loadMap(context)
        val updated = current.toMutableMap()
        if (draft.isBlank()) {
            updated.remove(key)
        } else {
            updated[key] = draft
            if (updated.size > MAX_DRAFTS) {
                val kept = updated.entries.toList().takeLast(MAX_DRAFTS).associate { it.key to it.value }
                updated.clear()
                updated.putAll(kept)
            }
        }
        SecureStore.putString(context, KEY_DRAFTS, encode(updated))
    }

    @Synchronized
    fun get(context: Context, address: String): String {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return ""
        return loadMap(context)[key].orEmpty()
    }

    @Synchronized
    fun remove(context: Context, address: String) {
        save(context, address, "")
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY_DRAFTS)
    }

    fun draftCount(context: Context): Int = loadMap(context).size

    private fun loadMap(context: Context): Map<String, String> =
        decode(SecureStore.getString(context, KEY_DRAFTS))

    internal fun encode(drafts: Map<String, String>): String {
        val root = JSONObject()
        drafts.forEach { (key, value) -> if (value.isNotBlank()) root.put(key, value) }
        return root.toString()
    }

    internal fun decode(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = root.optString(key)
                    if (key.isNotBlank() && value.isNotBlank()) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }
}
