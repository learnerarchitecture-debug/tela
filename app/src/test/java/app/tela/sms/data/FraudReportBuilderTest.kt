package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FraudReportBuilderTest {

    @Test
    fun `report contains sender category and body excerpt`() {
        val report = FraudReportBuilder.build(
            sender = "+91 90000 11842",
            body = "Your KYC is expired. Click http://fake-bank.com/kyc now.",
            category = TelaCategory.FRAUD,
            shieldReasons = listOf("KYC update request", "Unknown sender"),
            receivedAt = 1734567890000L,
        )

        assertTrue(report.summary.contains("+91 90000 11842"))
        assertTrue(report.summary.contains("Fraud"))
        assertTrue(report.summary.contains("KYC update request"))
        assertTrue(report.summary.contains("Your KYC is expired"))
        assertTrue(report.summary.contains("http://fake-bank.com"))
    }

    @Test
    fun `sms uri uses 1909 reporting number`() {
        val report = FraudReportBuilder.build(
            sender = "Unknown",
            body = "Test message",
            category = TelaCategory.SPAM,
        )
        assertTrue(report.smsUri.startsWith("sms:1909"))
    }

    @Test
    fun `helpline uri uses 1930`() {
        val report = FraudReportBuilder.build(
            sender = "Unknown",
            body = "Test",
            category = TelaCategory.FRAUD,
        )
        assertEquals("tel:1930", report.helplineUri)
    }

    @Test
    fun `web portal is cybercrime gov in`() {
        val report = FraudReportBuilder.build(
            sender = "Unknown",
            body = "Test",
            category = TelaCategory.FRAUD,
        )
        assertEquals("https://cybercrime.gov.in", report.webPortalUri)
    }

    @Test
    fun `empty sender shows unknown sender`() {
        val report = FraudReportBuilder.build(
            sender = "",
            body = "Test",
            category = TelaCategory.PROMOTIONS,
        )
        assertTrue(report.summary.contains("Unknown sender"))
    }
}
