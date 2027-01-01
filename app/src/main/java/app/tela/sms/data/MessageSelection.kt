package app.tela.sms.data

/** Quick smart-selection types offered in the conversation selection menu. */
enum class SelectionType(val label: String) {
    OTP("Select all OTP messages"),
    LINKS("Select all messages with links"),
    ATTACHMENTS("Select all with attachments"),
    MMS("Select all MMS"),
    SMS("Select all SMS"),
}

/** Date windows for smart selection, relative to now. */
enum class SelectionDateRange(val label: String, val days: Int, val olderThan: Boolean) {
    LAST_7_DAYS("Select last 7 days", 7, false),
    LAST_30_DAYS("Select last 30 days", 30, false),
    OLDER_THAN_30_DAYS("Select older than 30 days", 30, true),
}

/**
 * Pure selection and summary helpers used by the conversation and inbox
 * multi-select workflows. Everything works on already-loaded messages; nothing
 * touches the provider or the network.
 */
object MessageSelection {

    private val linkRegex = Regex("""(?:https?://|www\.)[^\s]+""", RegexOption.IGNORE_CASE)

    fun selectAll(messages: List<Message>): Set<String> = messages.map { it.id }.toSet()

    /** Incoming messages from the conversation's sender. */
    fun fromSender(messages: List<Message>): Set<String> =
        messages.filter { !it.isOutgoing }.map { it.id }.toSet()

    fun byCategory(messages: List<Message>, category: TelaCategory): Set<String> =
        messages.filter { it.category == category }.map { it.id }.toSet()

    fun hasLink(message: Message): Boolean = linkRegex.containsMatchIn(message.body)

    fun hasOtp(message: Message): Boolean = OtpExtractor.codeFrom(message.body) != null

    fun matchesType(message: Message, type: SelectionType): Boolean = when (type) {
        SelectionType.OTP -> hasOtp(message)
        SelectionType.LINKS -> hasLink(message)
        SelectionType.ATTACHMENTS -> message.hasAttachments
        SelectionType.MMS -> message.isMms
        SelectionType.SMS -> !message.isMms
    }

    fun byType(messages: List<Message>, type: SelectionType): Set<String> =
        messages.filter { matchesType(it, type) }.map { it.id }.toSet()

    fun byDateRange(
        messages: List<Message>,
        range: SelectionDateRange,
        nowMs: Long = System.currentTimeMillis(),
    ): Set<String> {
        val cutoff = nowMs - range.days * 24L * 60L * 60L * 1000L
        return messages
            .filter { message ->
                if (message.timestamp <= 0L) return@filter false
                if (range.olderThan) message.timestamp < cutoff else message.timestamp >= cutoff
            }
            .map { it.id }
            .toSet()
    }
}

/** What a delete or trash action will touch, shown before the user confirms. */
data class SelectionSummary(
    val smsCount: Int,
    val mmsCount: Int,
    val attachmentCount: Int,
    val starredCount: Int,
    val outgoingCount: Int,
    val incomingCount: Int,
) {
    val total: Int get() = smsCount + mmsCount
}

fun summarizeSelection(messages: List<Message>, starredIds: Set<String> = emptySet()): SelectionSummary =
    SelectionSummary(
        smsCount = messages.count { !it.isMms },
        mmsCount = messages.count { it.isMms },
        attachmentCount = messages.sumOf { it.attachments.size },
        starredCount = messages.count { it.id in starredIds },
        outgoingCount = messages.count { it.isOutgoing },
        incomingCount = messages.count { !it.isOutgoing },
    )

/** Plain-language explanation of what permanent deletion removes. */
fun permanentDeleteNote(summary: SelectionSummary): String = buildString {
    append("Permanently deletes ${summary.smsCount} SMS and ${summary.mmsCount} MMS from Android's SMS store.")
    if (summary.attachmentCount > 0) {
        append(" Also removes ${summary.attachmentCount} MMS attachment part")
        append(if (summary.attachmentCount == 1) "" else "s")
        append(" and their address rows.")
    } else if (summary.mmsCount > 0) {
        append(" Also removes the MMS address rows.")
    }
    if (summary.starredCount > 0) {
        append(" ${summary.starredCount} saved star${if (summary.starredCount == 1) "" else "s"} will be removed.")
    }
    append(" This cannot be undone.")
}
