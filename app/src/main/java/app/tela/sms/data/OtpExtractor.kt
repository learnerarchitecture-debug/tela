package app.tela.sms.data

/** Finds the one-time code in a verification SMS, ignoring nearby rupee amounts. */
object OtpExtractor {
    private val codeRegex = Regex("""(?<!\d)\d{4,8}(?!\d)""")
    private val amountPrefixRegex = Regex(
        """(?:rs\.?|₹|inr|amount|bal(?:ance)?|fee|charges?)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun codeFrom(body: String): String? {
        val matches = codeRegex.findAll(body).toList()
        if (matches.isEmpty()) return null
        val preferred = matches.firstOrNull { match -> !isAmountContext(body, match) }
        return (preferred ?: matches.first()).value
    }

    /**
     * Like [codeFrom] but returns null when every candidate looks like a rupee
     * amount, so evidence and export redaction never masks money figures as OTPs.
     */
    fun codeFromIgnoringAmounts(body: String): String? {
        val matches = codeRegex.findAll(body).toList()
        return matches.firstOrNull { match -> !isAmountContext(body, match) }?.value
    }

    /** True when the digits are immediately preceded by money wording such as "Rs." or "amount". */
    private fun isAmountContext(body: String, match: MatchResult): Boolean {
        val start = (match.range.first - 14).coerceAtLeast(0)
        val prefix = body.substring(start, match.range.first)
        return amountPrefixRegex.containsMatchIn(prefix)
    }
}
