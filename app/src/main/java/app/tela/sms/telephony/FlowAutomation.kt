package app.tela.sms.telephony

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.automation.FlowActionReceiver
import app.tela.sms.telephony.automation.ScheduledMessage
import app.tela.sms.telephony.automation.ScheduledRecurrence
import app.tela.sms.telephony.automation.ScheduledRepeat
import app.tela.sms.telephony.automation.ScheduledStatus
import app.tela.sms.telephony.automation.ScheduledStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Tela Flow background automation: OTP cleanup, scheduled send, auto-clean and the
 * daily digest. Alarms are inexact (no special exact-alarm permission) and Doze can
 * delay them; [BootReceiver] re-arms pending scheduled sends after a reboot or app
 * update, and Tela re-runs pending opportunities whenever the app opens, so work
 * can be late but is not lost while the app stays installed.
 */
object FlowAutomation {

    private const val REQUEST_DIGEST = 0x0F10
    private const val DUE_GRACE_MS = 60_000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    private val AUTO_CLEAN_CATEGORIES = TelaCategory.entries.toList()

    fun scheduleOtpDeletion(context: Context, rowId: Long, threadId: Long, delayMinutes: Int) {
        if (rowId <= 0L || delayMinutes <= 0) return
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(app, OtpCleanupReceiver::class.java).apply {
            action = OtpCleanupReceiver.ACTION_DELETE_OTP
            putExtra(OtpCleanupReceiver.EXTRA_ROW_ID, rowId)
            putExtra(OtpCleanupReceiver.EXTRA_THREAD_ID, threadId)
        }
        val pending = PendingIntent.getBroadcast(
            app,
            (rowId % Int.MAX_VALUE).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    /**
     * Catches up after a reboot or delayed alarm: deletes verification codes older
     * than the configured Flow interval when Tela opens. Nothing newer is touched.
     */
    fun cleanupExpiredOtps(context: Context, shieldEnabled: Boolean): Int = runCatching {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        val minutes = runCatching {
            prefs.getInt(TelaPrefs.KEY_AUTO_DELETE_OTP_MINUTES, 0)
        }.getOrDefault(0)
        if (minutes <= 0) return@runCatching 0
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching 0
        }
        val cutoff = System.currentTimeMillis() - minutes * 60_000L
        val result = TelephonyRepository.deleteIncomingByCategory(
            context = app,
            categories = setOf(TelaCategory.OTP),
            shieldEnabled = shieldEnabled,
            beforeMs = cutoff,
            sensitivity = shieldSensitivity(app),
        )
        if (result.messagesDeleted > 0) TelephonyEvents.notifyChanged()
        result.messagesDeleted
    }.getOrDefault(0)

    // ---- Scheduled send ----

    /** Registers an inexact alarm for a PENDING scheduled message. */
    fun scheduleMessageSend(context: Context, message: ScheduledMessage) {
        if (message.id.isBlank() || message.sendAtEpochMs <= 0L) return
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = scheduledPendingIntent(app, message.id)
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, message.sendAtEpochMs, pending)
        }
    }

    fun cancelScheduledAlarm(context: Context, id: String) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        runCatching { manager.cancel(scheduledPendingIntent(app, id)) }
    }

    /**
     * Re-arms the alarm of every PENDING scheduled message. Called after a reboot
     * or app update, when Android has cleared the previous alarms. Messages whose
     * time already passed stay PENDING and go out on the next app open.
     */
    fun rearmPendingAlarms(context: Context): Int = runCatching {
        val app = context.applicationContext
        val pending = ScheduledStore.pending(app)
        pending.forEach { scheduleMessageSend(app, it) }
        pending.size
    }.getOrDefault(0)

    /**
     * Re-registers every background alarm after a reboot or app update: pending
     * scheduled sends, pending reminders (a reminder that came due while the
     * phone was off posts once, exactly like a late alarm), and the daily digest,
     * weekly Shield digest, monthly Ledger summary and scheduled backups when
     * enabled. Never sends an SMS itself.
     */
    fun rearmAllAlarms(context: Context) {
        runCatching {
            val app = context.applicationContext
            rearmPendingAlarms(app)
            ReminderScheduler.catchUp(app)
            val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
            val digestEnabled = runCatching {
                prefs.getBoolean(TelaPrefs.KEY_FLOW_DIGEST_ENABLED, false)
            }.getOrDefault(false)
            if (digestEnabled) {
                val hour = runCatching {
                    prefs.getInt(TelaPrefs.KEY_FLOW_DIGEST_HOUR, 18)
                }.getOrDefault(18)
                scheduleDailyDigest(app, hour)
            }
            if (ShieldDigestAutomation.isEnabled(app)) ShieldDigestAutomation.scheduleWeekly(app)
            if (LedgerSummaryAutomation.isEnabled(app)) LedgerSummaryAutomation.scheduleMonthly(app)
            if (ScheduledBackup.isEnabled(app)) ScheduledBackup.scheduleNext(app)
        }
    }

    private fun scheduledPendingIntent(app: Context, id: String): PendingIntent {
        val intent = Intent(app, FlowActionReceiver::class.java).apply {
            action = FlowActionReceiver.ACTION_FLOW_TICK
            putExtra(FlowActionReceiver.EXTRA_SCHEDULED_ID, id)
        }
        return PendingIntent.getBroadcast(
            app,
            id.hashCode() and 0x7fffffff,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Fired by [FlowActionReceiver] when a scheduled message's alarm goes off. */
    @Synchronized
    fun deliverScheduled(context: Context, id: String) {
        runCatching {
            val app = context.applicationContext
            val message = ScheduledStore.get(app, id) ?: return@runCatching
            if (message.status != ScheduledStatus.PENDING) return@runCatching
            if (message.sendAtEpochMs > System.currentTimeMillis() + DUE_GRACE_MS) {
                // Alarm fired early: keep the message pending and try again at the right time.
                scheduleMessageSend(app, message)
                return@runCatching
            }
            if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
                // Stay PENDING so the next app resume can retry once Tela has the SMS role again.
                return@runCatching
            }
            val sent = runCatching {
                TelephonyRepository.sendSms(
                    context = app,
                    address = message.address,
                    body = message.body,
                    existingThreadId = null,
                    requestedSubscriptionId = message.subscriptionId,
                )
            }.isSuccess
            recordSendOutcome(app, message, sent)
        }
    }

    /**
     * Marks the message SENT or FAILED, and for a repeating message whose send
     * succeeded, queues the next occurrence as a fresh PENDING record with its own
     * alarm. A failed send is never retried automatically.
     */
    private fun recordSendOutcome(context: Context, message: ScheduledMessage, sent: Boolean) {
        val app = context.applicationContext
        if (sent && message.repeat != ScheduledRepeat.NONE) {
            val nextAt = ScheduledRecurrence.nextSendAfter(message, System.currentTimeMillis())
            if (nextAt != null) {
                val next = message.copy(
                    id = UUID.randomUUID().toString(),
                    sendAtEpochMs = nextAt,
                    status = ScheduledStatus.PENDING,
                )
                ScheduledStore.upsert(app, next)
                scheduleMessageSend(app, next)
            }
        }
        ScheduledStore.updateStatus(app, message.id, if (sent) ScheduledStatus.SENT else ScheduledStatus.FAILED)
        TelephonyEvents.notifyChanged()
    }

    /**
     * Sends every PENDING message whose time has come. Called on app resume to catch up
     * after Doze, a reboot or the app being closed when an alarm was due.
     */
    @Synchronized
    fun deliverDueScheduled(context: Context): Int = runCatching {
        val app = context.applicationContext
        val pending = ScheduledStore.pending(app)
        if (pending.isEmpty()) return@runCatching 0
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching 0
        }
        val now = System.currentTimeMillis()
        var delivered = 0
        pending.forEach { message ->
            if (message.sendAtEpochMs <= now + DUE_GRACE_MS) {
                val sent = runCatching {
                    TelephonyRepository.sendSms(
                        context = app,
                        address = message.address,
                        body = message.body,
                        existingThreadId = null,
                        requestedSubscriptionId = message.subscriptionId,
                    )
                }.isSuccess
                recordSendOutcome(app, message, sent)
                delivered++
            } else {
                scheduleMessageSend(app, message)
            }
        }
        if (delivered > 0) TelephonyEvents.notifyChanged()
        delivered
    }.getOrDefault(0)

    // ---- Auto-clean by age/category ----

    fun autoCleanDays(context: Context, category: TelaCategory): Int = runCatching {
        val prefs = context.applicationContext
            .getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        runCatching {
            prefs.getInt(TelaPrefs.autoCleanKey(category.name), 0)
        }.getOrDefault(0).coerceAtLeast(0)
    }.getOrDefault(0)

    /**
     * Deletes incoming messages older than the chosen number of days for OTP,
     * Transactions, Promotions and Spam. Personal messages are never touched, and
     * non-OTP categories need Shield enabled (mirrors Clean Slate).
     */
    fun cleanupExpiredByAge(context: Context, shieldEnabled: Boolean): Int = runCatching {
        val app = context.applicationContext
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching 0
        }
        val now = System.currentTimeMillis()
        var total = 0
        AUTO_CLEAN_CATEGORIES.forEach { category ->
            val days = autoCleanDays(app, category)
            if (days <= 0) return@forEach
            val result = runCatching {
                TelephonyRepository.deleteIncomingByCategory(
                    context = app,
                    categories = setOf(category),
                    shieldEnabled = shieldEnabled,
                    beforeMs = now - days * DAY_MS,
                    sensitivity = shieldSensitivity(app),
                )
            }.getOrNull()
            if (result != null) total += result.messagesDeleted
        }
        if (total > 0) TelephonyEvents.notifyChanged()
        total
    }.getOrDefault(0)

    private fun shieldSensitivity(context: Context): ShieldSensitivity = runCatching {
        val prefs = context.applicationContext
            .getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        ShieldSensitivity.fromKey(prefs.getString(TelaPrefs.KEY_SHIELD_SENSITIVITY, null))
    }.getOrDefault(ShieldSensitivity.BALANCED)

    // ---- Daily digest ----

    fun scheduleDailyDigest(context: Context, hour: Int) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = digestPendingIntent(app)
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
        }
    }

    fun cancelDailyDigest(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        runCatching { manager.cancel(digestPendingIntent(app)) }
    }

    private fun digestPendingIntent(app: Context): PendingIntent {
        val intent = Intent(app, FlowActionReceiver::class.java).apply {
            action = FlowActionReceiver.ACTION_FLOW_DIGEST
        }
        return PendingIntent.getBroadcast(
            app,
            REQUEST_DIGEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Posts the count-only daily digest at most once per day, only after the chosen
     * hour has passed. Never includes message bodies, so hide-preview is always honored.
     */
    @Synchronized
    fun postDigestIfDue(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        val digestEnabled = runCatching {
            prefs.getBoolean(TelaPrefs.KEY_FLOW_DIGEST_ENABLED, false)
        }.getOrDefault(false)
        if (!digestEnabled) return@runCatching false
        val hour = runCatching {
            prefs.getInt(TelaPrefs.KEY_FLOW_DIGEST_HOUR, 18)
        }.getOrDefault(18).coerceIn(0, 23)
        if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < hour) return@runCatching false
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val lastDigest = runCatching {
            prefs.getString(TelaPrefs.KEY_FLOW_LAST_DIGEST_DATE, "")
        }.getOrDefault("")
        if (lastDigest == today) return@runCatching false
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching false
        }
        val shieldEnabled = runCatching {
            prefs.getBoolean(TelaPrefs.KEY_SHIELD_ENABLED, true)
        }.getOrDefault(true)
        val conversations = runCatching {
            TelephonyRepository.loadConversations(app, shieldEnabled, shieldSensitivity(app))
        }.getOrNull() ?: return@runCatching false
        val unread = conversations.sumOf { it.unreadCount }
        val flagged = conversations.sumOf { conversation ->
            conversation.messages.count { message ->
                !message.isOutgoing && message.isUnread &&
                    (message.category == TelaCategory.SPAM || message.category == TelaCategory.FRAUD)
            }
        }
        val otps = conversations.sumOf { conversation ->
            conversation.messages.count { message ->
                !message.isOutgoing && message.isUnread && message.category == TelaCategory.OTP
            }
        }
        runCatching { prefs.edit().putString(TelaPrefs.KEY_FLOW_LAST_DIGEST_DATE, today).apply() }
        if (unread <= 0 && flagged <= 0 && otps <= 0) {
            scheduleDailyDigest(app, hour)
            return@runCatching false
        }
        NotificationHelper.notifyDigest(app, unread, flagged, otps)
        // Keep tomorrow's alarm scheduled even if this run came from app-open catch-up.
        scheduleDailyDigest(app, hour)
        true
    }.getOrDefault(false)
}
