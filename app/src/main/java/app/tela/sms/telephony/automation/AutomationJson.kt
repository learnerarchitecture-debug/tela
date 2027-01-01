package app.tela.sms.telephony.automation

import app.tela.sms.data.TelaCategory
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON encoding for Flow 2.0 automation data. Decoding is defensive: corrupt
 * entries are skipped instead of crashing, so a damaged preference can never break
 * SMS delivery.
 */
object AutomationJson {

    const val MAX_TEMPLATES = 100
    const val MAX_SCHEDULED = 200
    const val MAX_RULES = 50

    // ---- Templates ----

    fun encodeTemplates(templates: List<MessageTemplate>): String {
        val array = JSONArray()
        templates.forEach { template ->
            array.put(
                JSONObject()
                    .put("id", template.id)
                    .put("name", template.name)
                    .put("body", template.body),
            )
        }
        return array.toString()
    }

    fun decodeTemplates(raw: String?): List<MessageTemplate> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").trim()
                    val body = obj.optString("body")
                    if (id.isEmpty() || body.isBlank()) continue
                    val name = obj.optString("name").trim().ifEmpty { body.take(20) }
                    add(MessageTemplate(id = id, name = name, body = body))
                }
            }.take(MAX_TEMPLATES)
        }.getOrDefault(emptyList())
    }

    // ---- Scheduled messages ----

    fun encodeScheduled(messages: List<ScheduledMessage>): String {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(
                JSONObject()
                    .put("id", message.id)
                    .put("address", message.address)
                    .put("body", message.body)
                    .put("sendAtEpochMs", message.sendAtEpochMs)
                    .put("subscriptionId", message.subscriptionId)
                    .put("status", message.status.name)
                    .put("repeat", message.repeat.name),
            )
        }
        return array.toString()
    }

    fun decodeScheduled(raw: String?): List<ScheduledMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").trim()
                    val address = obj.optString("address").trim()
                    val body = obj.optString("body")
                    val sendAt = obj.optLong("sendAtEpochMs", 0L)
                    if (id.isEmpty() || address.isEmpty() || body.isBlank() || sendAt <= 0L) continue
                    val status = runCatching {
                        ScheduledStatus.valueOf(obj.optString("status", ScheduledStatus.PENDING.name))
                    }.getOrDefault(ScheduledStatus.PENDING)
                    // Older builds never wrote "repeat"; missing or unknown values stay NONE.
                    val repeat = runCatching {
                        ScheduledRepeat.valueOf(obj.optString("repeat", ScheduledRepeat.NONE.name))
                    }.getOrDefault(ScheduledRepeat.NONE)
                    add(
                        ScheduledMessage(
                            id = id,
                            address = address,
                            body = body,
                            sendAtEpochMs = sendAt,
                            subscriptionId = obj.optInt("subscriptionId", -1),
                            status = status,
                            repeat = repeat,
                        ),
                    )
                }
            }.take(MAX_SCHEDULED)
        }.getOrDefault(emptyList())
    }

    // ---- Per-contact DND ----

    fun encodeDnd(map: Map<String, ContactDnd>): String {
        val root = JSONObject()
        map.forEach { (key, dnd) ->
            if (key.isBlank()) return@forEach
            root.put(
                key,
                JSONObject()
                    .put("addressKey", key)
                    .put("startHour", dnd.startHour.coerceIn(0, 23))
                    .put("endHour", dnd.endHour.coerceIn(0, 23))
                    .put("enabled", dnd.enabled),
            )
        }
        return root.toString()
    }

    fun decodeDnd(raw: String?): Map<String, ContactDnd> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    if (key.isBlank()) continue
                    put(
                        key,
                        ContactDnd(
                            addressKey = key,
                            startHour = obj.optInt("startHour", 22).coerceIn(0, 23),
                            endHour = obj.optInt("endHour", 7).coerceIn(0, 23),
                            enabled = obj.optBoolean("enabled", true),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    // ---- Rules ----

    fun encodeRules(rules: List<AutomationRule>): String {
        val array = JSONArray()
        rules.forEach { array.put(encodeRule(it)) }
        return array.toString()
    }

    fun decodeRules(raw: String?): List<AutomationRule> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    decodeRule(obj)?.let { add(it) }
                }
            }.take(MAX_RULES)
        }.getOrDefault(emptyList())
    }

    private fun encodeRule(rule: AutomationRule): JSONObject {
        val trigger = JSONObject().apply {
            put("senderContains", rule.trigger.senderContains)
            put("senderIsHeader", rule.trigger.senderIsHeader ?: JSONObject.NULL)
            put("bodyContainsAny", JSONArray(rule.trigger.bodyContainsAny))
            put("bodyContainsAll", JSONArray(rule.trigger.bodyContainsAll))
            put("bodyRegex", rule.trigger.bodyRegex)
            put("category", rule.trigger.category ?: JSONObject.NULL)
            put("isContact", rule.trigger.isContact ?: JSONObject.NULL)
            put("activeFromHour", rule.trigger.activeFromHour ?: JSONObject.NULL)
            put("activeToHour", rule.trigger.activeToHour ?: JSONObject.NULL)
        }
        val actions = JSONArray()
        rule.actions.forEach { actions.put(encodeAction(it)) }
        return JSONObject()
            .put("id", rule.id)
            .put("name", rule.name)
            .put("enabled", rule.enabled)
            .put("trigger", trigger)
            .put("actions", actions)
            .put("cooldownMinutes", rule.cooldownMinutes)
            .put("lastFiredEpochMs", rule.lastFiredEpochMs)
    }

    private fun decodeRule(obj: JSONObject): AutomationRule? {
        val id = obj.optString("id").trim()
        if (id.isEmpty()) return null
        val triggerObj = obj.optJSONObject("trigger") ?: JSONObject()
        val categoryName = optionalString(triggerObj, "category")
            ?.takeIf { name -> TelaCategory.entries.any { it.name == name } }
        val trigger = RuleTrigger(
            senderContains = triggerObj.optString("senderContains", ""),
            senderIsHeader = optionalBoolean(triggerObj, "senderIsHeader"),
            bodyContainsAny = decodeStringList(triggerObj.optJSONArray("bodyContainsAny")),
            bodyContainsAll = decodeStringList(triggerObj.optJSONArray("bodyContainsAll")),
            bodyRegex = triggerObj.optString("bodyRegex", ""),
            category = categoryName,
            isContact = optionalBoolean(triggerObj, "isContact"),
            activeFromHour = optionalInt(triggerObj, "activeFromHour"),
            activeToHour = optionalInt(triggerObj, "activeToHour"),
        )
        val actionsArray = obj.optJSONArray("actions") ?: JSONArray()
        val actions = buildList {
            for (i in 0 until actionsArray.length()) {
                decodeAction(actionsArray.optJSONObject(i))?.let { add(it) }
            }
        }
        return AutomationRule(
            id = id,
            name = obj.optString("name", "").trim().ifEmpty { "Rule" },
            enabled = obj.optBoolean("enabled", true),
            trigger = trigger,
            actions = actions,
            cooldownMinutes = obj.optInt("cooldownMinutes", 0).coerceAtLeast(0),
            lastFiredEpochMs = obj.optLong("lastFiredEpochMs", 0L),
        )
    }

    private fun encodeAction(action: RuleAction): JSONObject = when (action) {
        is RuleAction.SetCategory -> JSONObject()
            .put("type", "set_category")
            .put("category", action.category)
        is RuleAction.Archive -> JSONObject().put("type", "archive").put("archive", action.archive)
        is RuleAction.Mute -> JSONObject().put("type", "mute").put("mute", action.mute)
        is RuleAction.BlockSender -> JSONObject().put("type", "block_sender").put("block", action.block)
        is RuleAction.TrustSender -> JSONObject().put("type", "trust_sender").put("trust", action.trust)
        is RuleAction.Notify -> JSONObject()
            .put("type", "notify")
            .put("title", action.title)
            .put("bodyPreview", action.bodyPreview)
        is RuleAction.AutoReply -> JSONObject()
            .put("type", "auto_reply")
            .put("templateId", action.templateId ?: JSONObject.NULL)
            .put("literalText", action.literalText)
        is RuleAction.DeleteMessage -> JSONObject().put("type", "delete_message").put("delete", action.delete)
    }

    private fun decodeAction(obj: JSONObject?): RuleAction? {
        if (obj == null) return null
        return when (obj.optString("type")) {
            "set_category" -> {
                val name = obj.optString("category")
                if (TelaCategory.entries.any { it.name == name }) RuleAction.SetCategory(name) else null
            }
            "archive" -> RuleAction.Archive(obj.optBoolean("archive", true))
            "mute" -> RuleAction.Mute(obj.optBoolean("mute", true))
            "block_sender" -> RuleAction.BlockSender(obj.optBoolean("block", true))
            "trust_sender" -> RuleAction.TrustSender(obj.optBoolean("trust", true))
            "notify" -> RuleAction.Notify(
                title = obj.optString("title", "Tela Flow").ifBlank { "Tela Flow" },
                bodyPreview = obj.optBoolean("bodyPreview", true),
            )
            "auto_reply" -> RuleAction.AutoReply(
                templateId = optionalString(obj, "templateId"),
                literalText = obj.optString("literalText", ""),
            )
            "delete_message" -> RuleAction.DeleteMessage(obj.optBoolean("delete", true))
            else -> null
        }
    }

    private fun decodeStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i, "").trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    private fun optionalString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optString(key, "").trim().ifEmpty { null }
    }

    private fun optionalBoolean(obj: JSONObject, key: String): Boolean? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optBoolean(key)
    }

    private fun optionalInt(obj: JSONObject, key: String): Int? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optInt(key, -1).takeIf { it in 0..23 }
    }
}
