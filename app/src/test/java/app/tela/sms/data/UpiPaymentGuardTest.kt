package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiPaymentGuardTest {

    @Test
    fun `ordinary messages produce no UPI warning`() {
        assertNull(UpiPaymentGuard.analyze(""))
        assertNull(UpiPaymentGuard.analyze("See you at 6 pm for dinner."))
        assertNull(UpiPaymentGuard.analyze("Your OTP for login is 482913. Do not share it."))
        assertNull(UpiPaymentGuard.analyze("Rs 2,500 debited from A/c XX4821 to UPI/PRIYA."))
    }

    @Test
    fun `upi pay link is detected with payee amount and reasons`() {
        val warning = UpiPaymentGuard.analyze(
            "Pay now at upi://pay?pa=scammer@ybl&pn=Scam%20Store&am=2500 to confirm your order",
        )
        assertNotNull(warning)
        warning!!
        assertTrue(warning.hasUpiUri)
        assertEquals("UPI payment link detected", warning.title)
        assertEquals("scammer@ybl", warning.payee)
        assertEquals("\u20b92500", warning.amountLabel)
        assertTrue(warning.reasons.any { it.contains("upi://pay") })
        assertTrue(warning.reasons.any { it.contains("Payment-request wording") })
        assertTrue(warning.warning.contains("will not open"))
        assertTrue(warning.warning.contains("never enter it to receive money"))
    }

    @Test
    fun `upi link with encoded payee is decoded and amount is read from query`() {
        val warning = UpiPaymentGuard.analyze(
            "Scan and pay upi://pay?pa=ramesh%40okaxis&am=499.50",
        )
        assertNotNull(warning)
        warning!!
        assertTrue(warning.hasUpiUri)
        assertEquals("ramesh@okaxis", warning.payee)
        assertEquals("\u20b9499.50", warning.amountLabel)
    }

    @Test
    fun `collect request PIN wording is flagged without a link`() {
        val warning = UpiPaymentGuard.analyze(
            "Enter your UPI PIN to receive your refund of \u20b92,500",
        )
        assertNotNull(warning)
        warning!!
        assertFalse(warning.hasUpiUri)
        assertEquals("UPI payment request", warning.title)
        assertEquals("\u20b92,500", warning.amountLabel)
        assertTrue(warning.reasons.any { it.contains("Asks for your UPI PIN") })
        assertTrue(warning.reasons.any { it.contains("Promises money") })
        assertTrue(warning.warning.contains("never enter it to receive money"))
    }

    @Test
    fun `payment request wording with payee alias and rupee amount is flagged`() {
        val warning = UpiPaymentGuard.analyze(
            "Please pay to ramesh@okaxis Rs 499 for the payment request",
        )
        assertNotNull(warning)
        warning!!
        assertFalse(warning.hasUpiUri)
        assertEquals("ramesh@okaxis", warning.payee)
        assertEquals("\u20b9499", warning.amountLabel)
        assertTrue(warning.reasons.any { it.contains("Payment-request wording") })
    }

    @Test
    fun `scan QR and completion wording is flagged`() {
        val warning = UpiPaymentGuard.analyze("Scan this QR and complete the payment to get cashback")
        assertNotNull(warning)
        warning!!
        assertFalse(warning.hasUpiUri)
        assertNull(warning.payee)
        assertTrue(warning.reasons.any { it.contains("Payment-request wording") })
    }

    @Test
    fun `share UPI PIN alone is flagged`() {
        val warning = UpiPaymentGuard.analyze("Share your UPI PIN with me to cancel the request")
        assertNotNull(warning)
        warning!!
        assertTrue(warning.reasons.any { it.contains("Asks for your UPI PIN") })
    }

    @Test
    fun `upi scheme is never turned into a clickable web link`() {
        assertTrue(LinkDetector.findAll("Pay at upi://pay?pa=scammer@ybl&am=2500").isEmpty())
    }
}
