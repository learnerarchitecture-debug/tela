package app.tela.sms.telephony

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-local change signal so open screens refresh immediately after SMS work. */
object TelephonyEvents {
    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val changes: SharedFlow<Unit> = _changes.asSharedFlow()

    fun notifyChanged() {
        _changes.tryEmit(Unit)
    }
}

/** A navigation request produced by a notification tap, sms: link, or share intent. */
data class TelaIntentRequest(
    val threadId: Long? = null,
    val address: String? = null,
    val body: String? = null,
    /** OTP quick-action: copy this code once Tela is unlocked and in the foreground. */
    val copyOtp: String? = null,
    /** Emergency lock Quick Settings tile or notification panic action: lock Tela immediately. */
    val emergencyLock: Boolean = false,
    /** Opened by tapping a message notification, used by "lock when a notification is opened". */
    val fromNotification: Boolean = false,
    /** Launcher shortcut "New message": open the compose dialog. */
    val newMessage: Boolean = false,
    /** Launcher shortcut "Search messages": open the inbox search bar. */
    val openSearch: Boolean = false,
)

/**
 * Bridges Activity intents to the Compose ViewModel. StateFlow keeps a request
 * until onboarding is complete or the ViewModel consumes it.
 */
object TelaIntentRouter {

    const val EXTRA_OPEN_THREAD_ID = "app.tela.sms.extra.OPEN_THREAD_ID"
    const val EXTRA_FROM_NOTIFICATION = "app.tela.sms.extra.FROM_NOTIFICATION"
    const val ACTION_COPY_OTP = "app.tela.sms.action.COPY_OTP"
    const val ACTION_EMERGENCY_LOCK = "app.tela.sms.action.EMERGENCY_LOCK"
    const val ACTION_NEW_MESSAGE = "app.tela.sms.action.NEW_MESSAGE"
    const val ACTION_OPEN_SEARCH = "app.tela.sms.action.OPEN_SEARCH"
    const val EXTRA_OTP_CODE = "app.tela.sms.extra.OTP_CODE"

    private val _requests = MutableStateFlow<TelaIntentRequest?>(null)
    val requests: StateFlow<TelaIntentRequest?> = _requests.asStateFlow()

    fun dispatch(context: Context, intent: Intent?) {
        if (intent == null) return
        val request = runCatching { parse(intent) }.getOrNull() ?: return
        _requests.value = request
    }

    fun clear(request: TelaIntentRequest) {
        _requests.compareAndSet(request, null)
    }

    private fun parse(intent: Intent): TelaIntentRequest? {
        if (intent.action == ACTION_EMERGENCY_LOCK) return TelaIntentRequest(emergencyLock = true)
        if (intent.action == ACTION_NEW_MESSAGE) return TelaIntentRequest(newMessage = true)
        if (intent.action == ACTION_OPEN_SEARCH) return TelaIntentRequest(openSearch = true)
        if (intent.action == ACTION_COPY_OTP) {
            val code = intent.getStringExtra(EXTRA_OTP_CODE)?.filter(Char::isDigit)
            if (code.isNullOrBlank()) return null
            return TelaIntentRequest(copyOtp = code)
        }
        val threadId = intent.getLongExtra(EXTRA_OPEN_THREAD_ID, -1L)
        if (threadId > 0L) {
            return TelaIntentRequest(
                threadId = threadId,
                fromNotification = intent.getBooleanExtra(EXTRA_FROM_NOTIFICATION, false),
            )
        }

        return when (intent.action) {
            Intent.ACTION_SENDTO, Intent.ACTION_VIEW -> parseSmsUri(intent)
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("text/") != true) return null
                val body = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
                val address = intent.getStringExtra("address")?.takeIf { it.isNotBlank() }
                TelaIntentRequest(address = address, body = body)
            }
            else -> null
        }
    }

    private fun parseSmsUri(intent: Intent): TelaIntentRequest? {
        val data = intent.data ?: return null
        if (data.scheme !in SMS_SCHEMES) return null
        val raw = data.schemeSpecificPart ?: return null
        val address = decode(raw.substringBefore('?')).trim().trimStart('/')
        var body = intent.getStringExtra("sms_body")?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }

        if (body == null) {
            val query = raw.substringAfter('?', "")
            if (query.isNotEmpty()) {
                query.split('&').forEach { pair ->
                    if (pair.substringBefore('=') == "body") {
                        body = decode(pair.substringAfter('=', ""))
                    }
                }
            }
        }
        if (address.isBlank() && body.isNullOrBlank()) return null
        return TelaIntentRequest(
            address = address.ifBlank { null },
            body = body?.takeIf { it.isNotBlank() },
        )
    }

    // Decode percent escapes only; a literal '+' in an SMS number must stay '+'.
    private fun decode(value: String): String = runCatching { Uri.decode(value) }.getOrDefault(value)

    private val SMS_SCHEMES = setOf("sms", "smsto", "mms", "mmsto")
}
