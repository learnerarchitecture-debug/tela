package app.tela.sms.telephony

import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineReplyPolicyTest {

    @Test
    fun acceptsRealPhoneNumbersInCommonFormats() {
        assertTrue(InlineReplyPolicy.isNumericAddress("9876543210"))
        assertTrue(InlineReplyPolicy.isNumericAddress("+91 98765 43210"))
        assertTrue(InlineReplyPolicy.isNumericAddress("+1 (555) 123-4567"))
        assertTrue(InlineReplyPolicy.isNumericAddress("  022-2654-3210 "))
        assertTrue(InlineReplyPolicy.isNumericAddress("51234"))
        assertTrue(InlineReplyPolicy.isNumericAddress("123"))
    }

    @Test
    fun rejectsCompanyHeadersAndMalformedAddresses() {
        assertFalse(InlineReplyPolicy.isNumericAddress("VM-HDFCBK"))
        assertFalse(InlineReplyPolicy.isNumericAddress("AD-SHOP"))
        assertFalse(InlineReplyPolicy.isNumericAddress("TELECOM"))
        assertFalse(InlineReplyPolicy.isNumericAddress("98765abc10"))
        assertFalse(InlineReplyPolicy.isNumericAddress(""))
        assertFalse(InlineReplyPolicy.isNumericAddress("   "))
        assertFalse(InlineReplyPolicy.isNumericAddress("12"))
        assertFalse(InlineReplyPolicy.isNumericAddress("1234567890123456"))
        assertFalse(InlineReplyPolicy.isNumericAddress("+91+9876543210"))
        assertFalse(InlineReplyPolicy.isNumericAddress("98+76543210"))
    }

    @Test
    fun inlineReplyOnlyForPersonalNumbersNotCompanies() {
        assertTrue(InlineReplyPolicy.canReply("+91 98765 43210", TelaCategory.PERSONAL))
        assertTrue(InlineReplyPolicy.canReply("9876543210", TelaCategory.PERSONAL))

        // Numeric sender but a company/service category -> no reply box.
        assertFalse(InlineReplyPolicy.canReply("9876543210", TelaCategory.OTP))
        assertFalse(InlineReplyPolicy.canReply("9876543210", TelaCategory.TRANSACTIONS))
        assertFalse(InlineReplyPolicy.canReply("9876543210", TelaCategory.PROMOTIONS))
        assertFalse(InlineReplyPolicy.canReply("9876543210", TelaCategory.SPAM))
        assertFalse(InlineReplyPolicy.canReply("9876543210", TelaCategory.FRAUD))

        // Personal-looking company header -> never a reply box.
        assertFalse(InlineReplyPolicy.canReply("VM-HDFCBK", TelaCategory.PERSONAL))
        assertFalse(InlineReplyPolicy.canReply("AD-SHOP", TelaCategory.PERSONAL))
    }

    @Test
    fun receiverRechecksNumericAddress() {
        assertTrue(InlineReplyPolicy.canSendReply("+91 98765 43210"))
        assertFalse(InlineReplyPolicy.canSendReply("VM-HDFCBK"))
        assertFalse(InlineReplyPolicy.canSendReply(""))
    }
}
