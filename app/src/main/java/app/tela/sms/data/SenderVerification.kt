package app.tela.sms.data

/**
 * Detects when a message claims to be from a bank, government or well-known service
 * but the sender header/number does not match that identity. This is a local,
 * explainable signal — not proof, and not a cloud lookup.
 */
object SenderVerification {

    data class Result(
        val claimedIdentity: String?,
        val mismatch: Boolean,
        val reason: String?,
        val points: Int,
    ) {
        companion object {
            val NONE = Result(claimedIdentity = null, mismatch = false, reason = null, points = 0)
        }
    }

    private data class Identity(
        val name: String,
        val headerTokens: List<String>,
        val numberPrefixes: List<String> = emptyList(),
    )

    private val identities = listOf(
        Identity("SBI", listOf("SBI", "SBIINB", "STATEBANK")),
        Identity("HDFC Bank", listOf("HDFC", "HDFCBK")),
        Identity("ICICI Bank", listOf("ICICI", "ICICIB")),
        Identity("Axis Bank", listOf("AXIS", "AXISBK")),
        Identity("Kotak Bank", listOf("KOTAK", "KOTAKB")),
        Identity("PNB", listOf("PNB", "PNBBNK")),
        Identity("Bank of Baroda", listOf("BOB", "BOBBNK")),
        Identity("Canara Bank", listOf("CANARA", "CANBNK")),
        Identity("Airtel", listOf("AIRTEL")),
        Identity("Jio", listOf("JIO")),
        Identity("Vodafone Idea", listOf("VI", "VODAFN", "VODA")),
        Identity("IRCTC", listOf("IRCTC")),
        Identity("Paytm", listOf("PAYTM")),
        Identity("PhonePe", listOf("PHONEPE")),
        Identity("Amazon", listOf("AMAZON")),
        Identity("Flipkart", listOf("FLIPKART")),
    )

    /**
     * @param sender the sender header or number
     * @param body the message text
     * @return a mismatch result when the message claims an identity the sender does not match
     */
    fun analyze(sender: String, body: String): Result {
        if (body.isBlank()) return Result.NONE
        val text = body.lowercase()
        val senderUpper = sender.trim().uppercase()
        val header = DltHeaderParser.parse(senderUpper)

        for (identity in identities) {
            val claimsIdentity = text.contains(identity.name.lowercase()) ||
                identity.headerTokens.any { text.contains(it.lowercase()) }
            if (!claimsIdentity) continue

            // A DLT header that clearly belongs to this identity is a match.
            val headerMatches = header != null &&
                identity.headerTokens.any { header.entityCode.contains(it) || it.contains(header.entityCode) }
            if (headerMatches) continue

            // A sender that is literally the identity (e.g. "HDFCBANK") is a match.
            val senderMatches = identity.headerTokens.any { senderUpper.contains(it) }
            if (senderMatches) continue

            // The message claims this identity but the sender is a plain phone number
            // or an unrelated header — that is a mismatch.
            val isPhone = senderUpper.startsWith("+") || senderUpper.filter { it.isDigit() }.length >= 10
            if (isPhone || header == null) {
                return Result(
                    claimedIdentity = identity.name,
                    mismatch = true,
                    reason = "Claims to be ${identity.name} but the sender is not a verified ${identity.name} header",
                    points = 22,
                )
            }
        }
        return Result.NONE
    }
}
