package app.tela.sms.telephony

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.tela.sms.data.LedgerDirection
import app.tela.sms.data.TelaLedger
import app.tela.sms.telephony.automation.FlowActionReceiver
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

/**
 * Optional monthly Ledger summary: a count-only notification posted at most once
 * per calendar month (after the 1st-of-month alarm or the next time you open Tela),
 * covering the previous month. No amounts, merchants or message bodies are included,
 * and nothing is uploaded. Off by default.
 */
object LedgerSummaryAutomation {

    private const val REQUEST_LEDGER_SUMMARY = 0x0F12

    /** Calendar month key such as "2026-12" used to avoid posting twice a month. */
    fun monthKey(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMs).atZone(zone)
        return String.format(Locale.US, "%04d-%02d", date.year, date.monthValue)
    }

    /** The month before [monthKey], e.g. "2026-12" -> "2026-11". */
    fun previousMonthKey(monthKey: String): String = runCatching {
        val year = monthKey.substringBefore('-').toInt()
        val month = monthKey.substringAfter('-').toInt()
        if (month == 1) String.format(Locale.US, "%04d-12", year - 1)
        else String.format(Locale.US, "%04d-%02d", year, month - 1)
    }.getOrDefault(monthKey)

    /** Human label such as "December 2026" for a "yyyy-MM" key. */
    fun monthLabel(monthKey: String): String = runCatching {
        val year = monthKey.substringBefore('-').toInt()
        val month = monthKey.substringAfter('-').toInt()
        val date = java.time.LocalDate.of(year, month.coerceIn(1, 12), 1)
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()).format(date)
    }.getOrDefault(monthKey)

    /** First instant of the month after [monthKey], as epoch ms. */
    fun nextMonthStartEpochMs(monthKey: String, zone: ZoneId = ZoneId.systemDefault()): Long? = runCatching {
        val year = monthKey.substringBefore('-').toInt()
        val month = monthKey.substringAfter('-').toInt()
        val firstOfNext = java.time.LocalDate.of(year, month.coerceIn(1, 12), 1).plusMonths(1)
        firstOfNext.atStartOfDay(zone).toInstant().toEpochMilli()
    }.getOrNull()

    fun isEnabled(context: Context): Boolean = runCatching {
        prefs(context).getBoolean(TelaPrefs.KEY_LEDGER_SUMMARY_ENABLED, false)
    }.getOrDefault(false)

    fun lastPostedMonth(context: Context): String? = runCatching {
        prefs(context).getString(TelaPrefs.KEY_LEDGER_SUMMARY_LAST_MONTH, null)
    }.getOrNull()

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)

    fun scheduleMonthly(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(app)
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.MONTH, 1)
        }
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
        }
    }

    fun cancelMonthly(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        runCatching { manager.cancel(pendingIntent(app)) }
    }

    private fun pendingIntent(app: Context): PendingIntent {
        val intent = Intent(app, FlowActionReceiver::class.java).apply {
            action = FlowActionReceiver.ACTION_LEDGER_SUMMARY
        }
        return PendingIntent.getBroadcast(
            app,
            REQUEST_LEDGER_SUMMARY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Posts the count-only summary for the previous calendar month when due.
     * Returns true when a notification was posted.
     */
    fun postIfDue(context: Context, force: Boolean = false): Boolean = runCatching {
        val app = context.applicationContext
        val prefs = prefs(app)
        val enabled = runCatching {
            prefs.getBoolean(TelaPrefs.KEY_LEDGER_SUMMARY_ENABLED, false)
        }.getOrDefault(false)
        if (!enabled) return@runCatching false
        val now = System.currentTimeMillis()
        val thisMonth = monthKey(now)
        val targetMonth = previousMonthKey(thisMonth)
        val lastMonth = runCatching {
            prefs.getString(TelaPrefs.KEY_LEDGER_SUMMARY_LAST_MONTH, null)
        }.getOrNull()
        if (!force && lastMonth == targetMonth) {
            scheduleMonthly(app)
            return@runCatching false
        }
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching false
        }
        val conversations = runCatching {
            TelephonyRepository.loadConversations(app, true)
        }.getOrNull() ?: return@runCatching false
        val monthStart = runCatching {
            val key = targetMonth
            val year = key.substringBefore('-').toInt()
            val month = key.substringAfter('-').toInt()
            java.time.LocalDate.of(year, month.coerceIn(1, 12), 1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull() ?: return@runCatching false
        val nextMonthStart = nextMonthStartEpochMs(targetMonth) ?: (now + 1)
        val transactions = TelaLedger.parse(conversations).filter { transaction ->
            transaction.timestamp in monthStart until nextMonthStart
        }
        val spendCount = transactions.count { it.direction == LedgerDirection.MONEY_OUT }
        val incomeCount = transactions.count { it.direction == LedgerDirection.MONEY_IN }
        val total = transactions.size
        if (total > 0) {
            runCatching {
                prefs.edit().putString(TelaPrefs.KEY_LEDGER_SUMMARY_LAST_MONTH, targetMonth).apply()
            }
            NotificationHelper.notifyLedgerSummary(app, monthLabel(targetMonth), total, spendCount, incomeCount)
        }
        scheduleMonthly(app)
        total > 0
    }.getOrDefault(false)
}