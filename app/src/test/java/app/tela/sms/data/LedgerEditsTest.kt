package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerEditsTest {

    private fun tx(messageId: String, category: LedgerCategory = LedgerCategory.FOOD) =
        LedgerTransaction(
            id = messageId,
            amount = 100.0,
            direction = LedgerDirection.MONEY_OUT,
            title = "T",
            category = category,
            sender = "X",
            body = "b",
            timestamp = 0L,
            messageId = messageId,
        )

    @Test
    fun `empty edits return the same list`() {
        val transactions = listOf(tx("a"))
        assertSame(transactions, applyLedgerEdits(transactions, emptyList()))
    }

    @Test
    fun `excluded messages drop out and overrides replace the category`() {
        val transactions = listOf(
            tx("a"),
            tx("b"),
            tx("c", category = LedgerCategory.TRANSPORT),
        )
        val edits = listOf(
            LedgerEdit(messageId = "a", excluded = true),
            LedgerEdit(messageId = "b", categoryOverride = LedgerCategory.BILLS),
            LedgerEdit(messageId = "zzz", excluded = true), // unknown id: ignored
        )
        val result = applyLedgerEdits(transactions, edits)
        assertEquals(listOf("b", "c"), result.map { it.messageId })
        assertEquals(LedgerCategory.BILLS, result[0].category)
        assertEquals(LedgerCategory.TRANSPORT, result[1].category)
    }

    @Test
    fun `json round trips and skips junk`() {
        val edits = listOf(
            LedgerEdit(messageId = "a", excluded = true),
            LedgerEdit(messageId = "b", categoryOverride = LedgerCategory.HEALTH),
        )
        assertEquals(edits, LedgerEditJson.decode(LedgerEditJson.encode(edits)))
        assertTrue(LedgerEditJson.decode(null).isEmpty())
        assertTrue(LedgerEditJson.decode("not json").isEmpty())

        val junk = LedgerEditJson.decode(
            """[{"messageId":"","excluded":true},{"nope":1},"bad",{"messageId":"ok"},{"messageId":"weird","category":"NOPE"}]""",
        )
        assertEquals(2, junk.size)
        assertEquals("ok", junk[0].messageId)
        assertNull(junk[0].categoryOverride)
        // An unknown category name degrades to no override instead of dropping the row.
        assertEquals("weird", junk[1].messageId)
        assertNull(junk[1].categoryOverride)
    }
}