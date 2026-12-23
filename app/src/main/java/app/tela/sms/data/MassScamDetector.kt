package app.tela.sms.data

/**
 * Detects coordinated scam waves: the same message wording arriving from several
 * different senders. Pure, on-device grouping — nothing is uploaded.
 */
object MassScamDetector {

    data class Campaign(
        val normalizedBody: String,
        val senderCount: Int,
        val senders: List<String>,
        val sampleMessage: String,
    ) {
        val isMassScam: Boolean get() = senderCount >= 3
    }

    /**
     * Groups incoming messages by a normalized body fingerprint. A campaign with
     * three or more distinct senders is treated as a coordinated scam wave.
     */
    fun detect(conversations: List<Conversation>, minSenders: Int = 3): List<Campaign> {
        val byFingerprint = LinkedHashMap<String, MutableSet<String>>()
        val sample = HashMap<String, String>()
        conversations.forEach { conversation ->
            conversation.messages.filter { !it.isOutgoing }.forEach { message ->
                val fingerprint = fingerprint(message.body)
                if (fingerprint.length < 12) return@forEach
                val sender = message.participants.firstOrNull { it.isNotBlank() }
                    ?: conversation.address
                byFingerprint.getOrPut(fingerprint) { mutableSetOf() }.add(sender)
                sample.putIfAbsent(fingerprint, message.body)
            }
        }
        return byFingerprint.mapNotNull { (fingerprint, senders) ->
            if (senders.size >= minSenders) {
                Campaign(
                    normalizedBody = fingerprint,
                    senderCount = senders.size,
                    senders = senders.toList(),
                    sampleMessage = sample[fingerprint].orEmpty(),
                )
            } else {
                null
            }
        }.sortedByDescending { it.senderCount }
    }

    /** Normalize whitespace, case and digits so the same scam template groups together. */
    fun fingerprint(body: String): String =
        body.lowercase()
            .replace(Regex("""\d+"""), "#")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(160)
}
