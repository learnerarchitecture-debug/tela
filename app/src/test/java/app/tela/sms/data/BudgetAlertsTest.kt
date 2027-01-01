package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BudgetAlertsTest {

    private fun progress(category: LedgerCategory, spent: Double, limit: Double) =
        BudgetProgress(budget = LedgerBudget(category, limit), spent = spent)

    // Fixed "now": 15 June 2026.
    private val now = Calendar.getInstance().apply {
        set(2026, Calendar.JUNE, 15, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `thresholds are eighty and one hundred percent`() {
        assertNull(BudgetAlertPolicy.stateFor(progress(LedgerCategory.FOOD, 790.0, 1000.0)))
        assertEquals(BudgetAlertState.NEAR, BudgetAlertPolicy.stateFor(progress(LedgerCategory.FOOD, 800.0, 1000.0)))
        assertEquals(BudgetAlertState.NEAR, BudgetAlertPolicy.stateFor(progress(LedgerCategory.FOOD, 999.0, 1000.0)))
        assertEquals(BudgetAlertState.OVER, BudgetAlertPolicy.stateFor(progress(LedgerCategory.FOOD, 1000.01, 1000.0)))
    }

    @Test
    fun `due alerts skip the already alerted state this month`() {
        val progressList = listOf(
            progress(LedgerCategory.FOOD, 900.0, 1000.0),
            progress(LedgerCategory.TRANSPORT, 100.0, 1000.0),
        )
        val due = BudgetAlertPolicy.dueAlerts(progressList, emptyMap(), now)
        assertEquals(1, due.size)
        assertEquals(LedgerCategory.FOOD, due[0].category)
        assertEquals(BudgetAlertState.NEAR, due[0].state)

        val token = BudgetAlertPolicy.tokenFor(LedgerCategory.FOOD, BudgetAlertState.NEAR, now)
        val afterNear = BudgetAlertPolicy.dueAlerts(progressList, mapOf("FOOD" to token), now)
        assertTrue(afterNear.isEmpty())
    }

    @Test
    fun `state change and month change alert again`() {
        val foodNear = progress(LedgerCategory.FOOD, 900.0, 1000.0)
        val foodOver = progress(LedgerCategory.FOOD, 1200.0, 1000.0)
        val nearToken = BudgetAlertPolicy.tokenFor(LedgerCategory.FOOD, BudgetAlertState.NEAR, now)

        // Near already alerted; crossing to OVER still alerts in the same month.
        val overDue = BudgetAlertPolicy.dueAlerts(listOf(foodOver), mapOf("FOOD" to nearToken), now)
        assertEquals(1, overDue.size)
        assertEquals(BudgetAlertState.OVER, overDue[0].state)

        // Next month the NEAR state can alert again.
        val nextMonth = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.MONTH, 1)
        }.timeInMillis
        val nextToken = BudgetAlertPolicy.tokenFor(LedgerCategory.FOOD, BudgetAlertState.NEAR, nextMonth)
        assertTrue(nextToken != nearToken)
        val nextDue = BudgetAlertPolicy.dueAlerts(listOf(foodNear), mapOf("FOOD" to nearToken), nextMonth)
        assertEquals(1, nextDue.size)
        assertEquals(BudgetAlertState.NEAR, nextDue[0].state)
    }

    @Test
    fun `json round trips and skips junk`() {
        val map = mapOf("FOOD" to "2026-5:NEAR", "TRANSPORT" to "2026-5:OVER")
        assertEquals(map, BudgetAlertJson.decode(BudgetAlertJson.encode(map)))
        assertTrue(BudgetAlertJson.decode(null).isEmpty())
        assertTrue(BudgetAlertJson.decode("not json").isEmpty())
        assertTrue(BudgetAlertJson.decode("""{"": "x", "A": ""}""").isEmpty())
    }
}