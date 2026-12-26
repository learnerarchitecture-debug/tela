package app.tela.sms.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives the system MMS service's send report for an MMS Tela uploaded.
 *
 * When Tela is the default SMS app, Android's MMS service persists the outgoing
 * row itself (sent, or failed) before broadcasting this report, so Tela does not
 * write a duplicate row. This receiver only cleans up the staged PDU file and
 * asks open screens to refresh so the persisted row appears.
 */
class MmsStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        runCatching { handle(context.applicationContext, intent) }
    }

    private fun handle(context: Context, intent: Intent) {
        intent.getStringExtra(EXTRA_PDU_PATH)?.let { path ->
            runCatching { MmsPduStaging.releasePath(context, path) }
        }
        TelephonyEvents.notifyChanged()
    }

    companion object {
        const val ACTION_MMS_SENT = "app.tela.sms.action.MMS_SENT"
        const val EXTRA_PDU_PATH = "pdu_path"
    }
}