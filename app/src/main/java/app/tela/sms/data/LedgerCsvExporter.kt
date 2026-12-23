package app.tela.sms.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds CSV text for the user's own Ledger so they can export it through Android's
 * file picker. The export is always user-initiated; Tela never uploads or auto-saves.
 */
object LedgerCsvExporter {

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun toCsv(transactions: List<LedgerTransaction>): String {
        val header = "Date,Direction,Amount,Merchant,Category,Sender"
        val rows = transactions.map { transaction ->
            listOf(
                dateFormatter.format(Date(transaction.timestamp)),
                if (transaction.direction == LedgerDirection.MONEY_IN) "In" else "Out",
                "%.2f".format(transaction.amount),
                escape(transaction.title),
                transaction.category.label,
                escape(transaction.sender),
            ).joinToString(",")
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    private fun escape(value: String): String {
        val clean = value.replace("\"", "'").replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains(" ")) "\"$clean\"" else clean
    }
}
