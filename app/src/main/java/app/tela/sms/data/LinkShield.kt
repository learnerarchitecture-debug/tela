package app.tela.sms.data

import java.net.URI
import java.net.URLDecoder

/** Tela Shield's plain-language verdict for a link found in an SMS. */
enum class LinkVerdict(val label: String) {
    PHISHING("Likely phishing"),
    SPAM("Looks like spam"),
    GENUINE("Looks genuine"),
}

/**
 * Result of checking one link's text and the message around it. Pure data so the
 * check stays on-device and unit-testable; no network request is ever made.
 */
data class LinkSafetyReport(
    val verdict: LinkVerdict,
    val score: Int,
    val domain: String,
    val url: String,
    val reasons: List<String>,
    val warning: String,
    val isOfficialDomain: Boolean,
)

/**
 * Offline phishing / spam link checker used before opening links in SMS.
 *
 * Tela Shield inspects the link text, its host and the message wording on the device.
 * It never opens, resolves, fetches or uploads the URL, so the verdict is an explainable
 * risk opinion (phishing, spam or no strong signals), not a guarantee about the website.
 */
object LinkShield {

    private const val PHISHING_THRESHOLD = 30
    private const val SPAM_THRESHOLD = 24

    private const val PHISHING_WARNING =
        "Tela Shield thinks this link is likely phishing. It could steal your OTP, bank " +
            "details or install a harmful app. Do not open it unless you are sure."
    private const val SPAM_WARNING =
        "Tela Shield thinks this link is spam or a marketing lure. Open it only if you " +
            "trust the sender."
    private const val GENUINE_WARNING =
        "Tela Shield found no strong phishing or spam signals in the link text. This check " +
            "runs offline on your phone and cannot guarantee a site is safe."

    private data class OfficialBrand(
        val name: String,
        val tokens: List<String>,
        val domains: List<String>,
    )

    private data class Signal(val reason: String, val points: Int)

    private val officialBrands = listOf(
        OfficialBrand(
            name = "SBI",
            tokens = listOf("sbi", "onlinesbi", "sbicard", "statebank"),
            domains = listOf(
                "sbi.co.in", "onlinesbi.sbi", "onlinesbi.com", "sbicard.com",
                "sbisecurities.in", "statebankofindia.com",
            ),
        ),
        OfficialBrand(
            name = "HDFC Bank",
            tokens = listOf("hdfc", "hdfcbank"),
            domains = listOf(
                "hdfcbank.com", "hdfc.com", "hdfcbank.net", "hdfcsec.com",
                "hdfclife.com", "hdfcmutualfund.com",
            ),
        ),
        OfficialBrand(
            name = "ICICI Bank",
            tokens = listOf("icici"),
            domains = listOf(
                "icicibank.com", "icicibank.co.in", "icicidirect.com", "icicilombard.com",
                "iciciprulife.com", "iciciamc.com",
            ),
        ),
        OfficialBrand(
            name = "Axis Bank",
            tokens = listOf("axis", "axisbank"),
            domains = listOf("axisbank.com", "axisbank.co.in", "axismf.com"),
        ),
        OfficialBrand(
            name = "Kotak Mahindra Bank",
            tokens = listOf("kotak"),
            domains = listOf("kotak.com", "kotakbank.com", "kotaksec.com", "kotakmf.com"),
        ),
        OfficialBrand(
            name = "PNB",
            tokens = listOf("pnb"),
            domains = listOf("pnbindia.in", "pnbindia.com", "pnb.bank.in"),
        ),
        OfficialBrand(
            name = "Bank of Baroda",
            tokens = listOf("bankofbaroda"),
            domains = listOf("bankofbaroda.in", "bankofbaroda.com"),
        ),
        OfficialBrand(
            name = "Canara Bank",
            tokens = listOf("canara"),
            domains = listOf("canarabank.com", "canarabank.in"),
        ),
        OfficialBrand(
            name = "Yes Bank",
            tokens = listOf("yesbank"),
            domains = listOf("yesbank.in"),
        ),
        OfficialBrand(
            name = "IDFC FIRST Bank",
            tokens = listOf("idfc", "idfcfirst"),
            domains = listOf("idfcfirstbank.com", "idfcbank.com"),
        ),
        OfficialBrand(
            name = "Paytm",
            tokens = listOf("paytm"),
            domains = listOf("paytm.com", "paytmbank.com", "paytmmall.com", "paytm.in"),
        ),
        OfficialBrand(
            name = "PhonePe",
            tokens = listOf("phonepe"),
            domains = listOf("phonepe.com"),
        ),
        OfficialBrand(
            name = "Google Pay",
            tokens = listOf("gpay", "googlepay"),
            domains = listOf("google.com", "google.co.in"),
        ),
        OfficialBrand(
            name = "Google",
            tokens = listOf("google"),
            domains = listOf("google.com", "google.co.in"),
        ),
        OfficialBrand(
            name = "Amazon",
            tokens = listOf("amazon", "amzn"),
            domains = listOf("amazon.in", "amazon.com", "amazon.co.uk", "amzn.in", "amzn.to", "amzn.eu"),
        ),
        OfficialBrand(
            name = "Flipkart",
            tokens = listOf("flipkart", "fkrt"),
            domains = listOf("flipkart.com", "fkrt.it"),
        ),
        OfficialBrand(
            name = "Myntra",
            tokens = listOf("myntra"),
            domains = listOf("myntra.com", "myntra.in"),
        ),
        OfficialBrand(
            name = "Netflix",
            tokens = listOf("netflix"),
            domains = listOf("netflix.com"),
        ),
        OfficialBrand(
            name = "IRCTC",
            tokens = listOf("irctc"),
            domains = listOf("irctc.co.in", "irctc.com", "irctc.gov.in"),
        ),
        OfficialBrand(
            name = "Income Tax Department",
            tokens = listOf("incometax"),
            domains = listOf("incometax.gov.in", "incometaxindia.gov.in"),
        ),
        OfficialBrand(
            name = "UIDAI",
            tokens = listOf("uidai", "aadhaar"),
            domains = listOf("uidai.gov.in"),
        ),
        OfficialBrand(
            name = "NPCI",
            tokens = listOf("npci"),
            domains = listOf("npci.org.in"),
        ),
        OfficialBrand(
            name = "India Post",
            tokens = listOf("indiapost"),
            domains = listOf("indiapost.gov.in", "indiapost.com"),
        ),
        OfficialBrand(
            name = "Airtel",
            tokens = listOf("airtel"),
            domains = listOf("airtel.in", "airtel.com"),
        ),
        OfficialBrand(
            name = "Jio",
            tokens = listOf("jio", "jiomart"),
            domains = listOf("jio.com", "jiomart.com", "jiocinema.com", "jiosaavn.com"),
        ),
        OfficialBrand(
            name = "Vodafone Idea",
            tokens = listOf("vodafone", "myvi"),
            domains = listOf("myvi.in", "vodafone.in", "vi.in"),
        ),
        OfficialBrand(
            name = "Zomato",
            tokens = listOf("zomato"),
            domains = listOf("zomato.com"),
        ),
        OfficialBrand(
            name = "Swiggy",
            tokens = listOf("swiggy"),
            domains = listOf("swiggy.com"),
        ),
        OfficialBrand(
            name = "WhatsApp",
            tokens = listOf("whatsapp"),
            domains = listOf("whatsapp.com", "wa.me"),
        ),
        OfficialBrand(
            name = "Telegram",
            tokens = listOf("telegram"),
            domains = listOf("telegram.org", "t.me"),
        ),
        OfficialBrand(
            name = "YouTube",
            tokens = listOf("youtube", "youtu"),
            domains = listOf("youtube.com", "youtu.be"),
        ),
        OfficialBrand(
            name = "LinkedIn",
            tokens = listOf("linkedin", "lnkd"),
            domains = listOf("linkedin.com", "lnkd.in"),
        ),
        OfficialBrand(
            name = "PayPal",
            tokens = listOf("paypal"),
            domains = listOf("paypal.com", "paypal.me"),
        ),
        OfficialBrand(
            name = "Microsoft",
            tokens = listOf("microsoft"),
            domains = listOf("microsoft.com", "microsoftonline.com", "live.com", "office.com"),
        ),
        OfficialBrand(
            name = "Apple",
            tokens = listOf("apple", "icloud"),
            domains = listOf("apple.com", "icloud.com"),
        ),
        OfficialBrand(
            name = "Facebook",
            tokens = listOf("facebook", "instagram"),
            domains = listOf("facebook.com", "fb.com", "instagram.com"),
        ),
        OfficialBrand(
            name = "X",
            tokens = emptyList(),
            domains = listOf("x.com", "twitter.com"),
        ),
    )

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd", "shorturl.at", "cutt.ly",
        "bit.do", "ow.ly", "goo.gl", "rebrand.ly", "s.id", "tiny.cc", "t.ly", "bl.ink",
        "shorturl.com", "clck.ru", "v.gd", "shorte.st", "adf.ly", "bc.vc", "soo.gd",
        "surl.li",
    )

    private val suspiciousTlds = setOf(
        "xyz", "top", "click", "link", "online", "site", "live", "icu", "buzz", "rest",
        "fit", "shop", "club", "work", "monster", "quest", "cfd", "sbs", "cyou", "lol",
        "loan", "download", "stream", "gq", "tk", "ml", "cf", "zip", "mov", "cam", "bar",
        "casa", "support",
    )

    private val riskyFileExtensions = listOf(
        ".apk", ".apks", ".xapk", ".exe", ".scr", ".bat", ".msi",
    )

    private val ipv4Regex = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")
    private val userInfoRegex = Regex("""^[a-zA-Z][a-zA-Z0-9+.\-]*://[^/?#]*@""")

    private val urlPhishWords = listOf(
        "kyc", "login", "signin", "verify", "verification", "netbanking", "wallet",
        "password", "passwd", "otp", "pin", "update", "account", "accounts", "secure",
        "security", "banking", "bank", "aadhaar", "blocked", "suspend", "suspended",
        "refund", "reward", "rewards", "claim", "prize", "lottery", "gift", "free",
    )

    private val urlSpamWords = listOf(
        "offer", "offers", "deal", "deals", "sale", "discount", "coupon", "free", "prize",
        "gift", "cashback", "recharge", "claim", "reward", "rewards", "winner", "lottery",
        "shop", "buy", "dhamaka", "bumper",
    )

    private val bodyPhishCues = listOf(
        "kyc", "share otp", "share the otp", "otp with", "share otp code", "upi pin", "cvv",
        "card details", "account will be blocked", "sim will be blocked", "sim blocked",
        "disconnected", "electricity bill", "digital arrest", "loan approved",
        "processing fee", "lottery", "prize money", "guaranteed returns", "double your money",
        "work from home", "part-time job", "part time job", "refund", "e-challan",
        "scan qr", "qr code", "apk", "update your kyc", "update kyc", "verify your account",
        "install this", "install the app", "download the app", "account suspended",
        "account blocked", "click here", "click the link", "dear customer", "dear user",
    )

    private val bodySpamWords = listOf(
        "congratulations", "congrats", "winner", "won", "lottery", "lucky draw", "cash prize",
        "prize", "prizes", "free", "gift", "gifts", "cashback", "offer", "offers", "sale",
        "sales", "discount", "discounts", "coupon", "coupons", "limited offer",
        "limited time", "act now", "reply yes", "claim", "recharge", "dhamaka", "bumper",
        "deal", "deals", "shop now", "subscribe", "exclusive",
    )

    private val urgencyRegex = Regex(
        """\b(urgent|urgently|immediately|expires today|expiring today|last chance|final warning|act fast|within 24 hours|within 2 hours)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** Checks one link, optionally with the SMS body around it for context. */
    fun check(url: String, body: String = ""): LinkSafetyReport {
        val normalized = normalizeUrl(url)
        val uri = runCatching { URI(normalized) }.getOrNull()
        val host = (uri?.host ?: LinkDetector.domainOf(normalized)).lowercase().trimEnd('.')
        val scheme = normalized.substringBefore("://", "").lowercase()
        val http = scheme == "http"
        val official = matchOfficial(host)
        val impersonated = if (official == null) matchImpersonation(host) else null

        val rawIp = ipv4Regex.matches(host) || host.startsWith("[") || host.contains(':')
        val punycode = host.split('.').any { it.startsWith("xn--") }
        val userInfo = userInfoRegex.containsMatchIn(normalized)
        val port = uri?.port ?: -1
        val unusualPort = port != -1 && port != 80 && port != 443
        val fileExtension = riskyExtension(normalized)

        val phish = mutableListOf<Signal>()
        val spam = mutableListOf<Signal>()

        // Structural signals are checked even on official domains.
        if (userInfo) phish += Signal("Uses @ to hide the real website address", 40)
        if (punycode) phish += Signal("Lookalike domain (punycode)", 38)
        if (fileExtension != null) {
            val label = if (fileExtension.startsWith(".apk")) {
                "App download link ($fileExtension)"
            } else {
                "Direct file download link ($fileExtension)"
            }
            phish += Signal(label, 38)
        }
        if (rawIp) phish += Signal("Raw IP address instead of a domain", 34)
        if (unusualPort) phish += Signal("Uses an unusual network port", 8)
        if (http) phish += Signal("Unencrypted link (http)", 6)

        if (official == null) {
            if (impersonated != null) {
                phish += Signal("Imitates ${impersonated.name} but is not its official domain", 40)
            }
            if (isShortener(host)) {
                phish += Signal("Shortened link hides the real destination", 12)
                spam += Signal("Shortened link hides the real destination", 24)
            }
            suspiciousTld(host)?.let { tld ->
                spam += Signal("Risky domain ending (.$tld)", 26)
                phish += Signal("Risky domain ending (.$tld)", 6)
            }

            val decoded = runCatching { URLDecoder.decode(normalized, "UTF-8") }
                .getOrDefault(normalized)
                .lowercase()
            val urlText = decoded.substringAfter("://").replace(Regex("""[^a-z0-9]+"""), " ")
            val phishTokens = matchedTokens(urlText, urlPhishWords)
            if (phishTokens.isNotEmpty()) {
                phish += Signal(
                    "Sensitive words in link: ${phishTokens.take(4).joinToString(", ")}",
                    (phishTokens.size * 8).coerceAtMost(16),
                )
            }
            val spamTokens = matchedTokens(urlText, urlSpamWords)
            if (spamTokens.isNotEmpty()) {
                spam += Signal(
                    "Promotional words in link: ${spamTokens.take(4).joinToString(", ")}",
                    (spamTokens.size * 8).coerceAtMost(16),
                )
            }

            val lowerBody = body.lowercase()
            if (lowerBody.isNotBlank()) {
                val bodyPhish = matchedPhrases(lowerBody, bodyPhishCues)
                if (bodyPhish.isNotEmpty()) {
                    phish += Signal(
                        "Scam wording in message: ${bodyPhish.take(2).joinToString(", ")}",
                        (bodyPhish.size * 14).coerceAtMost(28),
                    )
                }
                if (urgencyRegex.containsMatchIn(lowerBody)) {
                    phish += Signal("Urgency or threat in the message", 6)
                }
                val bodySpam = bodySpamWords.filter { containsWord(lowerBody, it) }
                val distinctSpam = bodySpam.filter { word ->
                    bodySpam.none { other -> other.length > word.length && other.contains(word) }
                }
                if (distinctSpam.isNotEmpty()) {
                    spam += Signal(
                        "Promotional or prize wording in message: ${distinctSpam.take(3).joinToString(", ")}",
                        (distinctSpam.size * 8).coerceAtMost(24),
                    )
                }
            }
        }

        val phishScore = phish.sumOf { it.points }
        val spamScore = spam.sumOf { it.points }
        val verdict = when {
            phishScore >= PHISHING_THRESHOLD -> LinkVerdict.PHISHING
            spamScore >= SPAM_THRESHOLD -> LinkVerdict.SPAM
            else -> LinkVerdict.GENUINE
        }
        val reasons = when (verdict) {
            LinkVerdict.PHISHING -> (phish.sortedByDescending { it.points } + spam.sortedByDescending { it.points })
                .map { it.reason }
                .distinct()
                .take(5)
            LinkVerdict.SPAM -> (spam.sortedByDescending { it.points } + phish.sortedByDescending { it.points })
                .map { it.reason }
                .distinct()
                .take(5)
            LinkVerdict.GENUINE -> buildList {
                if (official != null) {
                    add("Official ${official.name} domain")
                } else {
                    add("No strong phishing or spam signals found")
                }
                if (http) add("Unencrypted link (http)")
                if (unusualPort) add("Uses an unusual network port")
            }.distinct()
        }
        val warning = when (verdict) {
            LinkVerdict.PHISHING -> PHISHING_WARNING
            LinkVerdict.SPAM -> SPAM_WARNING
            LinkVerdict.GENUINE -> GENUINE_WARNING
        }
        return LinkSafetyReport(
            verdict = verdict,
            score = maxOf(phishScore, spamScore),
            domain = host,
            url = normalized,
            reasons = reasons,
            warning = warning,
            isOfficialDomain = official != null,
        )
    }

    /** Public name of the official brand for a URL, or null when the host is unknown. */
    fun brandForUrl(url: String): String? {
        val host = hostOf(url)
        return matchOfficial(host)?.name
    }

    /** Public name of the official brand for an email-style or bare domain, or null. */
    fun brandForDomain(domain: String): String? = matchOfficial(domain.lowercase().trimEnd('.'))?.name

    private fun hostOf(url: String): String {
        val normalized = normalizeUrl(url)
        val uri = runCatching { URI(normalized) }.getOrNull()
        return (uri?.host ?: LinkDetector.domainOf(normalized)).lowercase().trimEnd('.')
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
            trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
            else -> "https://$trimmed"
        }
    }

    private fun matchOfficial(host: String): OfficialBrand? = officialBrands.firstOrNull { brand ->
        brand.domains.any { domain -> host == domain || host.endsWith(".$domain") }
    }

    private fun matchImpersonation(host: String): OfficialBrand? {
        val labels = host.split('.', '-', '_').filter { it.isNotEmpty() }
        return officialBrands.firstOrNull { brand ->
            brand.tokens.any { token ->
                token.length >= 3 && labels.any { label ->
                    label == token || label.startsWith(token)
                }
            }
        }
    }

    private fun isShortener(host: String): Boolean =
        shorteners.any { host == it || host.endsWith(".$it") }

    private fun suspiciousTld(host: String): String? {
        val tld = host.substringAfterLast('.', "")
        return tld.takeIf { it.isNotEmpty() && it in suspiciousTlds }
    }

    private fun riskyExtension(normalized: String): String? {
        val path = normalized.substringAfter("://", normalized)
            .substringAfter('/', "")
            .substringBefore('?')
            .substringBefore('#')
            .lowercase()
        return riskyFileExtensions.firstOrNull { path.endsWith(it) }
    }

    private fun matchedTokens(lowerText: String, words: List<String>): List<String> {
        val tokens = lowerText.split(Regex("""[^a-z0-9]+""")).filter { it.isNotEmpty() }.toSet()
        return words.filter { it in tokens }.distinct()
    }

    private fun matchedPhrases(lowerText: String, phrases: List<String>): List<String> {
        val hits = phrases.filter { lowerText.contains(it) }
        return hits.filter { hit ->
            hits.none { other -> other.length > hit.length && other.contains(hit) }
        }.distinct()
    }

    private fun containsWord(lowerText: String, word: String): Boolean =
        Regex("""(?<![a-z0-9])${Regex.escape(word)}(?![a-z0-9])""").containsMatchIn(lowerText)
}
