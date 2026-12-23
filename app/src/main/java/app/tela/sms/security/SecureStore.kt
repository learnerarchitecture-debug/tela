package app.tela.sms.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypted app-private key/value storage backed by an Android Keystore AES-256-GCM key.
 *
 * Sensitive local data (blocked/trusted senders, drafts, Shield learning, thread
 * preferences and rules) is encrypted before it touches SharedPreferences. Message
 * history itself stays in Android's Telephony provider, which is owned by the system.
 */
object SecureStore {

    private const val PREFS = "tela_secure_prefs"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "tela_vault_aes_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    @Synchronized
    private fun encrypt(context: Context, plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Unexpected AES-GCM IV length." }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
    }

    @Synchronized
    private fun decrypt(context: Context, payload: String): String {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES) { "Invalid encrypted value." }
        val iv = bytes.copyOfRange(0, IV_BYTES)
        val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    fun putString(context: Context, key: String, value: String) {
        val encrypted = runCatching { encrypt(context, value) }.getOrNull() ?: return
        runCatching { prefs(context).edit().putString(key, encrypted).apply() }
    }

    fun getString(context: Context, key: String, default: String? = null): String? {
        val raw = runCatching { prefs(context).getString(key, null) }.getOrNull() ?: return default
        return runCatching { decrypt(context, raw) }.getOrNull() ?: default
    }

    fun putBoolean(context: Context, key: String, value: Boolean) {
        putString(context, key, if (value) "1" else "0")
    }

    fun getBoolean(context: Context, key: String, default: Boolean = false): Boolean {
        val raw = getString(context, key) ?: return default
        return when (raw) {
            "1", "true" -> true
            "0", "false" -> false
            else -> default
        }
    }

    fun putLong(context: Context, key: String, value: Long) {
        putString(context, key, value.toString())
    }

    fun getLong(context: Context, key: String, default: Long): Long =
        getString(context, key)?.toLongOrNull() ?: default

    fun putStringSet(context: Context, key: String, values: Set<String>) {
        val array = JSONArray()
        values.sorted().forEach { array.put(it) }
        putString(context, key, array.toString())
    }

    fun getStringSet(context: Context, key: String): Set<String> {
        val raw = getString(context, key) ?: return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (index in 0 until array.length()) {
                    array.optString(index).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun remove(context: Context, key: String) {
        runCatching { prefs(context).edit().remove(key).apply() }
    }

    /** Clears encrypted preference values but leaves the Keystore key in place. */
    fun clear(context: Context) {
        runCatching { prefs(context).edit().clear().apply() }
    }

    /** Removes both preference values and the Keystore key. */
    @Synchronized
    fun wipeAll(context: Context) {
        runCatching { prefs(context).edit().clear().apply() }
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
    }
}
