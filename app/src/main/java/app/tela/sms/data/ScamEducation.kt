package app.tela.sms.data

/**
 * Short, plain-English "how this scam works" cards shown when Shield flags a message.
 * Pure static content bundled in the app — no network, no cloud.
 */
object ScamEducation {

    data class Card(
        val id: String,
        val title: String,
        val howItWorks: String,
        val whatToDo: String,
        val keywords: List<String>,
    )

    val cards = listOf(
        Card(
            id = "kyc",
            title = "KYC / account-block scam",
            howItWorks = "A fake KYC or account-block threat pressures you to click a link and enter personal details or an OTP.",
            whatToDo = "Do not click. Your bank or Aadhaar provider never asks for an OTP by SMS. Verify in the official app.",
            keywords = listOf("kyc", "account will be blocked", "sim will be blocked", "update your kyc"),
        ),
        Card(
            id = "otp",
            title = "OTP / UPI PIN theft",
            howItWorks = "The message asks you to share an OTP, UPI PIN or CVV, often claiming a refund or verification.",
            whatToDo = "Never share an OTP, UPI PIN or CVV with anyone. Real banks and UPI apps never ask for them over SMS.",
            keywords = listOf("share otp", "upi pin", "cvv", "enter otp"),
        ),
        Card(
            id = "digital-arrest",
            title = "Digital arrest / impersonation",
            howItWorks = "Someone impersonates police, a court or an agency and threatens 'digital arrest' to frighten you into paying.",
            whatToDo = "Police and courts never arrest over SMS or video call. Hang up and call 1930 to verify.",
            keywords = listOf("digital arrest", "cyber crime", "enforcement directorate", "arrest"),
        ),
        Card(
            id = "loan",
            title = "Loan / advance-fee scam",
            howItWorks = "An 'instant loan' offer asks for a processing fee or personal details before any money is sent.",
            whatToDo = "Never pay a fee to receive a loan. Use only RBI-registered lenders and apps.",
            keywords = listOf("loan approved", "processing fee", "instant loan", "loan app"),
        ),
        Card(
            id = "job",
            title = "Work-from-home / task scam",
            howItWorks = "A 'daily income' or part-time task offer asks you to pay to unlock tasks or referrals.",
            whatToDo = "Real jobs do not ask you to pay to work. Ignore and report to 1909.",
            keywords = listOf("work from home", "daily income", "part-time job", "earn from home"),
        ),
        Card(
            id = "investment",
            title = "Investment / trading scam",
            howItWorks = "Guaranteed returns, doubling money or 'stock tips' lure you into a fake investment platform.",
            whatToDo = "No legitimate investment guarantees returns. Verify with SEBI-registered advisers only.",
            keywords = listOf("guaranteed returns", "double your money", "stock tips", "trading signals"),
        ),
        Card(
            id = "apk",
            title = "Malicious APK / remote-access scam",
            howItWorks = "You are asked to install an APK or a remote-access app (AnyDesk, TeamViewer) to 'verify' or receive a refund.",
            whatToDo = "Do not install unknown APKs or grant remote access. They can read OTPs and drain accounts.",
            keywords = listOf("install apk", "anydesk", "teamviewer", "share screen", "video call apk"),
        ),
        Card(
            id = "parcel",
            title = "Parcel / customs seizure scam",
            howItWorks = "A 'parcel seized by customs' or 'courier detained' message pressures you to pay a fake fine.",
            whatToDo = "Courier companies do not ask for fines by SMS. Contact the official courier service directly.",
            keywords = listOf("parcel seized", "customs", "courier parcel", "parcel detained"),
        ),
    )

    /** Returns cards whose keywords appear in the message body. */
    fun cardsFor(body: String): List<Card> {
        val text = body.lowercase()
        if (text.isBlank()) return emptyList()
        return cards.filter { card -> card.keywords.any { text.contains(it) } }
    }

    fun cardFor(id: String): Card? = cards.firstOrNull { it.id == id }
}
