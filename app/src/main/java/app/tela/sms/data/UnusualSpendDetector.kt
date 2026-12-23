package app.tela.sms.data

/** A transaction that stands out from the user's recent spending. */
data class UnusualSpend(
    val transaction: LedgerTransaction,
    val recentAverage: Double,
    val multipleOfAverage: Double,
) {
    val message: String
        get() = "${"₹%,.0f".format(transaction.amount)} is about " +
            "%.1f×".format(multipleOfAverage) + " your recent average for ${transaction.category.label}"
}

/**
 * Flags money-out transactions that are far larger than the user's recent average.
 * Local statistics only — nothing is uploaded and no alert leaves the phone.
 */
object UnusualSpendDetector {

    /**
     * @param transactions all parsed transactions (newest first)
     * @param recentWindow how many recent transactions form the baseline
     * @param multiplier flag when a transaction exceeds baseline average × multiplier
     */
    fun detect(
        transactions: List<LedgerTransaction>,
        recentWindow: Int = 20,
        multiplier: Double = 3.0,
    ): List<UnusualSpend> {
        val monthOut = transactions.filter { it.direction == LedgerDirection.MONEY_OUT }
        if (monthOut.size < 4) return emptyList()
        val baseline = monthOut.take(recentWindow).map { it.amount }
        val average = baseline.average()
        if (average <= 0) return emptyList()
        return monthOut
            .filter { it.amount > average * multiplier }
            .map { transaction ->
                UnusualSpend(
                    transaction = transaction,
                    recentAverage = average,
                    multipleOfAverage = transaction.amount / average,
                )
            }
            .sortedByDescending { it.multipleOfAverage }
    }
}
