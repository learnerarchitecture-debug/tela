package app.tela.sms.telephony.automation

import android.content.Context
import app.tela.sms.data.TelaCategory
import app.tela.sms.security.SecureStore
import app.tela.sms.telephony.SenderOverrides
import org.json.JSONObject

/**
 * Encrypted Flow 2.0 stores. Everything lives in [SecureStore] (Android Keystore
 * AES-256-GCM); clearing app data removes it and nothing syncs to a server.
 */
object TemplateStore {
    private const val KEY = "flow_templates_v1"

    fun all(context: Context): List<MessageTemplate> =
        AutomationJson.decodeTemplates(SecureStore.getString(context, KEY))

    @Synchronized
    fun save(context: Context, template: MessageTemplate): List<MessageTemplate> {
        val body = template.body.trim()
        if (template.id.isBlank() || body.isEmpty()) return all(context)
        val clean = template.copy(
            name = template.name.trim().ifEmpty { body.take(20) },
            body = body,
        )
        val current = all(context)
        val index = current.indexOfFirst { it.id == clean.id }
        val updated = when {
            index >= 0 -> current.toMutableList().also { it[index] = clean }
            current.size >= AutomationJson.MAX_TEMPLATES -> return current
            else -> current + clean
        }
        SecureStore.putString(context, KEY, AutomationJson.encodeTemplates(updated))
        return updated
    }

    @Synchronized
    fun delete(context: Context, id: String): List<MessageTemplate> {
        val updated = all(context).filterNot { it.id == id }
        SecureStore.putString(context, KEY, AutomationJson.encodeTemplates(updated))
        return updated
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

object ScheduledStore {
    private const val KEY = "flow_scheduled_v1"

    fun all(context: Context): List<ScheduledMessage> =
        AutomationJson.decodeScheduled(SecureStore.getString(context, KEY))

    fun pending(context: Context): List<ScheduledMessage> =
        all(context).filter { it.status == ScheduledStatus.PENDING }.sortedBy { it.sendAtEpochMs }

    fun get(context: Context, id: String): ScheduledMessage? =
        all(context).firstOrNull { it.id == id }

    @Synchronized
    fun upsert(context: Context, message: ScheduledMessage): List<ScheduledMessage> {
        val current = all(context).toMutableList()
        val index = current.indexOfFirst { it.id == message.id }
        if (index >= 0) current[index] = message else current.add(message)
        var updated: List<ScheduledMessage> = current
        if (updated.size > AutomationJson.MAX_SCHEDULED) {
            val overflow = updated.size - AutomationJson.MAX_SCHEDULED
            val removable = updated
                .filter { it.status != ScheduledStatus.PENDING }
                .sortedBy { it.sendAtEpochMs }
                .take(overflow)
                .map { it.id }
                .toSet()
            updated = updated.filterNot { it.id in removable }
        }
        SecureStore.putString(context, KEY, AutomationJson.encodeScheduled(updated))
        return updated
    }

    @Synchronized
    fun updateStatus(context: Context, id: String, status: ScheduledStatus) {
        val current = all(context)
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = current.toMutableList().also { it[index] = it[index].copy(status = status) }
        SecureStore.putString(context, KEY, AutomationJson.encodeScheduled(updated))
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        val updated = all(context).filterNot { it.id == id }
        SecureStore.putString(context, KEY, AutomationJson.encodeScheduled(updated))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

object ContactDndStore {
    private const val KEY = "flow_contact_dnd_v1"

    fun all(context: Context): Map<String, ContactDnd> =
        AutomationJson.decodeDnd(SecureStore.getString(context, KEY))

    fun get(context: Context, address: String): ContactDnd? {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return null
        return all(context)[key]
    }

    fun getByKey(context: Context, addressKey: String): ContactDnd? = all(context)[addressKey]

    @Synchronized
    fun set(context: Context, dnd: ContactDnd) {
        val key = SenderOverrides.normalizeKey(dnd.addressKey)
        if (key.isEmpty()) return
        val updated = all(context).toMutableMap()
        updated[key] = dnd.copy(
            addressKey = key,
            startHour = dnd.startHour.coerceIn(0, 23),
            endHour = dnd.endHour.coerceIn(0, 23),
        )
        SecureStore.putString(context, KEY, AutomationJson.encodeDnd(updated))
    }

    @Synchronized
    fun remove(context: Context, address: String) {
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return
        val updated = all(context) - key
        SecureStore.putString(context, KEY, AutomationJson.encodeDnd(updated))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

object RuleStore {
    private const val KEY = "flow_rules_v1"

    fun all(context: Context): List<AutomationRule> =
        AutomationJson.decodeRules(SecureStore.getString(context, KEY))

    fun enabled(context: Context): List<AutomationRule> = all(context).filter { it.enabled }

    @Synchronized
    fun upsert(context: Context, rule: AutomationRule): List<AutomationRule> {
        if (rule.id.isBlank()) return all(context)
        val current = all(context)
        val index = current.indexOfFirst { it.id == rule.id }
        val updated = when {
            index >= 0 -> current.toMutableList().also { it[index] = rule }
            current.size >= AutomationJson.MAX_RULES -> return current
            else -> current + rule
        }
        SecureStore.putString(context, KEY, AutomationJson.encodeRules(updated))
        return updated
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        SecureStore.putString(context, KEY, AutomationJson.encodeRules(all(context).filterNot { it.id == id }))
    }

    @Synchronized
    fun setEnabled(context: Context, id: String, enabled: Boolean) {
        val current = all(context)
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = current.toMutableList().also { it[index] = it[index].copy(enabled = enabled) }
        SecureStore.putString(context, KEY, AutomationJson.encodeRules(updated))
    }

    @Synchronized
    fun markFired(context: Context, id: String, epochMs: Long) {
        val current = all(context)
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = current.toMutableList().also {
            it[index] = it[index].copy(lastFiredEpochMs = epochMs)
        }
        SecureStore.putString(context, KEY, AutomationJson.encodeRules(updated))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

/** Rule-set category labels, keyed by Telephony thread id. Advisory; fraud is never downgraded. */
object CategoryOverrideStore {
    private const val KEY = "flow_category_overrides_v1"

    fun all(context: Context): Map<Long, TelaCategory> {
        val raw = SecureStore.getString(context, KEY)
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val threadId = key.toLongOrNull() ?: continue
                    val category = root.optString(key)
                    TelaCategory.entries.firstOrNull { it.name == category }?.let { put(threadId, it) }
                }
            }
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun get(context: Context, threadId: Long): TelaCategory? = all(context)[threadId]

    @Synchronized
    fun set(context: Context, threadId: Long, category: TelaCategory) {
        if (threadId <= 0L) return
        val root = runCatching { JSONObject(SecureStore.getString(context, KEY) ?: "{}") }
            .getOrElse { JSONObject() }
        root.put(threadId.toString(), category.name)
        SecureStore.putString(context, KEY, root.toString())
    }

    @Synchronized
    fun remove(context: Context, threadId: Long) {
        val root = runCatching { JSONObject(SecureStore.getString(context, KEY) ?: "{}") }
            .getOrElse { JSONObject() }
        if (root.has(threadId.toString())) {
            root.remove(threadId.toString())
            SecureStore.putString(context, KEY, root.toString())
        }
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}
