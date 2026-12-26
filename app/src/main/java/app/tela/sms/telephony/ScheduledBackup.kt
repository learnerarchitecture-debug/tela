package app.tela.sms.telephony

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.security.BackupCodec
import app.tela.sms.security.BackupSnapshot
import app.tela.sms.telephony.automation.FlowActionReceiver
import java.io.File

/**
 * Optional scheduled encrypted backups: every [intervalDays] (7, 14 or 30) Tela
 * seals the current conversations with the device key into the app's backups
 * directory and keeps only the newest [KEEP_COUNT] files. The alarm is inexact (no
 * exact-alarm permission) and a missed run is caught up the next time you open
 * Tela. Off by default; backups never leave the phone.
 */
object ScheduledBackup {

    const val KEEP_COUNT = 3
    const val INTERVAL_7_DAYS = 7
    const val INTERVAL_14_DAYS = 14
    const val INTERVAL_30_DAYS = 30

    private const val REQUEST_SCHEDULED_BACKUP = 0x0F13
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /** A backup file as far as retention planning is concerned. */
    data class BackupFile(val name: String, val lastModified: Long)

    /**
     * Pure retention plan: keeps the newest [keep] files by lastModified and lists
     * the rest for deletion. Never deletes when [keep] is zero or the list is small.
     */
    fun retentionPlan(files: List<BackupFile>, keep: Int): Pair<List<BackupFile>, List<BackupFile>> {
        if (keep <= 0 || files.size <= keep) return files.sortedByDescending { it.lastModified } to emptyList()
        val sorted = files.sortedByDescending { it.lastModified }
        return sorted.take(keep) to sorted.drop(keep)
    }

    fun listBackupFiles(context: Context): List<BackupFile> =
        BackupCodec.backupsDir(context).listFiles { file: File ->
            file.isFile && file.name.startsWith("tela-backup-") && file.name.endsWith(".tela")
        }?.map { BackupFile(it.name, it.lastModified()) }.orEmpty()

    /** Configured interval in days; 0 means scheduled backups are off. */
    fun intervalDays(context: Context): Int = runCatching {
        val stored = prefs(context).getInt(TelaPrefs.KEY_SCHEDULED_BACKUP_DAYS, 0)
        when (stored) {
            INTERVAL_7_DAYS, INTERVAL_14_DAYS, INTERVAL_30_DAYS -> stored
            else -> 0
        }
    }.getOrDefault(0)

    fun isEnabled(context: Context): Boolean = intervalDays(context) > 0

    fun lastRunEpochMs(context: Context): Long = runCatching {
        prefs(context).getLong(TelaPrefs.KEY_SCHEDULED_BACKUP_LAST_MS, 0L)
    }.getOrDefault(0L)

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)

    fun scheduleNext(context: Context) {
        val days = intervalDays(context)
        if (days <= 0) return
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val next = System.currentTimeMillis() + days * DAY_MS
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent(app))
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        runCatching { manager.cancel(pendingIntent(app)) }
    }

    private fun pendingIntent(app: Context): PendingIntent {
        val intent = Intent(app, FlowActionReceiver::class.java).apply {
            action = FlowActionReceiver.ACTION_SCHEDULED_BACKUP
        }
        return PendingIntent.getBroadcast(
            app,
            REQUEST_SCHEDULED_BACKUP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Writes one encrypted backup now and trims old ones. Returns the file, or null. */
    fun createBackupNow(context: Context): File? = runCatching {
        val app = context.applicationContext
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            return@runCatching null
        }
        val conversations = TelephonyRepository.loadConversations(app, true, ShieldSensitivity.BALANCED)
        if (conversations.none { it.threadId != null }) return@runCatching null
        val file = BackupSnapshot.writeSnapshot(app, conversations)
        val (_, stale) = retentionPlan(listBackupFiles(app), KEEP_COUNT)
        stale.forEach { entry ->
            runCatching { File(BackupCodec.backupsDir(app), entry.name).delete() }
        }
        file
    }.getOrNull()

    /**
     * Runs a backup when the interval has elapsed (or [force] is true), enforces
     * retention, records the run time and re-arms the alarm. Returns true when a
     * backup was written.
     */
    fun runIfDue(context: Context, force: Boolean = false): Boolean = runCatching {
        val app = context.applicationContext
        val days = intervalDays(app)
        if (days <= 0) return@runCatching false
        val now = System.currentTimeMillis()
        val last = lastRunEpochMs(app)
        if (!force && last > 0L && now - last < days * DAY_MS) {
            scheduleNext(app)
            return@runCatching false
        }
        val created = createBackupNow(app) ?: run {
            scheduleNext(app)
            return@runCatching false
        }
        runCatching {
            prefs(app).edit()
                .putLong(TelaPrefs.KEY_SCHEDULED_BACKUP_LAST_MS, created.lastModified().takeIf { it > 0L } ?: now)
                .apply()
        }
        scheduleNext(app)
        true
    }.getOrDefault(false)
}