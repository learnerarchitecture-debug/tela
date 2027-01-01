package app.tela.sms.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Device-bound AES-256-GCM encryption for Clean Slate backup files when the user does
 * not supply a passphrase. The key never leaves Android Keystore.
 *
 * Each envelope records the alias of the key that sealed it (see [BackupCodec]), so
 * rotating the backup key can re-encrypt app-private backups without breaking old
 * files if a rotation is interrupted.
 */
object DeviceKeyCrypto {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    internal const val LEGACY_ALIAS = "tela_backup_device_key_v1"
    private const val ALIAS_PREFIX = "tela_backup_device_key_"
    private const val META_PREFS = "tela_secure_meta"
    private const val KEY_ACTIVE_ALIAS = "backup_key_active_alias"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12

    data class EncryptedBytes(
        val ivBase64: String,
        val ciphertextBase64: String,
        val keyAlias: String = LEGACY_ALIAS,
    )

    private fun metaPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)

    fun activeAlias(context: Context): String =
        metaPrefs(context).getString(KEY_ACTIVE_ALIAS, null)
            ?.takeIf { it.startsWith(ALIAS_PREFIX) }
            ?: LEGACY_ALIAS

    @Synchronized
    private fun getOrCreateKey(alias: String, create: Boolean): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        if (!create) return null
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

    fun encrypt(context: Context, plaintext: ByteArray): EncryptedBytes =
        encryptWithAlias(context, plaintext, activeAlias(context))

    internal fun encryptWithAlias(context: Context, plaintext: ByteArray, alias: String): EncryptedBytes {
        val key = getOrCreateKey(alias, create = true) ?: error("Could not create the backup key.")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Unexpected AES-GCM IV length." }
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBytes(
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            keyAlias = alias,
        )
    }

    fun decrypt(context: Context, ivBase64: String, ciphertextBase64: String): ByteArray =
        decryptWithAlias(context, ivBase64, ciphertextBase64, activeAlias(context))

    internal fun decryptWithAlias(
        context: Context,
        ivBase64: String,
        ciphertextBase64: String,
        alias: String,
    ): ByteArray {
        val key = getOrCreateKey(alias, create = false)
            ?: throw IllegalStateException("This device no longer holds the key for that backup.")
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        if (iv.size != IV_BYTES) throw IllegalArgumentException("Invalid backup IV.")
        val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    internal fun nextAlias(currentAlias: String, now: Long = System.currentTimeMillis()): String =
        "$ALIAS_PREFIX${currentAlias.removePrefix(ALIAS_PREFIX).ifBlank { "v1" }}_r$now"

    internal fun createKey(alias: String): Boolean =
        runCatching { getOrCreateKey(alias, create = true) != null }.getOrDefault(false)

    internal fun deleteKey(alias: String) {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        }
    }

    internal fun setActiveAlias(context: Context, alias: String): Boolean =
        runCatching {
            metaPrefs(context).edit().putString(KEY_ACTIVE_ALIAS, alias).commit()
        }.getOrDefault(false)
}
