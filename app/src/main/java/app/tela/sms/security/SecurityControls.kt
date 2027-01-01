package app.tela.sms.security

import android.content.Context
import app.tela.sms.data.TelaCategory
import org.json.JSONArray
import org.json.JSONObject

/** How much a notification is allowed to reveal for a conversation or category. */
enum class PreviewMode(val label: String) {
    DEFAULT("Default"),
    SENDER_ONLY("Sender only"),
    HIDDEN("Hidden"),
}

/**
 * Encrypted per-thread and per-category notification preview controls. Previews
 * are resolved on the phone when a notification is posted; nothing leaves the
 * device. A thread override wins over a category override, and a secured thread
 * defaults to sender-only until the user picks something else.
 */
object PreviewMaskStore {
    private const val KEY_THREADS = "security_thread_preview_modes_v1"
    private const val KEY_CATEGORIES = "security_category_preview_modes_v1"

    fun threadModes(context: Context): Map<Long, PreviewMode> {
        val raw = SecureStore.getString(context, KEY_THREADS) ?: return emptyMap()
        return decodeModes(raw).mapNotNull { (key, mode) ->
            key.toLongOrNull()?.let { it to mode }
        }.toMap()
    }

    fun categoryModes(context: Context): Map<TelaCategory, PreviewMode> {
        val raw = SecureStore.getString(context, KEY_CATEGORIES) ?: return emptyMap()
        return decodeModes(raw).mapNotNull { (key, mode) ->
            TelaCategory.entries.firstOrNull { it.name == key }?.let { it to mode }
        }.toMap()
    }

    @Synchronized
    fun setThreadMode(context: Context, threadId: Long, mode: PreviewMode) {
        if (threadId <= 0L) return
        val current = threadModes(context).toMutableMap()
        if (mode == PreviewMode.DEFAULT) current.remove(threadId) else current[threadId] = mode
        SecureStore.putString(context, KEY_THREADS, encodeModes(current.mapKeys { it.key.toString() }))
    }

    @Synchronized
    fun setCategoryMode(context: Context, category: TelaCategory, mode: PreviewMode) {
        val current = categoryModes(context).toMutableMap()
        if (mode == PreviewMode.DEFAULT) current.remove(category) else current[category] = mode
        SecureStore.putString(context, KEY_CATEGORIES, encodeModes(current.mapKeys { it.key.name }))
    }

    internal fun encodeModes(modes: Map<String, PreviewMode>): String {
        val root = JSONObject()
        modes.toSortedMap().forEach { (key, mode) ->
            if (mode != PreviewMode.DEFAULT) root.put(key, mode.name)
        }
        return root.toString()
    }

    internal fun decodeModes(raw: String?): Map<String, PreviewMode> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { key ->
                    val mode = PreviewMode.entries.firstOrNull { it.name == root.optString(key) }
                    if (mode != null && mode != PreviewMode.DEFAULT) put(key, mode)
                }
            }
        }.getOrDefault(emptyMap())
    }
}

/** Pure preview-resolution rules shared by the notification builder and unit tests. */
object PreviewPolicy {

    data class Copy(
        val title: String,
        val body: String,
        val lockTitle: String?,
        val lockBody: String?,
        val hideEntirelyOnLockScreen: Boolean,
    )

    fun effectiveMode(
        threadMode: PreviewMode?,
        categoryMode: PreviewMode?,
        threadSecured: Boolean,
    ): PreviewMode = when {
        threadMode != null && threadMode != PreviewMode.DEFAULT -> threadMode
        categoryMode != null && categoryMode != PreviewMode.DEFAULT -> categoryMode
        threadSecured -> PreviewMode.SENDER_ONLY
        else -> PreviewMode.DEFAULT
    }

    fun resolve(
        mode: PreviewMode,
        title: String,
        body: String,
        hideContent: Boolean,
    ): Copy = when (mode) {
        PreviewMode.HIDDEN -> Copy(
            title = "Tela",
            body = "New message",
            lockTitle = null,
            lockBody = null,
            hideEntirelyOnLockScreen = true,
        )
        PreviewMode.SENDER_ONLY -> Copy(
            title = title,
            body = "New message",
            lockTitle = title,
            lockBody = "New message",
            hideEntirelyOnLockScreen = false,
        )
        PreviewMode.DEFAULT -> Copy(
            title = title,
            body = if (hideContent || body.isBlank()) "New message" else body,
            lockTitle = null,
            lockBody = null,
            hideEntirelyOnLockScreen = false,
        )
    }
}

/**
 * Local, encrypted, count-only log of failed unlock attempts. It stores only a
 * timestamp and a short method tag ("pin", "category", "sensitive", "biometric");
 * it never stores what was typed or any message content.
 */
object FailedUnlockLog {
    private const val KEY = "security_failed_unlock_log_v1"
    private const val MAX_ENTRIES = 20

    data class Entry(val timestampMs: Long, val method: String)

    data class Log(val total: Int, val entries: List<Entry>) {
        val lastEntry: Entry? get() = entries.lastOrNull()
    }

    internal fun encode(log: Log): String = JSONObject().apply {
        put("total", log.total.coerceAtLeast(0))
        val array = JSONArray()
        log.entries.takeLast(MAX_ENTRIES).forEach { entry ->
            array.put(
                JSONObject()
                    .put("timestampMs", entry.timestampMs)
                    .put("method", entry.method.take(24)),
            )
        }
        put("entries", array)
    }.toString()

    internal fun decode(raw: String?): Log {
        if (raw.isNullOrBlank()) return Log(0, emptyList())
        return runCatching {
            val root = JSONObject(raw)
            val array = root.optJSONArray("entries") ?: JSONArray()
            val entries = buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val timestamp = obj.optLong("timestampMs", 0L)
                    if (timestamp <= 0L) continue
                    val method = obj.optString("method").take(24)
                    add(Entry(timestamp, method))
                }
            }.takeLast(MAX_ENTRIES)
            val total = root.optInt("total", entries.size).coerceAtLeast(entries.size)
            Log(total, entries)
        }.getOrDefault(Log(0, emptyList()))
    }

    @Synchronized
    fun read(context: Context): Log = decode(SecureStore.getString(context, KEY))

    @Synchronized
    fun record(
        context: Context,
        method: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val current = read(context)
        val entries = (current.entries + Entry(nowMs, method.take(24))).takeLast(MAX_ENTRIES)
        SecureStore.putString(context, KEY, encode(Log(current.total + 1, entries)))
    }

    @Synchronized
    fun clear(context: Context) {
        SecureStore.remove(context, KEY)
    }
}
