package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONObject

/** Pure rules for choosing which SIM sends a message to a contact. */
object ContactSimRules {
    /**
     * Preference order: a per-contact choice first, then the thread's last SIM, then
     * the system default. A stored choice is used only when that SIM is still active.
     */
    fun resolve(
        contactChoice: Int?,
        threadSubscriptionId: Int,
        activeSubscriptionIds: List<Int>,
        defaultSubscriptionId: Int,
    ): Int {
        if (contactChoice != null && contactChoice >= 0 &&
            (activeSubscriptionIds.isEmpty() || contactChoice in activeSubscriptionIds)
        ) {
            return contactChoice
        }
        if (threadSubscriptionId >= 0 &&
            (activeSubscriptionIds.isEmpty() || threadSubscriptionId in activeSubscriptionIds)
        ) {
            return threadSubscriptionId
        }
        return defaultSubscriptionId
    }
}

/** Pure JSON encoding for per-contact SIM choices. */
object ContactSimJson {
    fun encode(map: Map<String, Int>): String {
        val root = JSONObject()
        map.forEach { (key, value) ->
            if (key.isNotBlank() && value >= 0) root.put(key, value)
        }
        return root.toString()
    }

    fun decode(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim()
                    if (key.isEmpty()) continue
                    val value = root.optInt(key, -1)
                    if (value >= 0) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }
}

/**
 * Per-contact default SIM choices, encrypted at rest with [SecureStore]. The choice
 * only affects new messages Tela sends from that conversation; it never changes the
 * system default SMS app.
 */
object ContactSimStore {
    private const val KEY = "contact_default_sim_v1"

    fun all(context: Context): Map<String, Int> =
        ContactSimJson.decode(SecureStore.getString(context, KEY))

    fun get(context: Context, address: String): Int? {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return null
        return all(context)[key]
    }

    fun set(context: Context, address: String, subscriptionId: Int) {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty() || subscriptionId < 0) return
        val updated = all(context).toMutableMap()
        updated[key] = subscriptionId
        SecureStore.putString(context, KEY, ContactSimJson.encode(updated))
    }

    fun remove(context: Context, address: String) {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return
        SecureStore.putString(
            context,
            KEY,
            ContactSimJson.encode(all(context) - key),
        )
    }

    fun resolve(
        context: Context,
        address: String,
        threadSubscriptionId: Int,
        defaultSubscriptionId: Int,
    ): Int {
        val sims = TelephonyRepository.activeSims(context).map { it.subscriptionId }
        return ContactSimRules.resolve(
            contactChoice = get(context, address),
            threadSubscriptionId = threadSubscriptionId,
            activeSubscriptionIds = sims,
            defaultSubscriptionId = defaultSubscriptionId,
        )
    }

    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}