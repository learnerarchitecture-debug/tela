package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.tela.sms.data.ShieldEngine
import app.tela.sms.data.TelaCategory
import java.util.Calendar

/**
 * Receives real incoming SMS because Tela is the default SMS app. The app is
 * responsible for writing each message to the Telephony provider and notifying.
 *
 * Shield classification uses the encrypted adaptive profile, Tela Flow applies
 * quiet hours and OTP cleanup, and muted threads stay silent without losing SMS.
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
        val rowId = try {
            TelephonyRepository.insertIncoming(app, address, body, timestamp, subscriptionId)
        } catch (error: Exception) {
            return
        }
        TelephonyEvents.notifyChanged()

        val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        val shieldEnabled = prefs.getBoolean(TelaPrefs.KEY_SHIELD_ENABLED, true)
        val hidePreview = prefs.getBoolean(TelaPrefs.KEY_HIDE_PREVIEW, true)
        val maskOtp = prefs.getBoolean(TelaPrefs.KEY_HIDE_OTP_LOCK, true)
        val contactName = TelephonyRepository.lookupContactName(app, address)
        val trusted = SenderOverrides.isTrusted(app, address)
        val verdict = ShieldEngine.classify(
            sender = address,
            body = body,
            isContact = contactName != null,
            adaptive = ShieldLearning.load(app),
        )
        var category = if (shieldEnabled) verdict.category else TelaCategory.PERSONAL
        if (trusted && category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD)) {
            category = TelaCategory.PERSONAL
        }

        // Tela Flow: delete verification codes after the chosen interval.
        val autoDeleteMinutes = prefs.getInt(TelaPrefs.KEY_AUTO_DELETE_OTP_MINUTES, 0)
        val threadId = runCatching { Telephony.Threads.getOrCreateThreadId(app, address) }.getOrDefault(-1L)
        if (autoDeleteMinutes > 0 && verdict.category == TelaCategory.OTP && rowId > 0L) {
            FlowAutomation.scheduleOtpDeletion(app, rowId, threadId, autoDeleteMinutes)
        }

        if (threadId <= 0L) return
        if (ThreadPrefs.isMuted(app, threadId)) return

        // Tela Flow quiet hours silence notifications but keep SMS saved. Trusted
        // senders still alert so family and work messages are not missed.
        val quietEnabled = prefs.getBoolean(TelaPrefs.KEY_QUIET_HOURS_ENABLED, false)
        val quietStart = prefs.getInt(TelaPrefs.KEY_QUIET_START_HOUR, 22)
        val quietEnd = prefs.getInt(TelaPrefs.KEY_QUIET_END_HOUR, 7)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (quietEnabled && !trusted && QuietHours.isQuiet(hour, quietStart, quietEnd)) return

        NotificationHelper.notifyIncoming(
            context = app,
            threadId = threadId,
            address = address,
            contactName = contactName,
            body = body,
            category = category,
            hideContent = hidePreview,
            maskOtpOnLockScreen = maskOtp,
            timestamp = timestamp,
            rowId = rowId,
        )
    }
}
