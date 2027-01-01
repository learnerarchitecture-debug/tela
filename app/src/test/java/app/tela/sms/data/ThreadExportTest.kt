package app.tela.sms.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadExportTest {

    private fun message(id: String, body: String, outgoing: Boolean = false) = Message(
        id = id,
        body = body,
        timeLabel = "10:00",
        isOutgoing = outgoing,
        category = if (outgoing) TelaCategory.PERSONAL else TelaCategory.OTP,
        timestamp = 1_800_000_000_000L,
        threadId = 7L,
    )

    private fun conversation() = Conversation(
        id = "c1",
        name = "Bank of Test",
        address = "+919812345678",
        avatarColorIndex = 0,
        category = TelaCategory.OTP,
        messages = listOf(
            message("m1", "Your OTP is 482913 for login"),
            message("m2", "Thanks!", outgoing = true),
        ),
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = 7L,
    )

    @Test
    fun `text export includes header and every message body`() {
        val text = ThreadExport.formatText(conversation(), nowMs = 1_800_000_000_000L)
        assertTrue(text.contains("Tela conversation export"))
        assertTrue(text.contains("Bank of Test"))
        assertTrue(text.contains("+919812345678"))
        assertTrue(text.contains("Your OTP is 482913 for login"))
        assertTrue(text.contains("Thanks!"))
    }

    @Test
    fun `redaction hides the OTP code but keeps the rest of the message`() {
        val redacted = ThreadExport.redactOtpCodes("Your OTP is 482913 for login")
        assertEquals("Your OTP is [OTP hidden] for login", redacted)
        val text = ThreadExport.formatText(conversation(), redactOtp = true, nowMs = 1_800_000_000_000L)
        assertFalse(text.contains("482913"))
        assertTrue(text.contains("[OTP hidden]"))
        assertTrue(text.contains("OTP codes in this file are hidden"))
    }

    @Test
    fun `sensitive redaction also masks long account numbers`() {
        val redacted = ThreadExport.redactSensitive("Transfer to ac 123456789012 now")
        assertFalse(redacted.contains("123456789012"))
        assertTrue(redacted.contains("9012"))
        val otp = ThreadExport.redactSensitive("Your OTP is 482913 for login")
        assertEquals("Your OTP is [OTP hidden] for login", otp)
        val amount = ThreadExport.redactSensitive("Paid Rs.50000 for the form")
        assertTrue(amount.contains("50000"))
    }

    @Test
    fun `redacted export notes both OTP and long-number masking`() {
        val text = ThreadExport.formatText(conversation(), redactOtp = true, nowMs = 1_800_000_000_000L)
        assertTrue(text.contains("long digit runs are masked"))
    }

    @Test
    fun `json export parses and carries every message`() {
        val json = JSONObject(ThreadExport.formatJson(conversation(), redactOtp = true))
        assertEquals("Tela", json.getString("app"))
        assertEquals("conversation-export", json.getString("kind"))
        assertEquals("+919812345678", json.getString("address"))
        assertTrue(json.getBoolean("redactedOtp"))
        val messages = json.getJSONArray("messages")
        assertEquals(2, messages.length())
        assertEquals("outgoing", messages.getJSONObject(1).getString("direction"))
        assertFalse(messages.getJSONObject(0).getString("body").contains("482913"))
    }

    @Test
    fun `suggested file name uses address digits and extension`() {
        val name = ThreadExport.suggestedFileName(conversation(), "txt", nowMs = 1_800_000_000_000L)
        assertTrue(name.startsWith("tela-thread-919812345678-"))
        assertTrue(name.endsWith(".txt"))
        val jsonName = ThreadExport.suggestedFileName(conversation(), "json", nowMs = 1_800_000_000_000L)
        assertTrue(jsonName.endsWith(".json"))
    }

    @Test
    fun `mms messages are annotated with attachment counts`() {
        val mms = conversation().copy(
            messages = listOf(
                Message(
                    id = "x1",
                    body = "",
                    timeLabel = "10:00",
                    isOutgoing = false,
                    category = TelaCategory.PERSONAL,
                    timestamp = 1_800_000_000_000L,
                    isMms = true,
                    attachments = listOf(
                        MessageAttachment(partId = 1, contentType = "image/jpeg"),
                        MessageAttachment(partId = 2, contentType = "image/png"),
                    ),
                ),
            ),
        )
        val text = ThreadExport.formatText(mms, nowMs = 1_800_000_000_000L)
        assertTrue(text.contains("MMS, 2 attachments"))
    }
}