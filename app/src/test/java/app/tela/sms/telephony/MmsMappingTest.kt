package app.tela.sms.telephony

import app.tela.sms.data.MessageAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MmsMappingTest {

    @Test
    fun `shouldInclude returns true for inbox sent outbox failed`() {
        assertTrue(MmsMapping.shouldInclude(1)) // INBOX
        assertTrue(MmsMapping.shouldInclude(2)) // SENT
        assertTrue(MmsMapping.shouldInclude(4)) // OUTBOX
        assertTrue(MmsMapping.shouldInclude(5)) // FAILED
        assertFalse(MmsMapping.shouldInclude(3)) // DRAFTS
    }

    @Test
    fun `isOutgoing identifies sent outbox failed`() {
        assertTrue(MmsMapping.isOutgoing(2)) // SENT
        assertTrue(MmsMapping.isOutgoing(4)) // OUTBOX
        assertTrue(MmsMapping.isOutgoing(5)) // FAILED
        assertFalse(MmsMapping.isOutgoing(1)) // INBOX
    }

    @Test
    fun `attachment marks image audio video`() {
        val image = MmsMapping.attachment(MmsPartInfo(1, 1, "image/jpeg", name = "photo.jpg"))
        assertTrue(image.isImage)
        assertEquals("photo.jpg", image.name)

        val audio = MmsMapping.attachment(MmsPartInfo(2, 1, "audio/amr", name = "voice.amr"))
        assertTrue(audio.isAudio)

        val video = MmsMapping.attachment(MmsPartInfo(3, 1, "video/mp4", name = "clip.mp4"))
        assertTrue(video.isVideo)

        val doc = MmsMapping.attachment(MmsPartInfo(4, 1, "application/pdf", name = "doc.pdf"))
        assertFalse(doc.isImage)
        assertFalse(doc.isAudio)
        assertFalse(doc.isVideo)
        assertEquals("application/pdf", doc.contentType)
    }

    @Test
    fun `attachments filters out text parts`() {
        val parts = listOf(
            MmsPartInfo(1, 1, "text/plain", text = "Hello"),
            MmsPartInfo(2, 1, "image/jpeg", name = "photo.jpg"),
        )
        val attachments = MmsMapping.attachments(parts)
        assertEquals(1, attachments.size)
        assertEquals("photo.jpg", attachments[0].name)
    }

    @Test
    fun `senderAddress returns first non-blank participant`() {
        assertEquals("+91 90000 11842", MmsMapping.senderAddress(listOf("", "+91 90000 11842")))
        assertEquals("", MmsMapping.senderAddress(listOf("", "")))
    }

    @Test
    fun `bodyFromParts prefers text over subject`() {
        assertEquals("Hello", MmsMapping.bodyFromParts(listOf("Hello"), subject = "Greeting"))
        assertEquals("Greeting", MmsMapping.bodyFromParts(emptyList(), subject = "Greeting"))
        assertEquals("", MmsMapping.bodyFromParts(emptyList()))
    }

    @Test
    fun `previewFallback returns box-appropriate text`() {
        assertEquals("MMS failed", MmsMapping.previewFallback(5)) // FAILED
        assertEquals("MMS queued", MmsMapping.previewFallback(4)) // OUTBOX
        assertEquals("MMS", MmsMapping.previewFallback(1)) // INBOX
    }
}
