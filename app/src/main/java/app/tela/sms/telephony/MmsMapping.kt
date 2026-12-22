package app.tela.sms.telephony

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

    fun senderAddress(participants: List<String>): String =
        participants.firstOrNull { it.isNotBlank() }.orEmpty()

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