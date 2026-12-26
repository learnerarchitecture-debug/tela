package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerFiltersTest {

    private fun transaction(id: String, title: String, sender: String, category: LedgerCategory, direction: LedgerDirection) =
        LedgerTransaction(
            id = id,
            amount = 100.0,
            direction = direction,
            title = title,
            category = category,
            sender = sender,
            body = "body",
            timestamp = 1L,
            messageId = id,
        )

    private val all = listOf(
        transaction("1", "BigBasket", "HDFCBK", LedgerCategory.FOOD, LedgerDirection.MONEY_OUT),
        transaction("2", "Salary", " employer".trim(), LedgerCategory.INCOME, LedgerDirection.MONEY_IN),
        transaction("3", "AIRTEL", "AIRTEL", LedgerCategory.BILLS, LedgerDirection.MONEY_OUT),
    )

    @Test
    fun `inactive query returns everything`() {
        val query = LedgerFilterQuery()
        assertFalse(query.isActive)
        assertEquals(all, LedgerFilters.apply(all, query))
    }

    @Test
    fun `text matches title or sender case insensitively`() {
        assertEquals(
            listOf("1"),
            LedgerFilters.apply(all, LedgerFilterQuery(text = "bigbasket")).map { it.id },
        )
        assertEquals(
            listOf("3"),
            LedgerFilters.apply(all, LedgerFilterQuery(text = "airtel")).map { it.id },
        )
        assertTrue(LedgerFilters.apply(all, LedgerFilterQuery(text = "nobody")).isEmpty())
    }

    @Test
    fun `category and direction filters combine`() {
        assertEquals(
            listOf("3"),
            LedgerFilters.apply(
                all,
                LedgerFilterQuery(categories = setOf(LedgerCategory.BILLS)),
            ).map { it.id },
        )
        assertEquals(
            listOf("2"),
            LedgerFilters.apply(
                all,
                LedgerFilterQuery(direction = LedgerDirection.MONEY_IN),
            ).map { it.id },
        )
        assertEquals(
            listOf("3"),
            LedgerFilters.apply(
                all,
                LedgerFilterQuery(text = "airtel", categories = setOf(LedgerCategory.BILLS), direction = LedgerDirection.MONEY_OUT),
            ).map { it.id },
        )
        assertTrue(
            LedgerFilters.apply(
                all,
                LedgerFilterQuery(categories = setOf(LedgerCategory.FOOD), direction = LedgerDirection.MONEY_IN),
            ).isEmpty(),
        )
    }
}