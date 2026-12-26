package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RefundMatcherTest {

    private val dayMs = 24L * 60 * 60 * 1000
    private val base = 1_800_000_000_000L

    private fun transaction(
        id: String,
        title: String,
        amount: Double,
        direction: LedgerDirection,
        body: String,
        timestamp: Long,
    ) = LedgerTransaction(
        id = id,
        amount = amount,
        direction = direction,
        title = title,
        category = LedgerCategory.SHOPPING,
        sender = "BKSBANK",
        body = body,
        timestamp = timestamp,
        messageId = id,
        threadId = 4L,
    )

    @Test
    fun `matches a refund credit with the original debit`() {
        val debit = transaction("1", "Flipkart", 2499.0, LedgerDirection.MONEY_OUT, "Rs.2499.00 debited at Flipkart", base)
        val refund = transaction("2", "Flipkart", 2499.0, LedgerDirection.MONEY_IN, "Rs.2499.00 refunded by Flipkart", base + 2 * dayMs)
        val matches = RefundMatcher.matchRefunds(listOf(debit, refund), nowMs = base + 3 * dayMs)
        assertEquals(1, matches.size)
        assertEquals("1", matches[0].original.id)
        assertEquals("2", matches[0].refund.id)
    }

    @Test
    fun `tolerates small amount differences`() {
        val debit = transaction("1", "Amazon", 500.0, LedgerDirection.MONEY_OUT, "Rs.500.00 debited at Amazon", base)
        val refund = transaction("2", "Amazon", 495.0, LedgerDirection.MONEY_IN, "Rs.495.00 refunded by Amazon", base + dayMs)
        assertEquals(1, RefundMatcher.matchRefunds(listOf(debit, refund)).size)
    }

    @Test
    fun `does not match outside the window or across merchants`() {
        val debit = transaction("1", "Amazon", 500.0, LedgerDirection.MONEY_OUT, "Rs.500.00 debited at Amazon", base)
        val lateRefund = transaction("2", "Amazon", 500.0, LedgerDirection.MONEY_IN, "Rs.500.00 refunded", base + 60 * dayMs)
        val otherMerchant = transaction("3", "Myntra", 500.0, LedgerDirection.MONEY_IN, "Rs.500.00 refunded", base + dayMs)
        assertTrue(RefundMatcher.matchRefunds(listOf(debit, lateRefund)).isEmpty())
        assertTrue(RefundMatcher.matchRefunds(listOf(debit, otherMerchant)).isEmpty())
    }

    @Test
    fun `refund wording without a matching debit is left alone`() {
        val refund = transaction("1", "Cashback", 25.0, LedgerDirection.MONEY_IN, "Rs.25.00 cashback credited", base)
        assertTrue(RefundMatcher.matchRefunds(listOf(refund)).isEmpty())
    }

    @Test
    fun `failed payments are detected from message bodies`() {
        val conversation = Conversation(
            id = "c1",
            name = "BKSBANK",
            address = "BKSBANK",
            avatarColorIndex = 0,
            category = TelaCategory.TRANSACTIONS,
            messages = listOf(
                Message(
                    id = "sms-1",
                    body = "Your transaction of Rs.1200.00 failed due to insufficient balance",
                    timeLabel = "10:00",
                    isOutgoing = false,
                    category = TelaCategory.TRANSACTIONS,
                    timestamp = base,
                    threadId = 8L,
                ),
                Message(
                    id = "sms-2",
                    body = "Your OTP is 123456",
                    timeLabel = "10:05",
                    isOutgoing = false,
                    category = TelaCategory.OTP,
                    timestamp = base + dayMs,
                    threadId = 8L,
                ),
            ),
            unreadCount = 0,
            isPinned = false,
            simLabel = "SIM 1",
            threadId = 8L,
        )
        val failures = RefundMatcher.detectFailedPayments(listOf(conversation))
        assertEquals(1, failures.size)
        assertEquals(1200.0, failures[0].amount!!, 0.001)
        assertEquals(8L, failures[0].threadId)
    }
}