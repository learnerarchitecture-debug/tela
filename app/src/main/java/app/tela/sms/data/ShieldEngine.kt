package app.tela.sms.data

/**
 * How eagerly Tela Shield flags a message. Thresholds shift together so the
 * user can trade false positives for fewer missed risks without any cloud model.
 */
enum class ShieldSensitivity(
    val key: String,
    val label: String,
    val description: String,
    val fraudDelta: Int,
    val spamDelta: Int,
) {
    LOW(
        key = "low",
        label = "Low",
        description = "Fewer alerts: only high-confidence fraud and spam are flagged.",
        fraudDelta = 20,
        spamDelta = 15,
    ),
    BALANCED(
        key = "balanced",
        label = "Balanced",
        description = "Recommended: flags strong fraud and spam signals.",
        fraudDelta = 0,
        spamDelta = 0,
    ),
    STRICT(
        key = "strict",
        label = "Strict",
        description = "More alerts: flags weaker risk signals too, so expect more false positives.",
        fraudDelta = -15,
        spamDelta = -12,
    );

    companion object {
        fun fromKey(raw: String?): ShieldSensitivity =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: BALANCED
    }
}

/**
 * Tela Shield — on-device classifier.
 *
 * Deterministic rules inspect the sender header and message text locally and
 * produce an explainable verdict. On top of the fixed Indian scam/spam signals,
 * the engine uses an encrypted, on-device [AdaptiveShieldProfile] built from the
 * user's own Trust / Block / reply choices. Nothing in this class uploads or logs
 * message text, and learned signals are bounded so hard fraud signals still win.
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

    // Hard fraud signals cannot be talked down by learned trust unless the sender
    // is explicitly marked trusted in SenderOverrides.
    private val hardFraudSignals = setOf(
        "share otp", "share the otp", "otp with", "share otp code", "cvv", "upi pin",
        "share upi pin", "apk", "share screen", "screen sharing", "anydesk", "teamviewer",
        "quick support", "digital arrest", "kyc update", "kyc expired", "kyc expiry",
    )

    private val fraudSignals: List<Pair<String, Int>> = listOf(
        // KYC / account-block scams
        "kyc update" to 24,
        "kyc expired" to 24,
        "kyc expiry" to 24,
        "update your kyc" to 24,
        "kyc" to 22,
        "sim will be blocked" to 24,
        "sim card blocked" to 24,
        "sim blocked" to 20,
        "account will be blocked" to 22,
        "disconnected" to 22,
        "disconnection" to 22,
        "electricity bill" to 22,
        "power will be" to 18,
        "power cut" to 12,
        "bijli" to 12,
        "gas subsidy" to 14,
        "pm kisan" to 12,
        "pension" to 8,
        // Impersonation / digital arrest
        "digital arrest" to 30,
        "enforcement directorate" to 22,
        "customs" to 18,
        "seized" to 18,
        "drugs" to 15,
        "cbi" to 15,
        "arrest" to 15,
        "police complaint" to 18,
        "fir filed" to 16,
        "warrant" to 16,
        "court notice" to 14,
        "income tax" to 12,
        "courier" to 8,
        "parcel" to 8,
        "army" to 8,
        // Credential / OTP theft
        "share otp" to 30,
        "share the otp" to 30,
        "share otp code" to 30,
        "otp with" to 20,
        "share upi pin" to 30,
        "upi pin" to 20,
        "enter upi pin" to 28,
        "pin" to 12,
        "cvv" to 18,
        "card details" to 18,
        "share screen" to 28,
        "screen sharing" to 28,
        "anydesk" to 28,
        "teamviewer" to 28,
        "quick support" to 24,
        // Urgency
        "urgent" to 12,
        "immediately" to 12,
        "today" to 8,
        "blocked" to 10,
        "suspend" to 12,
        "expires today" to 14,
        // Money / job / investment scams
        "refund" to 10,
        "tax refund" to 16,
        "gst refund" to 16,
        "e-challan" to 18,
        "challan" to 10,
        "processing fee" to 25,
        "loan approved" to 20,
        "instant loan" to 16,
        "part-time job" to 22,
        "part time job" to 22,
        "work from home" to 14,
        "earn from home" to 18,
        "daily income" to 18,
        "prepaid task" to 22,
        "online task" to 18,
        "complete tasks" to 18,
        "like and subscribe" to 18,
        "telegram" to 12,
        "guaranteed returns" to 25,
        "double your money" to 28,
        "investment" to 12,
        "trading" to 10,
        "forex" to 14,
        "crypto" to 14,
        "usdt" to 20,
        "stock tips" to 18,
        "ipo allotment" to 18,
        "lottery" to 25,
        "prize money" to 22,
        "kbc" to 18,
        "gift card" to 14,
        "scan qr" to 22,
        "qr code" to 14,
        "sextortion" to 25,
        "morphed" to 18,
        "apk" to 22,
        "army officer" to 16,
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
        if (DltHeaderParser.parse(trimmed)?.kind == DltHeaderKind.PROMOTIONAL) return true
        return trimmed.startsWith("AD-") || (trimmed.startsWith("AD") && trimmed.length <= 8)
    }

    fun classify(
        sender: String,
        body: String,
        isContact: Boolean = false,
        adaptive: AdaptiveShieldProfile = AdaptiveShieldProfile.EMPTY,
        sensitivity: ShieldSensitivity = ShieldSensitivity.BALANCED,
    ): ShieldVerdict {
        val fraudThreshold = FRAUD_THRESHOLD + sensitivity.fraudDelta
        val spamThreshold = SPAM_THRESHOLD + sensitivity.spamDelta
        val text = body.lowercase()
        val reasons = mutableListOf<String>()
        var fraudScore = 0

        val headerSender = isLikelyHeader(sender)
        val unknownSender = !isContact && !headerSender
        val promoHeader = isPromotionalHeader(sender)
        val linkReport = LinkRiskAnalyzer.analyze(body)
        val adaptiveAdjustment = adaptive.adjustmentFor(sender, body)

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
        if (linkReport.score > 0) {
            fraudScore += linkReport.score
            reasons += linkReport.reasons
        }
        // When this is a doorstep delivery code from a registered header, "share OTP"
        // is expected and should not count as fraud. Filter those blocklist matches out.
        val blocklistMatches = if (legitimateDeliveryCode) {
            ScamBlocklist.match(sender, body).filterNot { it.reason.contains("otp", ignoreCase = true) }
        } else {
            ScamBlocklist.match(sender, body)
        }
        if (blocklistMatches.isNotEmpty()) {
            fraudScore += blocklistMatches.sumOf { it.points }
            reasons += blocklistMatches.map { it.reason }
        }
        val spoof = SpoofDetector.analyze(sender, body, isContact)
        if (spoof.score > 0) {
            fraudScore += spoof.score
            reasons += spoof.reasons
        }
        // A message that claims a bank/government identity from a sender that does not
        // match is an impersonation signal (not proof).
        val verification = SenderVerification.analyze(sender, body)
        if (verification.mismatch && verification.points > 0) {
            fraudScore += verification.points
            verification.reason?.let { reasons += it }
        }
        if (linkReport.urls.isNotEmpty() && effectiveFraud.any {
                it.first in setOf("kyc", "kyc update", "disconnected", "disconnection", "electricity bill", "refund", "loan approved")
            }
        ) {
            fraudScore += 12
        }
        if (unknownSender) {
            fraudScore += 10
            reasons += "Unknown sender"
        }
        if (effectiveFraud.isNotEmpty() && otpCodeRegex.containsMatchIn(body) && text.contains("share")) {
            fraudScore += 20
        }

        val hardFraud = linkReport.score >= 20 ||
            blocklistMatches.any { it.hard } ||
            spoof.hard ||
            effectiveFraud.any { it.first in hardFraudSignals }
        val adaptiveDelta = when {
            adaptiveAdjustment.total > 0 -> adaptiveAdjustment.total
            hardFraud -> 0
            else -> adaptiveAdjustment.total
        }
        val effectiveFraudScore = (fraudScore + adaptiveDelta).coerceAtLeast(0)
        if (adaptiveDelta > 0 && adaptiveAdjustment.positiveReasons.isNotEmpty()) {
            reasons += adaptiveAdjustment.positiveReasons
        }

        if (effectiveFraudScore >= fraudThreshold) {
            val ordered = (
                listOf("Shortened link", "APK install link", "Unknown sender") + reasons
                ).filter { it in reasons }.distinct()
            return ShieldVerdict(
                category = TelaCategory.FRAUD,
                confidence = (0.72f + effectiveFraudScore / 300f).coerceAtMost(0.98f),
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
                reasons = listOf("Transactional update"),
                isFlagged = false,
            )
        }

        // 3) OTP / verification codes.
        if (otpCueRegex.containsMatchIn(body) && otpCodeRegex.containsMatchIn(body)) {
            val otpReasons = buildList {
                add("One-time code detected")
                if (otpGuardrailRegex.containsMatchIn(body)) add("Never-share reminder")
                if (headerSender) add("DLT-style sender header")
            }
            return ShieldVerdict(
                category = TelaCategory.OTP,
                confidence = 0.97f,
                reasons = otpReasons,
                isFlagged = false,
            )
        }

        // 4) Spam — unsolicited prizes, freebies and high-pressure bulk offers.
        val matchedSpam = spamSignals.filter { text.contains(it.first) }
        var spamScore = matchedSpam.sumOf { it.second }
        if (promoHeader) spamScore += 14
        if (matchedSpam.isNotEmpty() || promoHeader) {
            val spamDelta = adaptiveAdjustment.total
            val effectiveSpamScore = (spamScore + spamDelta).coerceAtLeast(0)
            if (effectiveSpamScore >= spamThreshold) {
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
                    if (promoHeader) add("Bulk promotional header")
                    if (spamDelta > 0) addAll(adaptiveAdjustment.positiveReasons)
                }
                return ShieldVerdict(
                    category = TelaCategory.SPAM,
                    confidence = (0.7f + effectiveSpamScore / 200f).coerceAtMost(0.96f),
                    reasons = spamReasons.distinct().take(4),
                    isFlagged = true,
                )
            }
        }

        // 5) Promotional / marketing messages.
        val matchedPromo = promotionSignals.filter { text.contains(it) }
        if (matchedPromo.isNotEmpty() || promoHeader) {
            val promoReasons = buildList {
                add("Promotional language")
                if (promoHeader) add("Promotional sender header")
                if (linkReport.urls.isNotEmpty() && "Shortened link" !in linkReport.reasons) add("Direct offer link")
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
        if (signals.any { it in setOf("kyc", "kyc update", "kyc expired", "kyc expiry", "update your kyc") }) out += "KYC update request"
        if (signals.any {
                it in setOf(
                    "disconnected", "disconnection", "electricity bill", "power will be",
                    "power cut", "bijli", "gas subsidy", "pm kisan", "pension",
                    "sim will be blocked", "sim card blocked", "sim blocked", "account will be blocked",
                )
            }
        ) {
            out += "Disconnection or block threat"
        }
        if (signals.any {
                it in setOf(
                    "share otp", "share the otp", "share otp code", "otp with", "share upi pin",
                    "upi pin", "enter upi pin", "pin", "cvv", "card details",
                )
            }
        ) {
            out += "Asks for OTP / PIN"
        }
        if (signals.any { it in setOf("urgent", "immediately", "today", "blocked", "suspend", "expires today") }) {
            out += "Urgency or threat"
        }
        if (signals.any {
                it in setOf(
                    "digital arrest", "cbi", "arrest", "customs", "seized", "drugs",
                    "enforcement directorate", "police complaint", "fir filed", "warrant",
                    "court notice", "income tax", "army", "army officer",
                )
            }
        ) {
            out += "Impersonation or arrest threat"
        }
        if (signals.any {
                it in setOf(
                    "share screen", "screen sharing", "anydesk", "teamviewer", "quick support",
                    "scan qr", "qr code", "sextortion", "morphed",
                )
            }
        ) {
            out += "Remote access or QR scam"
        }
        if (signals.any {
                it in setOf(
                    "loan approved", "instant loan", "processing fee", "part-time job", "part time job",
                    "investment", "guaranteed returns", "double your money", "stock tips", "ipo allotment",
                    "lottery", "prize money", "apk", "work from home", "earn from home", "daily income",
                    "prepaid task", "online task", "complete tasks", "like and subscribe", "telegram",
                    "trading", "forex", "crypto", "usdt", "gift card", "kbc",
                )
            }
        ) {
            out += "Common Indian scam pattern"
        }
        if (signals.any { it in setOf("courier", "parcel", "refund", "tax refund", "gst refund", "e-challan", "challan") }) {
            out += "Parcel or refund lure"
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
