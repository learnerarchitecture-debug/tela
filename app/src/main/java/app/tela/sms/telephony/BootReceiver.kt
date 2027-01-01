package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms Tela's background alarms after a reboot or app update, when Android
 * has cleared the previous alarms: scheduled sends, reminders, digests and
 * scheduled backups. The receiver only re-registers alarms; it never sends an
 * SMS itself. Scheduled messages whose time passed while the phone was off stay
 * PENDING and go out the next time Tela is opened; a reminder that came due
 * posts once, like any late alarm.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pending = goAsync()
        Thread {
            try {
                runCatching { FlowAutomation.rearmAllAlarms(context.applicationContext) }
            } finally {
                pending.finish()
            }
        }.start()
    }
}