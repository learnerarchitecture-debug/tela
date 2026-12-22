package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
import org.json.JSONArray
import org.json.JSONObject

/** Per-part result for a multipart SMS: pending, sent/delivered OK, or failed. */
enum class PartOutcome { PENDING, OK, FAILED }

/**
 * Tracking record for one outgoing SMS row: which parts were accepted by the
 * radio and which parts the carrier confirmed as delivered. Pure data so it can
 * be persisted and unit-tested without Android.
 */
data class DeliveryInfo(
    val state: DeliveryState,
    val totalParts: Int = 1,
    val sentParts: List<PartOutcome> = listOf(PartOutcome.PENDING),
    val deliveredParts: List<PartOutcome> = listOf(PartOutcome.PENDING),
    val sentAt: Long = 0L,
    val deliveredAt: Long? = null,
    val reason: String? = null,
    val updatedAt: Long = 0L,
)

/** Pure state machine for sent and delivery reports. */
object DeliveryStateLogic {

    fun compute(sent: List<PartOutcome>, delivered: List<PartOutcome>): DeliveryState = when {
        sent.any { it == PartOutcome.FAILED } -> DeliveryState.FAILED
        sent.isEmpty() || sent.any { it == PartOutcome.PENDING } -> DeliveryState.SENDING
        delivered.any { it == PartOutcome.FAILED } -> DeliveryState.NOT_DELIVERED
        delivered.isNotEmpty() && delivered.all { it == PartOutcome.OK } -> DeliveryState.DELIVERED
        else -> DeliveryState.SENT
    }
}

/**
 * Maps Android result codes to short, honest explanations. The numbers mirror
 * `android.telephony.SmsManager.RESULT_ERROR_*` and 3GPP TP-Status values so the
 * mapping stays unit-testable on the JVM.
 */
object DeliveryFailureReason {

    private const val SENT_ERROR_GENERIC_FAILURE = 1
    private const val SENT_ERROR_RADIO_OFF = 2
    private const val SENT_ERROR_NULL_PDU = 3
    private const val SENT_ERROR_NO_SERVICE = 4
    private const val SENT_ERROR_LIMIT_EXCEEDED = 5
    private const val SENT_ERROR_FDN_CHECK_FAILURE = 6
    private const val SENT_ERROR_SHORT_CODE_NOT_QUEUED = 11
    private const val SENT_ERROR_SHORT_CODE_NEVER_ALLOWED = 12

    fun forSentResult(resultCode: Int): String = when (resultCode) {
        SENT_ERROR_NO_SERVICE -> "No mobile network service"
        SENT_ERROR_RADIO_OFF -> "Radio is off (airplane mode?)"
        SENT_ERROR_NULL_PDU -> "Invalid message data"
        SENT_ERROR_LIMIT_EXCEEDED -> "Message queue limit exceeded"
        SENT_ERROR_FDN_CHECK_FAILURE -> "Blocked by fixed dialling numbers"
        SENT_ERROR_SHORT_CODE_NOT_QUEUED -> "Short code could not be queued"
        SENT_ERROR_SHORT_CODE_NEVER_ALLOWED -> "Short code is not allowed"
        SENT_ERROR_GENERIC_FAILURE -> "Network rejected the message"
        else -> "Network could not send the SMS (code $resultCode)"
    }

    /** Non-zero TP-Status values returned with a carrier delivery report. */
    fun forDeliveryStatus(statusCode: Int): String = when (statusCode) {
        32 -> "Network congestion"
        33 -> "Recipient busy"
        34 -> "No response from recipient"
        35 -> "Recipient did not answer"
        36 -> "Recipient unavailable"
        64 -> "Message rejected by network"
        else -> "Carrier reported not delivered (code $statusCode)"
    }
}

/**
 * JSON codec for persisted delivery records stored in [app.tela.sms.security.SecureStore].
 * Bounded to [MAX_RECORDS] newest entries; corrupt input decodes to an empty map.
 */
object DeliveryReportJson {

    const val MAX_RECORDS = 500
    const val MAX_PARTS = 20
    private const val MAX_REASON_LENGTH = 120
    private const val VERSION = 1

    fun encode(records: Map<Long, DeliveryInfo>): String {
        val root = JSONObject()
        root.put("v", VERSION)
        val items = JSONObject()
        records.entries
            .filter { it.key > 0L }
            .sortedWith(
                compareByDescending<Map.Entry<Long, DeliveryInfo>> { it.value.updatedAt }
                    .thenByDescending { it.key },
            )
            .take(MAX_RECORDS)
            .forEach { (rowId, raw) ->
                val info = normalize(raw)
                val obj = JSONObject()
                obj.put("parts", info.totalParts)
                obj.put("sent", encodeParts(info.sentParts))
                obj.put("delivered", encodeParts(info.deliveredParts))
                obj.put("sentAt", info.sentAt)
                info.deliveredAt?.let { obj.put("deliveredAt", it) }
                info.reason?.let { obj.put("reason", it) }
                obj.put("updatedAt", info.updatedAt)
                items.put(rowId.toString(), obj)
            }
        root.put("records", items)
        return root.toString()
    }

    fun decode(raw: String?): Map<Long, DeliveryInfo> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            if (root.optInt("v", 0) != VERSION) return emptyMap()
            val items = root.optJSONObject("records") ?: return emptyMap()
            val decoded = LinkedHashMap<Long, DeliveryInfo>()
            val keys = items.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val rowId = key.toLongOrNull() ?: continue
                if (rowId <= 0L) continue
                val obj = items.optJSONObject(key) ?: continue
                decoded[rowId] = decodeRecord(obj)
            }
            val bounded = LinkedHashMap<Long, DeliveryInfo>()
            decoded.entries
                .sortedWith(
                    compareByDescending<Map.Entry<Long, DeliveryInfo>> { it.value.updatedAt }
                        .thenByDescending { it.key },
                )
                .take(MAX_RECORDS)
                .forEach { bounded[it.key] = it.value }
            bounded
        }.getOrDefault(emptyMap())
    }

    private fun encodeParts(parts: List<PartOutcome>): JSONArray {
        val array = JSONArray()
        parts.forEach { outcome ->
            array.put(
                when (outcome) {
                    PartOutcome.PENDING -> 0
                    PartOutcome.OK -> 1
                    PartOutcome.FAILED -> 2
                },
            )
        }
        return array
    }

    private fun decodeRecord(obj: JSONObject): DeliveryInfo {
        val parts = obj.optInt("parts", 1).coerceIn(1, MAX_PARTS)
        val sent = decodeParts(obj.optJSONArray("sent"), parts)
        val delivered = decodeParts(obj.optJSONArray("delivered"), parts)
        val reason = if (obj.isNull("reason")) {
            null
        } else {
            obj.optString("reason", "").trim().take(MAX_REASON_LENGTH).ifEmpty { null }
        }
        val deliveredAt = if (obj.has("deliveredAt") && !obj.isNull("deliveredAt")) {
            obj.optLong("deliveredAt", 0L).takeIf { it > 0L }
        } else {
            null
        }
        return normalize(
            DeliveryInfo(
                state = DeliveryState.SENDING,
                totalParts = parts,
                sentParts = sent,
                deliveredParts = delivered,
                sentAt = obj.optLong("sentAt", 0L).coerceAtLeast(0L),
                deliveredAt = deliveredAt,
                reason = reason,
                updatedAt = obj.optLong("updatedAt", 0L).coerceAtLeast(0L),
            ),
        )
    }

    private fun decodeParts(array: JSONArray?, parts: Int): List<PartOutcome> {
        val outcomes = MutableList(parts) { PartOutcome.PENDING }
        if (array != null) {
            for (index in 0 until minOf(array.length(), parts)) {
                outcomes[index] = when (array.optInt(index, 0)) {
                    1 -> PartOutcome.OK
                    2 -> PartOutcome.FAILED
                    else -> PartOutcome.PENDING
                }
            }
        }
        return outcomes
    }

    private fun normalize(raw: DeliveryInfo): DeliveryInfo {
        val parts = raw.totalParts.coerceIn(1, MAX_PARTS)
        val sent = normalizeParts(raw.sentParts, parts)
        val delivered = normalizeParts(raw.deliveredParts, parts)
        val state = DeliveryStateLogic.compute(sent, delivered)
        val reason = raw.reason
            ?.trim()
            ?.take(MAX_REASON_LENGTH)
            ?.ifEmpty { null }
            ?.takeIf { state == DeliveryState.FAILED || state == DeliveryState.NOT_DELIVERED }
        return raw.copy(
            state = state,
            totalParts = parts,
            sentParts = sent,
            deliveredParts = delivered,
            reason = reason,
            deliveredAt = raw.deliveredAt?.takeIf { it > 0L && state == DeliveryState.DELIVERED },
            sentAt = raw.sentAt.coerceAtLeast(0L),
            updatedAt = raw.updatedAt.coerceAtLeast(0L),
        )
    }

    private fun normalizeParts(parts: List<PartOutcome>, total: Int): List<PartOutcome> =
        List(total) { index -> parts.getOrNull(index) ?: PartOutcome.PENDING }
}
