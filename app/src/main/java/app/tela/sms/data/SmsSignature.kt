package app.tela.sms.data

import android.content.Context
import app.tela.sms.security.SecureStore

/**
 * Appends a user-chosen signature to outgoing SMS (for example a name and number).
 * The signature is stored encrypted and only applied to messages Tela sends.
 */
object SmsSignature {
    private const val KEY_SIGNATURE = "sms_signature_v1"
    private const val KEY_ENABLED = "sms_signature_enabled_v1"

    fun isEnabled(context: Context): Boolean = SecureStore.getBoolean(context, KEY_ENABLED, false)
    fun setEnabled(context: Context, enabled: Boolean) = SecureStore.putBoolean(context, KEY_ENABLED, enabled)

    fun get(context: Context): String = SecureStore.getString(context, KEY_SIGNATURE, "").orEmpty()

    fun set(context: Context, signature: String) {
        SecureStore.putString(context, KEY_SIGNATURE, signature.trim().take(120))
    }

    /**
     * Returns the body to actually send: the signature appended on a new line when
     * enabled and non-blank, otherwise the original body. Never double-appends.
     */
    fun apply(context: Context, body: String): String {
        if (!isEnabled(context)) return body
        val signature = get(context)
        if (signature.isBlank() || body.isBlank()) return body
        if (body.contains(signature)) return body
        return body.trimEnd() + "\n\n" + signature
    }

    /** Predicted total length after applying the signature, for the parts counter. */
    fun projectedLength(context: Context, body: String): Int = apply(context, body).length
}
