package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpoofDetectorTest {

    @Test
    fun `header brand mismatch with unofficial link is hard spoof`() {
        val result = SpoofDetector.analyze(
            sender = "VM-HDFCBK",
            body = "Your KYC is expired. Verify at http://hdfc-verify.xyz.com/kyc",
        )
        assertTrue(result.hard)
        assertTrue(result.score > 0)
        assertTrue(result.reasons.any { it.contains("not its official domain") })
    }

    @Test
    fun `official domain link is not spoof`() {
        val result = SpoofDetector.analyze(
            sender = "VM-HDFCBK",
            body = "Your KYC is expired. Verify at http://hdfcbank.com/kyc",
        )
        assertFalse(result.hard)
    }

    @Test
    fun `phone number impersonating RBI asking for OTP is hard spoof`() {
        val result = SpoofDetector.analyze(
            sender = "+91 90000 11842",
            body = "Reserve Bank of India: Share OTP to verify your account immediately.",
            isContact = false,
        )
        assertTrue(result.hard)
        assertTrue(result.reasons.any { it.contains("impersonates") })
    }

    @Test
    fun `saved contact is not flagged as impersonation`() {
        val result = SpoofDetector.analyze(
            sender = "+91 90000 11842",
            body = "Reserve Bank of India: Share OTP to verify your account.",
            isContact = true,
        )
        assertFalse(result.hard)
    }

    @Test
    fun `company header asking for OTP raises spoof signal`() {
        val result = SpoofDetector.analyze(
            sender = "VM-ICICIB",
            body = "Share OTP with us to verify your identity.",
            isContact = false,
        )
        assertTrue(result.score > 0)
        assertTrue(result.reasons.any { it.contains("asks for OTP") })
    }

    @Test
    fun `empty body returns none`() {
        val result = SpoofDetector.analyze("+91 90000 11842", "")
        assertEquals(0, result.score)
        assertFalse(result.hard)
    }
}
