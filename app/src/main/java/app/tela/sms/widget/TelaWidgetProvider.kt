package app.tela.sms.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.tela.sms.MainActivity
import app.tela.sms.R
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.data.TelaWidgetSummary
import app.tela.sms.telephony.MessageReminderStore
import app.tela.sms.telephony.TelaPrefs
import app.tela.sms.telephony.TelephonyPermissions
import app.tela.sms.telephony.TelephonyRepository

/**
 * Home-screen count-only widget: unread total, flagged threads, waiting OTPs
 * and reminders. It never shows message bodies, OTP digits or sender names.
 */
class TelaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                val summary = loadSummary(app)
                val views = buildViews(app, summary)
                appWidgetIds.forEach { id ->
                    runCatching { appWidgetManager.updateAppWidget(id, views) }
                }
            } catch (_: Throwable) {
                // Widget updates are best-effort.
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        private const val REQUEST_WIDGET_TAP = 0x0A11

        /** Reloads counts off the main thread; safe to call from receivers. */
        fun refreshAsync(context: Context) {
            val app = context.applicationContext
            Thread {
                runCatching {
                    val manager = AppWidgetManager.getInstance(app)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(app, TelaWidgetProvider::class.java),
                    )
                    if (ids.isEmpty()) return@runCatching
                    push(app, loadSummary(app))
                }
            }.start()
        }

        /** Pushes an already-computed summary to every placed Tela widget. */
        fun push(context: Context, summary: TelaWidgetSummary) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, TelaWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(app, summary)
            ids.forEach { id ->
                runCatching { manager.updateAppWidget(id, views) }
            }
        }

        private fun loadSummary(app: Context): TelaWidgetSummary {
            val ready = runCatching {
                TelephonyPermissions.isDefaultSmsApp(app) &&
                    TelephonyPermissions.hasCoreSmsPermissions(app)
            }.getOrDefault(false)
            if (!ready) return TelaWidgetSummary.notReady()
            val prefs = app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
            val shield = runCatching {
                prefs.getBoolean(TelaPrefs.KEY_SHIELD_ENABLED, true)
            }.getOrDefault(true)
            val sensitivity = ShieldSensitivity.fromKey(
                runCatching { prefs.getString(TelaPrefs.KEY_SHIELD_SENSITIVITY, null) }.getOrNull(),
            )
            val conversations = runCatching {
                TelephonyRepository.loadConversations(app, shield, sensitivity)
            }.getOrDefault(emptyList())
            val reminders = runCatching { MessageReminderStore.all(app).size }.getOrDefault(0)
            return TelaWidgetSummary.from(conversations, reminders, ready = true)
        }

        private fun buildViews(context: Context, summary: TelaWidgetSummary): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_tela)
            views.setTextViewText(R.id.widget_headline, summary.headline)
            views.setTextViewText(R.id.widget_detail, summary.detail)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                REQUEST_WIDGET_TAP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            return views
        }
    }
}
