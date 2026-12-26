package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Calendar

class BillDetectorTest {

    private val utc = ZoneId.of("UTC")
    private val now = ZonedDateTime.of(2026, 12, 25, 9, 0, 0, 0, utc).toInstant().toEpochMilli()

    private fun transaction(
        id: String,
        title: String,
        amount: Double,
        body: String,
        timestamp: Long = now,
        threadId: Long? = 5L,
        direction: LedgerDirection = LedgerDirection.MONEY_OUT,
    ) = LedgerTransaction(
        id = id,
        amount = amount,
        direction = direction,
        title = title,
        category = LedgerCategory.BILLS,
        sender = "BKSBANK",
        body = body,
        timestamp = timestamp,
        messageId = id,
        threadId = threadId,
    )

    @Test
    fun `detects bill wording among money-out transactions`() {
        val bills = BillDetector.detect(
            listOf(
                transaction("1", "Electricity bill", 1240.0, "Your electricity bill of Rs.1240.00 is due on 5. Pay by VPA."),
                transaction("2", "Groceries", 300.0, "Rs.300.00 debited at BigBasket"),
                transaction("3", "EMI", 8500.0, "EMI of Rs.8500.00 debited for your card ending 4321"),
            ),
            nowMs = now,
        )
        assertEquals(2, bills.size)
        assertEquals(
            MerchantNormalizer.normalize("Electricity bill"),
            bills.first { it.merchant.contains("lectricity", ignoreCase = true) }.merchant,
        )
    }

    @Test
    fun `deduplicates by merchant and amount keeping the latest`() {
        val older = now - 30L * 24 * 60 * 60 * 1000
        val bills = BillDetector.detect(
            listOf(
                transaction("1", "Rent", 15000.0, "Rs.15000.00 rent debited", timestamp = older),
                transaction("2", "Rent", 15000.0, "Rs.15000.00 rent debited", timestamp = now),
            ),
            nowMs = now,
        )
        assertEquals(1, bills.size)
        assertEquals(now, bills[0].timestamp)
    }

    @Test
    fun `ignores money-in transactions`() {
        val bills = BillDetector.detect(
            listOf(
                transaction(
                    "1", "Salary", 50000.0, "Salary credited",
                    direction = LedgerDirection.MONEY_IN,
                ),
            ),
            nowMs = now,
        )
        assertTrue(bills.isEmpty())
    }

    @Test
    fun `parses due day from common wordings`() {
        assertEquals(5, BillDetector.parseDueDay("Your electricity bill of Rs.1240 is due on 5."))
        assertEquals(10, BillDetector.parseDueDay("Pay by 10th or late fee applies"))
        assertEquals(7, BillDetector.parseDueDay("Bill due date: 07. Pay now."))
        assertEquals(3, BillDetector.parseDueDay("Rent due by the 3rd of every month"))
        assertNull(BillDetector.parseDueDay("No date mentioned here"))
        assertNull(BillDetector.parseDueDay("due on 45"))
    }

    @Test
    fun `next due rolls to next month when the day has passed`() {
        // 28th is still ahead on 25 Dec, so it stays in December.
        val thisMonth = BillDetector.nextDueEpochMs(28, now, utc)
        assertNotNull(thisMonth)
        val calendar = Calendar.getInstance().apply { timeInMillis = thisMonth!! }
        assertEquals(28, calendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, calendar.get(Calendar.MONTH) + 1)
        assertEquals(2026, calendar.get(Calendar.YEAR))

        // The 20th has passed, so the next due date is in January.
        val nextMonth = BillDetector.nextDueEpochMs(20, now, utc)
        assertNotNull(nextMonth)
        val nextCalendar = Calendar.getInstance().apply { timeInMillis = nextMonth!! }
        assertEquals(20, nextCalendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(1, nextCalendar.get(Calendar.MONTH) + 1)
        assertEquals(2027, nextCalendar.get(Calendar.YEAR))
    }

    @Test
    fun `due day clamps to shorter months`() {
        // 30th does not exist in February 2027 (28 days); it clamps to the 28th.
        val febBase = ZonedDateTime.of(2027, 2, 1, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val clamped = BillDetector.nextDueEpochMs(30, febBase, utc)
        assertNotNull(clamped)
        val calendar = Calendar.getInstance().apply { timeInMillis = clamped!! }
        assertEquals(28, calendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(2, calendar.get(Calendar.MONTH) + 1)
        assertEquals(2027, calendar.get(Calendar.YEAR))
    }

    @Test
    fun `rent and emi match as whole words only`() {
        // "current account" contains the substring "rent" but is not a bill.
        assertTrue(
            BillDetector.detect(
                listOf(transaction("1", "Transfer", 5000.0, "Rs.5000.00 debited from your current account")),
                nowMs = now,
            ).isEmpty(),
        )
        // "semi-annual" contains "emi" but must not raise a bill on its own.
        assertTrue(
            BillDetector.detect(
                listOf(transaction("2", "Plan", 2000.0, "Rs.2000.00 debited for semi-annual plan")),
                nowMs = now,
            ).isEmpty(),
        )
        // A genuine rent debit is still detected.
        assertEquals(
            1,
            BillDetector.detect(
                listOf(transaction("3", "House rent", 12000.0, "Rs.12000.00 rent debited for House rent")),
                nowMs = now,
            ).size,
        )
    }

    @Test
    fun `results sort by soonest known due date`() {
        val bills = BillDetector.detect(
            listOf(
                transaction("1", "Water bill", 400.0, "Water bill Rs.400 due on 28"),
                transaction("2", "Gas bill", 900.0, "Gas bill Rs.900 due on 2"),
                transaction("3", "Misc", 100.0, "Rs.100 debited at store"),
            ),
            nowMs = now,
        )
        assertEquals(2, bills.size)
        val gas = bills.first { it.merchant.contains("Gas", ignoreCase = true) }
        val water = bills.first { it.merchant.contains("Water", ignoreCase = true) }
        // Water (due 28 Dec, still ahead) comes before gas (due 2 Jan, next month).
        assertTrue((water.nextDueEpochMs ?: 0) < (gas.nextDueEpochMs ?: 0))
        assertEquals(bills[0].merchant, water.merchant)
    }
}