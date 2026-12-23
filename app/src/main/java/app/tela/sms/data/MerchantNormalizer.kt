package app.tela.sms.data

/**
 * Groups merchant-name variants ("AMAZON", "Amazon Pay", "AMZN") into one canonical
 * merchant so the Ledger can show a single line per shop. Pure, on-device.
 */
object MerchantNormalizer {

    private val aliases: Map<String, String> = buildMap {
        put("AMAZON", "Amazon"); put("AMZN", "Amazon"); put("AMAZON PAY", "Amazon")
        put("FLIPKART", "Flipkart"); put("FKRT", "Flipkart")
        put("SWIGGY", "Swiggy"); put("ZOMATO", "Zomato")
        put("UBER", "Uber"); put("OLA", "Ola"); put("OLA CABS", "Ola")
        put("IRCTC", "IRCTC"); put("INDIGO", "IndiGo"); put("MAKE MY TRIP", "MakeMyTrip")
        put("NETFLIX", "Netflix"); put("PRIME VIDEO", "Prime Video"); put("HOTSTAR", "Hotstar")
        put("SPOTIFY", "Spotify"); put("YOUTUBE", "YouTube"); put("BOOK MY SHOW", "BookMyShow")
        put("PAYTM", "Paytm"); put("PHONE PE", "PhonePe"); put("PHONEPE", "PhonePe")
        put("GOOGLE PAY", "Google Pay"); put("GPAY", "Google Pay")
        put("BIG BASKET", "BigBasket"); put("BIGBASKET", "BigBasket"); put("BLINKIT", "Blinkit")
        put("ZEPTO", "Zepto"); put("DMART", "DMart"); put("RELIANCE DIGITAL", "Reliance Digital")
        put("MYNTRA", "Myntra"); put("AJIO", "Ajio"); put("MEESHO", "Meesho")
        put("APOLLO", "Apollo Pharmacy"); put("PHARMACY", "Pharmacy"); put("MEDICINE", "Medicine")
        put("AIRTEL", "Airtel"); put("JIO", "Jio"); put("VODAFONE", "Vodafone"); put("VI ", "Vi")
        put("BSNL", "BSNL"); put("ATM", "ATM"); put("CASH", "Cash")
    }

    /** Returns a canonical merchant name, or the trimmed original when unknown. */
    fun normalize(rawName: String): String {
        val cleaned = rawName.trim().replace(Regex("""\s+"""), " ")
        if (cleaned.isEmpty()) return cleaned
        val upper = cleaned.uppercase()
        aliases[upper]?.let { return it }
        // Try matching a known alias as a prefix (e.g. "AMAZON PRIME" -> "Amazon").
        aliases.forEach { (alias, canonical) ->
            if (upper.startsWith(alias.trim())) return canonical
        }
        // Title-case the original for readability.
        return cleaned.split(" ").joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    fun groupByMerchant(transactions: List<LedgerTransaction>): Map<String, List<LedgerTransaction>> =
        transactions.groupBy { normalize(it.title) }
}
