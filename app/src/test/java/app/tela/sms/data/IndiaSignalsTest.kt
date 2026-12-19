package app.tela.sms.data

import app.tela.sms.telephony.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkRiskAnalyzerTest {

    @Test
    fun `shortened http link raises risk score with reasons`() {
        val report = LinkRiskAnalyzer.analyze("Update KYC now: http://bit.ly/kyc-update-24x7")
        assertTrue(report.hasLinks)
        assertEquals(listOf("http://bit.ly/kyc-update-24x7"), report.urls)
        assertTrue(report.score >= 30)
        assertTrue(report.reasons.any { it.contains("Shortened link") })
        assertTrue(report.reasons.any { it.contains("Unencrypted link") })
    }

    @Test
    fun `www shortened link is detected even without scheme`() {
        val report = LinkRiskAnalyzer.analyze("Claim here www.tinyurl.com/offer")
        assertTrue(report.hasLinks)
        assertTrue(report.reasons.any { it.contains("Shortened link") })
    }

    @Test
    fun `apk download link is marked as install risk`() {
        val report = LinkRiskAnalyzer.analyze("Install this bank update: https://cdn.example.com/app.apk")
        assertTrue(report.reasons.any { it.contains("APK install link") })
        assertTrue(report.score >= 28)
    }

    @Test
    fun `raw ip and punycode and risky tld links are flagged`() {
        val ip = LinkRiskAnalyzer.analyze("Login at http://192.168.10.24/verify")
        assertTrue(ip.reasons.any { it.contains("Raw IP") })

        val puny = LinkRiskAnalyzer.analyze("Verify at https://xn--paypa1-secure.com/")
        assertTrue(puny.reasons.any { it.contains("punycode") })

        val tld = LinkRiskAnalyzer.analyze("Offer at https://mega-deal.xyz/today")
        assertTrue(tld.reasons.any { it.contains("Risky link domain") })
    }

    @Test
    fun `plain https link and text without links have no link risk`() {
        val clean = LinkRiskAnalyzer.analyze("Read more at https://example.com/help")
        assertTrue(clean.hasLinks)
        assertEquals(0, clean.score)
        assertTrue(clean.reasons.isEmpty())

        val none = LinkRiskAnalyzer.analyze("Your OTP is 123456. Do not share it.")
        assertFalse(none.hasLinks)
        assertEquals(0, none.score)
    }
}

class DltHeaderParserTest {

    @Test
    fun `parses service and promotional style headers with brand hints`() {
        val service = DltHeaderParser.parse(" vm-hdfcbk ")
        assertEquals("VM", service?.prefix)
        assertEquals("HDFCBK", service?.entityCode)
        assertEquals("HDFC Bank", service?.brand)
        assertEquals(DltHeaderKind.UNKNOWN, service?.kind)

        val promo = DltHeaderParser.parse("AD-KALAKRT")
        assertEquals("AD", promo?.prefix)
        assertEquals(DltHeaderKind.PROMOTIONAL, promo?.kind)
        assertNull(promo?.brand)

        val bank = DltHeaderParser.parse("AX-SBIINB")
        assertEquals("SBI", bank?.brand)
        assertEquals(DltHeaderKind.PROMOTIONAL, bank?.kind)
    }

    @Test
    fun `ignores phone numbers and plain words`() {
        assertNull(DltHeaderParser.parse("+91 90000 11842"))
        assertNull(DltHeaderParser.parse("HDFCBK"))
        assertNull(DltHeaderParser.parse(""))
    }
}

class SmsEncoderTest {

    @Test
    fun `gsm seven bit counting and multipart boundaries`() {
        val empty = SmsEncoder.analyze("")
        assertEquals(0, empty.parts)

        val short = SmsEncoder.analyze("Hello India")
        assertEquals(SmsEncoding.GSM7, short.encoding)
        assertEquals(11, short.length)
        assertEquals(1, short.parts)
        assertEquals(160, short.segmentSize)
        assertEquals(149, short.remainingInPart)

        val exact = SmsEncoder.analyze("a".repeat(160))
        assertEquals(1, exact.parts)
        assertEquals(160, exact.usedInPart)

        val overflow = SmsEncoder.analyze("a".repeat(161))
        assertEquals(2, overflow.parts)
        assertEquals(153, overflow.segmentSize)
        assertEquals(8, overflow.usedInPart)
        assertEquals(145, overflow.remainingInPart)
    }

    @Test
    fun `gsm extension characters count as two septets`() {
        val withExtension = SmsEncoder.analyze("^")
        assertEquals(SmsEncoding.GSM7, withExtension.encoding)
        assertEquals(2, withExtension.length)

        val boundary = SmsEncoder.analyze("a".repeat(159) + "^")
        assertEquals(161, boundary.length)
        assertEquals(2, boundary.parts)
    }

    @Test
    fun `unicode messages switch to ucs2 limits`() {
        val hindi = SmsEncoder.analyze("नमस्ते")
        assertEquals(SmsEncoding.UNICODE, hindi.encoding)
        assertEquals(1, hindi.parts)
        assertEquals(70, hindi.segmentSize)

        val emoji = SmsEncoder.analyze("😀")
        assertEquals(SmsEncoding.UNICODE, emoji.encoding)
        assertEquals(2, emoji.length)

        val overflow = SmsEncoder.analyze("क".repeat(71))
        assertEquals(SmsEncoding.UNICODE, overflow.encoding)
        assertEquals(2, overflow.parts)
        assertEquals(67, overflow.segmentSize)
        assertEquals(4, overflow.usedInPart)
    }
}

class QuietHoursTest {

    @Test
    fun `overnight quiet range spans midnight`() {
        assertTrue(QuietHours.isQuiet(22, 22, 7))
        assertTrue(QuietHours.isQuiet(23, 22, 7))
        assertTrue(QuietHours.isQuiet(0, 22, 7))
        assertTrue(QuietHours.isQuiet(6, 22, 7))
        assertFalse(QuietHours.isQuiet(7, 22, 7))
        assertFalse(QuietHours.isQuiet(21, 22, 7))
    }

    @Test
    fun `daytime quiet range and disabled range`() {
        assertTrue(QuietHours.isQuiet(9, 9, 17))
        assertFalse(QuietHours.isQuiet(17, 9, 17))
        assertFalse(QuietHours.isQuiet(8, 9, 17))
        assertFalse(QuietHours.isQuiet(12, 5, 5))
    }

    @Test
    fun `hour formatting uses twelve hour clock`() {
        assertEquals("10:00 PM", QuietHours.formatHour(22))
        assertEquals("12:00 AM", QuietHours.formatHour(0))
        assertEquals("12:00 PM", QuietHours.formatHour(12))
        assertEquals("7:00 AM", QuietHours.formatHour(7))
        assertEquals("11:00 PM", QuietHours.formatHour(-1))
    }
}
