package app.tela.sms.data

/** Filter state for the Ledger transaction list. Pure and on-device. */
data class LedgerFilterQuery(
    val text: String = "",
    val categories: Set<LedgerCategory> = emptySet(),
    val direction: LedgerDirection? = null,
) {
    val isActive: Boolean
        get() = text.isNotBlank() || categories.isNotEmpty() || direction != null
}

/** Applies [LedgerFilterQuery] to parsed transactions. Text matches title or sender. */
object LedgerFilters {

    fun apply(
        transactions: List<LedgerTransaction>,
        query: LedgerFilterQuery,
    ): List<LedgerTransaction> {
        if (!query.isActive) return transactions
        val text = query.text.trim()
        return transactions.filter { transaction ->
            (text.isEmpty() ||
                transaction.title.contains(text, ignoreCase = true) ||
                transaction.sender.contains(text, ignoreCase = true)) &&
                (query.categories.isEmpty() || transaction.category in query.categories) &&
                (query.direction == null || transaction.direction == query.direction)
        }
    }
}