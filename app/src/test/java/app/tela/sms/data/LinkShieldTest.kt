package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkShieldTest {

    @Test
    fun `shortened KYC link is flagged as phishing with reasons`() {
        val body = "Update KYC now: http://bit.ly/kyc-update-24x7"
        val report = LinkShield.check("http://bit.ly/kyc-update-24x7", body)
        assertEquals(LinkVerdict.PHISHING, report.verdict)
        assertEquals("bit.ly", report.domain)
        assertFalse(report.isOfficialDomain)
        assertTrue(report.reasons.any { it.contains("Shortened link") })
        assertTrue(report.reasons.any { it.contains("Unencrypted link") })
        assertTrue(report.reasons.any { it.contains("kyc", ignoreCase = true) })
        assertTrue(report.warning.contains("phishing", ignoreCase = true))
        assertTrue(report.score >= 30)
    }

    @Test
    fun `raw IP and verify path is phishing`() {
        val report = LinkShield.check("http://192.168.10.24/verify", "Login at http://192.168.10.24/verify")
        assertEquals(LinkVerdict.PHISHING, report.verdict)
        assertTrue(report.reasons.any { it.contains("Raw IP") })
        assertTrue(report.reasons.any { it.contains("Unencrypted link") })
    }

    @Test
    fun `punycode lookalike domain is phishing`() {
        val report = LinkShield.check("https://xn--paypa1-secure.com/", "Verify at https://xn--paypa1-secure.com/")
        assertEquals(LinkVerdict.PHISHING, report.verdict)
        assertTrue(report.reasons.any { it.contains("punycode") })
    }

    @Test
    fun `brand lookalike domain is flagged as impersonation`() {
        val report = LinkShield.check(
            url = "https://sbi-kyc-update.xyz/login",
            body = "Dear customer, your SBI KYC has expired. Update immediately.",
        )
        assertEquals(LinkVerdict.PHISHING, report.verdict)
        assertFalse(report.isOfficialDomain)
        assertTrue(report.reasons.any { it.contains("Imitates SBI") })
        assertTrue(report.reasons.any { it.contains("Risky domain ending (.xyz)") })
    }

    @Test
    fun `apk download link is phishing even without scam body`() {
        val fromBody = LinkShield.check(
            url = "https://cdn.example.com/app.apk",
            body = "Install this bank update: https://cdn.example.com/app.apk",
        )
        assertEquals(LinkVerdict.PHISHING, fromBody.verdict)
        assertTrue(fromBody.reasons.any { it.contains("App download link") })
        assertTrue(fromBody.reasons.any { it.contains("install this") })

        val standalone = LinkShield.check("https://cdn.example.com/bank.exe")
        assertEquals(LinkVerdict.PHISHING, standalone.verdict)
        assertTrue(standalone.reasons.any { it.contains("Direct file download link") })
    }

    @Test
    fun `at sign user-info trick is phishing`() {
        val report = LinkShield.check("https://sbi.co.in@evil.com/login")
        assertEquals(LinkVerdict.PHISHING, report.verdict)
        assertEquals("evil.com", report.domain)
        assertTrue(report.reasons.any { it.contains("@") })
    }

    @Test
    fun `shortened promotional link is spam`() {
        val body = "Claim here www.tinyurl.com/offer"
        val report = LinkShield.check("www.tinyurl.com/offer", body)
        assertEquals(LinkVerdict.SPAM, report.verdict)
        assertTrue(report.reasons.any { it.contains("Shortened link") })
        assertTrue(report.reasons.any { it.contains("Promotional words in link") })
        assertTrue(report.warning.contains("spam", ignoreCase = true))
    }

    @Test
    fun `risky TLD with offer wording is spam`() {
        val body = "Offer at https://mega-deal.xyz/today"
        val report = LinkShield.check("https://mega-deal.xyz/today", body)
        assertEquals(LinkVerdict.SPAM, report.verdict)
        assertTrue(report.reasons.any { it.contains("Risky domain ending (.xyz)") })
        assertTrue(report.reasons.any { it.contains("offer", ignoreCase = true) })
    }

    @Test
    fun `prize body with ordinary domain is spam`() {
        val report = LinkShield.check(
            url = "https://example.com/win",
            body = "Congratulations! You won a free gift https://example.com/win",
        )
        assertEquals(LinkVerdict.SPAM, report.verdict)
        assertTrue(report.reasons.any { it.contains("Promotional or prize wording") })
    }

    @Test
    fun `clean https link is genuine with honest disclaimer`() {
        val report = LinkShield.check("https://example.com/help", "Read more at https://example.com/help")
        assertEquals(LinkVerdict.GENUINE, report.verdict)
        assertEquals(0, report.score)
        assertEquals("example.com", report.domain)
        assertFalse(report.isOfficialDomain)
        assertTrue(report.reasons.any { it.contains("No strong phishing or spam signals") })
        assertTrue(report.warning.contains("cannot guarantee", ignoreCase = true))
        assertTrue(report.warning.contains("offline", ignoreCase = true))
    }

    @Test
    fun `unencrypted http link stays genuine but shows a caution`() {
        val report = LinkShield.check("http://example.com/help", "Read more")
        assertEquals(LinkVerdict.GENUINE, report.verdict)
        assertTrue(report.reasons.any { it.contains("Unencrypted link (http)") })
    }

    @Test
    fun `official bank domain is trusted even with KYC wording`() {
        val report = LinkShield.check(
            url = "https://sbi.co.in/web/personal-banking",
            body = "Your KYC is expiring. Update immediately at https://sbi.co.in/web/personal-banking",
        )
        assertEquals(LinkVerdict.GENUINE, report.verdict)
        assertTrue(report.isOfficialDomain)
        assertTrue(report.reasons.any { it.contains("Official SBI domain") })
    }

    @Test
    fun `official domains include subdomains and official short links`() {
        val hdfc = LinkShield.check("www.hdfcbank.com/personal", "KYC update offer")
        assertEquals(LinkVerdict.GENUINE, hdfc.verdict)
        assertTrue(hdfc.isOfficialDomain)
        assertTrue(hdfc.reasons.any { it.contains("Official HDFC Bank domain") })

        val amazonShort = LinkShield.check("https://amzn.to/abc", "Deal of the day")
        assertEquals(LinkVerdict.GENUINE, amazonShort.verdict)
        assertTrue(amazonShort.isOfficialDomain)
        assertTrue(amazonShort.reasons.any { it.contains("Official Amazon domain") })
    }

    @Test
    fun `ordinary domain containing a brand substring is not impersonation`() {
        val report = LinkShield.check("https://pineapple.com/recipe", "Try this recipe")
        assertEquals(LinkVerdict.GENUINE, report.verdict)
        assertFalse(report.reasons.any { it.contains("Apple") })
    }

    @Test
    fun `bare domain from LinkDetector gets normalized and checked`() {
        val body = "Check https://bit.ly/xyz now"
        val link = LinkDetector.first(body)!!
        val report = LinkShield.check(link.url, body)
        assertEquals("https://bit.ly/xyz", report.url)
        assertEquals(LinkVerdict.SPAM, report.verdict)
        assertEquals("bit.ly", report.domain)
    }
}
