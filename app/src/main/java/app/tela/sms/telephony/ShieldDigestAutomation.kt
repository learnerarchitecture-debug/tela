package app.tela.sms.telephony

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.tela.sms.data.ShieldDigest
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.telephony.automation.FlowActionReceiver
import java.util.Calendar

/**
 * Weekly count-only Shield digest. Posts at most once per ISO week and only
 * after the user opens Tela (or the Monday alarm fires). It never uploads and
 * never includes message bodies or sender names.
 */
object ShieldDigestAutomation {

    private const val REQUEST_SHIELD_DIGEST = 0x0F11

    fun isEnabled(context: Context): Boolean = runCatching {
        prefs(context).getBoolean(TelaPrefs.KEY_SHIELD_DIGEST_ENABLED, false)
    }.getOrDefault(false)

    fun lastPostedWeek(context: Context): String? = runCatching {
        prefs(context).getString(TelaPrefs.KEY_SHIELD_DIGEST_LAST_WEEK, null)
    }.getOrNull()

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)

    fun scheduleWeekly(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(app)
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            val daysUntilMonday = (Calendar.MONDAY - get(Calendar.DAY_OF_WEEK) + 7) % 7
            add(Calendar.DAY_OF_YEAR, daysUntilMonday)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 7)
        }
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
        }
    }

    fun cancelWeekly(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        runCatching { manager.cancel(pendingIntent(app)) }
    }

    private fun pendingIntent(app: Context): PendingIntent {
        val intent = Intent(app, FlowActionReceiver::class.java).apply {
            action = FlowActionReceiver.ACTION_SHIELD_DIGEST
        }
        return PendingIntent.getBroadcast(
            app,
            REQUEST_SHIELD_DIGEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun postIfDue(context: Context, force: Boolean = false): Boolean = runCatching {
        val app = context.applicationContext
        val prefs = prefs(app)
        val enabled = runCatching {
            prefs.getBoolean(TelaPrefs.KEY_SHIELD_DIGEST_ENABLED, false)
        }.getOrDefault(false)
        if (!enabled) return@runCatching false
        val now = System.currentTimeMillis()
        val week = ShieldDigest.weekKey(now)
        val lastWeek = runCatching {
            prefs.getString(TelaPrefs.KEY_SHIELD_DIGEST_LAST_WEEK, null)
        }.getOrNull()
        if (!force && lastWeek == week) {
            scheduleWeekly(app)
            return@runCatching false
        }
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching false
        }
        val shieldEnabled = runCatching {
            prefs.getBoolean(TelaPrefs.KEY_SHIELD_ENABLED, true)
        }.getOrDefault(true)
        val sensitivity = ShieldSensitivity.fromKey(
            runCatching { prefs.getString(TelaPrefs.KEY_SHIELD_SENSITIVITY, null) }.getOrNull(),
        )
        val conversations = runCatching {
            TelephonyRepository.loadConversations(app, shieldEnabled, sensitivity)
        }.getOrNull() ?: return@runCatching false
        val stats = ShieldDigest.stats(conversations, now)
        if (stats.hasActivity) {
            runCatching {
                prefs.edit().putString(TelaPrefs.KEY_SHIELD_DIGEST_LAST_WEEK, week).apply()
            }
            NotificationHelper.notifyShieldDigest(app, stats)
        }
        scheduleWeekly(app)
        stats.hasActivity
    }.getOrDefault(false)
}
