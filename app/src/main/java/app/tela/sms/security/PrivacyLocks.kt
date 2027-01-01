package app.tela.sms.security

import android.content.Context
import app.tela.sms.data.TelaCategory
import org.json.JSONArray

/**
 * Per-category lock: require auth before opening certain categories (for example OTP
 * or Transactions). Encrypted at rest. When a category is locked, opening a thread in
 * that category prompts for the PIN / device credential first.
 */
object PerCategoryLockStore {
    private const val KEY = "privacy_locked_categories_v1"

    fun lockedCategories(context: Context): Set<TelaCategory> {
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

    fun isLocked(context: Context, category: TelaCategory): Boolean = category in lockedCategories(context)

    @Synchronized
    fun setLocked(context: Context, category: TelaCategory, locked: Boolean) {
        val current = lockedCategories(context).toMutableSet()
        if (locked) current.add(category) else current.remove(category)
        val array = JSONArray()
        current.sortedBy { it.name }.forEach { array.put(it.name) }
        SecureStore.putString(context, KEY, array.toString())
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

/**
 * Ledger privacy lock: when enabled, opening the Ledger tab asks for the app-lock
 * PIN (or fingerprint/face) first. The unlock lasts for the app session only.
 * Encrypted at rest like the other privacy locks.
 */
object LedgerLockStore {
    private const val KEY = "privacy_ledger_lock_v1"

    fun isEnabled(context: Context): Boolean =
        SecureStore.getBoolean(context, KEY, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        SecureStore.putBoolean(context, KEY, enabled)
    }

    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

/**
 * Hidden / stealth threads: threads the user hides behind a secret gesture. Hidden
 * threads do not appear in the inbox or search until revealed. Encrypted at rest.
 */
object HiddenThreadStore {
    private const val KEY = "privacy_hidden_threads_v1"

    fun hiddenThreadIds(context: Context): Set<Long> {
        val raw = SecureStore.getString(context, KEY) ?: return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    array.optLong(i).takeIf { it > 0L }?.let(::add)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun isHidden(context: Context, threadId: Long): Boolean = threadId in hiddenThreadIds(context)

    @Synchronized
    fun toggle(context: Context, threadId: Long): Boolean {
        if (threadId <= 0L) return false
        val current = hiddenThreadIds(context).toMutableSet()
        val nowHidden = if (threadId in current) {
            current.remove(threadId)
            false
        } else {
            current.add(threadId)
            true
        }
        val array = JSONArray()
        current.sorted().forEach { array.put(it) }
        SecureStore.putString(context, KEY, array.toString())
        return nowHidden
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

/**
 * Encrypted clipboard vault: copied OTPs / PINs are stored locally (encrypted) with an
 * auto-wipe delay, and can be viewed only while the app is unlocked. Best-effort —
 * Android may restrict background clipboard access.
 */
object ClipboardVault {
    private const val KEY_VAULT = "privacy_clipboard_vault_v1"
    private const val KEY_ENABLED = "privacy_clipboard_enabled_v1"
    private const val KEY_SECONDS = "privacy_clipboard_seconds_v1"
    private const val MAX_ENTRIES = 20

    data class Entry(
        val id: String,
        val label: String,
        val value: String,
        val createdAtEpochMs: Long,
    )

    fun isEnabled(context: Context): Boolean = SecureStore.getBoolean(context, KEY_ENABLED, true)
    fun setEnabled(context: Context, enabled: Boolean) = SecureStore.putBoolean(context, KEY_ENABLED, enabled)

    fun autoWipeSeconds(context: Context): Int =
        SecureStore.getLong(context, KEY_SECONDS, 60L).toInt().coerceIn(15, 300)

    fun setAutoWipeSeconds(context: Context, seconds: Int) =
        SecureStore.putLong(context, KEY_SECONDS, seconds.coerceIn(15, 300).toLong())

    @Synchronized
    fun capture(context: Context, label: String, value: String) {
        if (!isEnabled(context) || value.isBlank()) return
        val current = all(context).toMutableList()
        current.add(0, Entry(id = java.util.UUID.randomUUID().toString(), label = label, value = value, createdAtEpochMs = System.currentTimeMillis()))
        val trimmed = if (current.size > MAX_ENTRIES) current.take(MAX_ENTRIES) else current
        SecureStore.putString(context, KEY_VAULT, encode(trimmed))
    }

    fun all(context: Context): List<Entry> = decode(SecureStore.getString(context, KEY_VAULT))

    @Synchronized
    fun remove(context: Context, id: String) {
        val current = all(context).filterNot { it.id == id }
        SecureStore.putString(context, KEY_VAULT, encode(current))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY_VAULT)
    }

    /** Removes entries older than the auto-wipe window. */
    @Synchronized
    fun pruneExpired(context: Context, nowEpochMs: Long = System.currentTimeMillis()) {
        val cutoff = nowEpochMs - autoWipeSeconds(context) * 1000L
        val current = all(context)
        val kept = current.filter { it.createdAtEpochMs >= cutoff }
        if (kept.size != current.size) {
            SecureStore.putString(context, KEY_VAULT, encode(kept))
        }
    }

    private fun encode(entries: List<Entry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                org.json.JSONObject()
                    .put("id", entry.id)
                    .put("label", entry.label)
                    .put("value", entry.value)
                    .put("createdAt", entry.createdAtEpochMs),
            )
        }
        return array.toString()
    }

    private fun decode(raw: String?): List<Entry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val value = obj.optString("value")
                    if (id.isEmpty() || value.isEmpty()) continue
                    add(Entry(id, obj.optString("label"), value, obj.optLong("createdAt", 0L)))
                }
            }
        }.getOrDefault(emptyList())
    }
}
