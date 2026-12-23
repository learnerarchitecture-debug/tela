package app.tela.sms.data

/** A recurring debit detected from repeated similar transactions (subscription/bill/EMI). */
data class RecurringCharge(
    val merchant: String,
    val category: LedgerCategory,
    val occurrences: Int,
    val typicalAmount: Double,
    val lastSeenEpochMs: Long,
) {
    val isMonthly: Boolean get() = occurrences >= 2
}

/**
 * Detects recurring charges (OT, recharge, EMI, subscriptions) by grouping money-out
 * transactions that share a merchant and a similar amount. Pure, on-device.
 */
object RecurringDetector {

    fun detect(transactions: List<LedgerTransaction>): List<RecurringCharge> {
        val monthOut = transactions.filter { it.direction == LedgerDirection.MONEY_OUT }
        val groups = monthOut.groupBy { transaction ->
            MerchantNormalizer.normalize(transaction.title).lowercase() to transaction.category
        }
        return groups.mapNotNull { (_, group) ->
            if (group.size < 2) return@mapNotNull null
            val amounts = group.map { it.amount }
            val typical = amounts.average()
            // Only treat as recurring when amounts are broadly similar (within 25%).
            val spread = amounts.max() - amounts.min()
            if (typical > 0 && spread / typical > 0.25) return@mapNotNull null
            RecurringCharge(
                merchant = MerchantNormalizer.normalize(group.first().title),
                category = group.first().category,
                occurrences = group.size,
                typicalAmount = typical,
                lastSeenEpochMs = group.maxOf { it.timestamp },
            )
        }.sortedByDescending { it.occurrences }
    }
}
