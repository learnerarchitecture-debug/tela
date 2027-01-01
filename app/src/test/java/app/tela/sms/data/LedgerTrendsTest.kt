package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LedgerTrendsTest {

    private fun calendarOf(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            set(year, month, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private fun tx(
        messageId: String,
        amount: Double,
        direction: LedgerDirection = LedgerDirection.MONEY_OUT,
        category: LedgerCategory = LedgerCategory.FOOD,
        epochMs: Long,
    ) = LedgerTransaction(
        id = messageId,
        amount = amount,
        direction = direction,
        title = "T",
        category = category,
        sender = "X",
        body = "b",
        timestamp = epochMs,
        messageId = messageId,
    )

    // Fixed "now": 15 June 2026. Test and analyzer share the device default zone.
    private val now = calendarOf(2026, Calendar.JUNE, 15).timeInMillis
    private val may = calendarOf(2026, Calendar.MAY, 10).timeInMillis
    private val april = calendarOf(2026, Calendar.APRIL, 10).timeInMillis

    @Test
    fun `empty input produces empty trends`() {
        val trends = LedgerTrendAnalyzer.analyze(emptyList(), now)
        assertTrue(trends.months.isEmpty())
        assertNull(trends.spendChangeVsLastMonthPct)
        assertNull(trends.threeMonthAverageOut)
    }

    @Test
    fun `months are newest first with totals and top category`() {
        val transactions = listOf(
            tx("a", 500.0, epochMs = calendarOf(2026, Calendar.JUNE, 2).timeInMillis),
            tx("b", 100.0, category = LedgerCategory.TRANSPORT, epochMs = calendarOf(2026, Calendar.JUNE, 3).timeInMillis),
            tx("c", 75.0, direction = LedgerDirection.MONEY_IN, category = LedgerCategory.INCOME, epochMs = calendarOf(2026, Calendar.JUNE, 4).timeInMillis),
            tx("d", 400.0, epochMs = may),
        )
        val trends = LedgerTrendAnalyzer.analyze(transactions, now)
        assertEquals(2, trends.months.size)
        val june = trends.months[0]
        assertEquals("2026-5", june.monthKey)
        assertEquals(600.0, june.moneyOut, 0.001)
        assertEquals(75.0, june.moneyIn, 0.001)
        assertEquals(LedgerCategory.FOOD, june.topCategory)
        assertEquals(3, june.transactionCount)
        val mayTrend = trends.months[1]
        assertEquals("2026-4", mayTrend.monthKey)
        assertEquals(400.0, mayTrend.moneyOut, 0.001)
        // (600 - 400) / 400 * 100 = 50%
        assertEquals(50.0, trends.spendChangeVsLastMonthPct!!, 0.001)
        // (600 + 400 + 0) / 3
        assertEquals(333.334, trends.threeMonthAverageOut!!, 0.01)
    }

    @Test
    fun `months without activity are hidden but still count in the average`() {
        val transactions = listOf(
            tx("a", 300.0, epochMs = calendarOf(2026, Calendar.JUNE, 2).timeInMillis),
            tx("b", 300.0, epochMs = april),
        )
        val trends = LedgerTrendAnalyzer.analyze(transactions, now)
        // June and April show; May (no data) stays hidden.
        assertEquals(2, trends.months.size)
        assertEquals("2026-5", trends.months[0].monthKey)
        assertEquals("2026-3", trends.months[1].monthKey)
        // (300 + 0 + 300) / 3
        assertEquals(200.0, trends.threeMonthAverageOut!!, 0.001)
        // Last month (May) had no spend, so there is nothing to compare against.
        assertNull(trends.spendChangeVsLastMonthPct)
    }

    @Test
    fun `current month is shown even when empty`() {
        val transactions = listOf(tx("a", 300.0, epochMs = may))
        val trends = LedgerTrendAnalyzer.analyze(transactions, now)
        assertEquals(2, trends.months.size)
        assertEquals("2026-5", trends.months[0].monthKey)
        assertEquals(0.0, trends.months[0].moneyOut, 0.001)
        // A quiet current month against a spending last month is a full drop.
        assertEquals(-100.0, trends.spendChangeVsLastMonthPct!!, 0.001)
    }

    @Test
    fun `single month has no change figure`() {
        val transactions = listOf(tx("a", 300.0, epochMs = calendarOf(2026, Calendar.JUNE, 2).timeInMillis))
        val trends = LedgerTrendAnalyzer.analyze(transactions, now)
        assertEquals(1, trends.months.size)
        assertNull(trends.spendChangeVsLastMonthPct)
        assertEquals(100.0, trends.threeMonthAverageOut!!, 0.001)
    }
}