package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore

/**
 * Encrypted local thread preferences (pin, mute and secure). Stored as thread-id sets in
 * [SecureStore]; the SMS themselves stay in Android's Telephony provider. A "secure" thread
 * blocks screenshots/recents previews and hides its message preview in the inbox.
 */
object ThreadPrefs {

    private const val KEY_PINNED = "threads_pinned_v1"
    private const val KEY_MUTED = "threads_muted_v1"
    private const val KEY_SECURED = "threads_secured_v1"
    private const val KEY_ARCHIVED = "threads_archived_v1"

    fun pinnedThreadIds(context: Context): Set<Long> =
        parseIds(SecureStore.getStringSet(context, KEY_PINNED))

    fun mutedThreadIds(context: Context): Set<Long> =
        parseIds(SecureStore.getStringSet(context, KEY_MUTED))

    fun securedThreadIds(context: Context): Set<Long> =
        parseIds(SecureStore.getStringSet(context, KEY_SECURED))

    /** Threads hidden from the main inbox without deleting any SMS. */
    fun archivedThreadIds(context: Context): Set<Long> =
        parseIds(SecureStore.getStringSet(context, KEY_ARCHIVED))

    fun isPinned(context: Context, threadId: Long): Boolean = threadId in pinnedThreadIds(context)

    fun isMuted(context: Context, threadId: Long): Boolean = threadId in mutedThreadIds(context)

    fun isSecured(context: Context, threadId: Long): Boolean = threadId in securedThreadIds(context)

    fun isArchived(context: Context, threadId: Long): Boolean = threadId in archivedThreadIds(context)

    /** Sets the archived flag explicitly (used by Flow rules and the conversation menu). */
    @Synchronized
    fun setArchived(context: Context, threadId: Long, archived: Boolean): Boolean {
        if (threadId <= 0L) return false
        val current = archivedThreadIds(context).toMutableSet()
        if (archived) current.add(threadId) else current.remove(threadId)
        SecureStore.putStringSet(context, KEY_ARCHIVED, current.map(Long::toString).toSet())
        return archived
    }

    @Synchronized
    fun toggleArchive(context: Context, threadId: Long): Boolean {
        if (threadId <= 0L) return false
        val currentlyArchived = threadId in archivedThreadIds(context)
        return setArchived(context, threadId, !currentlyArchived)
    }

    /** Sets the muted flag explicitly (used by Flow rules and the conversation menu). */
    @Synchronized
    fun setMuted(context: Context, threadId: Long, muted: Boolean): Boolean {
        if (threadId <= 0L) return false
        val current = mutedThreadIds(context).toMutableSet()
        if (muted) current.add(threadId) else current.remove(threadId)
        SecureStore.putStringSet(context, KEY_MUTED, current.map(Long::toString).toSet())
        return muted
    }

    /** Sets the secure flag explicitly (used by the screenshot-protection presets). */
    @Synchronized
    fun setSecured(context: Context, threadId: Long, secured: Boolean): Boolean {
        if (threadId <= 0L) return false
        val current = securedThreadIds(context).toMutableSet()
        if (secured) current.add(threadId) else current.remove(threadId)
        SecureStore.putStringSet(context, KEY_SECURED, current.map(Long::toString).toSet())
        return secured
    }

    @Synchronized
    fun toggleSecure(context: Context, threadId: Long): Boolean {
        if (threadId <= 0L) return false
        val current = securedThreadIds(context).toMutableSet()
        val nowSecured = if (threadId in current) {
            current.remove(threadId)
            false
        } else {
            current.add(threadId)
            true
        }
        SecureStore.putStringSet(context, KEY_SECURED, current.map(Long::toString).toSet())
        return nowSecured
    }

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
        SecureStore.remove(context, KEY_SECURED)
        SecureStore.remove(context, KEY_ARCHIVED)
    }

    internal fun parseIds(values: Set<String>): Set<Long> =
        values.mapNotNull { it.toLongOrNull() }.filter { it > 0L }.toSet()
}
