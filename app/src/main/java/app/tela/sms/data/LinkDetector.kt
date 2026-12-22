package app.tela.sms.data

/** A link found inside a message body, with the text span it occupies. */
data class DetectedLink(
    val url: String,
    val domain: String,
    val display: String,
    val start: Int,
    val end: Int,
)

/**
 * Finds web links in SMS bodies without touching the network.
 *
 * Recognises `http(s)://…`, `www.…` and bare domains with common TLDs (for example
 * `example.com/offer`). Only http/https URLs are produced, so `javascript:` or other
 * schemes can never be opened. Trailing sentence punctuation is trimmed.
 */
object LinkDetector {

    private val linkRegex = Regex(
        """(?i)(?:https?://|www\.)[^\s<>"']+|(?<![a-z0-9@._:/-])(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+(?:com|in|org|net|io|co|gov|edu|app|me|ly|gl|be|xyz|info|biz|us|uk|ai|dev|link|site|online|shop|store|page|to|cc|tv|fm|tech|club|live|news|website|space|pro|money|finance|bank|pay)(?:\b|(?=/))[^\s<>"']*""",
    )

    private const val TRAILING_PUNCTUATION = ".,;:!?)]}\"'"

    fun findAll(text: String): List<DetectedLink> {
        if (text.isBlank()) return emptyList()
        val matches = linkRegex.findAll(text)
        val links = mutableListOf<DetectedLink>()
        for (match in matches) {
            var raw = match.value.trimEnd(*TRAILING_PUNCTUATION.toCharArray())
            if (raw.isBlank()) continue
            // Skip tokens that are only a TLD-like fragment or too short to be useful.
            if (raw.length < 4) continue
            val normalized = when {
                raw.startsWith("http://", ignoreCase = true) -> "http://" + raw.substring(7)
                raw.startsWith("https://", ignoreCase = true) -> "https://" + raw.substring(8)
                else -> "https://$raw"
            }
            val domain = domainOf(raw)
            if (domain.isBlank() || !domain.contains('.')) continue
            val start = match.range.first
            val end = start + raw.length
            val display = normalized
                .substringAfter("://")
                .removePrefix("www.")
                .removePrefix("WWW.")
            links += DetectedLink(
                url = normalized,
                domain = domain,
                display = display,
                start = start,
                end = end,
            )
        }
        return links
    }

    fun first(text: String): DetectedLink? = findAll(text).firstOrNull()

    fun domainOf(raw: String): String {
        val withoutScheme = raw.substringAfter("://", raw)
        val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        return host.removePrefix("www.").removePrefix("WWW.").lowercase()
    }
}
