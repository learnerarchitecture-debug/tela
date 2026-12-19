package app.tela.sms.data

/**
 * Tela Shield — preview on-device rule engine.
 *
 * This is the deterministic first stage of the classifier described in the plan:
 * it runs locally, needs no network, and produces an explainable verdict. A compact
 * on-device ML model will be added behind the same ShieldEngine API for ambiguous
 * messages in a later milestone. Nothing in this class uploads or logs message text.
 */
data class ShieldVerdict(
    val category: TelaCategory,
    val confidence: Float,
    val reasons: List<String>,
    val isFlagged: Boolean,
)

object ShieldEngine {

    private const val FRAUD_THRESHOLD = 50
    private const val SPAM_THRESHOLD = 35

    private val urlRegex = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)
    private val shortLinkRegex = Regex(
        """https?://(?:bit\.ly|tinyurl\.com|t\.co|rb\.gy|is\.gd|shorturl\.at|cutt\.ly|bit\.do|ow\.ly|goo\.gl)/\S+""",
        RegexOption.IGNORE_CASE,
    )
    private val apkLinkRegex = Regex("""https?://\S+\.apk\b|install\s+(?:this\s+)?apk""", RegexOption.IGNORE_CASE)
    private val otpCodeRegex = Regex("""\b\d{4,8}\b""")
    private val otpCueRegex = Regex(
        """\botp\b|one[\s-]?time\s+password|verification\s+code|login\s+code|authentication\s+code|valid\s+for\s+\d+\s*(?:min|minute)""",
        RegexOption.IGNORE_CASE,
    )
    private val otpGuardrailRegex = Regex(
        """do\s+not\s+share|never\s+share|with\s+anyone|valid\s+for""",
        RegexOption.IGNORE_CASE,
    )
    private val dltHeaderRegex = Regex("""^(?:[A-Z]{2}-)?[A-Z0-9]{4,12}(?:-[PSTG])?$""")
    private val promoHeaderRegex = Regex("""^(?:AD|AX|BX|BX-|AD-).*""", RegexOption.IGNORE_CASE)

    private val fraudSignals: List<Pair<String, Int>> = listOf(
        "kyc" to 22,
        "disconnected" to 22,
        "disconnection" to 22,
        "electricity bill" to 22,
        "power will be" to 18,
        "digital arrest" to 30,
        "customs" to 18,
        "seized" to 18,
        "share otp" to 30,
        "share the otp" to 30,
        "otp with" to 20,
        "pin" to 12,
        "cvv" to 18,
        "urgent" to 12,
        "immediately" to 12,
        "today" to 8,
        "blocked" to 10,
        "suspend" to 12,
        "refund" to 10,
        "processing fee" to 25,
        "loan approved" to 20,
        "part-time job" to 22,
        "part time job" to 22,
        "work from home" to 14,
        "guaranteed returns" to 25,
        "investment" to 12,
        "stock tips" to 18,
        "ipo allotment" to 18,
        "lottery" to 25,
        "prize money" to 22,
        "gift card" to 14,
        "apk" to 22,
        "cbi" to 15,
        "arrest" to 15,
        "courier" to 8,
        "parcel" to 8,
        "army" to 8,
    )

    private val spamSignals: List<Pair<String, Int>> = listOf(
        "won" to 24,
        "winner" to 22,
        "congratulations" to 18,
        "free" to 16,
        "recharge" to 12,
        "reply yes" to 20,
        "claim" to 14,
        "cash prize" to 25,
        "lucky draw" to 25,
        "dth" to 8,
        "gift" to 10,
        "limited offer" to 12,
        "act now" to 12,
    )

    private val promotionSignals: List<String> = listOf(
        "sale", "off", "% off", "discount", "offer", "deal", "coupon", "shop now",
        "shop:", "subscribe", "festive", "midnight", "buy 1", "flat ", "save ",
        "exclusive", "launch", "store", "cashback",
    )

    private val transactionSignals: List<String> = listOf(
        "debited", "credited", "a/c", "account", "bal ", "balance", "txn", "upi",
        "pnr", "ticket booked", "booking confirmed", "out for delivery", "parcel",
        "order", "shipment", "invoice", "payment", "bill", "statement", "bank",
        "coach", "pnr", "delivery", "dispatched", "refund credited", "neft", "imps",
    )

    fun isLikelyHeader(sender: String): Boolean {
        val trimmed = sender.trim()
        return trimmed.isNotEmpty() && !trimmed.startsWith("+") && dltHeaderRegex.matches(trimmed)
    }

    fun isPromotionalHeader(sender: String): Boolean {
        val trimmed = sender.trim().uppercase()
        return trimmed.startsWith("AD-") || trimmed.startsWith("AD") && trimmed.length <= 8
    }

    fun classify(sender: String, body: String, isContact: Boolean = false): ShieldVerdict {
        val text = body.lowercase()
        val urls = urlRegex.findAll(body).map { it.value }.toList()
        val reasons = mutableListOf<String>()
        var fraudScore = 0

        val headerSender = isLikelyHeader(sender)
        val unknownSender = !isContact && !headerSender

        // Doorstep delivery codes are a normal India pattern: "share OTP with the delivery
        // agent at your door" from a registered header is transactional, not OTP theft.
        // It still trips fraud if links, APK installs or other scam signals are present.
        val legitimateDeliveryCode = headerSender &&
            otpCodeRegex.containsMatchIn(body) &&
            (text.contains("delivery agent") || text.contains("delivery partner") ||
                text.contains("delivery executive") || text.contains("at your door") ||
                text.contains("doorstep")) &&
            (text.contains("delivery") || text.contains("parcel") || text.contains("shipment"))

        // 1) Fraud / scam signals take priority over every other category.
        val matchedFraud = fraudSignals.filter { text.contains(it.first) }
        val effectiveFraud = if (legitimateDeliveryCode) {
            matchedFraud.filterNot { it.first in setOf("share otp", "share the otp", "otp with") }
        } else {
            matchedFraud
        }
        fraudScore += effectiveFraud.sumOf { it.second }
        if (effectiveFraud.isNotEmpty()) {
            reasons += fraudReasons(effectiveFraud.map { it.first })
        }
        if (shortLinkRegex.containsMatchIn(body)) {
            fraudScore += 26
            reasons += "Shortened link"
        }
        if (apkLinkRegex.containsMatchIn(body)) {
            fraudScore += 28
            reasons += "APK install link"
        }
        if (urls.isNotEmpty() && effectiveFraud.any { it.first in setOf("kyc", "kyc update", "disconnected", "disconnection", "electricity bill", "refund", "loan approved") }) {
            fraudScore += 12
        }
        if (unknownSender) {
            fraudScore += 10
            reasons += "Unknown sender"
        }
        if (effectiveFraud.isNotEmpty() && otpCodeRegex.containsMatchIn(body) && text.contains("share")) {
            fraudScore += 20
        }

        if (fraudScore >= FRAUD_THRESHOLD) {
            val ordered = (listOf("Shortened link", "APK install link", "Unknown sender") + reasons)
                .filter { it in reasons }
                .distinct()
            return ShieldVerdict(
                category = TelaCategory.FRAUD,
                confidence = (0.72f + fraudScore / 300f).coerceAtMost(0.98f),
                reasons = ordered.take(4),
                isFlagged = true,
            )
        }

        // 2) Transactional / service messages. Checked before OTP so delivery messages
        //    that include a doorstep code remain in Transactions.
        val matchedTransaction = transactionSignals.filter { text.contains(it) }.distinct()
        val strongTransaction = matchedTransaction.any {
            it in setOf(
                "debited", "credited", "a/c", "txn", "upi", "pnr", "ticket booked",
                "booking confirmed", "out for delivery", "shipment", "dispatched", "statement", "invoice",
            )
        }
        if (strongTransaction) {
            return ShieldVerdict(
                category = TelaCategory.TRANSACTIONS,
                confidence = 0.93f,
                reasons = listOf("Transactional update").ifEmpty { listOf("Account or service update") },
                isFlagged = false,
            )
        }

        // 3) OTP / verification codes.
        if (otpCueRegex.containsMatchIn(body) && otpCodeRegex.containsMatchIn(body)) {
            val reasons = buildList {
                add("One-time code detected")
                if (otpGuardrailRegex.containsMatchIn(body)) add("Never-share reminder")
                if (headerSender) add("Verified-style sender header")
            }
            return ShieldVerdict(
                category = TelaCategory.OTP,
                confidence = 0.97f,
                reasons = reasons,
                isFlagged = false,
            )
        }

        // 4) Spam — unsolicited prizes, freebies and high-pressure bulk offers.
        val matchedSpam = spamSignals.filter { text.contains(it.first) }
        var spamScore = matchedSpam.sumOf { it.second }
        if (isPromotionalHeader(sender)) spamScore += 14
        if (matchedSpam.isNotEmpty() && spamScore >= SPAM_THRESHOLD) {
            val spamReasons = buildList {
                if (matchedSpam.any { it.first in setOf("won", "winner", "congratulations", "cash prize", "lottery", "lucky draw") }) {
                    add("Prize or winner claim")
                }
                if (matchedSpam.any { it.first in setOf("free", "recharge", "dth", "gift", "claim") }) {
                    add("Freebie or recharge bait")
                }
                if (matchedSpam.any { it.first in setOf("reply yes", "act now", "limited offer") }) {
                    add("Pressure to respond")
                }
                if (isPromotionalHeader(sender)) add("Bulk promotional header")
            }
            return ShieldVerdict(
                category = TelaCategory.SPAM,
                confidence = (0.7f + spamScore / 200f).coerceAtMost(0.96f),
                reasons = spamReasons.distinct().take(4),
                isFlagged = true,
            )
        }

        // 5) Promotional / marketing messages.
        val matchedPromo = promotionSignals.filter { text.contains(it) }
        if (matchedPromo.isNotEmpty() || isPromotionalHeader(sender)) {
            val promoReasons = buildList {
                add("Promotional language")
                if (isPromotionalHeader(sender)) add("Promotional sender header")
                if (urls.isNotEmpty() && !shortLinkRegex.containsMatchIn(body)) add("Direct offer link")
            }
            return ShieldVerdict(
                category = TelaCategory.PROMOTIONS,
                confidence = 0.84f,
                reasons = promoReasons.distinct(),
                isFlagged = false,
            )
        }

        // 6) Personal by default.
        return ShieldVerdict(
            category = TelaCategory.PERSONAL,
            confidence = 0.80f,
            reasons = if (isContact) listOf("Saved contact") else listOf("No risk signals"),
            isFlagged = false,
        )
    }

    private fun fraudReasons(signals: List<String>): List<String> {
        val out = mutableListOf<String>()
        if (signals.any { it in setOf("kyc") }) out += "KYC update request"
        if (signals.any { it in setOf("disconnected", "disconnection", "electricity bill", "power will be") }) {
            out += "Disconnection threat"
        }
        if (signals.any { it in setOf("share otp", "share the otp", "otp with", "pin", "cvv") }) {
            out += "Asks for OTP / PIN"
        }
        if (signals.any { it in setOf("urgent", "immediately", "today", "blocked", "suspend") }) {
            out += "Urgency or threat"
        }
        if (signals.any { it in setOf("digital arrest", "cbi", "arrest", "customs", "seized") }) {
            out += "Impersonation or arrest threat"
        }
        if (signals.any { it in setOf("loan approved", "processing fee", "part-time job", "part time job", "investment", "guaranteed returns", "stock tips", "ipo allotment", "lottery", "prize money", "apk", "work from home", "gift card") }) {
            out += "Common Indian scam pattern"
        }
        if (signals.any { it in setOf("courier", "parcel", "army", "refund") }) {
            out += "Parcel / refund lure"
        }
        return out
    }
}

/** Picks the dominant inbox category for a thread. */
fun dominantCategory(messages: List<Message>): TelaCategory {
    val incoming = messages.filter { !it.isOutgoing }.map { it.category }
    return when {
        TelaCategory.FRAUD in incoming -> TelaCategory.FRAUD
        TelaCategory.SPAM in incoming -> TelaCategory.SPAM
        TelaCategory.TRANSACTIONS in incoming -> TelaCategory.TRANSACTIONS
        TelaCategory.PROMOTIONS in incoming -> TelaCategory.PROMOTIONS
        TelaCategory.OTP in incoming && incoming.all { it == TelaCategory.OTP } -> TelaCategory.OTP
        else -> TelaCategory.PERSONAL
    }
}
