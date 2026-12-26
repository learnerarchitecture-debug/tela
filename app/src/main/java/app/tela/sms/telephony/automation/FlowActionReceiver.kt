package app.tela.sms.telephony.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tela.sms.telephony.FlowAutomation
import app.tela.sms.telephony.LedgerSummaryAutomation
import app.tela.sms.telephony.ScheduledBackup
import app.tela.sms.telephony.ShieldDigestAutomation

/**
 * Non-exported receiver for Flow 2.0 alarms: scheduled message sends and the daily
 * digest. Work runs on a background thread via goAsync().
 */
class FlowActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            ACTION_FLOW_TICK -> {
                val id = intent.getStringExtra(EXTRA_SCHEDULED_ID).orEmpty()
                if (id.isBlank()) return
                val pending = goAsync()
                Thread {
                    try {
                        runCatching { FlowAutomation.deliverScheduled(app, id) }
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            ACTION_FLOW_DIGEST -> {
                val pending = goAsync()
                Thread {
                    try {
                        runCatching { FlowAutomation.postDigestIfDue(app) }
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            ACTION_SHIELD_DIGEST -> {
                val pending = goAsync()
                Thread {
                    try {
                        runCatching { ShieldDigestAutomation.postIfDue(app) }
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            ACTION_LEDGER_SUMMARY -> {
                val pending = goAsync()
                Thread {
                    try {
                        runCatching { LedgerSummaryAutomation.postIfDue(app) }
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            ACTION_SCHEDULED_BACKUP -> {
                val pending = goAsync()
                Thread {
                    try {
                        runCatching { ScheduledBackup.runIfDue(app) }
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
        }
    }

    companion object {
        const val ACTION_FLOW_TICK = "app.tela.sms.action.FLOW_TICK"
        const val ACTION_FLOW_DIGEST = "app.tela.sms.action.FLOW_DIGEST"
        const val ACTION_SHIELD_DIGEST = "app.tela.sms.action.SHIELD_DIGEST"
        const val ACTION_LEDGER_SUMMARY = "app.tela.sms.action.LEDGER_SUMMARY"
        const val ACTION_SCHEDULED_BACKUP = "app.tela.sms.action.SCHEDULED_BACKUP"
        const val EXTRA_SCHEDULED_ID = "scheduled_id"
    }
}
