package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory overlay of real sent and delivery reports for SMS sent by Tela.
 *
 * The Telephony provider only stores sent/failed status, so this tracker adds
 * Delivered / Not delivered plus multipart progress. It is pure JVM logic so it can
 * be unit-tested; [DeliveryReportStore] persists snapshots so the status survives
 * process death and reboots.
 */
object SmsDeliveryTracker {

    private val states = ConcurrentHashMap<Long, DeliveryInfo>()

    fun register(rowId: Long, totalParts: Int, now: Long = System.currentTimeMillis()) {
        if (rowId <= 0L) return
        val parts = totalParts.coerceIn(1, DeliveryReportJson.MAX_PARTS)
        states[rowId] = DeliveryInfo(
            state = DeliveryState.SENDING,
            totalParts = parts,
            sentParts = List(parts) { PartOutcome.PENDING },
            deliveredParts = List(parts) { PartOutcome.PENDING },
            sentAt = now,
            updatedAt = now,
        )
    }

    /** Loads persisted records without overwriting fresher in-memory state. */
    fun hydrate(records: Map<Long, DeliveryInfo>) {
        records.forEach { (rowId, info) ->
            if (rowId > 0L) states.putIfAbsent(rowId, info)
        }
    }

    @Synchronized
    fun markSentPart(
        rowId: Long,
        partIndex: Int,
        ok: Boolean,
        reason: String? = null,
        now: Long = System.currentTimeMillis(),
    ): DeliveryState {
        if (rowId <= 0L) return if (ok) DeliveryState.SENT else DeliveryState.FAILED
        val current = states[rowId] ?: baseForSentReceipt(ok, now)
        val sent = current.sentParts.toMutableList()
        if (partIndex in sent.indices) {
            sent[partIndex] = if (ok) PartOutcome.OK else PartOutcome.FAILED
        } else if (!ok) {
            for (index in sent.indices) sent[index] = PartOutcome.FAILED
        }
        val updated = current.copy(
            sentParts = sent,
            sentAt = current.sentAt.takeIf { it > 0L } ?: now,
            reason = if (!ok) {
                reason?.takeIf { it.isNotBlank() }
                    ?: current.reason
                    ?: "Network could not send the SMS"
            } else {
                current.reason
            },
            updatedAt = now,
        )
        return commit(rowId, finalize(updated, now))
    }

    @Synchronized
    fun markDeliveredPart(
        rowId: Long,
        partIndex: Int,
        ok: Boolean,
        reason: String? = null,
        now: Long = System.currentTimeMillis(),
    ): DeliveryState {
        if (rowId <= 0L) return if (ok) DeliveryState.DELIVERED else DeliveryState.NOT_DELIVERED
        val current = states[rowId] ?: baseForDeliveryReceipt(now)
        val delivered = current.deliveredParts.toMutableList()
        if (partIndex in delivered.indices) {
            delivered[partIndex] = if (ok) PartOutcome.OK else PartOutcome.FAILED
        } else if (!ok && delivered.isNotEmpty()) {
            delivered[partIndex.coerceIn(0, delivered.lastIndex)] = PartOutcome.FAILED
        }
        val updated = current.copy(
            deliveredParts = delivered,
            reason = if (!ok) {
                reason?.takeIf { it.isNotBlank() }
                    ?: current.reason
                    ?: "Carrier reported not delivered"
            } else {
                current.reason
            },
            updatedAt = now,
        )
        return commit(rowId, finalize(updated, now))
    }

    @Synchronized
    fun markFailed(
        rowId: Long,
        reason: String? = null,
        now: Long = System.currentTimeMillis(),
    ): DeliveryState {
        if (rowId <= 0L) return DeliveryState.FAILED
        val current = states[rowId] ?: DeliveryInfo(
            state = DeliveryState.SENDING,
            totalParts = 1,
            sentParts = listOf(PartOutcome.PENDING),
            deliveredParts = listOf(PartOutcome.PENDING),
            sentAt = now,
            updatedAt = now,
        )
        val updated = current.copy(
            sentParts = List(current.sentParts.size) { PartOutcome.FAILED },
            reason = reason?.takeIf { it.isNotBlank() }
                ?: current.reason
                ?: "The phone could not send this SMS",
            updatedAt = now,
        )
        return commit(rowId, finalize(updated, now))
    }

    fun infoFor(rowId: Long): DeliveryInfo? = states[rowId]

    fun stateFor(rowId: Long): DeliveryState? = states[rowId]?.state

    fun clearRow(rowId: Long) {
        states.remove(rowId)
    }

    fun clear() {
        states.clear()
    }

    private fun baseForSentReceipt(ok: Boolean, now: Long) = DeliveryInfo(
        state = DeliveryState.SENDING,
        totalParts = 1,
        sentParts = listOf(if (ok) PartOutcome.OK else PartOutcome.FAILED),
        deliveredParts = listOf(PartOutcome.PENDING),
        sentAt = now,
        updatedAt = now,
    )

    private fun baseForDeliveryReceipt(now: Long) = DeliveryInfo(
        state = DeliveryState.SENDING,
        totalParts = 1,
        sentParts = listOf(PartOutcome.OK),
        deliveredParts = listOf(PartOutcome.PENDING),
        sentAt = now,
        updatedAt = now,
    )

    private fun finalize(info: DeliveryInfo, now: Long): DeliveryInfo {
        val state = DeliveryStateLogic.compute(info.sentParts, info.deliveredParts)
        val fallbackReason = when (state) {
            DeliveryState.FAILED -> "The phone could not send this SMS"
            DeliveryState.NOT_DELIVERED -> "Carrier reported not delivered"
            else -> null
        }
        return info.copy(
            state = state,
            deliveredAt = if (state == DeliveryState.DELIVERED) {
                info.deliveredAt?.takeIf { it > 0L } ?: now
            } else {
                null
            },
            reason = when (state) {
                DeliveryState.FAILED, DeliveryState.NOT_DELIVERED ->
                    info.reason?.takeIf { it.isNotBlank() } ?: fallbackReason
                else -> null
            },
        )
    }

    private fun commit(rowId: Long, info: DeliveryInfo): DeliveryState {
        states[rowId] = info
        return info.state
    }
}
