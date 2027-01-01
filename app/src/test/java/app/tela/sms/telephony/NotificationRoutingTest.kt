package app.tela.sms.telephony

import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRoutingTest {

    @Test
    fun `otp and transactions get their own heads-up channels`() {
        assertEquals(NotificationRouting.CHANNEL_OTP, NotificationRouting.channelFor(TelaCategory.OTP))
        assertEquals(
            NotificationRouting.CHANNEL_TRANSACTIONS,
            NotificationRouting.channelFor(TelaCategory.TRANSACTIONS),
        )
        assertTrue(NotificationRouting.canHeadsUp(TelaCategory.OTP))
        assertTrue(NotificationRouting.canHeadsUp(TelaCategory.TRANSACTIONS))
    }

    @Test
    fun `everything else stays in the quieter messages channel`() {
        listOf(
            TelaCategory.PERSONAL,
            TelaCategory.PROMOTIONS,
            TelaCategory.SPAM,
            TelaCategory.FRAUD,
        ).forEach { category ->
            assertEquals(
                "category $category should route to the messages channel",
                NotificationRouting.CHANNEL_MESSAGES,
                NotificationRouting.channelFor(category),
            )
            assertFalse("category $category should not heads-up by default", NotificationRouting.canHeadsUp(category))
        }
    }

    @Test
    fun `channel ids are stable and distinct`() {
        val ids = setOf(
            NotificationRouting.CHANNEL_OTP,
            NotificationRouting.CHANNEL_TRANSACTIONS,
            NotificationRouting.CHANNEL_MESSAGES,
            NotificationRouting.CHANNEL_MMS,
            NotificationRouting.CHANNEL_AUTOMATION,
            NotificationRouting.CHANNEL_REMINDERS,
            NotificationRouting.CHANNEL_SHIELD,
        )
        assertEquals(7, ids.size)
        assertTrue(ids.all { it.startsWith("tela_") })
    }
}