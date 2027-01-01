package app.tela.sms.data

/** The categories used by Tela Shield and the inbox filters. */
enum class TelaCategory(val label: String, val description: String) {
    PERSONAL("Personal", "People you talk to"),
    OTP("OTP", "Verification codes"),
    TRANSACTIONS("Transactions", "Banks, bills, orders and travel"),
    PROMOTIONS("Promotions", "Offers and marketing"),
    SPAM("Spam", "Unsolicited bulk messages"),
    FRAUD("Fraud", "Likely scams and impersonation"),
}

enum class DeliveryState {
    SENDING,
    SENT,
    DELIVERED,
    /** The carrier sent a delivery report saying the SMS did not reach the recipient. */
    NOT_DELIVERED,
    FAILED,
}

data class MessageAttachment(
    val partId: Long,
    val contentType: String,
    val name: String? = null,
    val sizeBytes: Long? = null,
) {
    val isImage: Boolean get() = contentType.startsWith("image/", ignoreCase = true)
    val isAudio: Boolean get() = contentType.startsWith("audio/", ignoreCase = true)
    val isVideo: Boolean get() = contentType.startsWith("video/", ignoreCase = true)
    val label: String
        get() = name?.takeIf { it.isNotBlank() } ?: when {
            isImage -> "Picture"
            isVideo -> "Video"
            isAudio -> "Audio"
            else -> contentType.substringAfterLast('/', "Attachment")
        }
}

data class Message(
    val id: String,
    val body: String,
    val timeLabel: String,
    val isOutgoing: Boolean,
    val category: TelaCategory,
    val status: DeliveryState = DeliveryState.SENT,
    val flagReason: String? = null,
    val isUnread: Boolean = false,
    val timestamp: Long = 0L,
    val threadId: Long? = null,
    /** Why an outgoing message was not sent or not delivered (short, plain English). */
    val statusReason: String? = null,
    /** When the carrier confirmed delivery, or null if not delivered yet. */
    val deliveredAt: Long? = null,
    /** True when Tela tracked this send and expects a carrier delivery report. */
    val deliveryTracked: Boolean = false,
    /** True when this message came from Android's MMS provider, not the SMS table. */
    val isMms: Boolean = false,
    /** Attachment parts stored with an MMS. Empty for plain SMS. */
    val attachments: List<MessageAttachment> = emptyList(),
    /** Content type reported by the MMS provider, when present. */
    val mmsContentType: String? = null,
    /** Sender and recipient addresses from the MMS address table. */
    val participants: List<String> = emptyList(),
) {
    val hasAttachments: Boolean get() = attachments.isNotEmpty()

    /**
     * True when this MMS lists more than one distinct participant, i.e. a group
     * picture message. Labeling only: Tela still routes by the thread's contact.
     */
    val isGroupMms: Boolean
        get() = isMms && participants
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .size > 1
}

data class Conversation(
    val id: String,
    val name: String,
    val address: String,
    val avatarColorIndex: Int,
    val category: TelaCategory,
    val messages: List<Message>,
    val unreadCount: Int,
    val isPinned: Boolean,
    val simLabel: String,
    val categoryReason: String? = null,
    /** Telephony thread id, or null for a local draft thread not yet in the SMS provider. */
    val threadId: Long? = null,
    /** Subscription (SIM) id used for this thread, or -1 for the default SIM. */
    val subscriptionId: Int = -1,
    /** True when at least one message in this thread is an MMS. */
    val hasMms: Boolean = messages.any { it.isMms },
    /** System contact photo URI when the sender is a saved contact with a photo. */
    val contactPhotoUri: String? = null,
) {
    val preview: String
        get() {
            val last = messages.lastOrNull() ?: return ""
            val body = last.body.trim()
            if (body.isNotEmpty()) return body
            return when {
                !last.isMms -> ""
                last.hasAttachments -> {
                    val count = last.attachments.size
                    if (count == 1) "MMS • 1 attachment" else "MMS • $count attachments"
                }
                else -> "MMS"
            }
        }
    val lastTimeLabel: String get() = messages.lastOrNull()?.timeLabel.orEmpty()
    val initials: String
        get() {
            val cleaned = name.trim()
            if (cleaned.startsWith("+")) {
                val digits = cleaned.filter { it.isDigit() }
                return digits.takeLast(2).ifEmpty { "?" }
            }
            val words = cleaned.split(" ").filter { it.isNotBlank() }
            return when {
                words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase()
                else -> cleaned.take(2).uppercase()
            }
        }
}

/** Inbox filter chips. Spam and Fraud stay distinct here so each category is visible. */
enum class InboxFilter(val label: String, val categories: Set<TelaCategory>?) {
    ALL("All", null),
    UNREAD("Unread", null),
    OTP("OTP", setOf(TelaCategory.OTP)),
    TRANSACTIONS("Transactions", setOf(TelaCategory.TRANSACTIONS)),
    PROMOTIONS("Promotions", setOf(TelaCategory.PROMOTIONS)),
    SPAM("Spam", setOf(TelaCategory.SPAM)),
    FRAUD("Fraud", setOf(TelaCategory.FRAUD)),
    MMS("MMS", null),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class TelaTab(val label: String) {
    MESSAGES("Messages"),
    SHIELD("Shield"),
    LEDGER("Ledger"),
    SETTINGS("Settings"),
}

/** Clean Slate — the permanent deletion scopes offered from Settings. */
enum class CleanSlateScope(val label: String, val description: String) {
    ALL_CONVERSATIONS(
        "Delete all conversations",
        "Removes every conversation and message from the inbox.",
    ),
    OTP_MESSAGES(
        "Delete OTP messages",
        "Removes verification-code SMS from every conversation.",
    ),
    SPAM_AND_OFFERS(
        "Delete spam & promotions",
        "Removes messages Shield classifies as spam, fraud or promotional.",
    ),
    RESET_APP(
        "Reset app",
        "Removes the inbox, returns settings to defaults and shows onboarding again.",
    ),
}

data class CleanSlateResult(
    val success: Boolean,
    val backupSaved: Boolean,
    val backupFileName: String?,
    val conversationsDeleted: Int,
    val messagesDeleted: Int,
    val error: String? = null,
)
