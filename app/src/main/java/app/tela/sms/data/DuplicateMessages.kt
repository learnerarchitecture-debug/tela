package app.tela.sms.data

/** One copy of a message that appears more than once in the loaded inbox. */
data class DuplicateCopy(
    val conversationId: String,
    val conversationName: String,
    val message: Message,
)

/** A group of identical copies of the same message. The first copy is kept. */
data class DuplicateGroup(
    val signature: String,
    val bodyPreview: String,
    val copies: List<DuplicateCopy>,
) {
    val extraIds: List<String> get() = copies.drop(1).map { it.message.id }
}

/**
 * Finds duplicate copies of the same message across the loaded inbox. Copies match
 * when the normalized sender, direction, exact text and provider timestamp are the
 * same. Only the extra copies are offered for removal; the first copy always stays.
 */
object DuplicateMessages {

    fun normalizeAddress(address: String): String {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter { it.isDigit() }
        val hasLetters = trimmed.any { it.isLetter() }
        return when {
            !hasLetters && digits.length >= 10 -> digits.takeLast(10)
            !hasLetters && digits.isNotEmpty() -> digits
            else -> trimmed.uppercase()
        }
    }

    fun find(
        conversations: List<Conversation>,
        normalize: (String) -> String = ::normalizeAddress,
    ): List<DuplicateGroup> {
        data class Key(val sender: String, val outgoing: Boolean, val timestamp: Long, val body: String)

        val buckets = LinkedHashMap<Key, MutableList<DuplicateCopy>>()
        conversations.forEach { conversation ->
            val sender = normalize(conversation.address)
            conversation.messages.forEach { message ->
                val body = message.body.trim()
                if (body.isEmpty() && !message.isMms) return@forEach
                val key = Key(
                    sender = sender,
                    outgoing = message.isOutgoing,
                    timestamp = message.timestamp,
                    body = body,
                )
                buckets.getOrPut(key) { mutableListOf() }
                    .add(DuplicateCopy(conversation.id, conversation.name, message))
            }
        }
        return buckets.entries
            .filter { it.value.size > 1 }
            .map { (key, copies) ->
                DuplicateGroup(
                    signature = "${key.sender}|${key.outgoing}|${key.timestamp}|${key.body.hashCode()}",
                    bodyPreview = key.body.ifEmpty { "MMS message" },
                    copies = copies,
                )
            }
            .sortedByDescending { it.copies.first().message.timestamp }
    }

    /** All extra message ids across every group (the second and later copies). */
    fun extraIds(groups: List<DuplicateGroup>): List<String> =
        groups.flatMap { it.extraIds }.distinct()
}
