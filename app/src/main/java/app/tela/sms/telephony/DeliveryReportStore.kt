package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.security.SecureStore

/**
 * Encrypted persistence for outgoing SMS delivery receipts, keyed by Telephony row id.
 * Records survive process death and reboots so "Delivered" / "Not delivered" stays
 * visible in the conversation; clearing app data removes them.
 */
object DeliveryReportStore {

    private const val KEY = "delivery_reports_v1"

    @Synchronized
    fun all(context: Context): Map<Long, DeliveryInfo> =
        DeliveryReportJson.decode(SecureStore.getString(context, KEY))

    @Synchronized
    fun put(context: Context, rowId: Long, info: DeliveryInfo) {
        if (rowId <= 0L) return
        val current = all(context).toMutableMap()
        current[rowId] = info
        SecureStore.putString(context, KEY, DeliveryReportJson.encode(current))
    }

    @Synchronized
    fun remove(context: Context, rowIds: Collection<Long>) {
        val ids = rowIds.filter { it > 0L }.distinct()
        if (ids.isEmpty()) return
        val current = all(context).toMutableMap()
        var changed = false
        ids.forEach { if (current.remove(it) != null) changed = true }
        if (changed) {
            SecureStore.putString(context, KEY, DeliveryReportJson.encode(current))
        }
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}
