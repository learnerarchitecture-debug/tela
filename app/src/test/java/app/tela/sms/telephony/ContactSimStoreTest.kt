package app.tela.sms.telephony

import org.junit.Assert.assertEquals
import org.junit.Test

class ContactSimStoreTest {

    @Test
    fun `contact choice takes priority when active`() {
        val result = ContactSimRules.resolve(
            contactChoice = 5,
            threadSubscriptionId = 3,
            activeSubscriptionIds = listOf(1, 5, 7),
            defaultSubscriptionId = 1,
        )
        assertEquals(5, result)
    }

    fun `thread subscription used when no contact choice`() {
        val result = ContactSimRules.resolve(
            contactChoice = null,
            threadSubscriptionId = 3,
            activeSubscriptionIds = listOf(1, 3, 7),
            defaultSubscriptionId = 1,
        )
        assertEquals(3, result)
    }

    @Test
    fun `default subscription used as fallback`() {
        val result = ContactSimRules.resolve(
            contactChoice = null,
            threadSubscriptionId = -1,
            activeSubscriptionIds = listOf(1, 3, 7),
            defaultSubscriptionId = 1,
        )
        assertEquals(1, result)
    }

    @Test
    fun `inactive contact choice falls back to thread subscription`() {
        val result = ContactSimRules.resolve(
            contactChoice = 99,
            threadSubscriptionId = 3,
            activeSubscriptionIds = listOf(1, 3, 7),
            defaultSubscriptionId = 1,
        )
        assertEquals(3, result)
    }

    @Test
    fun `inactive thread subscription falls back to default`() {
        val result = ContactSimRules.resolve(
            contactChoice = null,
            threadSubscriptionId = 99,
            activeSubscriptionIds = listOf(1, 3, 7),
            defaultSubscriptionId = 1,
        )
        assertEquals(1, result)
    }

    @Test
    fun `empty active subscriptions falls back through chain`() {
        val result = ContactSimRules.resolve(
            contactChoice = null,
            threadSubscriptionId = -1,
            activeSubscriptionIds = emptyList(),
            defaultSubscriptionId = 1,
        )
        assertEquals(1, result)
    }
}
