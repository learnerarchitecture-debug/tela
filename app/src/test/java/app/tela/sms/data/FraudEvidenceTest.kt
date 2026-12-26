package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FraudEvidenceTest {

    private fun message(id: String, body: String, outgoing: Boolean = false) = Message(
        id = id,
        body = body,
        timeLabel = "10:00",
        isOutgoing = outgoing,
        category = TelaCategory.FRAUD,
        timestamp = 1_800_000_000_000L,
        threadId = 3L,
    )

    private fun conversation() = Conversation(
        id = "c1",
        name = "Unknown",
        address = "+919900112233",
        avatarColorIndex = 0,
        category = TelaCategory.FRAUD,
        messages = listOf(
            message("m1", "Your KYC will be blocked today. Share OTP 558899 to remain active."),
            message("m2", "Transfer Rs.50000 to ac 123456789012 for verification"),
        ),
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = 3L,
    )

    @Test
    fun `redaction hides OTP codes completely`() {
        val redacted = FraudEvidence.redactSensitive("Share OTP 558899 now")
        assertFalse(redacted.contains("558899"))
        assertTrue(redacted.contains("[OTP hidden]"))
    }

    @Test
    fun `redaction keeps only last four digits of long account numbers`() {
        val redacted = FraudEvidence.redactSensitive("Transfer to ac 123456789012 now")
        assertFalse(redacted.contains("123456789012"))
        assertTrue(redacted.contains("9012"))
        assertTrue(redacted.contains("******"))
    }

    @Test
    fun `short amounts are left alone`() {
        val redacted = FraudEvidence.redactSensitive("Paid Rs.50000 for the form")
        assertEquals("Paid Rs.50000 for the form", redacted)
    }

    @Test
    fun `evidence summary carries thread details reasons and redacted bodies`() {
        val evidence = FraudEvidence.build(
            conversation(),
            shieldReasons = listOf("KYC block threat", "Asks you to share an OTP"),
            nowMs = 1_800_000_000_000L,
        )
        assertTrue(evidence.contains("Tela Shield evidence summary"))
        assertTrue(evidence.contains("+919900112233"))
        assertTrue(evidence.contains("Fraud"))
        assertTrue(evidence.contains("KYC block threat"))
        assertTrue(evidence.contains("Asks you to share an OTP"))
        assertFalse(evidence.contains("558899"))
        assertFalse(evidence.contains("123456789012"))
        assertTrue(evidence.contains("1930"))
        assertTrue(evidence.contains("cybercrime.gov.in"))
        assertTrue(evidence.contains("1909"))
    }

    @Test
    fun `evidence caps the message excerpt`() {
        val many = Conversation(
            id = "big",
            name = "Many",
            address = "+919000000001",
            avatarColorIndex = 0,
            category = TelaCategory.SPAM,
            messages = (1..40).map { message("m$it", "Message number $it with enough words to matter") },
            unreadCount = 0,
            isPinned = false,
            simLabel = "SIM 1",
            threadId = 9L,
        )
        val evidence = FraudEvidence.build(many, maxMessages = 25, nowMs = 1_800_000_000_000L)
        assertTrue(evidence.contains("Messages shown: 25 (last 25 of 40)"))
        assertTrue(evidence.contains("Message number 40"))
        assertFalse(evidence.contains("Message number 1:"))
    }

    @Test
    fun `suggested file name marks evidence exports`() {
        val name = FraudEvidence.suggestedFileName(conversation(), nowMs = 1_800_000_000_000L)
        assertTrue(name.startsWith("tela-evidence-919900112233-"))
        assertTrue(name.endsWith(".txt"))
    }
}