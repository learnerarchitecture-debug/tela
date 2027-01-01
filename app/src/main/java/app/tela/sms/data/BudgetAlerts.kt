package app.tela.sms.data

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONObject
import java.util.Calendar

/** Which side of a budget threshold a category has crossed. */
enum class BudgetAlertState { NEAR, OVER }

/** A due budget alert: one category, one state, with the figures behind it. */
data class BudgetAlert(
    val category: LedgerCategory,
    val state: BudgetAlertState,
    val spent: Double,
    val limit: Double,
)

/**
 * Pure policy for budget alerts: NEAR at 80% of the monthly limit, OVER beyond
 * it, and at most one alert per category per state per calendar month. A
 * category that crosses from NEAR to OVER in the same month alerts once for
 * each state; next month both can alert again.
 */
object BudgetAlertPolicy {

    const val NEAR_FRACTION = 0.8

    fun stateFor(progress: BudgetProgress): BudgetAlertState? = when {
        progress.isOver -> BudgetAlertState.OVER
        progress.fraction >= NEAR_FRACTION -> BudgetAlertState.NEAR
        else -> null
    }

    /** The "once per month per state" marker for a category. */
    fun tokenFor(
        category: LedgerCategory,
        state: BudgetAlertState,
        now: Long = System.currentTimeMillis(),
    ): String = "${monthKeyOf(now)}:${state.name}"

    fun dueAlerts(
        progress: List<BudgetProgress>,
        lastAlerts: Map<String, String>,
        now: Long = System.currentTimeMillis(),
    ): List<BudgetAlert> = progress.mapNotNull { item ->
        val state = stateFor(item) ?: return@mapNotNull null
        val token = tokenFor(item.budget.category, state, now)
        if (lastAlerts[item.budget.category.name] == token) return@mapNotNull null
        BudgetAlert(
            category = item.budget.category,
            state = state,
            spent = item.spent,
            limit = item.budget.monthlyLimit,
        )
    }

    fun monthKeyOf(epochMs: Long): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = epochMs }
        return "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.MONTH)}"
    }
}

/** Pure JSON for the last-alerted state per category. */
object BudgetAlertJson {

    fun encode(alerts: Map<String, String>): String {
        val root = JSONObject()
        alerts.forEach { (category, token) -> root.put(category, token) }
        return root.toString()
    }

    fun decode(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = root.optString(key)
                    if (key.isNotBlank() && value.isNotBlank()) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }
}

/**
 * Remembers which budget alerts already went out, encrypted at rest, so a
 * category never spams the same threshold twice in one month.
 */
object BudgetAlertStore {
    private const val KEY = "ledger_budget_alerts_v1"

    fun all(context: Context): Map<String, String> =
        BudgetAlertJson.decode(SecureStore.getString(context, KEY))

    @Synchronized
    fun record(context: Context, alerts: List<BudgetAlert>) {
        if (alerts.isEmpty()) return
        val current = all(context).toMutableMap()
        val now = System.currentTimeMillis()
        alerts.forEach { alert ->
            current[alert.category.name] = BudgetAlertPolicy.tokenFor(alert.category, alert.state, now)
        }
        SecureStore.putString(context, KEY, BudgetAlertJson.encode(current))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}