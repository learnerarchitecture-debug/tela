package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore

/**
 * Local sender overrides for real SMS: blocked senders are dropped on arrival and
 * removed from the inbox; trusted senders are never flagged as spam or fraud by
 * Shield, while OTP and transaction categories still apply.
 *
 * Both lists are encrypted at rest with Android Keystore AES-256-GCM via
 * [SecureStore]. Existing plaintext overrides from 0.1/0.2 are migrated once and
 * the legacy preference file is cleared. Decrypted lists are cached in memory for
 * the current process to avoid a Keystore call for every inbox row.
 */
object SenderOverrides {

    private const val LEGACY_PREFS = "tela_sender_overrides"
    private const val LEGACY_KEY_BLOCKED = "blocked_senders"
    private const val LEGACY_KEY_TRUSTED = "trusted_senders"
    private const val KEY_BLOCKED = "sender_blocked_v1"
    private const val KEY_TRUSTED = "sender_trusted_v1"
    private const val KEY_MIGRATED = "sender_overrides_migrated_v1"

    private data class Lists(val blocked: Set<String>, val trusted: Set<String>)

    @Volatile
    private var cached: Lists? = null

    /**
     * Canonical key for matching a phone number or alphanumeric sender header
     * across formatting differences such as +91, spaces or dashes.
     */
    fun normalizeKey(address: String): String {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter { it.isDigit() }
        val hasLetters = trimmed.any { it.isLetter() }
        return when {
            !hasLetters && digits.length >= 10 -> digits.takeLast(10)
            !hasLetters && digits.isNotEmpty() -> digits
            else -> trimmed.uppercase()
        }
    }

    @Synchronized
    private fun ensureLoaded(context: Context): Lists {
        cached?.let { return it }
        val app = context.applicationContext ?: context
        runCatching { migrateLegacy(app) }
        val blocked = runCatching { SecureStore.getStringSet(app, KEY_BLOCKED) }
            .getOrDefault(emptySet())
        val trusted = runCatching { SecureStore.getStringSet(app, KEY_TRUSTED) }
            .getOrDefault(emptySet()) - blocked
        return Lists(blocked, trusted).also { cached = it }
    }

    @Synchronized
    private fun migrateLegacy(context: Context) {
        if (runCatching { SecureStore.getBoolean(context, KEY_MIGRATED, false) }.getOrDefault(false)) return
        val legacy = runCatching {
            context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        }.getOrNull() ?: return
        val oldBlocked = runCatching {
            legacy.getStringSet(LEGACY_KEY_BLOCKED, emptySet()).orEmpty()
        }.getOrDefault(emptySet())
        val oldTrusted = runCatching {
            legacy.getStringSet(LEGACY_KEY_TRUSTED, emptySet()).orEmpty()
        }.getOrDefault(emptySet())
        if (oldBlocked.isNotEmpty() || oldTrusted.isNotEmpty()) {
            val blocked = SecureStore.getStringSet(context, KEY_BLOCKED) + oldBlocked
            val trusted = (SecureStore.getStringSet(context, KEY_TRUSTED) + oldTrusted) - blocked
            SecureStore.putStringSet(context, KEY_BLOCKED, blocked)
            SecureStore.putStringSet(context, KEY_TRUSTED, trusted)
            runCatching { legacy.edit().clear().apply() }
        }
        SecureStore.putBoolean(context, KEY_MIGRATED, true)
    }

    fun isBlocked(context: Context, address: String): Boolean {
        val key = normalizeKey(address)
        if (key.isEmpty()) return false
        return key in ensureLoaded(context).blocked
    }

    fun isTrusted(context: Context, address: String): Boolean {
        val key = normalizeKey(address)
        if (key.isEmpty()) return false
        return key in ensureLoaded(context).trusted
    }

    @Synchronized
    fun block(context: Context, address: String) {
        val key = normalizeKey(address)
        if (key.isEmpty()) return
        val app = context.applicationContext
        val current = ensureLoaded(app)
        save(app, Lists(current.blocked + key, current.trusted - key))
    }

    @Synchronized
    fun trust(context: Context, address: String) {
        val key = normalizeKey(address)
        if (key.isEmpty()) return
        val app = context.applicationContext
        val current = ensureLoaded(app)
        save(app, Lists(current.blocked - key, current.trusted + key))
    }

    @Synchronized
    fun unblock(context: Context, address: String) {
        val key = normalizeKey(address)
        if (key.isEmpty()) return
        val app = context.applicationContext
        val current = ensureLoaded(app)
        save(app, Lists(current.blocked - key, current.trusted))
    }

    @Synchronized
    fun removeTrust(context: Context, address: String) {
        val key = normalizeKey(address)
        if (key.isEmpty()) return
        val app = context.applicationContext
        val current = ensureLoaded(app)
        save(app, Lists(current.blocked, current.trusted - key))
    }

    fun blockedKeys(context: Context): Set<String> = ensureLoaded(context).blocked

    fun trustedKeys(context: Context): Set<String> = ensureLoaded(context).trusted

    fun blockedCount(context: Context): Int = blockedKeys(context).size

    fun trustedCount(context: Context): Int = trustedKeys(context).size

    @Synchronized
    fun clear(context: Context) {
        val app = context.applicationContext
        SecureStore.remove(app, KEY_BLOCKED)
        SecureStore.remove(app, KEY_TRUSTED)
        SecureStore.putBoolean(app, KEY_MIGRATED, true)
        cached = Lists(emptySet(), emptySet())
        runCatching {
            app.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }

    private fun save(context: Context, lists: Lists) {
        SecureStore.putStringSet(context, KEY_BLOCKED, lists.blocked)
        SecureStore.putStringSet(context, KEY_TRUSTED, lists.trusted)
        cached = lists
    }
}
