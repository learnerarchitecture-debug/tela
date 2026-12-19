package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Required default-SMS-app receiver for MMS WAP push notifications. MMS download
 * and viewing are not implemented yet, so this only posts an honest notification.
 */
class MmsWapPushReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        NotificationHelper.notifyMms(context.applicationContext)
    }
}
