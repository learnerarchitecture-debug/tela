package app.tela.sms.telephony.automation

import android.content.Context
import app.tela.sms.data.TelaCategory
import app.tela.sms.security.SecureStore
import org.json.JSONArray

/**
 * Per-category Do-Not-Disturb: silence notifications for whole categories (for example
 * Promotions) while keeping OTP/Personal loud. Trusted senders still alert. Encrypted.
 */
object CategoryDndStore {
    private const val KEY = "flow_category_dnd_v1"

    fun mutedCategories(context: Context): Set<TelaCategory> {
        val raw = SecureStore.getString(context, KEY) ?: return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    val name = array.optString(i)
                    TelaCategory.entries.firstOrNull { it.name == name }?.let(::add)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun isMuted(context: Context, category: TelaCategory): Boolean = category in mutedCategories(context)

    @Synchronized
    fun setMuted(context: Context, category: TelaCategory, muted: Boolean) {
        val current = mutedCategories(context).toMutableSet()
        if (muted) current.add(category) else current.remove(category)
        val array = JSONArray()
        current.sortedBy { it.name }.forEach { array.put(it.name) }
        SecureStore.putString(context, KEY, array.toString())
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}
