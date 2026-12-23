package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Deletes a verification code after the interval chosen in Tela Flow. */
class OtpCleanupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            if (intent.action != ACTION_DELETE_OTP) return@runCatching
            val rowId = intent.getLongExtra(EXTRA_ROW_ID, -1L)
            val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
            if (rowId <= 0L) return@runCatching
            val app = context.applicationContext
            runCatching { TelephonyRepository.deleteMessage(app, rowId) }
            if (threadId > 0L) NotificationHelper.cancel(app, threadId)
            TelephonyEvents.notifyChanged()
        }
    }

    companion object {
        const val ACTION_DELETE_OTP = "app.tela.sms.action.DELETE_OTP"
        const val EXTRA_ROW_ID = "row_id"
        const val EXTRA_THREAD_ID = "thread_id"
    }
}
