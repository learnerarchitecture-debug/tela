package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelaLedgerTest {

    private fun conversation(address: String, messages: List<Message>): Conversation =
        Conversation(
            id = "thread-1",
            name = address,
            address = address,
            avatarColorIndex = 0,
            category = TelaCategory.TRANSACTIONS,
            messages = messages,
            unreadCount = 0,
            isPinned = false,
            simLabel = "SIM 1",
            threadId = 1L,
        )

    private fun message(body: String, timestamp: Long, outgoing: Boolean = false): Message =
        Message(
            id = "msg-1",
            body = body,
            timeLabel = "10:30 AM",
            isOutgoing = outgoing,
            category = TelaCategory.TRANSACTIONS,
            timestamp = timestamp,
        )

    @Test
    fun `credited bank message parses as money in`() {
        val now = System.currentTimeMillis()
        val tx = TelaLedger.parse(listOf(
            conversation("HDFC Bank", listOf(message("₹500.00 credited to your account ending 1234.", now)))
        ))
        assertEquals(1, tx.size)
        assertEquals(500.0, tx[0].amount, 0.001)
        assertEquals(LedgerDirection.MONEY_IN, tx[0].direction)
    }

    @Test
    fun `debited card message parses as money out`() {
        val now = System.currentTimeMillis()
        val tx = TelaLedger.parse(listOf(
            conversation("SBI Card", listOf(message("₹1,200.00 debited from your card ending 5678 at Amazon.", now)))
        ))
        assertEquals(1, tx.size)
        assertEquals(1200.0, tx[0].amount, 0.001)
        assertEquals(LedgerDirection.MONEY_OUT, tx[0].direction)
    }

    @Test
    fun `OTP message is ignored`() {
        val now = System.currentTimeMillis()
        val tx = TelaLedger.parse(listOf(
            conversation("HDFC Bank", listOf(message("482913 is your OTP for login. Valid for 5 minutes.", now)))
        ))
        assertTrue(tx.isEmpty())
    }

    @Test
    fun `failed transaction is ignored`() {
        val now = System.currentTimeMillis()
        val tx = TelaLedger.parse(listOf(
            conversation("SBI", listOf(message("Transaction failed. ₹500.00 could not be debited.", now)))
        ))
        assertTrue(tx.isEmpty())
    }

    @Test
    fun `summary groups by month`() {
        val now = System.currentTimeMillis()
        val tx = listOf(
            LedgerTransaction("1", 500.0, LedgerDirection.MONEY_IN, "Salary", LedgerCategory.INCOME, "Employer", "", now, "1"),
            LedgerTransaction("2", 200.0, LedgerDirection.MONEY_OUT, "Groceries", LedgerCategory.FOOD, "BigBasket", "", now, "2"),
        )
        val summary = TelaLedger.summarize(tx, now)
        assertEquals(500.0, summary.moneyIn, 0.001)
        assertEquals(200.0, summary.moneyOut, 0.001)
        assertEquals(2, summary.transactionCount)
        assertTrue(summary.byCategory.values.any { it == 200.0 })
    }

    @Test
    fun `empty transactions return zero summary`() {
        val summary = TelaLedger.summarize(emptyList())
        assertEquals(0.0, summary.moneyIn, 0.001)
        assertEquals(0.0, summary.moneyOut, 0.001)
        assertEquals(0, summary.transactionCount)
    }
}
