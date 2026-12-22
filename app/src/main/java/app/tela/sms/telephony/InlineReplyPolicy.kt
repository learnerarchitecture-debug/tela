package app.tela.sms.telephony

import app.tela.sms.data.TelaCategory

/**
 * Decides which incoming SMS notifications offer an inline reply box.
 *
 * Only real phone numbers are eligible. Company / service messages never get a reply
 * action: alphanumeric sender IDs (DLT headers such as `VM-HDFCBK` or `AD-SHOP`) are
 * rejected, and so are messages Shield classifies as OTP, Transactions, Promotions,
 * Spam or Fraud. A message from a person's number that Shield classes as `PERSONAL`
 * is the only case that qualifies.
 */
object InlineReplyPolicy {

    /** True when [address] is a phone number (digits, optionally with +, spaces or dashes). */
    fun isNumericAddress(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        val compact = trimmed.filterNot { it == ' ' || it == '-' || it == '(' || it == ')' || it == '.' }
        if (compact.isEmpty()) return false
        val digits = if (compact.startsWith("+")) compact.drop(1) else compact
        return digits.length in 3..15 && digits.all { it.isDigit() }
    }

    /** True when the notification for this sender/category should show the inline Reply action. */
    fun canReply(address: String, category: TelaCategory): Boolean =
        isNumericAddress(address) && category == TelaCategory.PERSONAL

    /** Defense-in-depth check used by the reply receiver before sending. */
    fun canSendReply(address: String): Boolean = isNumericAddress(address)
}
