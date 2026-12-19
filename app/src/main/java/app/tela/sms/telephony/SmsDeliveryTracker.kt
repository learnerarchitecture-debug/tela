package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
import java.util.concurrent.ConcurrentHashMap

/**
 * In-process delivery receipts for multipart SMS. The Telephony provider only stores
 * sent/failed status, so this overlay lets the UI show Sending, Sent, Delivered and
 * Failed accurately while the app process is alive.
 */
object SmsDeliveryTracker {

    private enum class PartState { PENDING, OK, FAILED }

    private class SendState(val totalParts: Int) {
        val sent = Array(totalParts) { PartState.PENDING }
        val delivered = Array(totalParts) { PartState.PENDING }
    }

    private val states = ConcurrentHashMap<Long, SendState>()

    fun register(rowId: Long, totalParts: Int) {
        if (rowId <= 0L) return
        states[rowId] = SendState(totalParts.coerceAtLeast(1))
    }

    @Synchronized
    fun markSentPart(rowId: Long, partIndex: Int, ok: Boolean): DeliveryState {
        val state = states[rowId] ?: return if (ok) DeliveryState.SENT else DeliveryState.FAILED
        if (partIndex in state.sent.indices) {
            state.sent[partIndex] = if (ok) PartState.OK else PartState.FAILED
        } else if (!ok) {
            state.sent.fill(PartState.FAILED)
        }
        return compute(state)
    }

    @Synchronized
    fun markDeliveredPart(rowId: Long, partIndex: Int, ok: Boolean): DeliveryState {
        val state = states[rowId] ?: return if (ok) DeliveryState.DELIVERED else DeliveryState.SENT
        if (partIndex in state.delivered.indices) {
            state.delivered[partIndex] = if (ok) PartState.OK else PartState.FAILED
        } else if (!ok) {
            state.delivered[partIndex.coerceAtLeast(0).coerceAtMost(state.delivered.lastIndex)] = PartState.FAILED
        }
        return compute(state)
    }

    @Synchronized
    fun markFailed(rowId: Long): DeliveryState {
        val state = states[rowId]
        if (state != null) state.sent.fill(PartState.FAILED)
        return DeliveryState.FAILED
    }

    fun stateFor(rowId: Long): DeliveryState? = synchronized(this) {
        states[rowId]?.let { compute(it) }
    }

    fun clearRow(rowId: Long) {
        states.remove(rowId)
    }

    fun clear() {
        states.clear()
    }

    private fun compute(state: SendState): DeliveryState = when {
        state.sent.any { it == PartState.FAILED } -> DeliveryState.FAILED
        state.sent.all { it == PartState.OK } -> {
            when {
                state.delivered.all { it == PartState.OK } -> DeliveryState.DELIVERED
                else -> DeliveryState.SENT
            }
        }
        else -> DeliveryState.SENDING
    }
}
