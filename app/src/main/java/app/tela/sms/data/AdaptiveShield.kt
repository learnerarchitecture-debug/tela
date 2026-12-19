package app.tela.sms.data

import org.json.JSONArray
import org.json.JSONObject

enum class ShieldFeedback {
    TRUSTED,
    BLOCKED,
    ENGAGED,
}

data class SenderFeedbackStats(
    val trustCount: Int = 0,
    val spamCount: Int = 0,
    val engagedCount: Int = 0,
)

data class AdaptiveAdjustment(
    val senderBias: Int,
    val tokenBias: Int,
    val positiveReasons: List<String>,
    val negativeReasons: List<String>,
) {
    val total: Int get() = senderBias + tokenBias

    companion object {
        val NONE = AdaptiveAdjustment(0, 0, emptyList(), emptyList())
    }
}

/**
 * On-device behavioural learning profile for Tela Shield.
 *
 * The profile only stores token weights and per-sender feedback counters derived
 * from the user's own Trust / Block / reply choices. It never stores message
 * bodies. Scoring adjustments are bounded so a single choice cannot make every
 * message spam — and hard fraud signals (OTP requests, APK links, shortened
 * links) still win over learned trust.
 */
data class AdaptiveShieldProfile(
    val senderStats: Map<String, SenderFeedbackStats> = emptyMap(),
    val tokenWeights: Map<String, Int> = emptyMap(),
) {

    fun adjustmentFor(sender: String, body: String): AdaptiveAdjustment {
        val senderKey = senderKey(sender)
        val stats = senderStats[senderKey]
        val senderBias = if (stats == null) {
            0
        } else {
            (
                stats.spamCount * SPAM_SENDER_WEIGHT -
                    stats.trustCount * TRUST_SENDER_WEIGHT -
                    stats.engagedCount.coerceAtMost(6) * ENGAGED_SENDER_WEIGHT
                ).coerceIn(-60, 40)
        }

        val tokens = extractTokens(body)
        var tokenSum = 0
        if (tokenWeights.isNotEmpty() && tokens.isNotEmpty()) {
            tokens.forEach { token -> tokenWeights[token]?.let { tokenSum += it } }
        }
        val tokenBias = tokenSum.coerceIn(-15, 15)

        val positive = buildList {
            if (senderBias >= 8) add("Similar to senders you blocked")
            if (tokenBias >= 4) add("Matches language you marked as spam")
        }
        val negative = buildList {
            if (senderBias <= -10) add("You trust this sender")
            if (tokenBias <= -4) add("Matches messages you kept")
        }
        if (senderBias == 0 && tokenBias == 0) return AdaptiveAdjustment.NONE
        return AdaptiveAdjustment(
            senderBias = senderBias,
            tokenBias = tokenBias,
            positiveReasons = positive,
            negativeReasons = negative,
        )
    }

    fun withFeedback(sender: String, feedback: ShieldFeedback, body: String? = null): AdaptiveShieldProfile {
        val key = senderKey(sender)
        val stats = senderStats[key] ?: SenderFeedbackStats()
        val updatedStats = when (feedback) {
            ShieldFeedback.TRUSTED -> stats.copy(
                trustCount = (stats.trustCount + 1).coerceAtMost(MAX_COUNTER),
                spamCount = 0,
                engagedCount = stats.engagedCount,
            )
            ShieldFeedback.BLOCKED -> stats.copy(
                trustCount = 0,
                spamCount = (stats.spamCount + 1).coerceAtMost(MAX_COUNTER),
                engagedCount = 0,
            )
            ShieldFeedback.ENGAGED -> stats.copy(
                engagedCount = (stats.engagedCount + 1).coerceAtMost(MAX_COUNTER),
            )
        }
        val updatedSenders = if (key.isEmpty()) {
            senderStats
        } else {
            senderStats + (key to updatedStats)
        }

        val tokens = body?.let { extractTokens(it) }.orEmpty()
        val delta = when (feedback) {
            ShieldFeedback.BLOCKED -> TOKEN_SPAM_WEIGHT
            ShieldFeedback.TRUSTED -> -TOKEN_TRUST_WEIGHT
            ShieldFeedback.ENGAGED -> -TOKEN_ENGAGE_WEIGHT
        }
        var weights = tokenWeights
        if (tokens.isNotEmpty() && delta != 0) {
            val mutable = weights.toMutableMap()
            tokens.forEach { token ->
                val next = ((mutable[token] ?: 0) + delta).coerceIn(-TOKEN_CAP, TOKEN_CAP)
                if (next == 0) mutable.remove(token) else mutable[token] = next
            }
            if (mutable.size > MAX_TOKENS) {
                weights = mutable.entries
                    .sortedByDescending { kotlin.math.abs(it.value) }
                    .take(MAX_TOKENS)
                    .associate { it.key to it.value }
            } else {
                weights = mutable
            }
        }
        return copy(senderStats = updatedSenders, tokenWeights = weights)
    }

    fun encode(): String {
        val root = JSONObject()
        root.put("version", FORMAT_VERSION)
        val senders = JSONObject()
        senderStats.forEach { (key, stats) ->
            senders.put(
                key,
                JSONObject()
                    .put("trust", stats.trustCount)
                    .put("spam", stats.spamCount)
                    .put("engaged", stats.engagedCount),
            )
        }
        root.put("senders", senders)
        val tokens = JSONObject()
        tokenWeights.forEach { (token, weight) -> tokens.put(token, weight) }
        root.put("tokens", tokens)
        return root.toString()
    }

    data class Stats(
        val learnedTokens: Int,
        val trustedSenders: Int,
        val blockedSenders: Int,
        val engagedSenders: Int,
    ) {
        val totalSignals: Int get() = learnedTokens + trustedSenders + blockedSenders + engagedSenders
    }

    fun stats(): Stats = Stats(
        learnedTokens = tokenWeights.size,
        trustedSenders = senderStats.values.count { it.trustCount > 0 },
        blockedSenders = senderStats.values.count { it.spamCount > 0 },
        engagedSenders = senderStats.values.count { it.engagedCount > 0 },
    )

    companion object {
        private const val FORMAT_VERSION = 1
        private const val MAX_COUNTER = 20
        private const val MAX_TOKENS = 400
        private const val TOKEN_CAP = 12
        private const val TOKEN_SPAM_WEIGHT = 3
        private const val TOKEN_TRUST_WEIGHT = 2
        private const val TOKEN_ENGAGE_WEIGHT = 1
        private const val SPAM_SENDER_WEIGHT = 18
        private const val TRUST_SENDER_WEIGHT = 45
        private const val ENGAGED_SENDER_WEIGHT = 6

        val EMPTY = AdaptiveShieldProfile()

        private val stopWords = setOf(
            "this", "that", "with", "from", "have", "will", "your", "you", "are", "for",
            "the", "and", "not", "can", "get", "now", "today", "please", "dear", "sir",
            "madam", "customer", "message", "account", "http", "https", "www", "com",
            "been", "were", "was", "has", "had", "but", "all", "any", "our", "out",
            "about", "more", "than", "then", "they", "them", "their", "there", "here",
            "what", "when", "where", "which", "who", "how", "why", "only", "just",
            "also", "into", "over", "after", "before", "very", "much", "some", "such",
            "should", "would", "could", "make", "made", "like", "need", "want", "know",
            "time", "will", "been", "being", "does", "did", "doing", "done", "its",
        )

        private val tokenRegex = Regex("""[\p{L}\p{N}]{4,}""")

        /** Lowercased meaningful words used as lightweight on-device features. */
        fun extractTokens(body: String): List<String> =
            tokenRegex.findAll(body.lowercase())
                .map { it.value }
                .filter { it.length in 4..24 && it !in stopWords && !it.all(Char::isDigit) }
                .distinct()
                .take(40)
                .toList()

        fun senderKey(sender: String): String {
            val trimmed = sender.trim()
            if (trimmed.isEmpty()) return ""
            val digits = trimmed.filter(Char::isDigit)
            val hasLetters = trimmed.any(Char::isLetter)
            return when {
                !hasLetters && digits.length >= 10 -> digits.takeLast(10)
                !hasLetters && digits.isNotEmpty() -> digits
                else -> trimmed.uppercase()
            }
        }

        fun decode(json: String?): AdaptiveShieldProfile {
            if (json.isNullOrBlank()) return EMPTY
            return runCatching {
                val root = JSONObject(json)
                val senders = mutableMapOf<String, SenderFeedbackStats>()
                root.optJSONObject("senders")?.let { objectValue ->
                    val keys = objectValue.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val item = objectValue.optJSONObject(key) ?: continue
                        if (key.isBlank()) continue
                        senders[key] = SenderFeedbackStats(
                            trustCount = item.optInt("trust", 0).coerceIn(0, MAX_COUNTER),
                            spamCount = item.optInt("spam", 0).coerceIn(0, MAX_COUNTER),
                            engagedCount = item.optInt("engaged", 0).coerceIn(0, MAX_COUNTER),
                        )
                    }
                }
                val tokens = mutableMapOf<String, Int>()
                root.optJSONObject("tokens")?.let { objectValue ->
                    val keys = objectValue.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val weight = objectValue.optInt(key, 0).coerceIn(-TOKEN_CAP, TOKEN_CAP)
                        if (key.isNotBlank() && weight != 0) tokens[key] = weight
                    }
                }
                AdaptiveShieldProfile(senders.toMap(), tokens.toMap())
            }.getOrDefault(EMPTY)
        }

        @Suppress("unused")
        private fun JSONArray.lengthSafe(): Int = length()
    }
}
