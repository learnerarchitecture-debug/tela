package app.tela.sms.data

enum class DltHeaderKind(val label: String) {
    PROMOTIONAL("Promotional header style"),
    SERVICE("Service header style"),
    UNKNOWN("DLT-style header"),
}

data class DltHeaderInfo(
    val sender: String,
    val prefix: String,
    val entityCode: String,
    val kind: DltHeaderKind,
    val brand: String?,
)

/**
 * Heuristic parser for TRAI DLT-style alphanumeric sender IDs such as VM-HDFCBK or
 * AD-KALAKRT. This is an explainable signal only: SMS sender IDs can be spoofed, so it
 * must never be presented as cryptographic sender verification.
 */
object DltHeaderParser {

    private val headerRegex = Regex("""^([A-Za-z]{2})-([A-Za-z0-9]{4,12})$""")
    private val promotionalPrefixes = setOf("AD", "AX", "BX")

    private val brandCodes = mapOf(
        "HDFCBK" to "HDFC Bank",
        "HDFC" to "HDFC Bank",
        "SBIINB" to "SBI",
        "SBI" to "SBI",
        "ICICIB" to "ICICI Bank",
        "ICICI" to "ICICI Bank",
        "AXISBK" to "Axis Bank",
        "AXIS" to "Axis Bank",
        "KOTAKB" to "Kotak Mahindra Bank",
        "PNBBNK" to "Punjab National Bank",
        "PNB" to "Punjab National Bank",
        "YESBNK" to "Yes Bank",
        "IDFCFB" to "IDFC FIRST Bank",
        "BOBBNK" to "Bank of Baroda",
        "CANBNK" to "Canara Bank",
        "UNIONB" to "Union Bank of India",
        "BOIIND" to "Bank of India",
        "AIRTEL" to "Airtel",
        "JIO" to "Jio",
        "VODAFN" to "Vi",
        "VODA" to "Vi",
        "IRCTC" to "IRCTC",
        "INDIGO" to "IndiGo",
    )

    fun parse(sender: String): DltHeaderInfo? {
        val trimmed = sender.trim().uppercase()
        val match = headerRegex.matchEntire(trimmed) ?: return null
        val prefix = match.groupValues[1]
        val entity = match.groupValues[2]
        val kind = when {
            prefix in promotionalPrefixes -> DltHeaderKind.PROMOTIONAL
            else -> DltHeaderKind.UNKNOWN
        }
        return DltHeaderInfo(
            sender = trimmed,
            prefix = prefix,
            entityCode = entity,
            kind = kind,
            brand = brandCodes[entity] ?: brandCodes.entries.firstOrNull { entity.startsWith(it.key) }?.value,
        )
    }
}
