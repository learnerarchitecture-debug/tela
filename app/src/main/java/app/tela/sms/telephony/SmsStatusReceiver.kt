package app.tela.sms.telephony

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.tela.sms.data.DeliveryState

/** Receives the system's sent and delivery reports for SMS sent by Tela. */
class SmsStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val rowId = intent.getLongExtra(EXTRA_ROW_ID, -1L)
        if (rowId <= 0L) return
        val partIndex = intent.getIntExtra(EXTRA_PART_INDEX, 0)
        val ok = resultCode == Activity.RESULT_OK

        when (intent.action) {
            ACTION_SMS_SENT -> {
                val state = SmsDeliveryTracker.markSentPart(rowId, partIndex, ok)
                val values = ContentValues().apply {
                    when (state) {
                        DeliveryState.FAILED -> {
                            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_FAILED)
                            put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_FAILED)
                        }
                        DeliveryState.SENT, DeliveryState.DELIVERED -> {
                            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                            put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_COMPLETE)
                        }
                        DeliveryState.SENDING -> Unit
                    }
                }
                if (values.size() > 0) {
                    runCatching {
                        context.contentResolver.update(
                            Telephony.Sms.CONTENT_URI,
                            values,
                            "${Telephony.Sms._ID} = ?",
                            arrayOf(rowId.toString()),
                        )
                    }
                }
                TelephonyEvents.notifyChanged()
            }

            ACTION_SMS_DELIVERED -> {
                SmsDeliveryTracker.markDeliveredPart(rowId, partIndex, ok)
                TelephonyEvents.notifyChanged()
            }
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "app.tela.sms.action.SMS_SENT"
        const val ACTION_SMS_DELIVERED = "app.tela.sms.action.SMS_DELIVERED"
        const val EXTRA_ROW_ID = "row_id"
        const val EXTRA_PART_INDEX = "part_index"
        const val EXTRA_PART_COUNT = "part_count"
    }
}
