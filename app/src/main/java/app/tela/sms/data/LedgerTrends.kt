package app.tela.sms.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** One month in the spending-trend view. */
data class MonthTrend(
    val monthKey: String,
    val monthLabel: String,
    val moneyIn: Double,
    val moneyOut: Double,
    val topCategory: LedgerCategory?,
    val transactionCount: Int,
)

/**
 * Month-by-month spending trends parsed from SMS. [months] is newest first;
 * [spendChangeVsLastMonthPct] compares this month's money out with last
 * month's and is null when there is no last-month figure to compare;
 * [threeMonthAverageOut] averages the last three calendar months, counting
 * months without transactions as zero.
 */
data class LedgerTrends(
    val months: List<MonthTrend>,
    val spendChangeVsLastMonthPct: Double?,
    val threeMonthAverageOut: Double?,
)

/**
 * Pure month-over-month analysis of parsed [LedgerTransaction]s. Only months
 * with activity are shown (the current month always is, so a quiet month is
 * visible). Everything is computed on this phone from SMS text; Tela never
 * links banks or uploads anything.
 */
object LedgerTrendAnalyzer {

    private const val MAX_WINDOW_MONTHS = 6

    fun analyze(
        transactions: List<LedgerTransaction>,
        now: Long = System.currentTimeMillis(),
        maxMonths: Int = MAX_WINDOW_MONTHS,
    ): LedgerTrends {
        if (transactions.isEmpty() || maxMonths <= 0) {
            return LedgerTrends(months = emptyList(), spendChangeVsLastMonthPct = null, threeMonthAverageOut = null)
        }
        val nowCal = Calendar.getInstance().apply { timeInMillis = now }
        // Index 0 is the current month; larger indexes go back in time.
        val calendars = (0 until maxMonths).map { offset ->
            (nowCal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
        }
        val entries = calendars.map { calendar ->
            val key = monthKeyOfCalendar(calendar)
            val inMonth = transactions.filter { monthKeyOf(it.timestamp) == key }
            val monthOut = inMonth.filter { it.direction == LedgerDirection.MONEY_OUT }
            MonthTrend(
                monthKey = key,
                monthLabel = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(calendar.time),
                moneyIn = inMonth.filter { it.direction == LedgerDirection.MONEY_IN }.sumOf { it.amount },
                moneyOut = monthOut.sumOf { it.amount },
                topCategory = monthOut
                    .groupBy { it.category }
                    .maxByOrNull { (_, items) -> items.sumOf { it.amount } }
                    ?.key,
                transactionCount = inMonth.size,
            )
        }
        val display = entries
            .filterIndexed { index, entry -> index == 0 || entry.transactionCount > 0 }
        val current = entries.first()
        val previous = entries.getOrNull(1)
        val changePct = if (previous != null && previous.moneyOut > 0.0) {
            (current.moneyOut - previous.moneyOut) / previous.moneyOut * 100.0
        } else {
            null
        }
        val recent = entries.take(3)
        val averageOut = recent.sumOf { it.moneyOut } / recent.size
        return LedgerTrends(
            months = display,
            spendChangeVsLastMonthPct = changePct,
            threeMonthAverageOut = averageOut,
        )
    }

    /** Same "yyyy-M" key format used by the budget store. */
    fun monthKeyOf(epochMs: Long): String = monthKeyOfCalendar(Calendar.getInstance().apply { timeInMillis = epochMs })

    private fun monthKeyOfCalendar(calendar: Calendar): String =
        "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.MONTH)}"
}