package app.tela.sms.telephony

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder

/** Handles Android's quick "respond via message" action from the dialer/notification. */
class RespondViaMessageService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val rawRecipient = intent?.data?.schemeSpecificPart?.substringBefore('?')
        val body = intent?.getStringExtra(Intent.EXTRA_TEXT)
        if (rawRecipient.isNullOrBlank() || body.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val app = applicationContext
        Thread {
            runCatching {
                val address = Uri.decode(rawRecipient).trim()
                TelephonyRepository.sendSms(app, address, body, null, -1)
                TelephonyEvents.notifyChanged()
            }
            stopSelf(startId)
        }.start()
        return START_NOT_STICKY
    }
}
