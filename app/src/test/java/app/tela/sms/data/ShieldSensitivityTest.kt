package app.tela.sms.data

import app.tela.sms.telephony.TelaPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldSensitivityTest {

    private val unknownSender = "+91 90000 11842"

    @Test
    fun `fromKey parses known keys and falls back to balanced`() {
        assertEquals(ShieldSensitivity.LOW, ShieldSensitivity.fromKey("low"))
        assertEquals(ShieldSensitivity.LOW, ShieldSensitivity.fromKey(" LOW "))
        assertEquals(ShieldSensitivity.BALANCED, ShieldSensitivity.fromKey("balanced"))
        assertEquals(ShieldSensitivity.STRICT, ShieldSensitivity.fromKey("Strict"))
        assertEquals(ShieldSensitivity.BALANCED, ShieldSensitivity.fromKey(null))
        assertEquals(ShieldSensitivity.BALANCED, ShieldSensitivity.fromKey(""))
        assertEquals(ShieldSensitivity.BALANCED, ShieldSensitivity.fromKey("off"))
    }

    @Test
    fun `threshold deltas run from low to strict`() {
        assertTrue(ShieldSensitivity.LOW.fraudDelta > 0)
        assertTrue(ShieldSensitivity.LOW.spamDelta > 0)
        assertEquals(0, ShieldSensitivity.BALANCED.fraudDelta)
        assertEquals(0, ShieldSensitivity.BALANCED.spamDelta)
        assertTrue(ShieldSensitivity.STRICT.fraudDelta < 0)
        assertTrue(ShieldSensitivity.STRICT.spamDelta < 0)
        assertTrue(
            ShieldSensitivity.STRICT.fraudDelta < ShieldSensitivity.BALANCED.fraudDelta &&
                ShieldSensitivity.BALANCED.fraudDelta < ShieldSensitivity.LOW.fraudDelta,
        )
        assertTrue(
            ShieldSensitivity.STRICT.spamDelta < ShieldSensitivity.BALANCED.spamDelta &&
                ShieldSensitivity.BALANCED.spamDelta < ShieldSensitivity.LOW.spamDelta,
        )
    }

    @Test
    fun `pref keys for sensitivity and digest are stable`() {
        assertEquals("shield_sensitivity", TelaPrefs.KEY_SHIELD_SENSITIVITY)
        assertEquals("shield_digest_enabled", TelaPrefs.KEY_SHIELD_DIGEST_ENABLED)
        assertEquals("shield_digest_last_week", TelaPrefs.KEY_SHIELD_DIGEST_LAST_WEEK)
        assertEquals("emergency_lock_pending", TelaPrefs.KEY_EMERGENCY_LOCK_PENDING)
    }

    @Test
    fun `strict flags a weaker fraud signal that balanced leaves alone`() {
        // KYC wording + urgency + unknown sender: below the balanced threshold,
        // above the strict threshold.
        val body = "Your KYC needs attention urgently."
        val balanced = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.BALANCED)
        val strict = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.STRICT)

        assertNotEquals(TelaCategory.FRAUD, balanced.category)
        assertEquals(TelaCategory.FRAUD, strict.category)
        assertTrue(strict.isFlagged)
    }

    @Test
    fun `low needs a stronger fraud signal than balanced`() {
        // KYC update wording + urgency + unknown sender: fraud at balanced,
        // below the stricter low threshold.
        val body = "Please update your KYC details urgently."
        val low = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.LOW)
        val balanced = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.BALANCED)

        assertNotEquals(TelaCategory.FRAUD, low.category)
        assertEquals(TelaCategory.FRAUD, balanced.category)
        assertTrue(balanced.isFlagged)
    }

    @Test
    fun `low still flags hard fraud and obvious spam`() {
        val fraud = ShieldEngine.classify(
            sender = unknownSender,
            body = "Share OTP immediately or your account will be blocked today.",
            sensitivity = ShieldSensitivity.LOW,
        )
        assertEquals(TelaCategory.FRAUD, fraud.category)
        assertTrue(fraud.isFlagged)

        val spam = ShieldEngine.classify(
            sender = "AD-TELEDEAL",
            body = "You have won a free DTH recharge worth Rs 499! Reply YES to claim before 6 PM today.",
            sensitivity = ShieldSensitivity.LOW,
        )
        assertEquals(TelaCategory.SPAM, spam.category)
        assertTrue(spam.isFlagged)
    }

    @Test
    fun `strict flags weaker spam while balanced does not`() {
        val body = "Congratulations on your gift."
        val low = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.LOW)
        val balanced = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.BALANCED)
        val strict = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.STRICT)

        assertNotEquals(TelaCategory.SPAM, low.category)
        assertNotEquals(TelaCategory.SPAM, balanced.category)
        assertEquals(TelaCategory.SPAM, strict.category)
        assertTrue(strict.isFlagged)
    }

    @Test
    fun `low needs stronger spam than balanced`() {
        val body = "Congratulations! Claim your gift."
        val low = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.LOW)
        val balanced = ShieldEngine.classify(unknownSender, body, sensitivity = ShieldSensitivity.BALANCED)

        assertNotEquals(TelaCategory.SPAM, low.category)
        assertEquals(TelaCategory.SPAM, balanced.category)
        assertTrue(balanced.isFlagged)
    }
}
