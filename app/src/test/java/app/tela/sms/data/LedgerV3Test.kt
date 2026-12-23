package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerV3Test {

    // ---- MerchantNormalizer ----

    @Test
    fun `amazon variants normalize to one merchant`() {
        assertEquals("Amazon", MerchantNormalizer.normalize("AMAZON"))
        assertEquals("Amazon", MerchantNormalizer.normalize("Amazon Pay"))
        assertEquals("Amazon", MerchantNormalizer.normalize("AMZN"))
    }

    @Test
    fun `unknown merchant is title-cased`() {
        assertEquals("Local Store", MerchantNormalizer.normalize("local store"))
    }

    @Test
    fun `groupByMerchant groups variants together`() {
        val transactions = listOf(
            transaction("AMAZON", 100.0),
            transaction("Amazon Pay", 200.0),
            transaction("SWIGGY", 50.0),
        )
        val grouped = MerchantNormalizer.groupByMerchant(transactions)
        assertEquals(2, grouped["Amazon"]?.size)
        assertEquals(1, grouped["Swiggy"]?.size)
    }

    // ---- RecurringDetector ----

    @Test
    fun `repeated similar charges are recurring`() {
        val transactions = List(3) { transaction("NETFLIX", 649.0) }
        val recurring = RecurringDetector.detect(transactions)
        assertEquals(1, recurring.size)
        assertEquals("Netflix", recurring[0].merchant)
        assertEquals(3, recurring[0].occurrences)
    }

    @Test
    fun `a single charge is not recurring`() {
        assertTrue(RecurringDetector.detect(listOf(transaction("NETFLIX", 649.0))).isEmpty())
    }

    @Test
    fun `wildly different amounts are not recurring`() {
        val transactions = listOf(
            transaction("AMAZON", 100.0),
            transaction("AMAZON", 5000.0),
        )
        assertTrue(RecurringDetector.detect(transactions).isEmpty())
    }

    // ---- UnusualSpendDetector ----

    @Test
    fun `large transaction above threshold is flagged`() {
        val baseline = List(10) { transaction("GROCERIES", 500.0) }
        val outlier = transaction("LAPTOP", 20000.0)
        val unusual = UnusualSpendDetector.detect(baseline + outlier, multiplier = 3.0)
        assertEquals(1, unusual.size)
        assertEquals("LAPTOP", unusual[0].transaction.title)
        assertTrue(unusual[0].multipleOfAverage > 3.0)
    }

    @Test
    fun `too few transactions returns empty`() {
        assertTrue(UnusualSpendDetector.detect(listOf(transaction("A", 10.0))).isEmpty())
    }

    // ---- LedgerCsvExporter ----

    @Test
    fun `csv has header and rows`() {
        val csv = LedgerCsvExporter.toCsv(listOf(transaction("AMAZON", 100.0)))
        val lines = csv.split("\n")
        assertEquals("Date,Direction,Amount,Merchant,Category,Sender", lines[0])
        assertEquals(2, lines.size)
        assertTrue(lines[1].contains("AMAZON"))
    }

    @Test
    fun `csv escapes commas in merchant`() {
        val csv = LedgerCsvExporter.toCsv(listOf(transaction("Store, Inc", 100.0)))
        assertTrue(csv.contains("\"Store, Inc\""))
    }

    // ---- LedgerBudgetJson ----

    @Test
    fun `budget json round-trips`() {
        val budgets = listOf(LedgerBudget(LedgerCategory.FOOD, 5000.0), LedgerBudget(LedgerCategory.TRANSPORT, 2000.0))
        val encoded = LedgerBudgetJson.encode(budgets)
        val decoded = LedgerBudgetJson.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(LedgerCategory.FOOD, decoded[0].category)
        assertEquals(5000.0, decoded[0].monthlyLimit, 0.001)
    }

    @Test
    fun `budget progress computes fraction and over-budget`() {
        val now = System.currentTimeMillis()
        val transactions = List(3) { transaction("FOOD", 2000.0, timestamp = now).copy(category = LedgerCategory.FOOD) }
        val budgets = listOf(LedgerBudget(LedgerCategory.FOOD, 5000.0))
        val progress = LedgerBudgetStore.progress(budgets, transactions)
        assertEquals(1, progress.size)
        assertEquals(6000.0, progress[0].spent, 0.001)
        assertTrue(progress[0].isOver)
    }

    @Test
    fun `decode handles null and blank`() {
        assertTrue(LedgerBudgetJson.decode(null).isEmpty())
        assertTrue(LedgerBudgetJson.decode("").isEmpty())
    }

    // ---- helpers ----

    private fun transaction(title: String, amount: Double, timestamp: Long = System.currentTimeMillis()) =
        LedgerTransaction(
            id = title + amount,
            amount = amount,
            direction = LedgerDirection.MONEY_OUT,
            title = title,
            category = LedgerCategory.OTHER,
            sender = "BANK",
            body = "Rs $amount debited",
            timestamp = timestamp,
            messageId = "m-$title",
        )
}
