package app.tela.sms.data

import java.net.URLEncoder

/**
 * Builds a plain-text fraud report the user can forward to India's junk-SMS reporting
 * number (1909) or use when filing a complaint. Tela never sends or submits this
 * report itself: every report action is opened explicitly by the user.
 */
object FraudReportBuilder {

    const val REPORT_SMS_NUMBER = "1909"
    const val HELPLINE_NUMBER = "1930"

    data class Report(
        val summary: String,
        val smsUri: String,
        val helplineUri: String,
        val webPortalUri: String,
    )

    fun build(
        sender: String,
        body: String,
        category: TelaCategory,
        shieldReasons: List<String> = emptyList(),
        receivedAt: Long? = null,
    ): Report {
        val cleanSender = sender.trim().ifEmpty { "Unknown sender" }
        val excerpt = body.trim().replace(Regex("""\s+"""), " ").take(260)
        val reasons = shieldReasons.filter { it.isNotBlank() }.distinct().take(4)
        val summary = buildString {
            append("Tela SMS fraud report\n")
            append("From: ").append(cleanSender).append('\n')
            append("Tela Shield category: ").append(category.label).append('\n')
            if (reasons.isNotEmpty()) {
                append("Why: ").append(reasons.joinToString("; ")).append('\n')
            }
            if (receivedAt != null && receivedAt > 0L) {
                append("Received: ").append(receivedAt).append('\n')
            }
            append("Message excerpt: ").append(excerpt.ifEmpty { "(no text)" })
        }
        return Report(
            summary = summary,
            smsUri = "sms:$REPORT_SMS_NUMBER?body=" +
                URLEncoder.encode(summary, "UTF-8").replace("+", "%20"),
            helplineUri = "tel:$HELPLINE_NUMBER",
            webPortalUri = "https://cybercrime.gov.in",
        )
    }
}