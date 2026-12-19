package app.tela.sms.data

data class LinkRiskReport(
    val score: Int,
    val reasons: List<String>,
    val urls: List<String>,
) {
    val hasLinks: Boolean get() = urls.isNotEmpty()
}

/**
 * Pure, on-device link heuristics for Shield. It never opens, fetches or uploads URLs;
 * it only inspects their text form and adds explainable risk signals.
 */
object LinkRiskAnalyzer {

    private val urlRegex = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"']+""")
    private val ipv4Regex = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")
    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd", "shorturl.at", "cutt.ly",
        "bit.do", "ow.ly", "goo.gl", "rebrand.ly", "s.id", "tiny.cc", "lnkd.in",
        "t.ly", "bl.ink", "shorturl.com", "clck.ru", "v.gd", "shorte.st", "adf.ly",
        "bc.vc", "soo.gd", "surl.li",
    )
    private val suspiciousTlds = listOf(
        ".xyz", ".top", ".click", ".link", ".online", ".site", ".live", ".icu", ".buzz",
        ".rest", ".fit", ".shop", ".club", ".work", ".monster", ".quest", ".cfd", ".sbs",
        ".cyou", ".lol", ".loan", ".download", ".stream", ".gq", ".tk", ".ml", ".cf",
    )
    private val riskyFileExtensions = listOf(".apk", ".exe", ".scr", ".bat", ".msi")

    fun analyze(body: String): LinkRiskReport {
        val urls = urlRegex.findAll(body)
            .map { it.value.trimEnd('.', ',', ';', '!', '?', ')', ']', '}', '"', '\'') }
            .filter { it.isNotBlank() }
            .toList()
        if (urls.isEmpty()) return LinkRiskReport(0, emptyList(), emptyList())

        var score = 0
        val reasons = mutableListOf<String>()
        val seenHosts = mutableSetOf<String>()
        urls.forEach { raw ->
            val normalized = if (raw.startsWith("www.", ignoreCase = true)) "http://$raw" else raw
            val uri = runCatching { java.net.URI(normalized) }.getOrNull()
            val host = uri?.host?.lowercase()?.trimEnd('.') ?: return@forEach
            val scheme = uri?.scheme?.lowercase().orEmpty()
            val lowerRaw = raw.lowercase()

            if (scheme == "http") {
                score += 8
                reasons += "Unencrypted link"
            }
            if (shorteners.any { host == it || host.endsWith(".$it") }) {
                score += 26
                reasons += "Shortened link"
            }
            if (host.startsWith("xn--") || host.contains(".xn--")) {
                score += 24
                reasons += "Lookalike domain (punycode)"
            }
            if (ipv4Regex.matches(host) || host.matches(ipv4Regex)) {
                score += 20
                reasons += "Raw IP address link"
            }
            if (suspiciousTlds.any { host.endsWith(it) }) {
                score += 14
                reasons += "Risky link domain"
            }
            if (riskyFileExtensions.any { lowerRaw.substringBefore('?').endsWith(it) }) {
                score += 28
                reasons += "APK install link"
            }
            if (host in seenHosts) return@forEach
            seenHosts += host
        }
        val distinctReasons = reasons.distinct()
        return LinkRiskReport(
            score = score.coerceAtMost(60),
            reasons = distinctReasons,
            urls = urls,
        )
    }
}
