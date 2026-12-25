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
        val preferred = matches.firstOrNull { match ->
            val start = (match.range.first - 14).coerceAtLeast(0)
            val prefix = body.substring(start, match.range.first)
            !amountPrefixRegex.containsMatchIn(prefix)
        }
        return (preferred ?: matches.first()).value
    }
}
