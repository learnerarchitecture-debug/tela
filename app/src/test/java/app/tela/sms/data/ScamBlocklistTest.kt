package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScamBlocklistTest {

    @Test
    fun `digital arrest phrase is hard fraud`() {
        val matches = ScamBlocklist.match("+91 90000 11842", "You are under digital arrest. Pay now.")
        assertTrue(matches.any { it.reason.contains("digital-arrest") && it.hard })
    }

    @Test
    fun `share otp is hard fraud`() {
        val matches = ScamBlocklist.match("Unknown", "Share OTP with the delivery agent immediately.")
        assertTrue(matches.any { it.reason.contains("share an OTP") && it.hard })
    }

    @Test
    fun `upi pin request is hard fraud`() {
        val matches = ScamBlocklist.match("Unknown", "Enter upi pin to receive money.")
        assertTrue(matches.any { it.reason.contains("UPI PIN") && it.hard })
    }

    @Test
    fun `install apk is hard fraud`() {
        val matches = ScamBlocklist.match("Unknown", "Install apk to verify your account.")
        assertTrue(matches.any { it.reason.contains("Side-load APK") && it.hard })
    }

    @Test
    fun `normal transaction produces no matches`() {
        val matches = ScamBlocklist.match("HDFC Bank", "₹500 credited to your account ending 1234.")
        assertTrue(matches.isEmpty())
    }

    @Test
    fun `score sums all match points`() {
        val score = ScamBlocklist.score("Unknown", "Digital arrest scam. Share OTP immediately.")
        assertTrue(score > 0)
    }

    @Test
    fun `isHard returns true for hard matches`() {
        assertTrue(ScamBlocklist.isHard("Unknown", "Digital arrest. Pay now."))
        assertFalse(ScamBlocklist.isHard("HDFC Bank", "₹500 credited to your account."))
    }
}
