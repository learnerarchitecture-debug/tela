package app.tela.sms.telephony.automation

import android.content.Context
import app.tela.sms.data.TelaCategory
import app.tela.sms.security.SecureStore
import app.tela.sms.telephony.TelaPrefs
import org.json.JSONArray
import org.json.JSONObject

/** One local record of a Flow rule firing. Bodies are truncated, never stored in full. */
data class FlowHistoryEntry(
    val id: String,
    val epochMs: Long,
    val ruleId: String,
    val ruleName: String,
    val sender: String,
    val bodyPreview: String,
    val categoryBefore: String,
    val categoryAfter: String,
    val actions: List<String>,
    val messageDeleted: Boolean,
)

/** Pure JSON encoding for Flow history (max 100 entries). */
object FlowHistoryJson {
    const val MAX_ENTRIES = 100

    fun encode(entries: List<FlowHistoryEntry>): String {
        val array = JSONArray()
        entries.take(MAX_ENTRIES).forEach { entry ->
            array.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("epochMs", entry.epochMs)
                    .put("ruleId", entry.ruleId)
                    .put("ruleName", entry.ruleName)
                    .put("sender", entry.sender)
                    .put("bodyPreview", entry.bodyPreview)
                    .put("categoryBefore", entry.categoryBefore)
                    .put("categoryAfter", entry.categoryAfter)
                    .put("actions", JSONArray(entry.actions))
                    .put("messageDeleted", entry.messageDeleted),
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<FlowHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    add(
                        FlowHistoryEntry(
                            id = id,
                            epochMs = obj.optLong("epochMs", 0L),
                            ruleId = obj.optString("ruleId"),
                            ruleName = obj.optString("ruleName").ifBlank { "Rule" },
                            sender = obj.optString("sender"),
                            bodyPreview = obj.optString("bodyPreview"),
                            categoryBefore = obj.optString("categoryBefore"),
                            categoryAfter = obj.optString("categoryAfter"),
                            actions = decodeActions(obj.optJSONArray("actions")),
                            messageDeleted = obj.optBoolean("messageDeleted", false),
                        ),
                    )
                }
            }.take(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }

    private fun decodeActions(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                array.optString(index).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    }

    fun preview(body: String, maxLength: Int = 72): String =
        body.replace(Regex("""\s+"""), " ").trim().take(maxLength)
}

/**
 * Optional encrypted record of Flow rule firings. Off by default; when enabled, the
 * last 100 events keep only a short sender/message preview for troubleshooting.
 */
object FlowHistoryStore {
    private const val KEY = "flow_history_v1"

    fun isEnabled(context: Context): Boolean =
        SecureStore.getBoolean(context, KEY + "_enabled", false)

    fun setEnabled(context: Context, enabled: Boolean) {
        SecureStore.putBoolean(context, KEY + "_enabled", enabled)
        if (!enabled) SecureStore.remove(context, KEY)
    }

    fun all(context: Context): List<FlowHistoryEntry> =
        FlowHistoryJson.decode(SecureStore.getString(context, KEY))

    fun add(context: Context, entry: FlowHistoryEntry): List<FlowHistoryEntry> {
        if (!isEnabled(context)) return emptyList()
        val updated = (listOf(entry) + all(context)).take(FlowHistoryJson.MAX_ENTRIES)
        SecureStore.putString(context, KEY, FlowHistoryJson.encode(updated))
        return updated
    }

    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}

/** Preflight check for the rule simulator. Pure and side-effect free. */
object RuleSimulator {
    data class Outcome(
        val matches: Boolean,
        val withinCooldown: Boolean,
        val plannedActions: List<String>,
        val explanation: String,
    )

    fun evaluate(
        rule: AutomationRule,
        sender: String,
        body: String,
        category: TelaCategory,
        isContact: Boolean,
        contactName: String? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Outcome {
        val matches = RuleMatcher.matches(rule.trigger, sender, body, category, isContact, contactName)
        val cooldownOk = RuleMatcher.withinCooldown(
            rule.lastFiredEpochMs,
            RuleMatcher.effectiveCooldownMinutes(rule),
            nowEpochMs,
        )
        val actions = rule.actions.map(::describeAction)
        val explanation = when {
            !rule.enabled -> "Rule is turned off."
            !matches -> "Trigger does not match this example."
            !cooldownOk -> "Trigger matches, but the cooldown has not expired."
            actions.isEmpty() -> "Trigger matches, but the rule has no actions."
            else -> "This rule would fire."
        }
        return Outcome(
            matches = matches,
            withinCooldown = cooldownOk,
            plannedActions = if (rule.enabled && matches && cooldownOk) actions else emptyList(),
            explanation = explanation,
        )
    }

    fun describeAction(action: RuleAction): String = when (action) {
        is RuleAction.SetCategory -> {
            val label = TelaCategory.entries.firstOrNull { it.name == action.category }?.label ?: action.category
            "Change category to $label"
        }
        is RuleAction.Archive -> if (action.archive) "Archive conversation" else "Unarchive conversation"
        is RuleAction.Mute -> if (action.mute) "Mute conversation" else "Unmute conversation"
        is RuleAction.BlockSender -> if (action.block) "Block sender" else "Unblock sender"
        is RuleAction.TrustSender -> if (action.trust) "Trust sender" else "Remove trust"
        is RuleAction.Notify -> "Send a Flow notification"
        is RuleAction.AutoReply -> "Send an auto-reply SMS (only when a real message arrives)"
        is RuleAction.DeleteMessage -> if (action.delete) "Delete the incoming message" else "Keep the message"
    }
}