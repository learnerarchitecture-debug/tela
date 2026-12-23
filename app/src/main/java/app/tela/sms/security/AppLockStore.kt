package app.tela.sms.security

import android.content.Context

/** Stores the app-lock PIN as a salted PBKDF2 hash inside [SecureStore]. */
object AppLockStore {

    private const val KEY_HASH = "app_lock_pin_hash"
    private const val KEY_SALT = "app_lock_pin_salt"

    fun isEnabled(context: Context): Boolean =
        !SecureStore.getString(context, KEY_HASH).isNullOrBlank() &&
            !SecureStore.getString(context, KEY_SALT).isNullOrBlank()

    fun setPin(context: Context, pin: String): Boolean = runCatching {
        if (!PinHasher.isValidPin(pin)) return@runCatching false
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash(pin, salt)
        SecureStore.putString(context, KEY_SALT, PinHasher.encodeSalt(salt))
        SecureStore.putString(context, KEY_HASH, hash)
        true
    }.getOrDefault(false)

    fun verifyPin(context: Context, pin: String): Boolean {
        val salt = SecureStore.getString(context, KEY_SALT) ?: return false
        val hash = SecureStore.getString(context, KEY_HASH) ?: return false
        return PinHasher.verify(pin, salt, hash)
    }

    fun clearPin(context: Context) {
        SecureStore.remove(context, KEY_HASH)
        SecureStore.remove(context, KEY_SALT)
    }
}
