package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
import app.tela.sms.data.MessageAttachment

/**
 * Pure data and rules for Android's MMS provider rows. The provider is read through
 * [TelephonyRepository]; keeping the row rules here makes them unit-testable without
 * a device or ContentResolver.
 */
object MmsMapping {

    const val MESSAGE_BOX_INBOX = 1
    const val MESSAGE_BOX_SENT = 2
    const val MESSAGE_BOX_DRAFTS = 3
    const val MESSAGE_BOX_OUTBOX = 4
    const val MESSAGE_BOX_FAILED = 5

    /** Drafts are never shown as received or sent conversation history. */
    fun shouldInclude(messageBox: Int): Boolean = messageBox in setOf(
        MESSAGE_BOX_INBOX,
        MESSAGE_BOX_SENT,
        MESSAGE_BOX_OUTBOX,
        MESSAGE_BOX_FAILED,
    )

    fun isOutgoing(messageBox: Int): Boolean = messageBox in setOf(
        MESSAGE_BOX_SENT,
        MESSAGE_BOX_OUTBOX,
        MESSAGE_BOX_FAILED,
    )

    /**
     * Delivery state for an outgoing MMS row. Android's MMS service writes SENT or
     * FAILED once the carrier upload finishes; OUTBOX rows (written by other apps
     * mid-send) are still in flight. MMS has no carrier delivery report, so a sent
     * MMS never claims DELIVERED.
     */
    fun deliveryStateFor(messageBox: Int): DeliveryState = when (messageBox) {
        MESSAGE_BOX_OUTBOX -> DeliveryState.SENDING
        MESSAGE_BOX_FAILED -> DeliveryState.FAILED
        else -> DeliveryState.SENT
    }

    /** Short plain-English reason shown under a failed outgoing MMS. */
    fun failureReasonFor(messageBox: Int): String? = when (messageBox) {
        MESSAGE_BOX_FAILED -> "The phone could not send this MMS."
        else -> null
    }

    fun senderAddress(participants: List<String>): String =
        participants.firstOrNull { it.isNotBlank() }.orEmpty()

    /** SMS and MMS provider row ids hidden inside a selection of message ids. */
    data class SelectedMessageIds(
        val smsRowIds: List<Long>,
        val mmsRowIds: List<Long>,
    ) {
        val isEmpty: Boolean get() = smsRowIds.isEmpty() && mmsRowIds.isEmpty()

        /** The same rows as "sms-<id>" / "mms-<id>" keys used by the starred store. */
        val starredIds: Set<String>
            get() = buildSet {
                smsRowIds.forEach { add("sms-$it") }
                mmsRowIds.forEach { add("mms-$it") }
            }
    }

    /**
     * Splits a multi-select of message ids into SMS and MMS provider row ids.
     * Ids that are not "sms-<id>" / "mms-<id>" with a positive number are ignored.
     */
    fun parseSelectedMessageIds(ids: List<String>): SelectedMessageIds {
        val sms = ids
            .filter { it.startsWith("sms-") }
            .mapNotNull { it.removePrefix("sms-").toLongOrNull()?.takeIf { value -> value > 0L } }
            .distinct()
        val mms = ids
            .filter { it.startsWith("mms-") }
            .mapNotNull { it.removePrefix("mms-").toLongOrNull()?.takeIf { value -> value > 0L } }
            .distinct()
        return SelectedMessageIds(sms, mms)
    }

    fun bodyFromParts(textParts: List<String>, subject: String = ""): String {
        val text = textParts.joinToString("\n") { it.trim() }.trim()
        if (text.isNotEmpty()) return text
        return subject.trim()
    }

    fun attachment(part: MmsPartInfo): MessageAttachment = MessageAttachment(
        partId = part.id,
        contentType = part.contentType.ifBlank { "application/octet-stream" },
        name = part.filename?.takeIf { it.isNotBlank() } ?: part.name?.takeIf { it.isNotBlank() },
        sizeBytes = part.sizeBytes?.takeIf { it > 0L },
    )

    fun attachments(parts: List<MmsPartInfo>): List<MessageAttachment> =
        parts.filter { !it.isText }.map(::attachment)

    fun previewFallback(messageBox: Int): String = when (messageBox) {
        MESSAGE_BOX_FAILED -> "MMS failed"
        MESSAGE_BOX_OUTBOX -> "MMS queued"
        else -> "MMS"
    }
}

data class MmsPartInfo(
    val id: Long,
    val messageId: Long,
    val contentType: String,
    val name: String? = null,
    val filename: String? = null,
    val text: String? = null,
    val sizeBytes: Long? = null,
) {
    val isText: Boolean
        get() = contentType.startsWith("text/", ignoreCase = true) ||
            (contentType.equals("application/vnd.wap.multipart.related", ignoreCase = true) &&
                !text.isNullOrBlank())
}

data class MmsRecord(
    val id: Long,
    val threadId: Long,
    val messageBox: Int,
    val date: Long,
    val read: Boolean,
    val contentType: String,
    val subject: String,
    val subscriptionId: Int,
    val senderAddress: String,
    val participants: List<String>,
    val text: String,
    val attachments: List<MessageAttachment>,
)