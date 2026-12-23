package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONObject

/** Local, encrypted per-sender reputation built from the user's own choices. */
data class SenderReputation(
    val addressKey: String,
    val trustedCount: Int = 0,
    val blockedCount: Int = 0,
    val flaggedCount: Int = 0,
    val lastSeenEpochMs: Long = 0L,
) {
    val netScore: Int get() = trustedCount - blockedCount
    val label: String
        get() = when {
            trustedCount > blockedCount && trustedCount > 0 -> "Trusted by you"
            blockedCount > trustedCount && blockedCount > 0 -> "Blocked by you"
            flaggedCount > 0 -> "Flagged before"
            else -> "Neutral"
        }
}

/** Pure JSON encoding for sender reputation. */
object SenderReputationJson {
    fun encode(map: Map<String, SenderReputation>): String {
        val root = JSONObject()
        map.forEach { (key, rep) ->
            if (key.isBlank()) return@forEach
            root.put(
                key,
                JSONObject()
                    .put("trusted", rep.trustedCount)
                    .put("blocked", rep.blockedCount)
                    .put("flagged", rep.flaggedCount)
                    .put("lastSeen", rep.lastSeenEpochMs),
            )
        }
        return root.toString()
    }

    fun decode(raw: String?): Map<String, SenderReputation> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim()
                    if (key.isEmpty()) continue
                    val obj = root.optJSONObject(key) ?: continue
                    put(
                        key,
                        SenderReputation(
                            addressKey = key,
                            trustedCount = obj.optInt("trusted", 0),
                            blockedCount = obj.optInt("blocked", 0),
                            flaggedCount = obj.optInt("flagged", 0),
                            lastSeenEpochMs = obj.optLong("lastSeen", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }
}

/**
 * Encrypted per-sender reputation. Counts only how the user has treated each sender
 * (trust / block / flagged) plus a last-seen timestamp. No message bodies are stored.
 */
object SenderReputationStore {
    private const val KEY = "sender_reputation_v1"
    private const val MAX_ENTRIES = 500

    fun all(context: Context): Map<String, SenderReputation> =
        SenderReputationJson.decode(SecureStore.getString(context, KEY))

    fun get(context: Context, address: String): SenderReputation? {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return null
        return all(context)[key]
    }

    @Synchronized
    fun recordTrust(context: Context, address: String) =
        update(context, address) { it.copy(trustedCount = it.trustedCount + 1) }

    @Synchronized
    fun recordBlock(context: Context, address: String) =
        update(context, address) { it.copy(blockedCount = it.blockedCount + 1) }

    @Synchronized
    fun recordFlag(context: Context, address: String) =
        update(context, address) { it.copy(flaggedCount = it.flaggedCount + 1) }

    @Synchronized
    private fun update(
        context: Context,
        address: String,
        transform: (SenderReputation) -> SenderReputation,
    ) {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return
        val current = all(context).toMutableMap()
        val existing = current[key] ?: SenderReputation(addressKey = key)
        current[key] = transform(existing).copy(addressKey = key, lastSeenEpochMs = System.currentTimeMillis())
        // Bound the store: drop the oldest-seen entries beyond the cap.
        val toRemove = if (current.size > MAX_ENTRIES) {
            current.entries
                .sortedBy { it.value.lastSeenEpochMs }
                .take(current.size - MAX_ENTRIES)
                .map { it.key }
                .toSet()
        } else {
            emptySet()
        }
        toRemove.forEach { current.remove(it) }
        SecureStore.putString(context, KEY, SenderReputationJson.encode(current))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}
