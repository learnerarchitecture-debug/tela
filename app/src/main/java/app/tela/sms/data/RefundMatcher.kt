package app.tela.sms.data

import java.util.Locale

/** A refund credit matched with the money-out transaction it most likely reverses. */
data class RefundMatch(
    val refund: LedgerTransaction,
    val original: LedgerTransaction,
)

/** A failed, declined or unsuccessful payment mentioned in an SMS. */
data class FailedPayment(
    val messageId: String,
    val threadId: Long?,
    val sender: String,
    val amount: Double?,
    val body: String,
    val timestamp: Long,
)

/**
 * Matches refund/reversal credits with the original debit and surfaces failed
 * payments, entirely on the phone. Matching is heuristic: same normalised merchant
 * and an amount within [amountTolerance] inside [windowMs]; wording varies by bank,
 * so unmatched cases are simply left out. Tela never contacts a bank.
 */
object RefundMatcher {

    private val refundPhrases = listOf(
        "refund", "refunded", "credited back", "cashback", "cash back",
        "reversal", "reversed", "money back", "amount credited back",
    )
    private val failurePhrases = listOf(
        "failed", "failure", "declined", "unsuccessful", "could not be completed",
        " transaction was not", "did not go through",
    )
    private val amountRegex = Regex("""(?:₹|rs\.?|inr)\s?([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)

    const val DEFAULT_WINDOW_MS = 45L * 24L * 60L * 60L * 1000L

    private fun parseAmount(text: String): Double? {
        val match = amountRegex.find(text) ?: return null
        return match.groupValues[1].replace(",", "").toDoubleOrNull()
    }

    private fun isRefundWording(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return refundPhrases.any { lower.contains(it) }
    }

    fun matchRefunds(
        transactions: List<LedgerTransaction>,
        windowMs: Long = DEFAULT_WINDOW_MS,
        amountTolerance: Double = 0.05,
        nowMs: Long = System.currentTimeMillis(),
    ): List<RefundMatch> {
        val refunds = transactions.filter { transaction ->
            transaction.direction == LedgerDirection.MONEY_IN && isRefundWording(transaction.body)
        }
        val debits = transactions.filter { it.direction == LedgerDirection.MONEY_OUT }
        if (refunds.isEmpty() || debits.isEmpty()) return emptyList()
        val matches = buildList {
            refunds.forEach { refund ->
                val candidate = debits
                    .filter { debit ->
                        debit.timestamp <= refund.timestamp &&
                            refund.timestamp - debit.timestamp <= windowMs &&
                            MerchantNormalizer.normalize(debit.title).equals(
                                MerchantNormalizer.normalize(refund.title),
                                ignoreCase = true,
                            ) &&
                            refund.amount > 0.0 && debit.amount > 0.0 &&
                            kotlin.math.abs(refund.amount - debit.amount) <=
                            kotlin.math.max(debit.amount * amountTolerance, 1.0)
                    }
                    .maxByOrNull { it.timestamp }
                if (candidate != null) add(RefundMatch(refund = refund, original = candidate))
            }
        }
        return matches.sortedByDescending { it.refund.timestamp }
    }

    /** Scans incoming message bodies for failed/declined payment wording. */
    fun detectFailedPayments(
        conversations: List<Conversation>,
        limit: Int = 20,
    ): List<FailedPayment> {
        val results = buildList {
            conversations.forEach { conversation ->
                conversation.messages.filter { !it.isOutgoing }.forEach { message ->
                    val lower = message.body.lowercase(Locale.US)
                    if (failurePhrases.any { lower.contains(it) } && parseAmount(message.body) != null) {
                        add(
                            FailedPayment(
                                messageId = message.id,
                                threadId = conversation.threadId,
                                sender = conversation.address,
                                amount = parseAmount(message.body),
                                body = message.body,
                                timestamp = message.timestamp,
                            ),
                        )
                    }
                }
            }
        }
        return results.sortedByDescending { it.timestamp }.take(limit.coerceAtLeast(1))
    }
}