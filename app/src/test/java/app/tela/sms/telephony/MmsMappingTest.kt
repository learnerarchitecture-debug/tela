package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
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

    @Test
    fun `deliveryStateFor maps outgoing boxes and never claims delivered`() {
        assertEquals(DeliveryState.SENDING, MmsMapping.deliveryStateFor(MmsMapping.MESSAGE_BOX_OUTBOX))
        assertEquals(DeliveryState.FAILED, MmsMapping.deliveryStateFor(MmsMapping.MESSAGE_BOX_FAILED))
        assertEquals(DeliveryState.SENT, MmsMapping.deliveryStateFor(MmsMapping.MESSAGE_BOX_SENT))
        assertEquals(DeliveryState.SENT, MmsMapping.deliveryStateFor(MmsMapping.MESSAGE_BOX_INBOX))
    }

    @Test
    fun `failureReasonFor only explains failures`() {
        assertEquals(
            "The phone could not send this MMS.",
            MmsMapping.failureReasonFor(MmsMapping.MESSAGE_BOX_FAILED),
        )
        assertEquals(null, MmsMapping.failureReasonFor(MmsMapping.MESSAGE_BOX_SENT))
        assertEquals(null, MmsMapping.failureReasonFor(MmsMapping.MESSAGE_BOX_OUTBOX))
    }

    @Test
    fun `parseSelectedMessageIds splits sms and mms rows`() {
        val selected = MmsMapping.parseSelectedMessageIds(
            listOf("sms-12", "mms-7", "sms-12", "junk", "sms-0", "mms-3"),
        )
        assertEquals(listOf(12L), selected.smsRowIds)
        assertEquals(listOf(7L, 3L), selected.mmsRowIds)
        assertFalse(selected.isEmpty)
        assertEquals(setOf("sms-12", "mms-7", "mms-3"), selected.starredIds)
    }

    @Test
    fun `parseSelectedMessageIds handles empty and invalid selections`() {
        val empty = MmsMapping.parseSelectedMessageIds(emptyList())
        assertTrue(empty.isEmpty)
        assertEquals(emptySet<String>(), empty.starredIds)
        val invalid = MmsMapping.parseSelectedMessageIds(listOf("sms-", "mms-x", "pending-9"))
        assertTrue(invalid.isEmpty)
    }
}
