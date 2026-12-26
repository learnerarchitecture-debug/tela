package app.tela.sms.data

import java.util.Calendar
import java.util.Locale

/** One parsed money-transaction message. Tela Ledger never pays, transfers or links accounts. */
data class LedgerTransaction(
    val id: String,
    val amount: Double,
    val direction: LedgerDirection,
    val title: String,
    val category: LedgerCategory,
    val sender: String,
    val body: String,
    val timestamp: Long,
    val messageId: String,
    /** Telephony thread id of the source SMS, or null for local draft threads. */
    val threadId: Long? = null,
)

enum class LedgerDirection { MONEY_IN, MONEY_OUT }

enum class LedgerCategory(val label: String) {
    FOOD("Food & dining"),
    SHOPPING("Shopping"),
    TRANSPORT("Transport"),
    BILLS("Bills & utilities"),
    RENT("Rent"),
    ENTERTAINMENT("Entertainment"),
    HEALTH("Health"),
    EDUCATION("Education"),
    TRANSFER("Transfer"),
    CASH("Cash"),
    INCOME("Income / refund"),
    OTHER("Other"),
}

data class LedgerSummary(
    val monthLabel: String,
    val moneyIn: Double,
    val moneyOut: Double,
    val byCategory: Map<LedgerCategory, Double>,
    val transactionCount: Int,
)

/**
 * Parses bank, UPI, card, ATM and wallet SMS into a private, on-device spending view.
 *
 * The parser is deliberately conservative: it recognises common Indian transaction
 * wording and amounts, ignores OTPs, payment requests, failures and reversals, and
 * labels ambiguous cases as Other. It is a reading aid, not accounting software, and
 * nothing is synced or uploaded.
 */
object TelaLedger {

    private val amountRegex = Regex(
        """(?:₹|rs\.?|inr)\s?([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )
    private val bareAmountRegex = Regex("""([0-9][0-9,]*\.[0-9]{1,2})""")

    private val creditPhrases = listOf(
        "credited", "credit", "money received", "received", "refund", "cashback",
        "added to", "deposited", "income tax refund",
    )
    private val debitPhrases = listOf(
        "debited", "debit", "paid", "pay", "sent", "sent from", "withdrawn", "withdrawl",
        "purchase", "swiped", "atm", "spent", "charged", "bill paid", "auto-pay",
        "autopay", "mandate", "subscription",
    )
    private val ignorePhrases = listOf(
        "otp", "one time password", "verification code", "failed", "failure",
        "unsuccessful", "could not", "declined", "reversed", "reversal", "pending",
        "awaiting", "requesting", "requested", "please pay", "pay now", "insufficient",
        "not sent", "will expire",
    )

    fun parse(conversations: List<Conversation>): List<LedgerTransaction> {
        val rows = conversations.flatMap { conversation ->
            conversation.messages.map { message -> message to conversation }
        }
        return rows.mapNotNull { (message, conversation) ->
            parse(message, conversation)?.let { transaction ->
                transaction.copy(
                    id = transaction.messageId,
                    sender = transaction.sender.ifBlank { conversation.address },
                )
            }
        }.sortedByDescending { it.timestamp }
    }

    fun parse(message: Message, conversation: Conversation): LedgerTransaction? {
        if (message.body.isBlank()) return null
        val text = message.body.lowercase(Locale.US)
        if (ignorePhrases.any { text.contains(it) }) return null
        // A bare 4–8 digit code with no money wording is an OTP, not a transaction.
        if (!amountRegex.containsMatchIn(text) && !hasMoneyContext(text)) return null

        val amount = extractAmount(message.body) ?: return null
        if (amount <= 0.0 || amount > 100_000_000.0) return null

        val hasCredit = creditPhrases.any { text.contains(it) }
        val hasDebit = debitPhrases.any { text.contains(it) }
        val direction = when {
            hasCredit && !hasDebit -> LedgerDirection.MONEY_IN
            hasDebit && !hasCredit -> LedgerDirection.MONEY_OUT
            message.isOutgoing -> LedgerDirection.MONEY_OUT
            text.contains("to ac") || text.contains("to a/c") -> LedgerDirection.MONEY_OUT
            text.contains("from ac") || text.contains("from a/c") -> LedgerDirection.MONEY_IN
            hasCredit && hasDebit -> if (text.indexOf("credit") < text.indexOf("debit")) {
                LedgerDirection.MONEY_IN
            } else {
                LedgerDirection.MONEY_OUT
            }
            else -> return null
        }

        return LedgerTransaction(
            id = message.id,
            amount = amount,
            direction = direction,
            title = titleFor(message.body, conversation),
            category = categoryFor(message.body),
            sender = if (message.isOutgoing) conversation.address else senderFor(message, conversation),
            body = message.body,
            timestamp = message.timestamp,
            messageId = message.id,
            threadId = conversation.threadId,
        )
    }

    fun summarize(transactions: List<LedgerTransaction>, now: Long = System.currentTimeMillis()): LedgerSummary {
        val calendar = Calendar.getInstance().apply { timeInMillis = now }
        val monthKey = monthKey(calendar)
        val monthTransactions = transactions.filter { transaction ->
            val transactionCalendar = Calendar.getInstance().apply { timeInMillis = transaction.timestamp }
            monthKey(transactionCalendar) == monthKey
        }
        val moneyIn = monthTransactions
            .filter { it.direction == LedgerDirection.MONEY_IN }
            .sumOf { it.amount }
        val moneyOut = monthTransactions
            .filter { it.direction == LedgerDirection.MONEY_OUT }
            .sumOf { it.amount }
        val byCategory = monthTransactions
            .filter { it.direction == LedgerDirection.MONEY_OUT }
            .groupingBy { it.category }
            .fold(0.0) { total, transaction -> total + transaction.amount }
            .filterValues { it > 0.0 }
            .entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }
        return LedgerSummary(
            monthLabel = SimpleDateFormatHolder.monthLabel(calendar),
            moneyIn = moneyIn,
            moneyOut = moneyOut,
            byCategory = byCategory,
            transactionCount = monthTransactions.size,
        )
    }

    private fun hasMoneyContext(text: String): Boolean =
        debitPhrases.any { text.contains(it) } || creditPhrases.any { text.contains(it) } ||
            text.contains("txn") || text.contains("transaction") || text.contains("a/c")

    private fun extractAmount(body: String): Double? {
        val match = amountRegex.find(body)
            ?: bareAmountRegex.find(body)?.takeIf { hasMoneyContext(body.lowercase(Locale.US)) }
            ?: return null
        return runCatching {
            match.groupValues[1].replace(",", "").toDouble()
        }.getOrNull()
    }

    private fun senderFor(message: Message, conversation: Conversation): String =
        message.participants.firstOrNull { it.isNotBlank() && it != conversation.address }
            ?: conversation.address

    private fun titleFor(body: String, conversation: Conversation): String {
        val clean = body.replace(Regex("""\s+"""), " ").trim()
        val merchantPatterns = listOf(
            """to ([A-Za-z0-9 .&'-]{2,32})(?:\s+on|\s+from|\s+ref|\s+txn|\s+bal|\s*a/c|\s*\.|$)""",
            """at ([A-Za-z0-9 .&'-]{2,32})(?:\s+on|\s+from|\s+ref|\s+txn|\s*\.|$)""",
            """paid to ([A-Za-z0-9 .&'-]{2,32})(?:\s+on|\s+from|\s+ref|\s+txn|\s*\.|$)""",
            """received from ([A-Za-z0-9 .&'-]{2,32})(?:\s+on|\s+from|\s+ref|\s+txn|\s*\.|$)""",
        )
        for (pattern in merchantPatterns) {
            val match = Regex(pattern, RegexOption.IGNORE_CASE).find(body)
            if (match != null) {
                val value = match.groupValues[1].trim(' ', '.', ',', '-')
                if (value.length >= 2) return value
            }
        }
        return conversation.name.ifBlank { conversation.address }
    }

    private fun categoryFor(body: String): LedgerCategory {
        val text = body.lowercase(Locale.US)
        fun has(vararg words: String) = words.any { text.contains(it) }
        return when {
            has("restaurant", "food", "swiggy", "zomato", "cafe", "pizza", "dominos", "burger") -> LedgerCategory.FOOD
            has("amazon", "flipkart", "myntra", "meesho", "shop", "store", "mart", "reliance digital") -> LedgerCategory.SHOPPING
            has("uber", "ola", "irctc", "rail", "flight", "indigo", "makemytrip", "metro", "fuel", "petrol", "diesel") -> LedgerCategory.TRANSPORT
            has("rent", "landlord", "society maintenance") -> LedgerCategory.RENT
            has("electricity", "gas bill", "water bill", "broadband", "wifi", "recharge", "dth", "mobile bill", "airtel", "jio", "vi ") -> LedgerCategory.BILLS
            has("netflix", "prime video", "hotstar", "spotify", "youtube", "cinema", "bookmyshow") -> LedgerCategory.ENTERTAINMENT
            has("hospital", "pharmacy", "medical", "doctor", "apollo", "medicine", "health") -> LedgerCategory.HEALTH
            has("school", "college", "tuition", "course", "udemy", "university") -> LedgerCategory.EDUCATION
            has("atm", "cash withdrawal", "withdrawn from", "cashback") -> LedgerCategory.CASH
            has("refund", "cashback", "interest credited", "salary") -> LedgerCategory.INCOME
            has("transfer", "sent", "paid to", "upi", "imps", "neft", "rtgs") -> LedgerCategory.TRANSFER
            else -> LedgerCategory.OTHER
        }
    }

    private fun monthKey(calendar: Calendar): String =
        "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.MONTH)}"

    private object SimpleDateFormatHolder {
        private val formatter = java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        fun monthLabel(calendar: Calendar): String = formatter.format(calendar.time)
    }
}