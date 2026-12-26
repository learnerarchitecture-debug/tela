package app.tela.sms.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds a redacted, plain-text evidence summary of a flagged conversation for the
 * user to share with India's fraud helplines (1930) or cybercrime.gov.in. OTP codes
 * are hidden and long digit runs (account/card numbers) keep only their last four
 * digits. The summary is produced on the phone; Tela never sends, files or uploads it.
 */
object FraudEvidence {

    private val longDigitRun = Regex("""\d{6,}""")

    private fun timeFormatter(): SimpleDateFormat =
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())

    /**
     * Hides OTP codes first (amount-like digit runs are never treated as OTPs, so
     * rupee figures survive for the report), then masks all but the last 4 digits
     * of long digit runs such as account or card numbers.
     */
    fun redactSensitive(body: String): String {
        var redacted = body
        val code = OtpExtractor.codeFromIgnoringAmounts(redacted)
        if (code != null) {
            redacted = redacted.replace(code, "[OTP hidden]")
        }
        redacted = longDigitRun.replace(redacted) { match ->
            val value = match.value
            "*".repeat((value.length - 4).coerceAtLeast(1)) + value.takeLast(4)
        }
        return redacted
    }

    fun build(
        conversation: Conversation,
        shieldReasons: List<String> = emptyList(),
        maxMessages: Int = 25,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val reasons = shieldReasons.filter { it.isNotBlank() }.distinct().take(5)
        val incoming = conversation.messages.filter { !it.isOutgoing }
        val excerpt = (if (incoming.isEmpty()) conversation.messages else incoming).takeLast(maxMessages.coerceAtLeast(1))
        return buildString {
            appendLine("Tela Shield evidence summary")
            appendLine("Generated: ${timeFormatter().format(Date(nowMs))} (on this device)")
            appendLine("Thread: ${conversation.name.ifBlank { "(no name)" }} (${conversation.address.ifBlank { "unknown number" }})")
            appendLine("Tela category: ${conversation.category.label}")
            if (reasons.isNotEmpty()) {
                appendLine("Shield reasons: ${reasons.joinToString("; ")}")
            }
            val shownNote = if (conversation.messages.size > excerpt.size) {
                " (last ${excerpt.size} of ${conversation.messages.size})"
            } else {
                ""
            }
            appendLine("Messages shown: ${excerpt.size}$shownNote")
            appendLine("----------------------------------------")
            excerpt.forEach { message ->
                val direction = if (message.isOutgoing) "OUT" else "IN "
                val stamp = if (message.timestamp > 0L) {
                    " ${timeFormatter().format(Date(message.timestamp))}"
                } else {
                    ""
                }
                append(direction).append(stamp).append(": ").append(redactSensitive(message.body)).appendLine()
            }
            appendLine("----------------------------------------")
            appendLine("OTP codes and long account numbers are masked above. Review before sharing.")
            appendLine("Tela never uploaded this summary. Official channels: helpline 1930, cybercrime.gov.in, junk SMS to 1909.")
        }
    }

    /** Suggested file name such as `tela-evidence-9876543210-20261225.txt`. */
    fun suggestedFileName(conversation: Conversation, nowMs: Long = System.currentTimeMillis()): String {
        val digits = conversation.address.filter { it.isDigit() }.takeLast(12)
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        val base = if (digits.isNotBlank()) "tela-evidence-$digits" else "tela-evidence"
        return "$base-$stamp.txt"
    }
}