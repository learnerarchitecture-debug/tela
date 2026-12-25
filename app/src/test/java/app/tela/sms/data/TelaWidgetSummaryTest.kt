package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelaWidgetSummaryTest {

    @Test
    fun `from counts unread messages flagged threads and waiting OTPs`() {
        val conversations = listOf(
            conversation(
                id = "fraud",
                category = TelaCategory.FRAUD,
                unreadCount = 2,
                messages = listOf(
                    message("a1", TelaCategory.OTP, unread = true),
                    message("a2", TelaCategory.OTP, unread = false),
                ),
            ),
            conversation(
                id = "spam",
                category = TelaCategory.SPAM,
                unreadCount = 1,
                messages = listOf(
                    message("b1", TelaCategory.OTP, unread = true),
                    message("b2", TelaCategory.OTP, unread = true, outgoing = true),
                    message("b3", TelaCategory.SPAM, unread = true),
                ),
            ),
            conversation(
                id = "plain",
                category = TelaCategory.PERSONAL,
                unreadCount = 0,
                messages = listOf(message("c1", TelaCategory.PERSONAL, unread = true)),
            ),
        )

        val summary = TelaWidgetSummary.from(conversations, reminders = 2)
        assertTrue(summary.ready)
        assertEquals(3, summary.unreadMessages)
        assertEquals(2, summary.flaggedThreads)
        assertEquals(2, summary.otpWaiting)
        assertEquals(2, summary.reminders)
        assertEquals("3 unread", summary.headline)
        assertEquals("2 flagged \u00b7 2 OTP waiting", summary.detail)
    }

    @Test
    fun `headline falls back to all caught up and detail shows counts`() {
        val flaggedOnly = TelaWidgetSummary.from(
            listOf(conversation("f", TelaCategory.FRAUD, 0)),
            reminders = 0,
        )
        assertEquals("All caught up", flaggedOnly.headline)
        assertEquals("1 flagged by Shield", flaggedOnly.detail)

        val otpOne = TelaWidgetSummary.from(
            listOf(
                conversation(
                    id = "o",
                    category = TelaCategory.OTP,
                    unreadCount = 0,
                    messages = listOf(message("m", TelaCategory.OTP, unread = true)),
                ),
            ),
            reminders = 0,
        )
        assertEquals("All caught up", otpOne.headline)
        assertEquals("1 OTP waiting", otpOne.detail)

        val otpTwo = TelaWidgetSummary.from(
            listOf(
                conversation(
                    id = "o2",
                    category = TelaCategory.OTP,
                    unreadCount = 0,
                    messages = listOf(
                        message("m1", TelaCategory.OTP, unread = true),
                        message("m2", TelaCategory.OTP, unread = true),
                    ),
                ),
            ),
            reminders = 0,
        )
        assertEquals("2 OTPs waiting", otpTwo.detail)

        val reminderOne = TelaWidgetSummary.from(emptyList(), reminders = 1)
        assertEquals("All caught up", reminderOne.headline)
        assertEquals("1 reminder set", reminderOne.detail)

        val reminderThree = TelaWidgetSummary.from(emptyList(), reminders = 3)
        assertEquals("3 reminders set", reminderThree.detail)
    }

    @Test
    fun `unread headline wins and quiet inbox shows the tagline`() {
        val unread = TelaWidgetSummary.from(
            listOf(conversation("u", TelaCategory.PERSONAL, 4)),
            reminders = 5,
        )
        assertEquals("4 unread", unread.headline)
        assertEquals("5 reminders set", unread.detail)

        val quiet = TelaWidgetSummary.from(emptyList(), reminders = 0)
        assertEquals("All caught up", quiet.headline)
        assertEquals("Private texting, made for India.", quiet.detail)
    }

    @Test
    fun `not ready state asks to finish SMS setup and hides counts`() {
        val notReady = TelaWidgetSummary.notReady()
        assertFalse(notReady.ready)
        assertEquals("Finish SMS setup", notReady.headline)
        assertEquals("Private texting, made for India.", notReady.detail)
        assertEquals(0, notReady.unreadMessages)
        assertEquals(0, notReady.reminders)

        val forced = TelaWidgetSummary.from(
            conversations = listOf(conversation("u", TelaCategory.PERSONAL, 3)),
            reminders = 1,
            ready = false,
        )
        assertFalse(forced.ready)
        assertEquals("Finish SMS setup", forced.headline)
        assertEquals("Private texting, made for India.", forced.detail)
    }

    @Test
    fun `negative reminder counts are clamped`() {
        val summary = TelaWidgetSummary.from(emptyList(), reminders = -4)
        assertEquals(0, summary.reminders)
        assertEquals("Private texting, made for India.", summary.detail)
    }

    private fun message(
        id: String,
        category: TelaCategory,
        unread: Boolean = false,
        outgoing: Boolean = false,
    ): Message = Message(
        id = id,
        body = "private body $id",
        timeLabel = "10:00",
        isOutgoing = outgoing,
        category = category,
        isUnread = unread,
        timestamp = 1_000L,
    )

    private fun conversation(
        id: String,
        category: TelaCategory,
        unreadCount: Int,
        messages: List<Message> = emptyList(),
    ): Conversation = Conversation(
        id = id,
        name = "Name $id",
        address = "+919000000000",
        avatarColorIndex = 0,
        category = category,
        messages = messages,
        unreadCount = unreadCount,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = id.hashCode().toLong(),
    )
}
