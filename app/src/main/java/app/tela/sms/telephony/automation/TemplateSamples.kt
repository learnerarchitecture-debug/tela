package app.tela.sms.telephony.automation

/** One ready-made reply sample in an Indian language. */
data class TemplateSample(
    val id: String,
    val language: String,
    val context: String,
    val body: String,
)

/**
 * Bundled regional reply samples for India. Bodies are plain text imported
 * into the user's Templates, where they can be edited; nothing is ever sent
 * until the user sends it. Samples avoid gendered verb forms where a neutral
 * phrasing exists.
 */
object TemplateSamples {

    val samples: List<TemplateSample> = listOf(
        // Hindi
        TemplateSample("hi-onway", "Hindi", "On the way", "मैं रास्ते में हूँ।"),
        TemplateSample("hi-late", "Hindi", "Running late", "मैं देर से पहुँच रहा/रही हूँ।"),
        TemplateSample("hi-agreed", "Hindi", "Agreed", "ठीक है, मिलते हैं।"),
        // Marathi
        TemplateSample("mr-onway", "Marathi", "On the way", "मी रस्त्यावर आहे."),
        TemplateSample("mr-late", "Marathi", "Running late", "थोडा उशीर होईल."),
        TemplateSample("mr-agreed", "Marathi", "Agreed", "ठीक आहे, भेटूया."),
        // Tamil
        TemplateSample("ta-onway", "Tamil", "On the way", "நான் வழியில் இருக்கிறேன்."),
        TemplateSample("ta-late", "Tamil", "Running late", "எனக்கு சற்று தாமதமாகிறது."),
        TemplateSample("ta-agreed", "Tamil", "Agreed", "சரி, சந்திப்போம்."),
        // Telugu
        TemplateSample("te-onway", "Telugu", "On the way", "నేను దారిలో ఉన్నాను."),
        TemplateSample("te-late", "Telugu", "Running late", "కొంచం ఆలస్యం అవుతోంది."),
        TemplateSample("te-agreed", "Telugu", "Agreed", "సరే, కలుద్దాం."),
        // Bengali
        TemplateSample("bn-onway", "Bengali", "On the way", "আমি পথে আছি."),
        TemplateSample("bn-late", "Bengali", "Running late", "একটু দেরি হয়ে যাবে."),
        TemplateSample("bn-agreed", "Bengali", "Agreed", "ঠিক আছে, দেখা হবে."),
        // Gujarati
        TemplateSample("gu-onway", "Gujarati", "On the way", "હું રસ્તામાં છું."),
        TemplateSample("gu-late", "Gujarati", "Running late", "થોડું મોડું થઈ જશે."),
        TemplateSample("gu-agreed", "Gujarati", "Agreed", "ઠીક છે, મળીએ છીએ."),
        // Kannada
        TemplateSample("kn-onway", "Kannada", "On the way", "ನಾನು ದಾರಿಯಲ್ಲಿ ಇದ್ದೇನೆ."),
        TemplateSample("kn-late", "Kannada", "Running late", "ಸ್ವಲ್ಪ ತಡವಾಗುತ್ತದೆ."),
        TemplateSample("kn-agreed", "Kannada", "Agreed", "ಸರಿ, ಭೇಟಿಯಾಗೋಣ."),
    )

    /** Languages in display order. */
    val languages: List<String> = samples.map { it.language }.distinct()

    fun forLanguage(language: String): List<TemplateSample> =
        samples.filter { it.language == language }
}