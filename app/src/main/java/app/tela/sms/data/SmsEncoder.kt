package app.tela.sms.data

import kotlin.math.ceil

enum class SmsEncoding(val label: String) {
    GSM7("GSM-7"),
    UNICODE("Unicode"),
}

data class SmsEncodingInfo(
    val encoding: SmsEncoding,
    val length: Int,
    val parts: Int,
    val segmentSize: Int,
    val usedInPart: Int,
    val remainingInPart: Int,
)

/**
 * Counts SMS parts using GSM 03.38 (160 chars, or 153 per part when concatenated)
 * and UCS-2/Unicode (70 UTF-16 code units, or 67 per part). GSM extension characters
 * count as two septets.
 */
object SmsEncoder {

    private val gsmBasic = buildSet {
        for (code in 0x20..0x7E) add(code.toChar())
        add('\n')
        add('\r')
        add('\u000C') // form feed
        add('\u0000')
        add('\u0003')
        add('\u0004')
        add('\u001A')
        add('\u001B')
        add('@')
        add('£')
        add('$')
        add('¥')
        add('è')
        add('é')
        add('ù')
        add('ì')
        add('ò')
        add('Ç')
        add('Ø')
        add('ø')
        add('Å')
        add('å')
        add('Δ')
        add('Φ')
        add('Γ')
        add('Λ')
        add('Ω')
        add('Π')
        add('Ψ')
        add('Σ')
        add('Θ')
        add('Ξ')
        add('Æ')
        add('æ')
        add('ß')
        add('É')
        add('¤')
        add('¡')
        add('Ä')
        add('Ö')
        add('Ñ')
        add('Ü')
        add('§')
        add('¿')
        add('ä')
        add('ö')
        add('ñ')
        add('ü')
        add('à')
    }

    // Characters in the GSM 03.38 extension table cost two septets.
    private val gsmExtended = setOf('^', '{', '}', '\\', '[', '~', ']', '|', '€', '\u000C')

    fun analyze(text: String): SmsEncodingInfo {
        if (text.isEmpty()) {
            return SmsEncodingInfo(
                encoding = SmsEncoding.GSM7,
                length = 0,
                parts = 0,
                segmentSize = 160,
                usedInPart = 0,
                remainingInPart = 160,
            )
        }
        var gsm = true
        var gsmLength = 0
        for (char in text) {
            if (char in gsmExtended) {
                gsmLength += 2
            } else if (char in gsmBasic) {
                gsmLength += 1
            } else {
                gsm = false
                break
            }
        }
        if (gsm) {
            val parts = if (gsmLength <= 160) 1 else ceil(gsmLength / 153.0).toInt()
            val segmentSize = if (parts == 1) 160 else 153
            val used = if (parts == 1) gsmLength else ((gsmLength - 1) % segmentSize) + 1
            return SmsEncodingInfo(
                encoding = SmsEncoding.GSM7,
                length = gsmLength,
                parts = parts,
                segmentSize = segmentSize,
                usedInPart = used.coerceAtMost(segmentSize),
                remainingInPart = (segmentSize - used).coerceAtLeast(0),
            )
        }
        val unicodeLength = text.length // UTF-16 code units, 2 for surrogate pairs
        val parts = if (unicodeLength <= 70) 1 else ceil(unicodeLength / 67.0).toInt()
        val segmentSize = if (parts == 1) 70 else 67
        val used = if (parts == 1) unicodeLength else ((unicodeLength - 1) % segmentSize) + 1
        return SmsEncodingInfo(
            encoding = SmsEncoding.UNICODE,
            length = unicodeLength,
            parts = parts,
            segmentSize = segmentSize,
            usedInPart = used.coerceAtMost(segmentSize),
            remainingInPart = (segmentSize - used).coerceAtLeast(0),
        )
    }
}
