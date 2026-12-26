package app.tela.sms.data

import java.time.ZoneId
import java.util.Calendar
import java.util.Locale

/** A bill/EMI/rent-style recurring payment detected from transaction SMS. */
data class DetectedBill(
    val merchant: String,
    val amount: Double,
    val category: LedgerCategory,
    val timestamp: Long,
    val threadId: Long?,
    /** Day of month parsed from the SMS wording (1..31), or null when not stated. */
    val dueDayOfMonth: Int?,
    /** Best-effort next due date in epoch ms, or null when the wording had no day. */
    val nextDueEpochMs: Long?,
    val body: String,
)

/**
 * Detects bills, EMIs, rent, insurance premiums and recharges among parsed money-out
 * transactions, and parses a stated due day ("due on 5", "pay by 10th") into a
 * best-effort next-due date. Pure, on-device heuristics: wording varies by bank, a
 * missing or wrong due day is always possible, and Tela never pays anything.
 */
object BillDetector {

    private val billPhrases = listOf(
        "bill", "due date", "due on", "due by", "pay by", "payment due",
        "insurance", "premium", "recharge", "electricity", "gas bill",
        "water bill", "broadband", "wifi bill", "postpaid", "credit card",
        "minimum amount due", "landline", "telephone bill", "society charge",
        "maintenance charge", "tuition fee", "fee due",
    )

    /**
     * Short, ambiguous phrases that must match as whole words only: "rent" inside
     * "current account" or "emi" inside "semi-annual" must not raise a bill.
     */
    private val wholeWordRegex = Regex("""\b(rent|emi|dth)\b""", RegexOption.IGNORE_CASE)

    private val dueDayRegex = Regex(
        """(?i)(?:due\s*(?:date|on|by)?|pay\s*by|pay\s*the\s*bill\s*by|last\s*date)[:\s]*(\d{1,2})(?:st|nd|rd|th)?\b""",
    )

    private val daySuffixRegex = Regex("""(?i)\b(?:on\s*the\s*|by\s*the\s*)(\d{1,2})(?:st|nd|rd|th)\b""")

    fun isBillWording(text: String): Boolean {
        if (wholeWordRegex.containsMatchIn(text)) return true
        val lower = text.lowercase(Locale.US)
        return billPhrases.any { lower.contains(it) }
    }

    /** Parses a stated due day (1..31) from bank wording, or null. */
    fun parseDueDay(body: String): Int? {
        val match = dueDayRegex.find(body) ?: daySuffixRegex.find(body) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        return day.takeIf { it in 1..31 }
    }

    /**
     * Next occurrence of [dueDay] (clamped to the month's last day) at local noon:
     * this month when that day has not passed yet, otherwise next month.
     */
    fun nextDueEpochMs(dueDay: Int, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (dueDay !in 1..31) return null
        val calendar = Calendar.getInstance(java.util.TimeZone.getTimeZone(zone))
            .apply { timeInMillis = nowMs }
        val today = calendar.get(Calendar.DAY_OF_MONTH)
        val monthsAhead = if (dueDay >= today) 0 else 1
        return runCatching {
            (calendar.clone() as Calendar).apply {
                add(Calendar.MONTH, monthsAhead)
                set(Calendar.DAY_OF_MONTH, dueDay.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.getOrNull()
    }

    /**
     * Finds bill-like money-out transactions, de-duplicated by merchant and amount
     * (latest kept). Up to [limit] results, soonest known due date first.
     */
    fun detect(
        transactions: List<LedgerTransaction>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 12,
    ): List<DetectedBill> {
        val candidates = transactions
            .filter { it.direction == LedgerDirection.MONEY_OUT }
            .filter { isBillWording(it.body) || isBillWording(it.title) }
            .sortedByDescending { it.timestamp }
        val seen = mutableSetOf<String>()
        val bills = buildList {
            candidates.forEach { transaction ->
                val merchant = MerchantNormalizer.normalize(transaction.title).ifBlank { transaction.sender }
                val key = "${merchant.lowercase(Locale.US)}|${transaction.amount}"
                if (!seen.add(key)) return@forEach
                val dueDay = parseDueDay(transaction.body)
                add(
                    DetectedBill(
                        merchant = merchant.ifBlank { "Bill" },
                        amount = transaction.amount,
                        category = transaction.category,
                        timestamp = transaction.timestamp,
                        threadId = transaction.threadId,
                        dueDayOfMonth = dueDay,
                        nextDueEpochMs = dueDay?.let { nextDueEpochMs(it, nowMs) },
                        body = transaction.body,
                    ),
                )
            }
        }
        return bills
            .sortedWith(
                compareBy({ it.nextDueEpochMs ?: Long.MAX_VALUE }, { it.timestamp }, { it.merchant }),
            )
            .take(limit.coerceAtLeast(1))
    }
}