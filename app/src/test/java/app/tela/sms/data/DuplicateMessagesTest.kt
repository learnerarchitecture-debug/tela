package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateMessagesTest {

    private fun message(id: String, body: String, timestamp: Long = 1_800_000_000_000L, outgoing: Boolean = false) =
        Message(
            id = id,
            body = body,
            timeLabel = "10:00",
            isOutgoing = outgoing,
            category = TelaCategory.PERSONAL,
            timestamp = timestamp,
        )

    private fun conversation(id: String, address: String, messages: List<Message>) = Conversation(
        id = id,
        name = id,
        address = address,
        avatarColorIndex = 0,
        category = TelaCategory.PERSONAL,
        messages = messages,
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = id.hashCode().toLong(),
    )

    @Test
    fun `duplicate copies with the same sender body direction and time are grouped`() {
        val ts = 1_800_000_000_000L
        val inbox = listOf(
            conversation(
                "c1",
                "+91 98765 43210",
                listOf(message("sms-1", "Your OTP is 482913", ts), message("sms-2", "Unique", ts)),
            ),
            conversation(
                "c2",
                "098765-43210",
                listOf(message("sms-3", "Your OTP is 482913", ts)),
            ),
        )
        val groups = DuplicateMessages.find(inbox)
        assertEquals(1, groups.size)
        assertEquals(2, groups.first().copies.size)
        assertEquals(listOf("sms-3"), groups.first().extraIds)
        assertEquals(listOf("sms-3"), DuplicateMessages.extraIds(groups))
    }

    @Test
    fun `forwarded or different-timestamp messages are not duplicates`() {
        val ts = 1_800_000_000_000L
        val inbox = listOf(
            conversation(
                "c1",
                "9876543210",
                listOf(
                    message("sms-1", "Same", ts),
                    message("sms-2", "Same", ts + 1000),
                    message("sms-3", "Same", ts, outgoing = true),
                ),
            ),
        )
        assertTrue(DuplicateMessages.find(inbox).isEmpty())
        assertTrue(DuplicateMessages.extraIds(emptyList()).isEmpty())
    }

    @Test
    fun `normalizeAddress matches plus and leading zero variants`() {
        assertEquals("9876543210", DuplicateMessages.normalizeAddress("+91 98765 43210"))
        assertEquals("9876543210", DuplicateMessages.normalizeAddress("098765-43210"))
        assertEquals("VM-HDFCBK", DuplicateMessages.normalizeAddress(" vm-hdfcbk "))
    }
}
