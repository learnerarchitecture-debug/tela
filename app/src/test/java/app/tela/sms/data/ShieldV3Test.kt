package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldV3Test {

    // ---- SenderVerification ----

    @Test
    fun `bank claim from plain phone number is a mismatch`() {
        val result = SenderVerification.analyze(
            "+91 90000 11842",
            "HDFC Bank: your account will be blocked. Update KYC now.",
        )
        assertTrue(result.mismatch)
        assertEquals("HDFC Bank", result.claimedIdentity)
        assertTrue(result.points > 0)
    }

    @Test
    fun `matching DLT header is not a mismatch`() {
        val result = SenderVerification.analyze(
            "VM-HDFCBK",
            "HDFC Bank: your statement is ready.",
        )
        assertFalse(result.mismatch)
    }

    @Test
    fun `no identity claim means no mismatch`() {
        val result = SenderVerification.analyze("+91 90000 11842", "Hey, are we still on for lunch?")
        assertFalse(result.mismatch)
        assertEquals(0, result.points)
    }

    // ---- MassScamDetector ----

    @Test
    fun `same scam text from three senders is a campaign`() {
        val conversations = listOf(
            conversation("111", "Sender A", scamBody()),
            conversation("222", "Sender B", scamBody()),
            conversation("333", "Sender C", scamBody()),
        )
        val campaigns = MassScamDetector.detect(conversations)
        assertEquals(1, campaigns.size)
        assertTrue(campaigns[0].isMassScam)
        assertEquals(3, campaigns[0].senderCount)
    }

    @Test
    fun `two senders is below the campaign threshold`() {
        val conversations = listOf(
            conversation("111", "Sender A", scamBody()),
            conversation("222", "Sender B", scamBody()),
        )
        assertTrue(MassScamDetector.detect(conversations).isEmpty())
    }

    @Test
    fun `different bodies do not group`() {
        val conversations = listOf(
            conversation("111", "A", "Win a free prize now!"),
            conversation("222", "B", "Your OTP is 123456"),
            conversation("333", "C", "Buy groceries today"),
        )
        assertTrue(MassScamDetector.detect(conversations).isEmpty())
    }

    @Test
    fun `fingerprint normalizes digits and case`() {
        val a = MassScamDetector.fingerprint("Claim ₹500 now! Ref 12345")
        val b = MassScamDetector.fingerprint("claim ₹500 now! ref 99999")
        assertEquals(a, b)
    }

    // ---- DuplicateSenderDetector ----

    @Test
    fun `same number with two names is a duplicate`() {
        val conversations = listOf(
            conversation("9000011842", "Rahul", "hi"),
            conversation("+91 90000 11842", "Loan Offer", "loan"),
        )
        val duplicates = DuplicateSenderDetector.detect(conversations)
        assertEquals(1, duplicates.size)
        assertTrue(duplicates[0].isDuplicate)
        assertEquals(2, duplicates[0].names.size)
    }

    @Test
    fun `different numbers are not duplicates`() {
        val conversations = listOf(
            conversation("9000011842", "Rahul", "hi"),
            conversation("9111111111", "Priya", "hi"),
        )
        assertTrue(DuplicateSenderDetector.detect(conversations).isEmpty())
    }

    // ---- ScamEducation ----

    @Test
    fun `kyc wording returns the kyc card`() {
        val cards = ScamEducation.cardsFor("Update your KYC immediately or account blocked")
        assertTrue(cards.any { it.id == "kyc" })
    }

    @Test
    fun `otp theft wording returns the otp card`() {
        val cards = ScamEducation.cardsFor("Share OTP to receive your refund")
        assertTrue(cards.any { it.id == "otp" })
    }

    @Test
    fun `normal message returns no cards`() {
        assertTrue(ScamEducation.cardsFor("See you at 6pm").isEmpty())
    }

    @Test
    fun `cardFor returns a known card`() {
        assertEquals("Digital arrest / impersonation", ScamEducation.cardFor("digital-arrest")?.title)
        assertEquals(null, ScamEducation.cardFor("does-not-exist"))
    }

    // ---- helpers ----

    private fun scamBody() = "Your account will be blocked today. Update KYC at http://bit.ly/kyc"

    private fun conversation(address: String, name: String, body: String) = Conversation(
        id = "thread-$address",
        name = name,
        address = address,
        avatarColorIndex = 0,
        category = TelaCategory.FRAUD,
        messages = listOf(
            Message(
                id = "msg-$address",
                body = body,
                timeLabel = "10:00",
                isOutgoing = false,
                category = TelaCategory.FRAUD,
                timestamp = System.currentTimeMillis(),
            ),
        ),
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = address.hashCode().toLong(),
    )
}
