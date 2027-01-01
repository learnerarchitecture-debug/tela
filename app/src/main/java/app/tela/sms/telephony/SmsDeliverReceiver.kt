package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.provider.Telephony
import app.tela.sms.data.AdaptiveShieldProfile
import app.tela.sms.data.ShieldEngine
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.data.ShieldVerdict
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.automation.CategoryDndStore
import app.tela.sms.telephony.automation.CategoryOverrideStore
import app.tela.sms.telephony.automation.ContactDndStore
import app.tela.sms.telephony.automation.FlowEngine
import app.tela.sms.widget.TelaWidgetProvider
import java.util.Calendar

/**
 * Receives real incoming SMS because Tela is the default SMS app. The app is
 * responsible for writing each message to the Telephony provider and notifying.
 *
 * Shield classification uses the encrypted adaptive profile, Tela Flow applies
 * quiet hours and OTP cleanup, and muted threads stay silent without losing SMS.
 * Every optional layer (Shield, learning, overrides, Flow) is failure-isolated so a
 * damaged preference or encrypted profile can never drop the message or crash the
 * default SMS app.
 */
class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        try {
            val app = context.applicationContext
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

            val blocked = runCatching { SenderOverrides.isBlocked(app, address) }
                .getOrDefault(false)
            if (blocked) return

            val rowId = try {
                TelephonyRepository.insertIncoming(app, address, body, timestamp, subscriptionId)
            } catch (error: Exception) {
                return
            }
            TelephonyEvents.notifyChanged()

            // Everything after the provider insert is best-effort; the SMS is already
            // safely stored even if a preference or helper fails.
            runCatching {
                processIncoming(app, rowId, address, body, timestamp, subscriptionId)
            }
            runCatching { TelaWidgetProvider.refreshAsync(app) }
        } catch (error: Exception) {
            // Never let an incoming SMS crash the default SMS app process.
        }
    }

    private fun processIncoming(
        app: Context,
        rowId: Long,
        address: String,
        body: String,
        timestamp: Long,
        subscriptionId: Int,
    ) {
        val prefs = runCatching {
            app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        }.getOrNull()
        val shieldEnabled = prefs.safeBoolean(TelaPrefs.KEY_SHIELD_ENABLED, true)
        val sensitivity = ShieldSensitivity.fromKey(prefs.safeString(TelaPrefs.KEY_SHIELD_SENSITIVITY))
        val hidePreview = prefs.safeBoolean(TelaPrefs.KEY_HIDE_PREVIEW, true)
        val maskOtp = prefs.safeBoolean(TelaPrefs.KEY_HIDE_OTP_LOCK, true)

        val contactName = runCatching { TelephonyRepository.lookupContactName(app, address) }
            .getOrNull()
        val trusted = runCatching { SenderOverrides.isTrusted(app, address) }
            .getOrDefault(false)
        val adaptive = runCatching { ShieldLearning.load(app) }
            .getOrDefault(AdaptiveShieldProfile.EMPTY)
        val verdict = runCatching {
            ShieldEngine.classify(
                sender = address,
                body = body,
                isContact = contactName != null,
                adaptive = adaptive,
                sensitivity = sensitivity,
            )
        }.getOrElse {
            ShieldVerdict(
                category = TelaCategory.PERSONAL,
                confidence = 0f,
                reasons = emptyList(),
                isFlagged = false,
            )
        }
        var category = if (shieldEnabled) verdict.category else TelaCategory.PERSONAL
        if (trusted && category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD)) {
            category = TelaCategory.PERSONAL
        }

        // Tela Flow: delete verification codes after the chosen interval.
        val autoDeleteMinutes = prefs.safeInt(TelaPrefs.KEY_AUTO_DELETE_OTP_MINUTES, 0)
        val threadId = runCatching { Telephony.Threads.getOrCreateThreadId(app, address) }
            .getOrDefault(-1L)
        if (autoDeleteMinutes > 0 && verdict.category == TelaCategory.OTP && rowId > 0L) {
            runCatching {
                FlowAutomation.scheduleOtpDeletion(app, rowId, threadId, autoDeleteMinutes)
            }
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
        if (deletedByRule) return
        if (runCatching { SenderOverrides.isBlocked(app, address) }.getOrDefault(false)) return
        if (runCatching { ThreadPrefs.isMuted(app, threadId) }.getOrDefault(false)) return

        // Tela Flow quiet hours silence notifications but keep SMS saved. Trusted
        // senders still alert so family and work messages are not missed.
        val quietEnabled = prefs.safeBoolean(TelaPrefs.KEY_QUIET_HOURS_ENABLED, false)
        val quietStart = prefs.safeInt(TelaPrefs.KEY_QUIET_START_HOUR, 22)
        val quietEnd = prefs.safeInt(TelaPrefs.KEY_QUIET_END_HOUR, 7)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (quietEnabled && !trusted && QuietHours.isQuiet(hour, quietStart, quietEnd)) return

        // Opt-in national holiday mode: silence all notifications on India's
        // fixed-date national holidays. Trusted senders still alert and the
        // SMS is always saved to the inbox.
        val holidayQuiet = prefs.safeBoolean(TelaPrefs.KEY_QUIET_HOLIDAYS_ENABLED, false)
        if (holidayQuiet && !trusted && IndiaHolidays.isNationalHoliday(timestamp)) return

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

private fun SharedPreferences?.safeBoolean(key: String, default: Boolean): Boolean =
    if (this == null) default else runCatching { getBoolean(key, default) }.getOrDefault(default)

private fun SharedPreferences?.safeInt(key: String, default: Int): Int =
    if (this == null) default else runCatching { getInt(key, default) }.getOrDefault(default)

private fun SharedPreferences?.safeString(key: String): String? =
    if (this == null) null else runCatching { getString(key, null) }.getOrNull()
