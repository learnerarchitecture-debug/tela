package app.tela.sms.telephony

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MmsPduTest {

    private fun request(
        text: String = "Hello",
        attachment: ByteArray? = null,
        from: String? = null,
        subject: String? = null,
        to: List<String> = listOf("+919876543210"),
        transactionId: String = "abc123def456",
        dateSeconds: Long = 1_700_000_000L,
    ) = MmsSendRequest(
        transactionId = transactionId,
        to = to,
        from = from,
        subject = subject,
        dateSeconds = dateSeconds,
        parts = buildList {
            if (text.isNotEmpty()) {
                add(
                    MmsPart(
                        contentType = "text/plain",
                        data = text.toByteArray(Charsets.UTF_8),
                        name = "text.txt",
                        contentId = "text.txt",
                        contentLocation = "text.txt",
                        charset = MmsPdu.CHARSET_UTF8,
                    ),
                )
            }
            attachment?.let { bytes ->
                add(
                    MmsPart(
                        contentType = "image/jpeg",
                        data = bytes,
                        name = "photo.jpg",
                        contentId = "photo.jpg",
                        contentLocation = "photo.jpg",
                    ),
                )
            }
        },
    )

    @Test
    fun `composes a send-req header with insert-address-token from`() {
        val parsed = WapPdu.parse(MmsPdu.compose(request()))
        assertEquals(MmsPdu.MESSAGE_TYPE_SEND_REQ, parsed.messageType)
        assertEquals("abc123def456", parsed.transactionId)
        assertEquals(MmsPdu.MMS_VERSION_1_2, parsed.mmsVersion)
        assertEquals(1_700_000_000L, parsed.date)
        assertTrue(parsed.fromInsertAddressToken)
        assertNull(parsed.from)
        assertEquals(listOf("+919876543210"), parsed.to)
        assertEquals(MmsPdu.MESSAGE_CLASS_PERSONAL, parsed.messageClass)
    }

    @Test
    fun `composes an explicit from address as an encoded string`() {
        val parsed = WapPdu.parse(MmsPdu.compose(request(from = "+911234567890")))
        assertFalse(parsed.fromInsertAddressToken)
        assertEquals("+911234567890", parsed.from)
    }

    @Test
    fun `composes multiple recipients in order`() {
        val parsed = WapPdu.parse(
            MmsPdu.compose(request(to = listOf("+911111111111", "+912222222222"))),
        )
        assertEquals(listOf("+911111111111", "+912222222222"), parsed.to)
    }

    @Test
    fun `composes a subject with non-ascii text`() {
        val parsed = WapPdu.parse(MmsPdu.compose(request(subject = "नमस्ते_photo")))
        assertEquals("नमस्ते_photo", parsed.subject)
    }

    @Test
    fun `composes a text-only message body`() {
        val parsed = WapPdu.parse(MmsPdu.compose(request()))
        assertEquals("application/vnd.wap.multipart.related", parsed.bodyContentType)
        assertEquals(1, parsed.parts.size)
        val part = parsed.parts.single()
        assertEquals("text/plain", part.contentType)
        assertEquals("text.txt", part.name)
        assertEquals("<text.txt>", part.contentId)
        assertEquals("text.txt", part.contentLocation)
        assertEquals(MmsPdu.CHARSET_UTF8, part.charset)
        assertArrayEquals("Hello".toByteArray(Charsets.UTF_8), part.data)
        assertEquals("<text.txt>", parsed.startParam)
    }

    @Test
    fun `composes text plus an image part with exact bytes`() {
        val image = ByteArray(5000) { (it % 251).toByte() }
        val parsed = WapPdu.parse(MmsPdu.compose(request(attachment = image)))
        assertEquals("application/vnd.wap.multipart.related", parsed.bodyContentType)
        assertEquals(2, parsed.parts.size)
        val text = parsed.parts[0]
        val photo = parsed.parts[1]
        assertEquals("text/plain", text.contentType)
        assertEquals("image/jpeg", photo.contentType)
        assertEquals("photo.jpg", photo.name)
        assertEquals("<photo.jpg>", photo.contentId)
        assertEquals("photo.jpg", photo.contentLocation)
        assertNull(photo.charset)
        assertArrayEquals(image, photo.data)
    }

    @Test
    fun `composes a large attachment with multi-octet length prefixes`() {
        val image = ByteArray(200_000) { (it % 199).toByte() }
        val parsed = WapPdu.parse(MmsPdu.compose(request(attachment = image)))
        assertEquals(2, parsed.parts.size)
        assertArrayEquals(image, parsed.parts[1].data)
    }

    @Test
    fun `composes multiple photo parts in pick order`() {
        val first = ByteArray(3000) { (it % 241).toByte() }
        val second = ByteArray(4200) { (it % 199).toByte() }
        val base = request(attachment = first)
        val parsed = WapPdu.parse(
            MmsPdu.compose(
                base.copy(
                    parts = base.parts + MmsPart(
                        contentType = "image/jpeg",
                        data = second,
                        name = "photo-2.jpg",
                        contentId = "photo-2.jpg",
                        contentLocation = "photo-2.jpg",
                    ),
                ),
            ),
        )
        assertEquals(3, parsed.parts.size)
        assertEquals("text/plain", parsed.parts[0].contentType)
        assertArrayEquals(first, parsed.parts[1].data)
        assertEquals("photo-2.jpg", parsed.parts[2].name)
        assertArrayEquals(second, parsed.parts[2].data)
    }

    @Test
    fun `the photo limit plus text stays inside the pdu cap`() {
        // Every photo at 55 KB keeps the whole message comfortably under the
        // 590 KB ceiling even with ten photos and a text part.
        val parts = buildList {
            add(
                MmsPart(
                    contentType = "text/plain",
                    data = "Party this weekend".toByteArray(Charsets.UTF_8),
                    name = "text.txt",
                    contentId = "text.txt",
                    contentLocation = "text.txt",
                    charset = MmsPdu.CHARSET_UTF8,
                ),
            )
            repeat(MmsAttachmentPrep.MAX_ATTACHMENTS) { index ->
                add(
                    MmsPart(
                        contentType = "image/jpeg",
                        data = ByteArray(55 * 1024) { (it % 251).toByte() },
                        name = "photo-$index.jpg",
                        contentId = "photo-$index.jpg",
                        contentLocation = "photo-$index.jpg",
                    ),
                )
            }
        }
        val pdu = MmsPdu.compose(
            MmsSendRequest(
                transactionId = "multi123",
                to = listOf("+919876543210"),
                from = null,
                subject = null,
                dateSeconds = 1_700_000_000L,
                parts = parts,
            ),
        )
        assertTrue(pdu.size < MmsPdu.MAX_PDU_BYTES)
        val parsed = WapPdu.parse(pdu)
        assertEquals(1 + MmsAttachmentPrep.MAX_ATTACHMENTS, parsed.parts.size)
    }

    @Test
    fun `composes long part names using the length-quote value length`() {
        val longName = "a-very-long-file-name-that-exceeds-thirty-octets.jpg"
        val parsed = WapPdu.parse(
            MmsPdu.compose(
                request().copy(
                    parts = listOf(
                        MmsPart(
                            contentType = "image/jpeg",
                            data = byteArrayOf(1, 2, 3),
                            name = longName,
                            contentId = longName,
                            contentLocation = longName,
                        ),
                    ),
                ),
            ),
        )
        assertEquals(1, parsed.parts.size)
        assertEquals(longName, parsed.parts.single().name)
        assertEquals("<$longName>", parsed.parts.single().contentId)
        assertEquals(longName, parsed.parts.single().contentLocation)
    }

    @Test
    fun `composes non-ascii text part content`() {
        val hindi = "नमस्ते दोस्तों, यह एक परीक्षण संदेश है।"
        val parsed = WapPdu.parse(MmsPdu.compose(request(text = hindi)))
        assertEquals(hindi, String(parsed.parts.single().data, Charsets.UTF_8))
    }

    @Test
    fun `encodes a utf-8 text part that starts above ascii`() {
        // A leading byte above 127 forces the WSP quote octet; the parser must skip it.
        val text = "€uro"
        val parsed = WapPdu.parse(MmsPdu.compose(request(text = text)))
        assertEquals(text, String(parsed.parts.single().data, Charsets.UTF_8))
    }

    @Test
    fun `validate rejects missing recipients parts and names`() {
        assertNotNull(MmsPdu.validate(request(to = emptyList())))
        assertNotNull(MmsPdu.validate(request(text = "", attachment = null)))
        assertNotNull(
            MmsPdu.validate(
                request().copy(
                    parts = listOf(MmsPart(contentType = "image/jpeg", data = byteArrayOf(1))),
                ),
            ),
        )
        assertNotNull(MmsPdu.validate(request().copy(transactionId = " ")))
        assertNotNull(MmsPdu.validate(request().copy(dateSeconds = 0L)))
        assertNull(MmsPdu.validate(request()))
        assertNull(MmsPdu.validate(request(attachment = byteArrayOf(1, 2, 3))))
    }

    @Test
    fun `validate rejects oversized messages`() {
        val huge = ByteArray(MmsPdu.MAX_PDU_BYTES + 1)
        assertNotNull(MmsPdu.validate(request(text = "", attachment = huge)))
    }

    @Test
    fun `content type codes match the WAP well-known table`() {
        assertEquals(0x00, MmsContentTypes.codeOf("*/*"))
        assertEquals(0x03, MmsContentTypes.codeOf("text/plain"))
        assertEquals(0x1D, MmsContentTypes.codeOf("image/gif"))
        assertEquals(0x1E, MmsContentTypes.codeOf("image/jpeg"))
        assertEquals(0x20, MmsContentTypes.codeOf("image/png"))
        assertEquals(0x33, MmsContentTypes.codeOf("application/vnd.wap.multipart.related"))
        assertEquals(0x52, MmsContentTypes.codeOf("application/mikey"))
        assertEquals(0x53, MmsContentTypes.wellKnown.size)
        // Unknown types fall back to a text-string, never a wrong code.
        assertNull(MmsContentTypes.codeOf("image/webp"))
        assertEquals(0x1E, MmsContentTypes.codeOf("IMAGE/JPEG"))
        assertEquals(0x1E, MmsContentTypes.codeOf("image/jpeg; charset=binary"))
    }

    @Test
    fun `uintvar encoding matches WSP`() {
        assertEquals(listOf<Byte>(0x00), uintvar(0))
        assertEquals(listOf<Byte>(0x01), uintvar(1))
        assertEquals(listOf<Byte>(0x80.toByte(), 0x7F), uintvar(127))
        assertEquals(listOf<Byte>(0x81.toByte(), 0x00), uintvar(128))
        assertEquals(listOf<Byte>(0x82.toByte(), 0x2C), uintvar(300))
        assertEquals(listOf<Byte>(0x81.toByte(), 0x80.toByte(), 0x00), uintvar(16384))
    }

    @Test
    fun `long-integer encoding uses the minimum octets`() {
        assertEquals(listOf<Byte>(0x00), longInt(0))
        assertEquals(listOf<Byte>(0x01, 0xFF.toByte()), longInt(255))
        assertEquals(listOf<Byte>(0x02, 0x01, 0x00), longInt(256))
        val date = longInt(1_700_000_000L)
        // Four octets of value behind a one-octet short-length.
        assertEquals(0x04, date.first().toInt())
        assertEquals(5, date.size)
    }

    @Test
    fun `value-length switches to the length quote at 31`() {
        assertEquals(listOf<Byte>(0x1E), valueLength(30))
        val quoted = valueLength(31)
        assertEquals(0x1F, quoted.first().toInt())
        assertTrue(quoted.size > 1)
    }

    private fun uintvar(value: Long): List<Byte> {
        val out = java.io.ByteArrayOutputStream()
        MmsPdu.writeUintvar(out, value)
        return out.toByteArray().toList()
    }

    private fun longInt(value: Long): List<Byte> {
        val out = java.io.ByteArrayOutputStream()
        MmsPdu.writeLongInteger(out, value)
        return out.toByteArray().toList()
    }

    private fun valueLength(value: Long): List<Byte> {
        val out = java.io.ByteArrayOutputStream()
        MmsPdu.writeValueLength(out, value)
        return out.toByteArray().toList()
    }
}