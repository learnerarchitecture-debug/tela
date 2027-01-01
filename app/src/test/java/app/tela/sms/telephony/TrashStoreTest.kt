package app.tela.sms.telephony

import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashStoreTest {

    private fun entry(id: String, mms: Boolean = false, attachments: Int = 0) = TrashEntry(
        messageId = id,
        conversationId = "conversation-$id",
        threadId = 42L,
        address = "+919876543210",
        contactName = "Asha",
        body = "Your OTP is 482913",
        timeLabel = "10:42",
        timestamp = 1_800_000_000_000L,
        isOutgoing = false,
        isMms = mms,
        category = TelaCategory.OTP,
        attachmentCount = attachments,
        trashedAtMs = 1_800_000_100_000L,
    )

    @Test
    fun `encode and decode round trip keeps every field`() {
        val entries = listOf(
            entry("sms-1"),
            entry("mms-2", mms = true, attachments = 2),
        )
        val decoded = TrashStore.decode(TrashStore.encode(entries))
        assertEquals(entries, decoded)
        assertEquals(TelaCategory.OTP, decoded.first().category)
        assertEquals(2, decoded.last().attachmentCount)
        assertTrue(decoded.last().isMms)
    }

    @Test
    fun `blank or corrupt data decodes to an empty list`() {
        assertTrue(TrashStore.decode(null).isEmpty())
        assertTrue(TrashStore.decode("").isEmpty())
        assertTrue(TrashStore.decode("not json").isEmpty())
        assertTrue(TrashStore.decode("[{\"messageId\":\"\"}]").isEmpty())
    }

    @Test
    fun `missing thread id becomes null and unknown category falls back to personal`() {
        val raw = "[{\"messageId\":\"sms-9\",\"threadId\":-1,\"category\":\"UNKNOWN\",\"trashedAtMs\":5}]"
        val entry = TrashStore.decode(raw).single()
        assertEquals(null, entry.threadId)
        assertEquals(TelaCategory.PERSONAL, entry.category)
        assertEquals(5L, entry.trashedAtMs)
    }
}
