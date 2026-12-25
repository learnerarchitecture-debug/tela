package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {

    @Test
    fun `extracts the one time code from a verification SMS`() {
        assertEquals(
            "482913",
            OtpExtractor.codeFrom("482913 is your QuickPay OTP for login. Valid for 5 minutes."),
        )
        assertEquals("7788", OtpExtractor.codeFrom("Use code 7788 to verify your email."))
    }

    @Test
    fun `ignores nearby rupee amount and picks the OTP`() {
        assertEquals(
            "482913",
            OtpExtractor.codeFrom("Order amount \u20b94999 paid. OTP 482913 valid for 10 mins."),
        )
        assertEquals(
            "8842",
            OtpExtractor.codeFrom("Fee 2500 paid. Code 8842 for login."),
        )
    }

    @Test
    fun `falls back to the first candidate when every number is amount prefixed`() {
        assertEquals("1234", OtpExtractor.codeFrom("Amount 1234 credited to your account."))
    }

    @Test
    fun `returns null when no 4 to 8 digit code exists`() {
        assertNull(OtpExtractor.codeFrom(""))
        assertNull(OtpExtractor.codeFrom("Call 123 for help."))
        assertNull(OtpExtractor.codeFrom("Reference 123456789 is too long."))
        assertNull(OtpExtractor.codeFrom("No digits at all here."))
    }

    @Test
    fun `long reference numbers do not leak digits into the code`() {
        assertEquals(
            "123456",
            OtpExtractor.codeFrom("Your OTP is 123456. Ref 9876543210."),
        )
    }
}
