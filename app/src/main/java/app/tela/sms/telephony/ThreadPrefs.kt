package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore

/**
 * Encrypted local thread preferences (pin and mute). Stored as thread-id sets in
 * [SecureStore]; the SMS themselves stay in Android's Telephony provider.
 */
object ThreadPrefs {

    private const val KEY_PINNED = "threads_pinned_v1"
    private const val KEY_MUTED = "threads_muted_v1"

    fun pinnedThreadIds(context: Context): Set<Long> =
        parseIds(SecureStore.getStringSet(context, KEY_PINNED))

    fun mutedThreadIds(context: Context): Set<Long> =
        parseIds(SecureStore.getStringSet(context, KEY_MUTED))

    fun isPinned(context: Context, threadId: Long): Boolean = threadId in pinnedThreadIds(context)

    fun isMuted(context: Context, threadId: Long): Boolean = threadId in mutedThreadIds(context)

    @Synchronized
    fun togglePin(context: Context, threadId: Long): Boolean {
        if (threadId <= 0L) return false
        val current = pinnedThreadIds(context).toMutableSet()
        val nowPinned = if (threadId in current) {
            current.remove(threadId)
            false
        } else {
            current.add(threadId)
            true
        }
        SecureStore.putStringSet(context, KEY_PINNED, current.map(Long::toString).toSet())
        return nowPinned
    }

    @Synchronized
    fun toggleMute(context: Context, threadId: Long): Boolean {
        if (threadId <= 0L) return false
        val current = mutedThreadIds(context).toMutableSet()
        val nowMuted = if (threadId in current) {
            current.remove(threadId)
            false
        } else {
            current.add(threadId)
            true
        }
        SecureStore.putStringSet(context, KEY_MUTED, current.map(Long::toString).toSet())
        return nowMuted
    }

    fun clear(context: Context) {
        SecureStore.remove(context, KEY_PINNED)
        SecureStore.remove(context, KEY_MUTED)
    }

    internal fun parseIds(values: Set<String>): Set<Long> =
        values.mapNotNull { it.toLongOrNull() }.filter { it > 0L }.toSet()
}
