package app.tela.sms.telephony

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.tela.sms.data.TelaCategory

/**
 * Tela Flow: schedules on-device cleanup of verification codes. Alarms are inexact
 * (no special exact-alarm permission) and may be reset by a reboot; the app also
 * re-runs pending cleanup opportunities whenever it opens.
 */
object FlowAutomation {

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
    fun cleanupExpiredOtps(context: Context, shieldEnabled: Boolean): Int {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
        val minutes = prefs.getInt(TelaPrefs.KEY_AUTO_DELETE_OTP_MINUTES, 0)
        if (minutes <= 0) return 0
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return 0
        }
        val cutoff = System.currentTimeMillis() - minutes * 60_000L
        val result = TelephonyRepository.deleteIncomingByCategory(
            context = app,
            categories = setOf(TelaCategory.OTP),
            shieldEnabled = shieldEnabled,
            beforeMs = cutoff,
        )
        if (result.messagesDeleted > 0) TelephonyEvents.notifyChanged()
        return result.messagesDeleted
    }
}
