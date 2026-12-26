package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore

/**
 * Encrypted store of starred message ids (the "Saved" view). Individual messages —
 * not whole threads — are starred from the conversation's selection mode. The ids
 * are the same `sms-<rowId>` / `mms-<id>` strings the inbox uses, stored with
 * Android Keystore AES-256-GCM via [SecureStore]. The messages themselves stay in
 * Android's Telephony provider.
 */
object StarredMessages {

    private const val KEY_STARRED = "starred_messages_v1"

    fun starredIds(context: Context): Set<String> =
        runCatching { SecureStore.getStringSet(context, KEY_STARRED) }.getOrDefault(emptySet())

    fun isStarred(context: Context, messageId: String): Boolean =
        messageId.isNotBlank() && messageId in starredIds(context)

    /** Returns the new starred state, or false when the id was blank. */
    @Synchronized
    fun toggle(context: Context, messageId: String): Boolean {
        if (messageId.isBlank()) return false
        val current = starredIds(context).toMutableSet()
        val nowStarred = if (messageId in current) {
            current.remove(messageId)
            false
        } else {
            current.add(messageId)
            true
        }
        SecureStore.putStringSet(context, KEY_STARRED, current)
        return nowStarred
    }

    @Synchronized
    fun setStarred(context: Context, messageId: String, starred: Boolean): Boolean {
        if (messageId.isBlank()) return false
        val current = starredIds(context).toMutableSet()
        if (starred) current.add(messageId) else current.remove(messageId)
        SecureStore.putStringSet(context, KEY_STARRED, current)
        return starred
    }

    /** Ids of starred messages that still exist in the inbox, in inbox order. */
    fun resolveExisting(context: Context, conversations: List<app.tela.sms.data.Conversation>): Set<String> {
        val starred = starredIds(context)
        if (starred.isEmpty()) return emptySet()
        val existing = conversations.asSequence()
            .flatMap { it.messages.asSequence() }
            .map { it.id }
            .toSet()
        return starred.filter { it in existing }.toSet()
    }

    fun count(context: Context): Int = starredIds(context).size

    /** Drops ids (used when starred messages are deleted). */
    @Synchronized
    fun removeIds(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val current = starredIds(context).toMutableSet()
        current.removeAll(ids.toSet())
        SecureStore.putStringSet(context, KEY_STARRED, current)
    }

    fun clear(context: Context) {
        SecureStore.remove(context, KEY_STARRED)
    }
}