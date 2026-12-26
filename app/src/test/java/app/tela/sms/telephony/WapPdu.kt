package app.tela.sms.telephony

import java.io.ByteArrayOutputStream

/**
 * Minimal WAP/WSP reader used only by tests to check that [MmsPdu] produces
 * bytes an MMS peer can parse. It mirrors the rules in AOSP's `PduParser`
 * (value-length, short-integer, long-integer, uintvar, text-string with the
 * 0x7F quote, quoted-string, encoded-string-value) without any Android code.
 */
object WapPdu {

    class ParsedPart(
        val contentType: String,
        val name: String?,
        val contentId: String?,
        val contentLocation: String?,
        val charset: Int?,
        val data: ByteArray,
    )

    class Parsed(
        val messageType: Int,
        val transactionId: String?,
        val mmsVersion: Int,
        val date: Long,
        val fromInsertAddressToken: Boolean,
        val from: String?,
        val to: List<String>,
        val subject: String?,
        val messageClass: Int,
        val bodyContentType: String,
        val startParam: String?,
        val parts: List<ParsedPart>,
    )

    private class Reader(val data: ByteArray) {
        var pos = 0

        fun read(): Int = if (pos < data.size) data[pos++].toInt() and 0xff else -1

        fun peek(): Int = if (pos < data.size) data[pos].toInt() and 0xff else -1

        fun take(count: Int): ByteArray {
            val slice = data.copyOfRange(pos, pos + count)
            pos += count
            return slice
        }

        fun unsignedInt(): Int {
            var result = 0
            var temp = read()
            while ((temp and 0x80) != 0) {
                result = (result shl 7) or (temp and 0x7f)
                temp = read()
            }
            return (result shl 7) or (temp and 0x7f)
        }

        fun valueLength(): Int {
            val first = read()
            return if (first <= 30) first else unsignedInt()
        }

        fun shortInteger(): Int = read() and 0x7f

        fun longInteger(): Long {
            val size = read()
            var value = 0L
            repeat(size) { value = (value shl 8) or (read().toLong() and 0xff) }
            return value
        }

        fun textString(): String {
            if (peek() == 0x7f) read() // quote octet
            val out = ByteArrayOutputStream()
            while (true) {
                val b = read()
                if (b == 0 || b == -1) break
                out.write(b)
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        }

        fun quotedString(): String {
            read() // 0x22
            val out = ByteArrayOutputStream()
            while (true) {
                val b = read()
                if (b == 0 || b == -1) break
                out.write(b)
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        }

        fun encodedString(): String {
            valueLength()
            shortInteger() // char-set
            return textString()
        }
    }

    fun parse(pdu: ByteArray): Parsed {
        val reader = Reader(pdu)
        var messageType = -1
        var transactionId: String? = null
        var mmsVersion = 0
        var date = 0L
        var fromInsertAddressToken = false
        var from: String? = null
        val to = mutableListOf<String>()
        var subject: String? = null
        var messageClass = 0
        var bodyContentType = ""
        var startParam: String? = null
        val parts = mutableListOf<ParsedPart>()

        while (reader.pos < reader.data.size) {
            val field = reader.read()
            when (field) {
                MmsPdu.FIELD_MESSAGE_TYPE -> messageType = reader.read()
                MmsPdu.FIELD_MMS_VERSION -> mmsVersion = reader.shortInteger()
                MmsPdu.FIELD_TRANSACTION_ID -> transactionId = reader.textString()
                MmsPdu.FIELD_DATE -> date = reader.longInteger()
                MmsPdu.FIELD_FROM -> {
                    reader.valueLength()
                    val token = reader.read()
                    if (token == MmsPdu.FROM_INSERT_ADDRESS_TOKEN) {
                        fromInsertAddressToken = true
                    } else {
                        from = reader.encodedString()
                    }
                }
                MmsPdu.FIELD_TO -> to += reader.encodedString()
                MmsPdu.FIELD_SUBJECT -> subject = reader.encodedString()
                MmsPdu.FIELD_MESSAGE_CLASS -> messageClass = reader.read()
                MmsPdu.FIELD_CONTENT_TYPE -> {
                    val length = reader.valueLength()
                    val start = reader.pos
                    bodyContentType = readContentType(reader)
                    val paramEnd = start + length
                    while (reader.pos < paramEnd) {
                        when (val code = reader.read()) {
                            MmsPdu.PART_DEP_START -> startParam = reader.textString()
                            MmsPdu.PART_CT_MR_TYPE -> reader.textString()
                            else -> error("unknown body content-type parameter 0x${code.toString(16)}")
                        }
                    }
                    val partCount = reader.unsignedInt()
                    repeat(partCount) {
                        val headerLength = reader.unsignedInt()
                        val dataLength = reader.unsignedInt()
                        val headersEnd = reader.pos + headerLength
                        val partLength = reader.valueLength()
                        val partStart = reader.pos
                        val contentType = readContentType(reader)
                        var name: String? = null
                        var charset: Int? = null
                        val partParamEnd = partStart + partLength
                        while (reader.pos < partParamEnd) {
                            when (val code = reader.read()) {
                                MmsPdu.PART_DEP_NAME -> name = reader.textString()
                                MmsPdu.PART_CHARSET -> charset = reader.shortInteger()
                                else -> error("unknown part parameter 0x${code.toString(16)}")
                            }
                        }
                        var contentId: String? = null
                        var contentLocation: String? = null
                        while (reader.pos < headersEnd) {
                            when (val code = reader.read()) {
                                MmsPdu.PART_CONTENT_ID -> contentId = reader.quotedString()
                                MmsPdu.PART_CONTENT_LOCATION -> contentLocation = reader.textString()
                                else -> error("unknown part header 0x${code.toString(16)}")
                            }
                        }
                        parts += ParsedPart(
                            contentType = contentType,
                            name = name,
                            contentId = contentId,
                            contentLocation = contentLocation,
                            charset = charset,
                            data = reader.take(dataLength),
                        )
                    }
                }
                else -> error("unknown header field 0x${field.toString(16)} at offset ${reader.pos - 1}")
            }
        }
        return Parsed(
            messageType = messageType,
            transactionId = transactionId,
            mmsVersion = mmsVersion,
            date = date,
            fromInsertAddressToken = fromInsertAddressToken,
            from = from,
            to = to,
            subject = subject,
            messageClass = messageClass,
            bodyContentType = bodyContentType,
            startParam = startParam,
            parts = parts,
        )
    }

    private fun readContentType(reader: Reader): String {
        val first = reader.peek()
        return if (first > 127) {
            val code = reader.shortInteger()
            MmsContentTypes.wellKnown.getOrNull(code) ?: "code:$code"
        } else {
            reader.textString()
        }
    }
}