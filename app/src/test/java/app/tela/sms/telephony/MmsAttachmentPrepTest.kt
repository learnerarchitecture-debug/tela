package app.tela.sms.telephony

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MmsAttachmentPrepTest {

    @Test
    fun rejectionForCountOnlyRefusesAboveThePhotoLimit() {
        assertNull(MmsAttachmentPrep.rejectionForCount(0))
        assertNull(MmsAttachmentPrep.rejectionForCount(1))
        assertNull(MmsAttachmentPrep.rejectionForCount(MmsAttachmentPrep.MAX_ATTACHMENTS))
        val reason = MmsAttachmentPrep.rejectionForCount(MmsAttachmentPrep.MAX_ATTACHMENTS + 1)
        assertTrue("a plain-English reason is required", !reason.isNullOrBlank())
        assertTrue(
            reason!!.contains(MmsAttachmentPrep.MAX_ATTACHMENTS.toString()),
        )
    }

    @Test
    fun `normalizeContentType maps common aliases and cases`() {
        assertEquals("image/jpeg", MmsAttachmentPrep.normalizeContentType("image/jpg", null))
        assertEquals("image/jpeg", MmsAttachmentPrep.normalizeContentType("IMAGE/JPEG", null))
        assertEquals("image/jpeg", MmsAttachmentPrep.normalizeContentType("image/pjpeg", null))
        assertEquals("image/png", MmsAttachmentPrep.normalizeContentType("image/png; charset=x", null))
        assertEquals("image/webp", MmsAttachmentPrep.normalizeContentType(null, "sticker.WEBP"))
        assertEquals("image/jpeg", MmsAttachmentPrep.normalizeContentType(null, "photo.jpg"))
        assertEquals("application/pdf", MmsAttachmentPrep.normalizeContentType("application/pdf", null))
        assertEquals("application/octet-stream", MmsAttachmentPrep.normalizeContentType(null, null))
        assertEquals("application/octet-stream", MmsAttachmentPrep.normalizeContentType("", "readme.txt"))
    }

    @Test
    fun `safeFileName strips paths and keeps a matching extension`() {
        assertEquals("photo.jpg", MmsAttachmentPrep.safeFileName(null, "image/jpeg"))
        assertEquals("photo.png", MmsAttachmentPrep.safeFileName("", "image/png"))
        assertEquals("My_Photo.png", MmsAttachmentPrep.safeFileName("My Photo.PNG", "image/png"))
        assertEquals("passwd.jpg", MmsAttachmentPrep.safeFileName("../../etc/passwd", "image/jpeg"))
        assertEquals("evil_rm_-rf.gif", MmsAttachmentPrep.safeFileName("evil;rm -rf", "image/gif"))
        val longName = MmsAttachmentPrep.safeFileName("a".repeat(200) + ".jpg", "image/jpeg")
        assertTrue(longName.length <= 52)
        assertTrue(longName.endsWith(".jpg"))
    }

    @Test
    fun `canPassThrough only for small jpeg png gif`() {
        assertTrue(MmsAttachmentPrep.canPassThrough("image/jpeg", 1024))
        assertTrue(MmsAttachmentPrep.canPassThrough("image/png", MmsAttachmentPrep.MAX_ATTACHMENT_BYTES.toLong()))
        assertTrue(MmsAttachmentPrep.canPassThrough("image/gif", 10))
        assertFalse(MmsAttachmentPrep.canPassThrough("image/webp", 1024))
        assertFalse(MmsAttachmentPrep.canPassThrough("image/jpeg", MmsAttachmentPrep.MAX_ATTACHMENT_BYTES + 1L))
        assertFalse(MmsAttachmentPrep.canPassThrough("image/jpeg", null))
        assertFalse(MmsAttachmentPrep.canPassThrough("image/jpeg", 0))
    }

    @Test
    fun `compression ladder starts best and ends smallest`() {
        val ladder = MmsAttachmentPrep.compressionLadder()
        assertTrue(ladder.isNotEmpty())
        assertEquals(85 to 1600, ladder.first())
        assertEquals(35 to 640, ladder.last())
        // Quality and longest edge never increase as we go down the ladder.
        ladder.zipWithNext().forEach { (current, next) ->
            assertTrue(next.first <= current.first)
            assertTrue(next.second <= current.second)
        }
    }

    @Test
    fun `calculateSample halves until the image fits the cap`() {
        assertEquals(1, MmsAttachmentPrep.calculateSample(800, 600, 1600))
        assertEquals(2, MmsAttachmentPrep.calculateSample(3200, 2400, 1600))
        // 12800 wide needs a sample of 8 to land at or below the 1600 cap.
        assertEquals(8, MmsAttachmentPrep.calculateSample(12800, 9600, 1600))
        assertEquals(1, MmsAttachmentPrep.calculateSample(0, 0, 1600))
        assertEquals(1, MmsAttachmentPrep.calculateSample(100, 100, 0))
    }
}