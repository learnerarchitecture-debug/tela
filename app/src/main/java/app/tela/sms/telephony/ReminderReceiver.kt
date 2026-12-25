package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Non-exported alarm receiver for encrypted message reminders. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER_DUE) return
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID).orEmpty()
        if (id.isBlank()) return
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                runCatching { ReminderScheduler.deliver(app, id) }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
