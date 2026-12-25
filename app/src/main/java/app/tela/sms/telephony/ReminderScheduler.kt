package app.tela.sms.telephony

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Quick presets offered in the reminder dialog. */
enum class ReminderPreset(val label: String) {
    IN_1_HOUR("In 1 hour"),
    IN_3_HOURS("In 3 hours"),
    TOMORROW_MORNING("Tomorrow 9 AM"),
    IN_3_DAYS("In 3 days"),
    IN_1_WEEK("In 1 week"),
}

/**
 * Schedules encrypted message reminders with inexact alarms (no exact-alarm
 * permission). Alarms may be delayed by Doze or reset by a reboot; Tela re-arms
 * and catches up reminders whenever the app opens.
 */
object ReminderScheduler {

    const val ACTION_REMINDER_DUE = "app.tela.sms.action.REMINDER_DUE"
    const val EXTRA_REMINDER_ID = "reminder_id"
    private const val REQUEST_BASE = 0x0F20
    private const val DUE_GRACE_MS = 60_000L
    private const val HOUR_MS = 60L * 60L * 1000L
    private const val DAY_MS = 24L * HOUR_MS

    fun timeFor(
        preset: ReminderPreset,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long = when (preset) {
        ReminderPreset.IN_1_HOUR -> nowMs + HOUR_MS
        ReminderPreset.IN_3_HOURS -> nowMs + 3 * HOUR_MS
        ReminderPreset.TOMORROW_MORNING -> Instant.ofEpochMilli(nowMs)
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
            .atTime(9, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        ReminderPreset.IN_3_DAYS -> nowMs + 3 * DAY_MS
        ReminderPreset.IN_1_WEEK -> nowMs + 7 * DAY_MS
    }

    fun formatTime(
        epochMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val target = Instant.ofEpochMilli(epochMs).atZone(zone)
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(target)
        val day = when (target.toLocalDate()) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            today.minusDays(1) -> "Yesterday"
            else -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(target)
        }
        return "$day, $time"
    }

    fun schedule(context: Context, reminder: MessageReminder) {
        if (reminder.id.isBlank() || reminder.remindAtEpochMs <= 0L) return
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(app, reminder.id)
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.remindAtEpochMs, pending)
        }
    }

    fun cancel(context: Context, id: String) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        runCatching { manager.cancel(pendingIntent(app, id)) }
    }

    private fun pendingIntent(app: Context, id: String): PendingIntent {
        val intent = Intent(app, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER_DUE
            putExtra(EXTRA_REMINDER_ID, id)
        }
        return PendingIntent.getBroadcast(
            app,
            REQUEST_BASE + (id.hashCode() and 0x00FFFFFF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Fired by [ReminderReceiver] or catch-up when a reminder is due. */
    @Synchronized
    fun deliver(context: Context, id: String): Boolean {
        val app = context.applicationContext
        val reminder = MessageReminderStore.all(app).firstOrNull { it.id == id } ?: return false
        if (reminder.notifiedAtEpochMs != null) return false
        val now = System.currentTimeMillis()
        if (reminder.remindAtEpochMs > now + DUE_GRACE_MS) {
            schedule(app, reminder)
            return false
        }
        val notified = reminder.copy(notifiedAtEpochMs = now)
        MessageReminderStore.add(app, notified)
        NotificationHelper.notifyReminder(app, notified)
        TelephonyEvents.notifyChanged()
        return true
    }

    /**
     * Re-arms future alarms and posts due reminders after a reboot, Doze or
     * process death. Already-notified reminders are left alone so nothing repeats.
     */
    @Synchronized
    fun catchUp(context: Context): Int {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        var posted = 0
        MessageReminderStore.all(app).forEach { reminder ->
            when {
                reminder.notifiedAtEpochMs != null -> Unit
                reminder.remindAtEpochMs <= now + DUE_GRACE_MS -> {
                    if (deliver(app, reminder.id)) posted++
                }
                else -> schedule(app, reminder)
            }
        }
        return posted
    }

    @Synchronized
    fun complete(context: Context, id: String) {
        val app = context.applicationContext
        cancel(app, id)
        MessageReminderStore.remove(app, id)
        NotificationHelper.cancelReminder(app, id)
    }

    @Synchronized
    fun snooze(context: Context, id: String, minutes: Int = 10): Boolean {
        val app = context.applicationContext
        val reminder = MessageReminderStore.all(app).firstOrNull { it.id == id } ?: return false
        val until = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        val updated = reminder.copy(
            remindAtEpochMs = until,
            snoozedUntilEpochMs = until,
            notifiedAtEpochMs = null,
        )
        MessageReminderStore.add(app, updated)
        NotificationHelper.cancelReminder(app, id)
        schedule(app, updated)
        TelephonyEvents.notifyChanged()
        return true
    }
}
