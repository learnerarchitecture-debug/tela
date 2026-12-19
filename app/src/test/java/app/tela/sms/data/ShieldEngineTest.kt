package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldEngineTest {

    @Test
    fun `electricity bill kyc message with shortened link is fraud`() {
        val verdict = ShieldEngine.classify(
            sender = "+91 90000 11842",
            body = "Dear customer, your electricity bill is overdue. Your power will be disconnected today. Update KYC immediately: http://bit.ly/kyc-update-24x7",
        )
        assertEquals(TelaCategory.FRAUD, verdict.category)
        assertTrue(verdict.isFlagged)
        assertTrue(verdict.reasons.any { it.contains("Shortened link") })
        assertTrue(verdict.reasons.any { it.contains("KYC") })
    }

    @Test
    fun `otp message is classified as otp and not flagged`() {
        val verdict = ShieldEngine.classify(
            sender = "JD-QCKPAY",
            body = "482913 is your QuickPay OTP for login. Valid for 5 minutes. Never share this code with anyone.",
        )
        assertEquals(TelaCategory.OTP, verdict.category)
        assertFalse(verdict.isFlagged)
    }

    @Test
    fun `doorstep delivery code stays in transactions`() {
        val verdict = ShieldEngine.classify(
            sender = "JD-QCKSHIP",
            body = "Your parcel TELA9284 is out for delivery today between 2–6 PM. Share OTP 4471 with the delivery agent only at your door.",
        )
        assertEquals(TelaCategory.TRANSACTIONS, verdict.category)
    }

    @Test
    fun `bank debit alert is transactional`() {
        val verdict = ShieldEngine.classify(
            sender = "JD-BNBANK",
            body = "Rs 2,500.00 debited from A/c XX4821 on 18-12-26 to UPI/PRIYA. Bal Rs 48,210.35.",
        )
        assertEquals(TelaCategory.TRANSACTIONS, verdict.category)
    }

    @Test
    fun `free dth recharge reply yes is spam`() {
        val verdict = ShieldEngine.classify(
            sender = "AD-TELEDEAL",
            body = "You have won a free DTH recharge worth Rs 499! Reply YES to claim before 6 PM today.",
        )
        assertEquals(TelaCategory.SPAM, verdict.category)
        assertTrue(verdict.isFlagged)
    }

    @Test
    fun `festive sale from promotional header is promotion`() {
        val verdict = ShieldEngine.classify(
            sender = "AD-KALAKRT",
            body = "Kalakart Festive Sale: Up to 60% off on electronics and home. Offer ends midnight. Shop: https://klk.in/festive",
        )
        assertEquals(TelaCategory.PROMOTIONS, verdict.category)
        assertFalse(verdict.isFlagged)
    }

    @Test
    fun `personal message from known contact stays personal`() {
        val verdict = ShieldEngine.classify(
            sender = "+91 98765 43210",
            body = "Are we still on for dinner at 8? There's a new place near Indiranagar.",
            isContact = true,
        )
        assertEquals(TelaCategory.PERSONAL, verdict.category)
        assertFalse(verdict.isFlagged)
    }

    @Test
    fun `asking to share otp is fraud`() {
        val verdict = ShieldEngine.classify(
            sender = "+91 90000 11842",
            body = "Sir, your KYC is pending. Share OTP immediately or your account will be blocked.",
        )
        assertEquals(TelaCategory.FRAUD, verdict.category)
    }

    @Test
    fun `dlt style header detection`() {
        assertTrue(ShieldEngine.isLikelyHeader("JD-BNBANK"))
        assertTrue(ShieldEngine.isLikelyHeader("AD-KALAKRT"))
        assertFalse(ShieldEngine.isLikelyHeader("+91 90000 11842"))
        assertTrue(ShieldEngine.isPromotionalHeader("AD-KALAKRT"))
    }
}
