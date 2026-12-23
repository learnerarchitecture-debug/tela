package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.tela.sms.data.ShieldEngine
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.automation.CategoryDndStore
import app.tela.sms.telephony.automation.CategoryOverrideStore
import app.tela.sms.telephony.automation.ContactDndStore
import app.tela.sms.telephony.automation.FlowEngine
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

        // Flow 2.0 rules run after the SMS is saved and classified. They may archive,
        // mute, auto-reply, relabel, delete and more. If a rule deleted the message or
        // blocked the sender, skip the notification.
        val deletedByRule = runCatching {
            FlowEngine.onIncomingSms(
                context = app,
                threadId = threadId,
                rowId = rowId,
                address = address,
                body = body,
                category = category,
                isContact = contactName != null,
                contactName = contactName,
                subscriptionId = subscriptionId,
            )
        }.getOrDefault(false)
        if (deletedByRule || SenderOverrides.isBlocked(app, address)) return
        if (ThreadPrefs.isMuted(app, threadId)) return

        // Tela Flow quiet hours silence notifications but keep SMS saved. Trusted
        // senders still alert so family and work messages are not missed.
        val quietEnabled = prefs.getBoolean(TelaPrefs.KEY_QUIET_HOURS_ENABLED, false)
        val quietStart = prefs.getInt(TelaPrefs.KEY_QUIET_START_HOUR, 22)
        val quietEnd = prefs.getInt(TelaPrefs.KEY_QUIET_END_HOUR, 7)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (quietEnabled && !trusted && QuietHours.isQuiet(hour, quietStart, quietEnd)) return

        // Per-contact DND window: silence this sender's notifications but keep the SMS.
        val contactDnd = runCatching { ContactDndStore.get(app, address) }.getOrNull()
        if (!trusted && contactDnd != null && contactDnd.enabled &&
            QuietHours.isQuiet(hour, contactDnd.startHour, contactDnd.endHour)
        ) {
            return
        }

        // Per-category DND (Flow 3.0): silence whole categories, but still alert for
        // senders the user explicitly trusts. The SMS is always saved to the inbox.
        val categoryMuted = runCatching {
            CategoryDndStore.isMuted(app, category)
        }.getOrDefault(false)
        if (!trusted && categoryMuted) return

        // A Flow rule may have re-labeled the thread. Mirror the override on the
        // notification badge, but never downgrade a FRAUD flag.
        val overrideCategory = runCatching { CategoryOverrideStore.get(app, threadId) }.getOrNull()
        val shownCategory = if (category == TelaCategory.FRAUD && overrideCategory != TelaCategory.FRAUD) {
            category
        } else {
            overrideCategory ?: category
        }

        NotificationHelper.notifyIncoming(
            context = app,
            threadId = threadId,
            address = address,
            contactName = contactName,
            body = body,
            category = shownCategory,
            hideContent = hidePreview,
            maskOtpOnLockScreen = maskOtp,
            timestamp = timestamp,
            rowId = rowId,
        )
    }
}
