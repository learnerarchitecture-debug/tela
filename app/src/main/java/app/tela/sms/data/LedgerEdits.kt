package app.tela.sms.data

import android.content.Context
import app.tela.sms.security.SecureStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * A user correction for one parsed transaction, keyed by message id: either
 * "not a transaction" (excluded) or a category override. Corrections change
 * only how the message appears in Tela Ledger; the original SMS is untouched.
 */
data class LedgerEdit(
    val messageId: String,
    val excluded: Boolean = false,
    val categoryOverride: LedgerCategory? = null,
)

/** One correction for the UI: the stored edit plus the parsed title, if the message still exists. */
data class LedgerCorrection(
    val messageId: String,
    val title: String?,
    val excluded: Boolean,
    val categoryOverride: LedgerCategory?,
)

/** Pure JSON encoding for ledger corrections. */
object LedgerEditJson {

    fun encode(edits: List<LedgerEdit>): String {
        val array = JSONArray()
        edits.forEach { edit ->
            array.put(
                JSONObject()
                    .put("messageId", edit.messageId)
                    .put("excluded", edit.excluded)
                    .put("category", edit.categoryOverride?.name ?: JSONObject.NULL),
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<LedgerEdit> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val messageId = obj.optString("messageId").trim()
                    if (messageId.isEmpty()) continue
                    val categoryName = if (obj.isNull("category")) {
                        null
                    } else {
                        obj.optString("category").trim().takeIf { it.isNotEmpty() }
                    }
                    val category = categoryName?.let { name ->
                        LedgerCategory.entries.firstOrNull { it.name == name }
                    }
                    add(
                        LedgerEdit(
                            messageId = messageId,
                            excluded = obj.optBoolean("excluded", false),
                            categoryOverride = category,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/** Encrypted store for ledger corrections. */
object LedgerEditStore {
    private const val KEY = "ledger_edits_v1"

    fun all(context: Context): List<LedgerEdit> =
        LedgerEditJson.decode(SecureStore.getString(context, KEY))

    @Synchronized
    fun setExcluded(context: Context, messageId: String, excluded: Boolean) {
        if (messageId.isBlank()) return
        update(context, messageId) { it.copy(excluded = excluded) }
    }

    @Synchronized
    fun setCategory(context: Context, messageId: String, category: LedgerCategory) {
        if (messageId.isBlank()) return
        update(context, messageId) { it.copy(categoryOverride = category) }
    }

    @Synchronized
    fun reset(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val updated = all(context).filterNot { it.messageId == messageId }
        SecureStore.putString(context, KEY, LedgerEditJson.encode(updated))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }

    private fun update(context: Context, messageId: String, transform: (LedgerEdit) -> LedgerEdit) {
        val current = all(context).toMutableList()
        val index = current.indexOfFirst { it.messageId == messageId }
        if (index >= 0) {
            current[index] = transform(current[index])
        } else {
            current.add(transform(LedgerEdit(messageId = messageId)))
        }
        SecureStore.putString(context, KEY, LedgerEditJson.encode(current))
    }
}

/**
 * Applies corrections to parsed transactions: excluded messages drop out of
 * the ledger entirely and category overrides replace the parsed category.
 * Pure so it is unit tested without a device.
 */
fun applyLedgerEdits(
    transactions: List<LedgerTransaction>,
    edits: List<LedgerEdit>,
): List<LedgerTransaction> {
    if (edits.isEmpty()) return transactions
    val byMessage = edits.associateBy { it.messageId }
    return transactions.mapNotNull { transaction ->
        val edit = byMessage[transaction.messageId] ?: return@mapNotNull transaction
        if (edit.excluded) return@mapNotNull null
        val override = edit.categoryOverride
        if (override != null && override != transaction.category) {
            transaction.copy(category = override)
        } else {
            transaction
        }
    }
}