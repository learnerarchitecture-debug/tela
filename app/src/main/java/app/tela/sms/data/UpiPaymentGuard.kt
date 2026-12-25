package app.tela.sms.data

import java.net.URLDecoder

/** A UPI payment-request warning shown inline on incoming messages. */
data class UpiPaymentWarning(
    val hasUpiUri: Boolean,
    val amountLabel: String?,
    val payee: String?,
    val reasons: List<String>,
    val warning: String,
) {
    val title: String get() = if (hasUpiUri) "UPI payment link detected" else "UPI payment request"
}

/**
 * Detects UPI collect/payment requests and `upi://pay` links in plain text.
 *
 * It is a read-only text check: Tela never opens a `upi://` link, never launches
 * a payment app and never approves a collect request. The warning exists because
 * fraudsters often ask victims to "enter UPI PIN to receive money" — a UPI PIN
 * only sends money.
 */
object UpiPaymentGuard {

    private val upiUriRegex = Regex("""(?i)\bupi://[^\s<>"']+""")
    private val uriPayeeRegex = Regex("""(?i)[?&](?:pa|pn)=([^&\s]+)""")
    private val uriAmountRegex = Regex("""(?i)[?&]am=([^&\s]+)""")
    private val bodyAmountRegex = Regex(
        """(?i)(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
    )

    private val strongCues = listOf(
        "payment request",
        "collect request",
        "request money",
        "money request",
        "pay now",
        "pay to receive",
        "receive money",
        "receive payment",
        "send money",
        "transfer money",
        "enter upi pin",
        "enter your upi pin",
        "share upi pin",
        "upi pin",
        "scan qr",
        "scan this qr",
        "approve payment",
        "approve the payment",
        "accept payment request",
        "pending payment",
        "complete payment",
        "complete the payment",
    )

    private val pinCues = listOf("upi pin", "enter upi pin", "enter your upi pin", "share upi pin")
    private val receiveCues = listOf(
        "pay to receive", "receive money", "receive payment", "to receive", "refund",
    )

    fun analyze(body: String): UpiPaymentWarning? {
        if (body.isBlank()) return null
        val lower = body.lowercase()
        val uri = upiUriRegex.find(body)?.value
        val hasUri = uri != null
        val matchedCues = strongCues.filter { lower.contains(it) }.distinct()
        if (!hasUri && matchedCues.isEmpty()) return null

        val payee = (uri?.let { uriPayeeRegex.find(it)?.groupValues?.getOrNull(1) } ?: Regex(
            """(?i)\b(?:pay|payee|send to|pay to)\s+(?:to\s+)?([a-z0-9._-]+@[a-z0-9]+)\b""",
        ).find(body)?.groupValues?.getOrNull(1))
            ?.let { decode(it).take(48) }
            ?.takeIf { it.isNotBlank() }
        val rawAmount = uri?.let { uriAmountRegex.find(it)?.groupValues?.getOrNull(1) }
            ?: bodyAmountRegex.find(body)?.groupValues?.getOrNull(1)
        val amountLabel = rawAmount
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { if (it.startsWith("₹")) it else "₹$it" }

        val reasons = buildList {
            if (hasUri) add("Contains a UPI payment link (upi://pay)")
            if (pinCues.any { lower.contains(it) }) add("Asks for your UPI PIN")
            if (receiveCues.any { lower.contains(it) } &&
                (hasUri || matchedCues.any { it != "upi pin" } || lower.contains("upi"))
            ) {
                add("Promises money, a refund or a payment request")
            }
            if (isNotEmpty() && matchedCues.any { it !in pinCues }) {
                add("Payment-request wording in the message")
            }
        }.distinct().take(4)

        val advice = "Tela never starts or approves a payment. A UPI PIN is only for sending money — " +
            "never enter it to receive money. Verify the payee in your own UPI app before paying."
        val warning = if (hasUri) {
            "This message contains a UPI payment link. Tela will not open it. $advice"
        } else {
            "This message looks like a UPI payment request. $advice"
        }
        return UpiPaymentWarning(
            hasUpiUri = hasUri,
            amountLabel = amountLabel,
            payee = payee,
            reasons = reasons.ifEmpty { listOf("Payment-request wording in the message") },
            warning = warning,
        )
    }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
