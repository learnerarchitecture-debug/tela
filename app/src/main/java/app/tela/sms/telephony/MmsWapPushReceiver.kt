package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Required default-SMS-app receiver for MMS WAP push notifications. Tela sends
 * MMS but does not download incoming MMS from the carrier, so this only posts an
 * honest notification instead of fetching the message.
 */
class MmsWapPushReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        NotificationHelper.notifyMms(context.applicationContext)
    }
}
