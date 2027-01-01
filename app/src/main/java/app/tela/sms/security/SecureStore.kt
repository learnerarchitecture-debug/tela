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
 *
 * The active key alias is recorded beside the encrypted values, so [rotateKey] can
 * re-encrypt every stored value under a fresh Keystore key in one atomic commit.
 */
object SecureStore {

    private const val PREFS = "tela_secure_prefs"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    internal const val DEFAULT_KEY_ALIAS = "tela_vault_aes_v1"
    private const val KEY_ALIAS_PREFIX = "tela_vault_aes_"
    private const val KEY_ALIAS_MARKER = "__tela_key_alias"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12

    data class RotationResult(
        val ok: Boolean,
        val rotatedEntries: Int,
        val message: String,
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun activeAlias(context: Context): String =
        prefs(context).getString(KEY_ALIAS_MARKER, null)
            ?.takeIf { it.startsWith(KEY_ALIAS_PREFIX) }
            ?: DEFAULT_KEY_ALIAS

    @Synchronized
    private fun secretKey(context: Context, alias: String = activeAlias(context)): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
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
    private fun encrypt(context: Context, plaintext: String, alias: String = activeAlias(context)): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(context, alias))
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Unexpected AES-GCM IV length." }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
    }

    @Synchronized
    private fun decrypt(
        context: Context,
        payload: String,
        alias: String = activeAlias(context),
    ): String {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES) { "Invalid encrypted value." }
        val iv = bytes.copyOfRange(0, IV_BYTES)
        val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(context, alias), GCMParameterSpec(GCM_TAG_BITS, iv))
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
        runCatching {
            val current = prefs(context)
            val editor = current.edit()
            current.all.keys
                .filter { it != KEY_ALIAS_MARKER }
                .forEach { editor.remove(it) }
            editor.apply()
        }
    }

    /**
     * Re-encrypts every stored value under a fresh Android Keystore key and updates the
     * active alias in one atomic SharedPreferences commit. If anything cannot be read or
     * the commit fails, the old values and key are left untouched. Returns a result with
     * no secret material in its message.
     */
    @Synchronized
    fun rotateKey(context: Context): RotationResult {
        val app = context.applicationContext
        val currentPrefs = prefs(app)
        val oldAlias = activeAlias(app)
        val entries = currentPrefs.all.filterKeys { it != KEY_ALIAS_MARKER }
        val plaintext = LinkedHashMap<String, String>()
        for ((key, value) in entries) {
            if (value !is String) {
                return RotationResult(
                    ok = false,
                    rotatedEntries = 0,
                    message = "Vault rotation stopped: stored preference $key has an unexpected type. Nothing was changed.",
                )
            }
            val decoded = runCatching { decrypt(app, value, oldAlias) }.getOrNull()
                ?: return RotationResult(
                    ok = false,
                    rotatedEntries = 0,
                    message = "Vault rotation stopped: an encrypted value could not be read. Nothing was changed.",
                )
            plaintext[key] = decoded
        }
        val newAlias = nextKeyAlias(oldAlias)
        runCatching { secretKey(app, newAlias) }.getOrElse { error ->
            return RotationResult(
                ok = false,
                rotatedEntries = 0,
                message = "Vault rotation could not create a new key: ${error.message ?: "Keystore error"}.",
            )
        }
        val encrypted = LinkedHashMap<String, String>()
        for ((key, value) in plaintext) {
            val encoded = runCatching { encrypt(app, value, newAlias) }.getOrNull()
                ?: return RotationResult(
                    ok = false,
                    rotatedEntries = 0,
                    message = "Vault rotation could not re-encrypt stored data. Nothing was changed.",
                )
            encrypted[key] = encoded
        }
        val editor = currentPrefs.edit().clear().putString(KEY_ALIAS_MARKER, newAlias)
        encrypted.forEach { (key, value) -> editor.putString(key, value) }
        if (!runCatching { editor.commit() }.getOrDefault(false)) {
            runCatching { deleteKey(newAlias) }
            return RotationResult(
                ok = false,
                rotatedEntries = 0,
                message = "Vault rotation could not save the new encrypted data. The old key is still active.",
            )
        }
        if (oldAlias != newAlias) runCatching { deleteKey(oldAlias) }
        return RotationResult(
            ok = true,
            rotatedEntries = plaintext.size,
            message = "Vault key rotated: ${plaintext.size} encrypted ${if (plaintext.size == 1) "entry" else "entries"} re-encrypted.",
        )
    }

    /** Removes both preference values and all vault Keystore keys. */
    @Synchronized
    fun wipeAll(context: Context) {
        val app = context.applicationContext
        runCatching { prefs(app).edit().clear().apply() }
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.aliases().toList()
                .filter { it.startsWith(KEY_ALIAS_PREFIX) }
                .forEach { alias -> runCatching { keyStore.deleteEntry(alias) } }
        }
    }

    internal fun nextKeyAlias(currentAlias: String, now: Long = System.currentTimeMillis()): String {
        val suffix = currentAlias.removePrefix(KEY_ALIAS_PREFIX).ifBlank { "v1" }
        return "$KEY_ALIAS_PREFIX${suffix}_r$now"
    }

    private fun deleteKey(alias: String) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }
}
