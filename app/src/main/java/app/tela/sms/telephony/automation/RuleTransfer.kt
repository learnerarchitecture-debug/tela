package app.tela.sms.telephony.automation

import app.tela.sms.security.BackupCodec

/**
 * Exports and imports Flow rules and templates as an encrypted payload the user can
 * move between phones. The payload is sealed with the device key (or a passphrase),
 * so it never travels in plaintext. User-initiated only.
 */
object RuleTransfer {

    data class Bundle(
        val rules: List<AutomationRule>,
        val templates: List<MessageTemplate>,
    )

    fun encode(rules: List<AutomationRule>, templates: List<MessageTemplate>): String {
        val payload = JSONObject()
            .put("rules", AutomationJson.encodeRules(rules))
            .put("templates", AutomationJson.encodeTemplates(templates))
            .toString()
        return payload
    }

    fun decode(raw: String): Bundle? {
        return runCatching {
            val obj = JSONObject(raw)
            Bundle(
                rules = AutomationJson.decodeRules(obj.optString("rules")),
                templates = AutomationJson.decodeTemplates(obj.optString("templates")),
            )
        }.getOrNull()
    }

    fun sealWithDeviceKey(context: android.content.Context, payload: String): String =
        BackupCodec.sealWithDeviceKey(context, payload)

    fun sealWithPassphrase(payload: String, passphrase: CharArray): String =
        BackupCodec.sealWithPassphrase(payload, passphrase)

    fun needsPassphrase(raw: String): Boolean = BackupCodec.needsPassphrase(raw)

    fun open(context: android.content.Context, raw: String, passphrase: CharArray?): String? {
        return runCatching {
            if (BackupCodec.needsPassphrase(raw)) {
                if (passphrase == null) return null
                BackupCodec.openWithPassphrase(raw, passphrase)
            } else {
                BackupCodec.openWithDeviceKey(context, raw)
            }
        }.getOrNull()
    }
}

private typealias JSONObject = org.json.JSONObject
