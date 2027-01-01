package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tela.sms.data.ShieldFeedback

/** Handles Mark read / Delete / Archive / Not spam actions from SMS notifications. */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        runCatching { handle(context, intent) }
    }

    private fun handle(context: Context, intent: Intent) {
        val app = context.applicationContext
        val rowId = intent.getLongExtra(EXTRA_ROW_ID, -1L)
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
        when (intent.action) {
            ACTION_MARK_READ -> {
                if (threadId > 0L) {
                    runCatching { TelephonyRepository.markThreadRead(app, threadId) }
                    NotificationHelper.cancel(app, threadId)
                    TelephonyEvents.notifyChanged()
                }
            }
            ACTION_DELETE -> {
                if (rowId > 0L) runCatching { TelephonyRepository.deleteMessage(app, rowId) }
                if (threadId > 0L) NotificationHelper.cancel(app, threadId)
                TelephonyEvents.notifyChanged()
            }
            ACTION_ARCHIVE -> {
                // Archive hides the thread from the inbox; nothing is deleted.
                if (threadId > 0L) {
                    runCatching { ThreadPrefs.setArchived(app, threadId, true) }
                    NotificationHelper.cancel(app, threadId)
                    TelephonyEvents.notifyChanged()
                }
            }
            ACTION_NOT_SPAM -> {
                val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
                val body = intent.getStringExtra(EXTRA_BODY)
                if (address.isNotBlank()) {
                    runCatching { SenderOverrides.trust(app, address) }
                    runCatching {
                        ShieldLearning.recordFeedback(app, address, ShieldFeedback.TRUSTED, body)
                    }
                    runCatching { SenderReputationStore.recordTrust(app, address) }
                    if (threadId > 0L) {
                        runCatching { TelephonyRepository.markThreadRead(app, threadId) }
                        NotificationHelper.cancel(app, threadId)
                    }
                    TelephonyEvents.notifyChanged()
                }
            }
        }
    }

    companion object {
        const val ACTION_MARK_READ = "app.tela.sms.action.NOTIF_MARK_READ"
        const val ACTION_DELETE = "app.tela.sms.action.NOTIF_DELETE"
        const val ACTION_ARCHIVE = "app.tela.sms.action.NOTIF_ARCHIVE"
        const val ACTION_NOT_SPAM = "app.tela.sms.action.NOTIF_NOT_SPAM"
        const val EXTRA_ROW_ID = "row_id"
        const val EXTRA_THREAD_ID = "thread_id"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_BODY = "body"
    }
}
