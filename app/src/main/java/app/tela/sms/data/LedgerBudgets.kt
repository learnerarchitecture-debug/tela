package app.tela.sms.data

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONObject

/** A monthly spending budget for one Ledger category. */
data class LedgerBudget(
    val category: LedgerCategory,
    val monthlyLimit: Double,
) {
    val isPositive: Boolean get() = monthlyLimit > 0.0
}

/** Progress of one budget against actual spend. */
data class BudgetProgress(
    val budget: LedgerBudget,
    val spent: Double,
) {
    val fraction: Double get() = if (budget.monthlyLimit > 0) (spent / budget.monthlyLimit) else 0.0
    val isOver: Boolean get() = spent > budget.monthlyLimit
    val isNear: Boolean get() = !isOver && fraction >= 0.8
    val remaining: Double get() = (budget.monthlyLimit - spent).coerceAtLeast(0.0)
}

/** Pure JSON encoding for budgets. */
object LedgerBudgetJson {
    fun encode(budgets: List<LedgerBudget>): String {
        val array = org.json.JSONArray()
        budgets.forEach { budget ->
            array.put(JSONObject().put("category", budget.category.name).put("limit", budget.monthlyLimit))
        }
        return array.toString()
    }

    fun decode(raw: String?): List<LedgerBudget> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("category")
                    val category = LedgerCategory.entries.firstOrNull { it.name == name } ?: continue
                    val limit = obj.optDouble("limit", 0.0)
                    if (limit > 0) add(LedgerBudget(category, limit))
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Monthly category budgets, encrypted at rest. Progress is computed from parsed SMS
 * transactions; Tela never connects to a bank or initiates a payment.
 */
object LedgerBudgetStore {
    private const val KEY = "ledger_budgets_v1"

    fun all(context: Context): List<LedgerBudget> =
        LedgerBudgetJson.decode(SecureStore.getString(context, KEY))

    @Synchronized
    fun set(context: Context, category: LedgerCategory, monthlyLimit: Double) {
        val current = all(context).toMutableList()
        current.removeAll { it.category == category }
        if (monthlyLimit > 0) current.add(LedgerBudget(category, monthlyLimit))
        SecureStore.putString(context, KEY, LedgerBudgetJson.encode(current))
    }

    @Synchronized
    fun remove(context: Context, category: LedgerCategory) {
        val current = all(context).filterNot { it.category == category }
        SecureStore.putString(context, KEY, LedgerBudgetJson.encode(current))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }

    /** Computes progress for each budget from this month's money-out transactions. */
    fun progress(budgets: List<LedgerBudget>, transactions: List<LedgerTransaction>): List<BudgetProgress> {
        val now = System.currentTimeMillis()
        val monthKey = monthKeyOf(now)
        val monthOut = transactions.filter { transaction ->
            transaction.direction == LedgerDirection.MONEY_OUT &&
                monthKeyOf(transaction.timestamp) == monthKey
        }
        return budgets.map { budget ->
            val spent = monthOut
                .filter { it.category == budget.category }
                .sumOf { it.amount }
            BudgetProgress(budget = budget, spent = spent)
        }.sortedByDescending { it.fraction }
    }

    private fun monthKeyOf(epochMs: Long): String {
        val calendar = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
        return "${calendar.get(java.util.Calendar.YEAR)}-${calendar.get(java.util.Calendar.MONTH)}"
    }
}
