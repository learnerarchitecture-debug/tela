package app.tela.sms.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats one conversation as plain text or JSON for a user-initiated export via
 * Android's Storage Access Framework. Tela never writes files in the background and
 * never uploads anything; the user picks the destination every time. With
 * [redactOtp] the detected one-time code in each message is replaced and long
 * digit runs (account/card numbers) keep only their last four digits, so exported
 * files do not carry live verification codes or full account numbers.
 */
object ThreadExport {

    /** Replaces the OTP code detected in [body] with a placeholder. */
    fun redactOtpCodes(body: String): String {
        val code = OtpExtractor.codeFrom(body) ?: return body
        return body.replace(code, "[OTP hidden]")
    }

    /**
     * Redacts both the OTP code and long digit runs. Amount-like figures are never
     * treated as OTPs, matching Tela Shield's evidence summary.
     */
    fun redactSensitive(body: String): String = FraudEvidence.redactSensitive(body)

    private fun messageBody(message: Message, redactOtp: Boolean): String =
        if (redactOtp) redactSensitive(message.body) else message.body

    private fun timeFormatter(): SimpleDateFormat =
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())

    fun formatText(
        conversation: Conversation,
        redactOtp: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): String = buildString {
        appendLine("Tela conversation export")
        appendLine("Exported: ${timeFormatter().format(Date(nowMs))} (on this device)")
        appendLine("Name: ${conversation.name.ifBlank { "(no name)" }}")
        appendLine("Number: ${conversation.address.ifBlank { "(unknown)" }}")
        appendLine("Category: ${conversation.category.label}")
        appendLine("SIM: ${conversation.simLabel.ifBlank { "default" }}")
        if (redactOtp) {
            appendLine("Note: OTP codes in this file are hidden; long digit runs are masked too.")
        }
        appendLine("Messages: ${conversation.messages.size}")
        appendLine("----------------------------------------")
        conversation.messages.forEach { message ->
            val direction = if (message.isOutgoing) "You" else conversation.name.ifBlank { conversation.address }
            val stamp = if (message.timestamp > 0L) {
                " [${timeFormatter().format(Date(message.timestamp))}]"
            } else {
                ""
            }
            append(direction).append(": ").append(messageBody(message, redactOtp)).append(stamp)
            if (message.hasAttachments) {
                append(" (MMS, ${message.attachments.size} attachment")
                append(if (message.attachments.size == 1) ")" else "s)")
            }
            appendLine()
        }
        appendLine("----------------------------------------")
        appendLine("Exported by Tela. Your messages stay on your phone; review this file before sharing it.")
    }

    fun formatJson(conversation: Conversation, redactOtp: Boolean = false): String {
        val root = JSONObject()
        root.put("app", "Tela")
        root.put("kind", "conversation-export")
        root.put("name", conversation.name)
        root.put("address", conversation.address)
        root.put("category", conversation.category.name)
        root.put("simLabel", conversation.simLabel)
        root.put("redactedOtp", redactOtp)
        root.put("redactedSensitive", redactOtp)
        val messages = JSONArray()
        conversation.messages.forEach { message ->
            messages.put(
                JSONObject()
                    .put("id", message.id)
                    .put("direction", if (message.isOutgoing) "outgoing" else "incoming")
                    .put("body", messageBody(message, redactOtp))
                    .put("timestamp", message.timestamp)
                    .put("category", message.category.name)
                    .put("isMms", message.isMms),
            )
        }
        root.put("messages", messages)
        return root.toString(2)
    }

    /** Suggested file name such as `tela-thread-9876543210-20261225.txt`. */
    fun suggestedFileName(conversation: Conversation, extension: String, nowMs: Long = System.currentTimeMillis()): String {
        val digits = conversation.address.filter { it.isDigit() }.takeLast(12)
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        val base = if (digits.isNotBlank()) "tela-thread-$digits" else "tela-thread"
        return "$base-$stamp.$extension"
    }
}