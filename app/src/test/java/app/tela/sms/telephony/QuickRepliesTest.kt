package app.tela.sms.telephony

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickRepliesTest {

    @Test
    fun `json round trip keeps id and text`() {
        val replies = listOf(
            QuickReply("a", "On my way"),
            QuickReply("b", "Will update you shortly"),
        )
        val decoded = QuickReplyJson.decode(QuickReplyJson.encode(replies))
        assertEquals(replies, decoded)
    }

    @Test
    fun `decode skips blank or malformed entries`() {
        val raw = """[{"id":"a","text":"ok"},{"id":"","text":"no id"},{"id":"b","text":"  "},"junk",{"text":"no text"}]"""
        val decoded = QuickReplyJson.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("a", decoded[0].id)
    }

    @Test
    fun `decode trims over-long text`() {
        val long = "x".repeat(400)
        val raw = QuickReplyJson.encode(listOf(QuickReply("a", long)))
        val decoded = QuickReplyJson.decode(raw)
        assertEquals(QuickReplyStore.MAX_TEXT_LENGTH, decoded[0].text.length)
    }

    @Test
    fun `blank and null input decode to empty lists`() {
        assertTrue(QuickReplyJson.decode(null).isEmpty())
        assertTrue(QuickReplyJson.decode("").isEmpty())
        assertTrue(QuickReplyJson.encode(emptyList()) == "[]")
    }
}