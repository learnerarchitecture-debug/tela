package app.tela.sms.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageGroupMmsTest {

    private fun mms(participants: List<String>) = Message(
        id = "mms-1",
        body = "Look at this",
        timeLabel = "10:00",
        isOutgoing = false,
        category = TelaCategory.PERSONAL,
        isMms = true,
        participants = participants,
    )

    @Test
    fun `a single participant is not a group message`() {
        assertFalse(mms(listOf("+919876543210")).isGroupMms)
        assertFalse(mms(emptyList()).isGroupMms)
        assertFalse(mms(listOf(" ", "")).isGroupMms)
    }

    @Test
    fun `more than one distinct participant is a group message`() {
        assertTrue(
            mms(listOf("+919876543210", "+919876543211")).isGroupMms,
        )
        assertTrue(
            // Duplicates of the same address, even with spacing, are not a group.
            mms(listOf("+919876543210", " +919876543210 ")).isGroupMms.not(),
        )
        assertTrue(
            mms(listOf("+919876543210", "", "+919876543211")).isGroupMms,
        )
    }

    @Test
    fun `plain SMS is never a group picture message`() {
        val sms = Message(
            id = "sms-1",
            body = "Hi",
            timeLabel = "10:00",
            isOutgoing = false,
            category = TelaCategory.PERSONAL,
            participants = listOf("a", "b", "c"),
        )
        assertFalse(sms.isGroupMms)
    }
}