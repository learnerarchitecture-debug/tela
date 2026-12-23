package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput

/**
 * Sends an inline reply typed directly in the SMS notification shade.
 *
 * The notification only offers Reply for personal phone numbers (see
 * [InlineReplyPolicy]). This receiver re-checks that the address is numeric and that
 * Tela still holds the default SMS role and permissions before sending through the
 * normal [TelephonyRepository.sendSms] path, so delivery ticks and the thread list
 * update exactly like a reply sent from the app.
 */
class NotificationReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        runCatching { handle(context, intent) }
    }

    private fun handle(context: Context, intent: Intent) {
        if (intent.action != ACTION_NOTIF_REPLY) return
        val reply = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(KEY_REPLY_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty().trim()
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
        if (reply.isEmpty() || !InlineReplyPolicy.canSendReply(address)) return

        val app = context.applicationContext
        val pendingResult = goAsync()
        Thread {
            try {
                if (TelephonyPermissions.isDefaultSmsApp(app) &&
                    TelephonyPermissions.hasCoreSmsPermissions(app)
                ) {
                    runCatching {
                        TelephonyRepository.sendSms(
                            context = app,
                            address = address,
                            body = reply,
                            existingThreadId = threadId.takeIf { it > 0L },
                            requestedSubscriptionId = -1,
                        )
                    }
                    TelephonyEvents.notifyChanged()
                }
                // Always clear the notification so the shade does not keep a spinner.
                if (threadId > 0L) NotificationHelper.cancel(app, threadId)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_NOTIF_REPLY = "app.tela.sms.action.NOTIF_REPLY"
        const val KEY_REPLY_TEXT = "notif_reply_text"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_THREAD_ID = "thread_id"
    }
}
