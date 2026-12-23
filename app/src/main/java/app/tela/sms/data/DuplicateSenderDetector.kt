package app.tela.sms.data

/**
 * Flags the same phone number appearing under different contact names across the
 * inbox — a common sign of a number being reused or spoofed. Local only.
 */
object DuplicateSenderDetector {

    data class Duplicate(
        val normalizedNumber: String,
        val names: List<String>,
    ) {
        val isDuplicate: Boolean get() = names.size >= 2
    }

    fun detect(conversations: List<Conversation>): List<Duplicate> {
        val byNumber = LinkedHashMap<String, MutableSet<String>>()
        conversations.forEach { conversation ->
            val number = app.tela.sms.telephony.SenderOverrides.normalizeKey(conversation.address)
            if (number.isEmpty() || number.any { it.isLetter() }) return@forEach
            if (conversation.name.isBlank()) return@forEach
            byNumber.getOrPut(number) { mutableSetOf() }.add(conversation.name.trim())
        }
        return byNumber.mapNotNull { (number, names) ->
            if (names.size >= 2) Duplicate(number, names.toList()) else null
        }.sortedByDescending { it.names.size }
    }
}
