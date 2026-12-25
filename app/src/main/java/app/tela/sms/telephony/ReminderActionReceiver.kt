package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tela.sms.widget.TelaWidgetProvider

/** Handles Done and Snooze 10 min actions on reminder notifications. */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            val app = context.applicationContext
            val id = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID).orEmpty()
            if (id.isBlank()) return@runCatching
            when (intent.action) {
                ACTION_REMINDER_DONE -> {
                    ReminderScheduler.complete(app, id)
                    TelephonyEvents.notifyChanged()
                    TelaWidgetProvider.refreshAsync(app)
                }
                ACTION_REMINDER_SNOOZE -> {
                    ReminderScheduler.snooze(app, id, 10)
                    TelephonyEvents.notifyChanged()
                    TelaWidgetProvider.refreshAsync(app)
                }
            }
        }
    }

    companion object {
        const val ACTION_REMINDER_DONE = "app.tela.sms.action.REMINDER_DONE"
        const val ACTION_REMINDER_SNOOZE = "app.tela.sms.action.REMINDER_SNOOZE"
    }
}
