package app.tela.sms.telephony

import android.content.Context

/**
 * Local sender overrides for real SMS: blocked senders are dropped on arrival and
 * removed from the inbox; trusted senders are never flagged as spam or fraud by
 * Shield, while OTP and transaction categories still apply.
 * Stored only in app-private SharedPreferences on this phone.
 */
object SenderOverrides {

    private const val PREFS = "tela_sender_overrides"
    private const val KEY_BLOCKED = "blocked_senders"
    private const val KEY_TRUSTED = "trusted_senders"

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

    fun isBlocked(context: Context, address: String): Boolean =
        normalizeKey(address).let { key -> key.isNotEmpty() && prefs(context).getStringSet(KEY_BLOCKED, emptySet()).orEmpty().contains(key) }

    fun isTrusted(context: Context, address: String): Boolean =
        normalizeKey(address).let { key -> key.isNotEmpty() && prefs(context).getStringSet(KEY_TRUSTED, emptySet()).orEmpty().contains(key) }

    fun block(context: Context, address: String) {
        val key = normalizeKey(address)
        if (key.isEmpty()) return
        val current = prefs(context).getStringSet(KEY_BLOCKED, emptySet()).orEmpty().toMutableSet()
        current.add(key)
        prefs(context).edit().putStringSet(KEY_BLOCKED, current).apply()
    }

    fun trust(context: Context, address: String) {
        val key = normalizeKey(address)
        if (key.isEmpty()) return
        val trusted = prefs(context).getStringSet(KEY_TRUSTED, emptySet()).orEmpty().toMutableSet()
        trusted.add(key)
        val blocked = prefs(context).getStringSet(KEY_BLOCKED, emptySet()).orEmpty().toMutableSet()
        blocked.remove(key)
        prefs(context).edit()
            .putStringSet(KEY_TRUSTED, trusted)
            .putStringSet(KEY_BLOCKED, blocked)
            .apply()
    }

    fun blockedCount(context: Context): Int =
        prefs(context).getStringSet(KEY_BLOCKED, emptySet()).orEmpty().size

    fun trustedCount(context: Context): Int =
        prefs(context).getStringSet(KEY_TRUSTED, emptySet()).orEmpty().size

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
