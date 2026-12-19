package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.tela.sms.data.ShieldEngine

/**
 * Receives real incoming SMS because Tela is the default SMS app. The app is
 * responsible for writing each message to the Telephony provider and notifying.
 */
class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }
            .getOrNull()
            ?: return
        if (messages.isEmpty()) return

        val address = messages.firstNotNullOfOrNull { message ->
            message.originatingAddress?.takeIf { it.isNotBlank() }
                ?: message.displayOriginatingAddress?.takeIf { it.isNotBlank() }
        }?.trim() ?: return
        val body = messages.joinToString("") { it.messageBody.orEmpty() }
        if (body.isBlank()) return
        val timestamp = messages.firstOrNull { it.timestampMillis > 0L }?.timestampMillis
            ?: System.currentTimeMillis()
        val subscriptionId = intent.getIntExtra("subscription", -1)

        if (SenderOverrides.isBlocked(context, address)) return

        val app = context.applicationContext
        try {
            TelephonyRepository.insertIncoming(app, address, body, timestamp, subscriptionId)
        } catch (error: Exception) {
            return
        }
        TelephonyEvents.notifyChanged()

        val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        val hidePreview = prefs.getBoolean(TelaPrefs.KEY_HIDE_PREVIEW, true)
        val maskOtp = prefs.getBoolean(TelaPrefs.KEY_HIDE_OTP_LOCK, true)
        val contactName = TelephonyRepository.lookupContactName(app, address)
        val rawCategory = ShieldEngine.classify(
            sender = address,
            body = body,
            isContact = contactName != null,
        ).category
        val threadId = runCatching { Telephony.Threads.getOrCreateThreadId(app, address) }.getOrDefault(-1L)
        if (threadId > 0L) {
            NotificationHelper.notifyIncoming(
                context = app,
                threadId = threadId,
                address = address,
                contactName = contactName,
                body = body,
                category = rawCategory,
                hideContent = hidePreview,
                maskOtpOnLockScreen = maskOtp,
                timestamp = timestamp,
            )
        }
    }
}
