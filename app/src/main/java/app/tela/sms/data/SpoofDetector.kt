package app.tela.sms.data

/**
 * Explainable sender-spoofing heuristics. These are risk signals, not proof: SMS
 * sender IDs can be spoofed, and a phone number can legitimately message about a
 * bank or government service. The detector only combines a claimed identity with
 * behaviour that is inconsistent with that identity.
 */
object SpoofDetector {

    data class Result(
        val score: Int,
        val reasons: List<String>,
        val hard: Boolean,
    ) {
        companion object {
            val NONE = Result(score = 0, reasons = emptyList(), hard = false)
        }
    }

    private val otpCodeRegex = Regex("""\b\d{4,8}\b""")

    private val institutionPhrases = listOf(
        "reserve bank of india" to "RBI",
        "rbi" to "RBI",
        "income tax department" to "Income Tax Department",
        "incometax" to "Income Tax Department",
        "income tax" to "Income Tax Department",
        "aadhaar update" to "UIDAI / Aadhaar",
        "aadhaar seeding" to "UIDAI / Aadhaar",
        "uidai" to "UIDAI",
        "cyber crime" to "Cyber-crime police",
        "cyber cell" to "Cyber-crime police",
        "digital arrest" to "Police / court",
        "enforcement directorate" to "Enforcement Directorate",
        "customs department" to "Customs",
        "cbi" to "CBI",
        "supreme court" to "Court",
        "police complaint" to "Police",
        "fir filed" to "Police",
    )

    private val credentialAskPatterns = listOf(
        "share otp", "share the otp", "enter otp", "otp to verify",
        "share upi pin", "enter upi pin", "upi pin", "cvv", "card details",
        "share screen", "screen sharing", "install apk", "anydesk", "teamviewer",
    )

    private val brandAliases = mapOf(
        "sbi" to setOf("sbi", "state bank of india"),
        "hdfc bank" to setOf("hdfc bank", "hdfc"),
        "icici bank" to setOf("icici bank", "icici"),
        "axis bank" to setOf("axis bank", "axis"),
        "kotak mahindra bank" to setOf("kotak mahindra bank", "kotak bank", "kotak"),
        "pnb" to setOf("pnb", "punjab national bank"),
        "bank of baroda" to setOf("bank of baroda", "bob"),
        "canara bank" to setOf("canara bank", "canara"),
        "yes bank" to setOf("yes bank", "yes"),
        "idfc first bank" to setOf("idfc first bank", "idfc"),
        "airtel" to setOf("airtel"),
        "jio" to setOf("jio"),
        "vi" to setOf("vi", "vodafone idea", "vodafone"),
        "irctc" to setOf("irctc"),
        "indigo" to setOf("indigo", "indiGo"),
    )

    fun analyze(sender: String, body: String, isContact: Boolean = false): Result {
        if (body.isBlank()) return Result.NONE
        val text = body.lowercase()
        val header = DltHeaderParser.parse(sender)
        val reasons = mutableListOf<String>()
        var score = 0
        var hard = false

        val firstLink = LinkDetector.findAll(body).firstOrNull()
        val linkBrand = firstLink?.let { LinkShield.brandForUrl(it.url) }
        val linkOfficial = firstLink?.let { LinkShield.check(it.url, body).isOfficialDomain } == true

        // Doorstep delivery codes from a registered header are a normal India pattern:
        // "Share OTP with the delivery agent at your door" is transactional, not spoof.
        val legitimateDeliveryCode = header != null &&
            otpCodeRegex.containsMatchIn(body) &&
            (text.contains("delivery agent") || text.contains("delivery partner") ||
                text.contains("delivery executive") || text.contains("at your door") ||
                text.contains("doorstep")) &&
            (text.contains("delivery") || text.contains("parcel") || text.contains("shipment"))

        // 1) A DLT/company header names a brand, but the only link is not that brand's
        //    official domain. This is a strong impersonation signal.
        if (header?.brand != null && firstLink != null && !linkOfficial) {
            val sameBrand = linkBrand != null && brandNamesMatch(header.brand, linkBrand)
            if (!sameBrand) {
                score += 30
                hard = true
                reasons += "Sender claims ${header.brand} but the link is not its official domain"
            }
        }

        // 2) A plain phone number (not a saved contact) impersonating an institution
        //    while asking for credentials or pressing the user to act.
        val institution = institutionPhrases.firstOrNull { text.contains(it.first) }?.second
        val looksLikePhone = !ShieldEngine.isLikelyHeader(sender)
        val asksForCredentials = credentialAskPatterns.any { text.contains(it) }
        if (institution != null && looksLikePhone && !isContact && asksForCredentials) {
            score += 30
            hard = true
            reasons += "Phone number impersonates $institution and asks for credentials"
        } else if (institution != null && looksLikePhone && !isContact &&
            (text.contains("urgent") || text.contains("immediately") || text.contains("blocked") ||
                text.contains("suspend") || text.contains("arrest"))
        ) {
            score += 20
            reasons += "Phone number impersonates $institution"
        }

        // 3) A company header asking for OTP/PIN/remote access is not a normal service
        //    pattern, even when the sender name looks legitimate. Doorstep delivery
        //      OTP sharing from a registered header is exempted.
        if (header != null && asksForCredentials && !isContact && !legitimateDeliveryCode) {
            score += 18
            reasons += "Company header asks for OTP, PIN or remote access"
        }

        // 4) The message claims to be from a brand, but the link host belongs to a
        //    different official brand.
        val claimedBrand = officialBrandClaimedInText(text)
        if (claimedBrand != null && linkBrand != null && !linkOfficial &&
            !brandNamesMatch(claimedBrand, linkBrand)
        ) {
            score += 24
            hard = true
            reasons += "Message claims $claimedBrand but links to $linkBrand, not its official site"
        }

        return Result(
            score = score.coerceAtMost(60),
            reasons = reasons.distinct(),
            hard = hard,
        )
    }

    private fun officialBrandClaimedInText(lowerText: String): String? {
        val known = listOf(
            "sbi" to "SBI", "state bank of india" to "SBI",
            "hdfc" to "HDFC Bank", "icici" to "ICICI Bank", "axis bank" to "Axis Bank",
            "kotak" to "Kotak Mahindra Bank", "pnb" to "PNB", "punjab national bank" to "PNB",
            "bank of baroda" to "Bank of Baroda", "canara" to "Canara Bank",
            "yes bank" to "Yes Bank", "idfc" to "IDFC FIRST Bank",
            "airtel" to "Airtel", "jio" to "Jio", "vodafone" to "Vodafone Idea",
            "irctc" to "IRCTC", "paytm" to "Paytm", "phonepe" to "PhonePe",
            "amazon" to "Amazon", "flipkart" to "Flipkart",
        )
        return known.firstOrNull { lowerText.contains(it.first) }?.second
    }

    private fun brandNamesMatch(left: String, right: String): Boolean {
        if (left.equals(right, ignoreCase = true)) return true
        val leftNames = brandAliases[left.lowercase()] ?: setOf(left.lowercase())
        val rightNames = brandAliases[right.lowercase()] ?: setOf(right.lowercase())
        return leftNames.any { leftName ->
            rightNames.any { rightName ->
                leftName.contains(rightName) || rightName.contains(leftName)
            }
        }
    }
}