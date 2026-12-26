package app.tela.sms.telephony

import java.io.ByteArrayOutputStream

/**
 * Pure Kotlin composer for the MMS `m-send-req` PDU that Android's system MMS
 * service uploads to the carrier MMSC.
 *
 * The byte layout mirrors AOSP's `PduComposer` (WAP-230 / OMA-TS-MMS-ENC) so the
 * platform's own `PduParser` accepts it:
 *
 * ```
 * X-Mms-Message-Type   0x8C 0x80            (Send-req)
 * X-Mms-Transaction-ID 0x98 <text-string>
 * X-Mms-MMS-Version    0x8D <short-int 1.2>
 * X-Mms-Date           0x85 <long-integer>
 * X-Mms-From           0x89 <value-length 0x81 | value-length 0x80 + encoded-string>
 * X-Mms-To             0x97 <encoded-string>   (one per recipient)
 * X-Mms-Message-Class  0x8A 0x80            (personal)
 * X-Mms-Subject        0x96 <encoded-string>   (optional)
 * Content-Type         0x84 <value-length [0xB3 params...]> <uintvar parts> <parts...>
 * ```
 *
 * Every part is `[uintvar headerLength][uintvar dataLength][headers][data]`, where
 * the headers are a value-length wrapped content-type (with optional name and
 * charset parameters) followed by optional Content-Id and Content-Location.
 *
 * This file has no Android imports on purpose: the encoding rules are unit tested
 * without a device (see `MmsPduTest`).
 */
object MmsPdu {

    // ---- PDU header field codes (PduHeaders) ----
    const val FIELD_BCC = 0x81
    const val FIELD_CC = 0x82
    const val FIELD_CONTENT_TYPE = 0x84
    const val FIELD_DATE = 0x85
    const val FIELD_DELIVERY_REPORT = 0x86
    const val FIELD_EXPIRY = 0x88
    const val FIELD_FROM = 0x89
    const val FIELD_MESSAGE_CLASS = 0x8A
    const val FIELD_MESSAGE_TYPE = 0x8C
    const val FIELD_MMS_VERSION = 0x8D
    const val FIELD_PRIORITY = 0x8F
    const val FIELD_READ_REPORT = 0x90
    const val FIELD_SUBJECT = 0x96
    const val FIELD_TO = 0x97
    const val FIELD_TRANSACTION_ID = 0x98

    // ---- Header values ----
    const val MESSAGE_TYPE_SEND_REQ = 0x80
    const val MMS_VERSION_1_2 = 0x12
    const val FROM_ADDRESS_PRESENT_TOKEN = 0x80
    const val FROM_INSERT_ADDRESS_TOKEN = 0x81
    const val MESSAGE_CLASS_PERSONAL = 0x80
    const val VALUE_RELATIVE_TOKEN = 0x81

    // ---- Part header codes (PduPart) ----
    const val PART_CHARSET = 0x81
    const val PART_DEP_NAME = 0x85
    const val PART_CT_MR_TYPE = 0x89
    const val PART_DEP_START = 0x8A
    const val PART_CONTENT_LOCATION = 0x8E
    const val PART_CONTENT_ID = 0xC0

    // ---- WSP primitives ----
    private const val TEXT_MAX = 127
    private const val QUOTE = 0x7F
    private const val LENGTH_QUOTE = 31
    private const val SHORT_LENGTH_MAX = 30
    private const val QUOTED_STRING_FLAG = 0x22
    private const val END_STRING_FLAG = 0x00

    /** IANA MIBEnum for UTF-8, the charset MMS clients understand for text. */
    const val CHARSET_UTF8 = 106

    /** Hard ceiling for one composed PDU. Carriers reject far smaller messages. */
    const val MAX_PDU_BYTES = 590 * 1024

    /** Safety cap on recipients so a bad address list cannot build a huge PDU. */
    const val MAX_RECIPIENTS = 10

    /**
     * Validates a request before composing. Returns null when the request is safe
     * to send, otherwise a short technical reason the caller can surface.
     */
    fun validate(request: MmsSendRequest): String? {
        if (request.transactionId.isBlank()) return "Transaction id is missing."
        if (request.dateSeconds <= 0L) return "Message date is missing."
        if (request.to.isEmpty()) return "Add a phone number before sending."
        if (request.to.size > MAX_RECIPIENTS) return "Too many recipients for one MMS."
        if (request.to.any { it.isBlank() }) return "A recipient address is empty."
        if (request.parts.isEmpty()) return "An MMS needs at least one part."
        var total = 0L
        request.parts.forEachIndexed { index, part ->
            if (part.contentType.isBlank()) return "Part $index has no content type."
            val named = !part.name.isNullOrBlank() ||
                !part.contentLocation.isNullOrBlank() ||
                !part.filename.isNullOrBlank()
            if (!named) return "Part $index has no name."
            if (part.data.isEmpty()) return "Part $index is empty."
            total += part.data.size
            if (total > MAX_PDU_BYTES) return "This MMS is too large for the phone network."
        }
        return null
    }

    /** Composes the Send-req PDU bytes. Throws [IllegalArgumentException] when invalid. */
    fun compose(request: MmsSendRequest): ByteArray {
        validate(request)?.let { throw IllegalArgumentException(it) }
        val out = ByteArrayOutputStream()
        writeSendReqHeaders(out, request)
        writeBody(out, request.parts)
        return out.toByteArray()
    }

    private fun writeSendReqHeaders(out: ByteArrayOutputStream, request: MmsSendRequest) {
        // X-Mms-Message-Type: Send-req
        out.write(FIELD_MESSAGE_TYPE)
        out.write(MESSAGE_TYPE_SEND_REQ)

        // X-Mms-Transaction-ID
        out.write(FIELD_TRANSACTION_ID)
        writeTextString(out, request.transactionId.toByteArray(Charsets.US_ASCII))

        // X-Mms-MMS-Version (1.2)
        out.write(FIELD_MMS_VERSION)
        writeShortInteger(out, MMS_VERSION_1_2)

        // X-Mms-Date (seconds since epoch, as a WAP long-integer)
        out.write(FIELD_DATE)
        writeLongInteger(out, request.dateSeconds)

        // X-Mms-From: insert-address-token unless the caller supplies an MSISDN.
        out.write(FIELD_FROM)
        val from = request.from?.trim().orEmpty()
        if (from.isEmpty()) {
            out.write(1)
            out.write(FROM_INSERT_ADDRESS_TOKEN)
        } else {
            val buffer = ByteArrayOutputStream()
            buffer.write(FROM_ADDRESS_PRESENT_TOKEN)
            writeEncodedString(buffer, CHARSET_UTF8, from.toByteArray(Charsets.UTF_8))
            writeValueLength(out, buffer.size().toLong())
            out.write(buffer.toByteArray())
        }

        // X-Mms-To: one encoded-string per recipient.
        request.to.forEach { recipient ->
            out.write(FIELD_TO)
            writeEncodedString(out, CHARSET_UTF8, recipient.trim().toByteArray(Charsets.UTF_8))
        }

        // X-Mms-Message-Class: personal.
        out.write(FIELD_MESSAGE_CLASS)
        out.write(request.messageClassOctet)

        // X-Mms-Subject (optional).
        request.subject?.trim()?.takeIf { it.isNotEmpty() }?.let { subject ->
            out.write(FIELD_SUBJECT)
            writeEncodedString(out, CHARSET_UTF8, subject.toByteArray(Charsets.UTF_8))
        }
    }

    private fun writeBody(out: ByteArrayOutputStream, parts: List<MmsPart>) {
        // Content-Type header value: multipart/related plus the first part's parameters.
        out.write(FIELD_CONTENT_TYPE)
        val header = ByteArrayOutputStream()
        writeShortInteger(header, MmsContentTypes.codeOf(MmsContentTypes.MULTIPART_RELATED) ?: error("unknown body type"))
        val first = parts.first()
        first.contentId?.trim()?.takeIf { it.isNotEmpty() }?.let { contentId ->
            header.write(PART_DEP_START)
            writeTextString(header, wrapAngleBrackets(contentId).toByteArray(Charsets.UTF_8))
        }
        header.write(PART_CT_MR_TYPE)
        writeTextString(header, first.contentType.toByteArray(Charsets.UTF_8))
        writeValueLength(out, header.size().toLong())
        out.write(header.toByteArray())

        // Part count, then each part.
        writeUintvar(out, parts.size.toLong())
        parts.forEach { part -> writePart(out, part) }
    }

    private fun writePart(out: ByteArrayOutputStream, part: MmsPart) {
        // Content-type parameter block: content-type value, name, optional charset.
        val contentTypeBlock = ByteArrayOutputStream()
        val code = MmsContentTypes.codeOf(part.contentType)
        if (code != null) {
            writeShortInteger(contentTypeBlock, code)
        } else {
            writeTextString(contentTypeBlock, part.contentType.toByteArray(Charsets.UTF_8))
        }

        // name parameter: name, then filename, then content-location (first wins).
        val name = part.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: part.filename?.trim()?.takeIf { it.isNotEmpty() }
            ?: part.contentLocation?.trim()?.takeIf { it.isNotEmpty() }
            ?: error("part has no name")
        contentTypeBlock.write(PART_DEP_NAME)
        writeTextString(contentTypeBlock, name.toByteArray(Charsets.UTF_8))

        // Optional charset parameter (text parts).
        part.charset?.takeIf { it != 0 }?.let { charset ->
            contentTypeBlock.write(PART_CHARSET)
            writeShortInteger(contentTypeBlock, charset)
        }

        // Full part header section: value-length wrapped content-type, then
        // Content-Id and Content-Location. Its length is the part headerLength.
        val headers = ByteArrayOutputStream()
        writeValueLength(headers, contentTypeBlock.size().toLong())
        headers.write(contentTypeBlock.toByteArray())
        part.contentId?.trim()?.takeIf { it.isNotEmpty() }?.let { contentId ->
            headers.write(PART_CONTENT_ID)
            writeQuotedString(headers, wrapAngleBrackets(contentId).toByteArray(Charsets.UTF_8))
        }
        part.contentLocation?.trim()?.takeIf { it.isNotEmpty() }?.let { location ->
            headers.write(PART_CONTENT_LOCATION)
            writeTextString(headers, location.toByteArray(Charsets.UTF_8))
        }

        // A part is [uintvar headerLength][uintvar dataLength][headers][data].
        writeUintvar(out, headers.size().toLong())
        writeUintvar(out, part.data.size.toLong())
        out.write(headers.toByteArray())
        out.write(part.data)
    }

    // ---- WSP encoding primitives (ported from AOSP PduComposer) ----

    /** Short-integer: 0-127 stored in one octet with the high bit set. */
    internal fun writeShortInteger(out: ByteArrayOutputStream, value: Int) {
        out.write((value or 0x80) and 0xff)
    }

    /** Short-length: an octet in 0-30. */
    internal fun writeShortLength(out: ByteArrayOutputStream, value: Int) {
        require(value in 0..SHORT_LENGTH_MAX) { "short length out of range: $value" }
        out.write(value)
    }

    /** Long-integer: short-length byte count followed by big-endian octets. */
    internal fun writeLongInteger(out: ByteArrayOutputStream, value: Long) {
        require(value >= 0L) { "long-integer must not be negative: $value" }
        var size = 0
        var temp = value
        while (temp != 0L && size < 8) {
            temp = temp ushr 8
            size++
        }
        writeShortLength(out, size)
        var shift = (size - 1) * 8
        var i = 0
        while (i < size) {
            out.write(((value ushr shift) and 0xff).toInt())
            shift -= 8
            i++
        }
    }

    /** Value-length: short-length under 31, otherwise the length quote plus uintvar. */
    internal fun writeValueLength(out: ByteArrayOutputStream, value: Long) {
        require(value >= 0L) { "value length must not be negative: $value" }
        if (value < LENGTH_QUOTE) {
            writeShortLength(out, value.toInt())
            return
        }
        out.write(LENGTH_QUOTE)
        writeUintvar(out, value)
    }

    /** Uintvar-integer: 7-bit groups, high bit set on every octet but the last. */
    internal fun writeUintvar(out: ByteArrayOutputStream, value: Long) {
        require(value >= 0L) { "uintvar must not be negative: $value" }
        var index = 0
        var max = 127L
        while (index < 5) {
            if (value < max) break
            max = (max shl 7) or 0x7fL
            index++
        }
        var i = index
        while (i > 0) {
            val temp = (value ushr (i * 7)) and 0x7f
            out.write(((temp or 0x80) and 0xff).toInt())
            i--
        }
        out.write((value and 0x7f).toInt())
    }

    /**
     * Text-string: an optional quote octet when the first byte is above 127,
     * the bytes, then the end-of-string octet.
     */
    internal fun writeTextString(out: ByteArrayOutputStream, text: ByteArray) {
        if (text.isEmpty()) {
            out.write(END_STRING_FLAG)
            return
        }
        if ((text[0].toInt() and 0xff) > TEXT_MAX) {
            out.write(QUOTE)
        }
        out.write(text)
        out.write(END_STRING_FLAG)
    }

    /** Quoted-string: 0x22, the bytes, then the end-of-string octet. */
    internal fun writeQuotedString(out: ByteArrayOutputStream, text: ByteArray) {
        out.write(QUOTED_STRING_FLAG)
        out.write(text)
        out.write(END_STRING_FLAG)
    }

    /**
     * Encoded-string-value: value-length wrapping a charset short-integer and a
     * text-string. This is the form every MMS peer understands for addresses and
     * subjects, including non-ASCII text.
     */
    internal fun writeEncodedString(
        out: ByteArrayOutputStream,
        charset: Int,
        text: ByteArray,
    ) {
        val buffer = ByteArrayOutputStream()
        writeShortInteger(buffer, charset)
        writeTextString(buffer, text)
        writeValueLength(out, buffer.size().toLong())
        out.write(buffer.toByteArray())
    }

    internal fun wrapAngleBrackets(value: String): String =
        if (value.startsWith("<") && value.endsWith(">") && value.length >= 2) value else "<$value>"
}

/** One WAP multipart body part of an MMS. */
data class MmsPart(
    val contentType: String,
    val data: ByteArray,
    val name: String? = null,
    val filename: String? = null,
    val contentId: String? = null,
    val contentLocation: String? = null,
    /** Char-set short-integer (106 = UTF-8); null for binary parts. */
    val charset: Int? = null,
) {
    override fun equals(other: Any?): Boolean = other is MmsPart &&
        contentType == other.contentType &&
        data.contentEquals(other.data) &&
        name == other.name &&
        filename == other.filename &&
        contentId == other.contentId &&
        contentLocation == other.contentLocation &&
        charset == other.charset

    override fun hashCode(): Int {
        var result = contentType.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + (name?.hashCode() ?: 0)
        result = 31 * result + (filename?.hashCode() ?: 0)
        result = 31 * result + (contentId?.hashCode() ?: 0)
        result = 31 * result + (contentLocation?.hashCode() ?: 0)
        result = 31 * result + (charset ?: 0)
        return result
    }
}

/** A validated `m-send-req` description handed to [MmsPdu.compose]. */
data class MmsSendRequest(
    val transactionId: String,
    val to: List<String>,
    /** Sender MSISDN; null or blank sends the insert-address-token instead. */
    val from: String? = null,
    val subject: String? = null,
    /** Seconds since the epoch. */
    val dateSeconds: Long,
    val parts: List<MmsPart>,
    val messageClassOctet: Int = MmsPdu.MESSAGE_CLASS_PERSONAL,
)

/**
 * Well-known WAP content-type codes, indexed by code. Mirrors AOSP
 * `PduContentTypes` so a part's content type can be encoded as a one-octet
 * short-integer instead of a text-string.
 */
object MmsContentTypes {

    const val MULTIPART_RELATED = "application/vnd.wap.multipart.related"

    private val WELL_KNOWN = listOf(
        "*/*",                                   // 0x00
        "text/*",                                // 0x01
        "text/html",                             // 0x02
        "text/plain",                            // 0x03
        "text/x-hdml",                           // 0x04
        "text/x-ttml",                           // 0x05
        "text/x-vCalendar",                      // 0x06
        "text/x-vCard",                          // 0x07
        "text/vnd.wap.wml",                      // 0x08
        "text/vnd.wap.wmlscript",                // 0x09
        "text/vnd.wap.wta-event",                // 0x0A
        "multipart/*",                           // 0x0B
        "multipart/mixed",                       // 0x0C
        "multipart/form-data",                   // 0x0D
        "multipart/byteranges",                  // 0x0E
        "multipart/alternative",                 // 0x0F
        "application/*",                         // 0x10
        "application/java-vm",                   // 0x11
        "application/x-www-form-urlencoded",     // 0x12
        "application/x-hdmlc",                   // 0x13
        "application/vnd.wap.wmlc",              // 0x14
        "application/vnd.wap.wmlscriptc",        // 0x15
        "application/vnd.wap.wta-eventc",        // 0x16
        "application/vnd.wap.uaprof",            // 0x17
        "application/vnd.wap.wtls-ca-certificate", // 0x18
        "application/vnd.wap.wtls-user-certificate", // 0x19
        "application/x-x509-ca-cert",            // 0x1A
        "application/x-x509-user-cert",          // 0x1B
        "image/*",                               // 0x1C
        "image/gif",                             // 0x1D
        "image/jpeg",                            // 0x1E
        "image/tiff",                            // 0x1F
        "image/png",                             // 0x20
        "image/vnd.wap.wbmp",                    // 0x21
        "application/vnd.wap.multipart.*",       // 0x22
        "application/vnd.wap.multipart.mixed",   // 0x23
        "application/vnd.wap.multipart.form-data", // 0x24
        "application/vnd.wap.multipart.byteranges", // 0x25
        "application/vnd.wap.multipart.alternative", // 0x26
        "application/xml",                       // 0x27
        "text/xml",                              // 0x28
        "application/vnd.wap.wbxml",             // 0x29
        "application/x-x968-cross-cert",         // 0x2A
        "application/x-x968-ca-cert",            // 0x2B
        "application/x-x968-user-cert",          // 0x2C
        "text/vnd.wap.si",                       // 0x2D
        "application/vnd.wap.sic",               // 0x2E
        "text/vnd.wap.sl",                       // 0x2F
        "application/vnd.wap.slc",               // 0x30
        "text/vnd.wap.co",                       // 0x31
        "application/vnd.wap.coc",               // 0x32
        "application/vnd.wap.multipart.related", // 0x33
        "application/vnd.wap.sia",               // 0x34
        "text/vnd.wap.connectivity-xml",         // 0x35
        "application/vnd.wap.connectivity-wbxml", // 0x36
        "application/pkcs7-mime",                // 0x37
        "application/vnd.wap.hashed-certificate", // 0x38
        "application/vnd.wap.signed-certificate", // 0x39
        "application/vnd.wap.cert-response",     // 0x3A
        "application/xhtml+xml",                 // 0x3B
        "application/wml+xml",                   // 0x3C
        "text/css",                              // 0x3D
        "application/vnd.wap.mms-message",       // 0x3E
        "application/vnd.wap.rollover-certificate", // 0x3F
        "application/vnd.wap.locc+wbxml",        // 0x40
        "application/vnd.wap.loc+xml",           // 0x41
        "application/vnd.syncml.dm+wbxml",       // 0x42
        "application/vnd.syncml.dm+xml",         // 0x43
        "application/vnd.syncml.notification",   // 0x44
        "application/vnd.wap.xhtml+xml",         // 0x45
        "application/vnd.wv.csp.cir",            // 0x46
        "application/vnd.oma.dd+xml",            // 0x47
        "application/vnd.oma.drm.message",       // 0x48
        "application/vnd.oma.drm.content",       // 0x49
        "application/vnd.oma.drm.rights+xml",    // 0x4A
        "application/vnd.oma.drm.rights+wbxml",  // 0x4B
        "application/vnd.wv.csp+xml",            // 0x4C
        "application/vnd.wv.csp+wbxml",          // 0x4D
        "application/vnd.syncml.ds.notification", // 0x4E
        "audio/*",                               // 0x4F
        "video/*",                               // 0x50
        "application/vnd.oma.dd2+xml",           // 0x51
        "application/mikey",                     // 0x52
    )

    private val BY_NAME = WELL_KNOWN.withIndex().associate { (index, type) ->
        type.lowercase() to index
    }

    /** The well-known content-type table, indexed by one-octet code. */
    val wellKnown: List<String> get() = WELL_KNOWN

    /** The one-octet code for a content type, or null when it is not well known. */
    fun codeOf(contentType: String): Int? = BY_NAME[normalize(contentType)]

    /** Normalizes a MIME type for comparison: trims, lowercases, drops parameters. */
    fun normalize(contentType: String): String =
        contentType.substringBefore(';').trim().lowercase()
}