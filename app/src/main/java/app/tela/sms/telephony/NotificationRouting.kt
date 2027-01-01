package app.tela.sms.telephony

import app.tela.sms.data.TelaCategory

/**
 * Notification channel routing and heads-up policy. Tela's channels let users
 * control each kind of alert independently in Android's notification settings.
 * Only verification codes and transaction alerts may heads-up by default;
 * everything else arrives in the quieter messages channel. Pure so the mapping
 * is unit tested without a device.
 */
object NotificationRouting {

    /** Verification codes: heads-up by default. */
    const val CHANNEL_OTP = "tela_otp"

    /** Banks, bills, orders and travel: heads-up by default. */
    const val CHANNEL_TRANSACTIONS = "tela_transactions"

    /** Personal, promotions, spam and fraud. */
    const val CHANNEL_MESSAGES = "tela_messages"

    const val CHANNEL_MMS = "tela_mms"
    const val CHANNEL_AUTOMATION = "tela_automation"
    const val CHANNEL_REMINDERS = "tela_reminders"
    const val CHANNEL_SHIELD = "tela_shield"

    /** The channel an incoming message of [category] posts to. */
    fun channelFor(category: TelaCategory): String = when (category) {
        TelaCategory.OTP -> CHANNEL_OTP
        TelaCategory.TRANSACTIONS -> CHANNEL_TRANSACTIONS
        else -> CHANNEL_MESSAGES
    }

    /**
     * True when a category's channel is created with heads-up importance.
     * Users can always change any channel in Android's notification settings.
     */
    fun canHeadsUp(category: TelaCategory): Boolean = when (category) {
        TelaCategory.OTP, TelaCategory.TRANSACTIONS -> true
        else -> false
    }
}