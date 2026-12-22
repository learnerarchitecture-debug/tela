package app.tela.sms.data

/**
 * A small, curated offline list of widely reported Indian SMS fraud patterns.
 *
 * This is a deterministic heuristic, not a trained model and not a complete threat
 * feed. It only contains high-confidence phrases used in common KYC, OTP, digital
 * arrest, parcel, loan, job, investment and UPI scams. It never fetches or uploads
 * anything; matching happens on the phone.
 */
object ScamBlocklist {

    data class Match(
        val reason: String,
        val points: Int,
        val hard: Boolean = false,
    )

    private data class Pattern(
        val phrase: String,
        val reason: String,
        val points: Int,
        val hard: Boolean = false,
    )

    private val patterns = listOf(
        Pattern("digital arrest", "Known digital-arrest scam", 34, true),
        Pattern("cyber crime cell", "Fake cyber-crime cell claim", 28),
        Pattern("cyber cell", "Fake cyber-crime cell claim", 22),
        Pattern("income tax refund", "Income-tax refund lure", 24),
        Pattern("gst refund", "GST refund lure", 22),
        Pattern("parcel seized", "Parcel-seizure scam", 26),
        Pattern("courier parcel", "Courier parcel lure", 16),
        Pattern("parcel detained", "Parcel-seizure scam", 24),
        Pattern("customs notice", "Fake customs notice", 24),
        Pattern("kyc expired", "KYC expiry threat", 28, true),
        Pattern("kyc will be blocked", "KYC block threat", 28, true),
        Pattern("kyc pending", "KYC pressure tactic", 20),
        Pattern("sim will be blocked", "SIM block threat", 26, true),
        Pattern("sim deactivated", "SIM deactivation threat", 24),
        Pattern("electricity bill disconnected", "Electricity disconnection threat", 24),
        Pattern("share otp", "Asks you to share an OTP", 34, true),
        Pattern("share the otp", "Asks you to share an OTP", 34, true),
        Pattern("otp to verify", "OTP verification bait", 22),
        Pattern("share upi pin", "Asks for a UPI PIN", 34, true),
        Pattern("enter upi pin", "Asks for a UPI PIN", 30, true),
        Pattern("upi pin to receive", "Fake receive-money UPI trick", 30, true),
        Pattern("receive money enter pin", "Fake receive-money UPI trick", 30, true),
        Pattern("pay processing fee", "Advance-fee scam", 30),
        Pattern("processing fee before", "Advance-fee scam", 28),
        Pattern("loan without collateral", "Fake no-check loan lure", 16),
        Pattern("loan approved instantly", "Instant-loan lure", 22),
        Pattern("loan app install", "Loan app install lure", 24),
        Pattern("part-time job", "Part-time job scam", 22),
        Pattern("work from home daily", "Work-from-home income scam", 22),
        Pattern("earn daily income", "Daily-income scam", 24),
        Pattern("daily income guaranteed", "Daily-income scam", 26),
        Pattern("investment guaranteed returns", "Guaranteed-return investment scam", 28),
        Pattern("double your money", "Money-doubling scam", 28),
        Pattern("trading signals", "Trading-signal scam", 20),
        Pattern("stock tips", "Stock-tip scam", 20),
        Pattern("forex signals", "Forex-signal scam", 22),
        Pattern("crypto investment", "Crypto investment scam", 22),
        Pattern("usdt transfer", "USDT transfer scam", 24),
        Pattern("install apk", "Side-load APK request", 30, true),
        Pattern("video call apk", "Video-call APK scam", 30, true),
        Pattern("anydesk", "Remote-access app request", 28, true),
        Pattern("teamviewer", "Remote-access app request", 28, true),
        Pattern("share screen", "Screen-sharing scam request", 30, true),
        Pattern("quick support", "Quick-support scam", 24),
        Pattern("selected lucky draw", "Lucky-draw lure", 26),
        Pattern("winner selected", "Prize-winner lure", 24),
        Pattern("cash prize", "Cash-prize lure", 24),
        Pattern("lottery prize money", "Lottery-prize lure", 26),
        Pattern("kbc lottery", "KBC lottery lure", 22),
        Pattern("claim your reward", "Reward-claim lure", 20),
        Pattern("aadhaar linking", "Aadhaar-linking lure", 24),
        Pattern("aadhaar will be deactivated", "Aadhaar deactivation threat", 26),
        Pattern("pan link", "PAN-link lure", 20),
        Pattern("e-waybill suspended", "E-waybill suspension threat", 22),
        Pattern("account compromised", "Account-compromise threat", 24),
        Pattern("verify your account now", "Account-verification threat", 24),
        Pattern("click to update", "Pressure to click an update link", 18),
    )

    /** Returns the curated patterns present in the message, de-duplicated by reason. */
    fun match(sender: String, body: String): List<Match> {
        val text = body.lowercase()
        if (text.isBlank()) return emptyList()
        val hits = patterns.filter { text.contains(it.phrase) }
        return hits
            .distinctBy { it.reason }
            .sortedByDescending { it.points }
            .map { Match(reason = it.reason, points = it.points, hard = it.hard) }
    }

    fun score(sender: String, body: String): Int = match(sender, body).sumOf { it.points }
    fun isHard(sender: String, body: String): Boolean = match(sender, body).any { it.hard }
}