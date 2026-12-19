package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveShieldTest {

    private val scamSender = "+91 90000 11842"
    private val electricityBody = "Dear customer your electricity bill is overdue"
    private val offerBody = "Free recharge offer"

    @Test
    fun `blocked feedback increases sender and token risk and explains it`() {
        val profile = AdaptiveShieldProfile.EMPTY.withFeedback(
            sender = scamSender,
            feedback = ShieldFeedback.BLOCKED,
            body = electricityBody,
        )
        val stats = profile.stats()
        assertEquals(1, stats.blockedSenders)
        assertEquals(0, stats.trustedSenders)
        assertEquals(3, stats.learnedTokens)

        val adjustment = profile.adjustmentFor(scamSender, electricityBody)
        assertTrue(adjustment.senderBias > 0)
        assertTrue(adjustment.tokenBias > 0)
        assertTrue(adjustment.positiveReasons.any { it.contains("senders you blocked") })
        assertTrue(adjustment.positiveReasons.any { it.contains("marked as spam") })
    }

    @Test
    fun `trusted feedback lowers sender risk and leaves spam counters clean`() {
        val blocked = AdaptiveShieldProfile.EMPTY.withFeedback(
            sender = scamSender,
            feedback = ShieldFeedback.BLOCKED,
            body = offerBody,
        )
        val trusted = blocked.withFeedback(
            sender = scamSender,
            feedback = ShieldFeedback.TRUSTED,
            body = offerBody,
        )
        val stats = trusted.stats()
        assertEquals(0, stats.blockedSenders)
        assertEquals(1, stats.trustedSenders)
        val adjustment = trusted.adjustmentFor(scamSender, offerBody)
        assertTrue(adjustment.senderBias < 0)
        assertTrue(adjustment.negativeReasons.any { it.contains("You trust this sender") })
    }

    @Test
    fun `engaged feedback accumulates replying signal`() {
        val profile = AdaptiveShieldProfile.EMPTY
            .withFeedback(scamSender, ShieldFeedback.ENGAGED, offerBody)
            .withFeedback(scamSender, ShieldFeedback.ENGAGED, offerBody)
        assertEquals(1, profile.stats().engagedSenders)
        assertTrue(profile.adjustmentFor(scamSender, offerBody).senderBias < 0)
    }

    @Test
    fun `profile survives encode decode roundtrip and rejects garbage`() {
        val original = AdaptiveShieldProfile.EMPTY
            .withFeedback(scamSender, ShieldFeedback.BLOCKED, electricityBody)
            .withFeedback("VM-HDFCBK", ShieldFeedback.TRUSTED, null)
        val decoded = AdaptiveShieldProfile.decode(original.encode())
        assertEquals(original.encode(), decoded.encode())
        assertEquals(original.stats(), decoded.stats())
        assertEquals(AdaptiveShieldProfile.EMPTY.stats(), AdaptiveShieldProfile.decode("not json").stats())
        assertEquals(AdaptiveShieldProfile.EMPTY.stats(), AdaptiveShieldProfile.decode(null).stats())
    }

    @Test
    fun `blocked sender feedback can push a borderline scam over the fraud threshold`() {
        val baseline = ShieldEngine.classify(sender = scamSender, body = electricityBody)
        assertFalse(baseline.isFlagged)
        assertEquals(TelaCategory.PERSONAL, baseline.category)

        val profile = AdaptiveShieldProfile.EMPTY
            .withFeedback(scamSender, ShieldFeedback.BLOCKED, electricityBody)
            .withFeedback(scamSender, ShieldFeedback.BLOCKED, electricityBody)
        val adapted = ShieldEngine.classify(sender = scamSender, body = electricityBody, adaptive = profile)
        assertEquals(TelaCategory.FRAUD, adapted.category)
        assertTrue(adapted.isFlagged)
        assertTrue(adapted.reasons.any { it.contains("senders you blocked") || it.contains("marked as spam") })
    }

    @Test
    fun `adaptive spam feedback turns a borderline promo into spam`() {
        val baseline = ShieldEngine.classify(sender = scamSender, body = offerBody)
        assertEquals(TelaCategory.PROMOTIONS, baseline.category)
        assertFalse(baseline.isFlagged)

        val profile = AdaptiveShieldProfile.EMPTY.withFeedback(
            sender = scamSender,
            feedback = ShieldFeedback.BLOCKED,
            body = offerBody,
        )
        val adapted = ShieldEngine.classify(sender = scamSender, body = offerBody, adaptive = profile)
        assertEquals(TelaCategory.SPAM, adapted.category)
        assertTrue(adapted.isFlagged)
        assertTrue(adapted.reasons.any { it.contains("senders you blocked") })
    }

    @Test
    fun `learned trust cannot override hard fraud signals such as shortened links`() {
        val body = "Dear customer, your electricity bill is overdue. Your power will be disconnected today. " +
            "Update KYC immediately: http://bit.ly/kyc-update-24x7"
        var profile = AdaptiveShieldProfile.EMPTY
        repeat(5) {
            profile = profile.withFeedback(scamSender, ShieldFeedback.TRUSTED, body)
        }
        val verdict = ShieldEngine.classify(sender = scamSender, body = body, adaptive = profile)
        assertEquals(TelaCategory.FRAUD, verdict.category)
        assertTrue(verdict.isFlagged)
        assertTrue(verdict.reasons.any { it.contains("Shortened link") })
    }

    @Test
    fun `token weights and counters stay bounded`() {
        var profile = AdaptiveShieldProfile.EMPTY
        repeat(50) {
            profile = profile.withFeedback(scamSender, ShieldFeedback.BLOCKED, offerBody)
        }
        val adjustment = profile.adjustmentFor(scamSender, offerBody)
        assertTrue(adjustment.senderBias <= 40)
        assertTrue(adjustment.tokenBias <= 15)
        assertEquals(1, profile.stats().blockedSenders)
    }
}
