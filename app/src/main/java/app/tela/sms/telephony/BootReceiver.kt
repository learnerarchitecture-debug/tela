package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms Tela Flow scheduled-send alarms after a reboot or app update, when
 * Android has cleared the previous alarms. The receiver only re-registers alarms;
 * it never sends anything itself. Scheduled messages whose time passed while the
 * phone was off stay PENDING and go out the next time Tela is opened.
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
                runCatching { FlowAutomation.rearmPendingAlarms(context.applicationContext) }
            } finally {
                pending.finish()
            }
        }.start()
    }
}