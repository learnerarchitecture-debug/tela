package app.tela.sms.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-based AES-256-GCM encryption for Clean Slate backups.
 * PBKDF2-HMAC-SHA256 (120,000 iterations) derives the key from the passphrase
 * and a random 16-byte salt. The GCM tag detects tampering.
 */
object BackupCrypto {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    data class EncryptedPayload(
        val saltBase64: String,
        val ivBase64: String,
        val ciphertextBase64: String,
    )

    fun encryptWithPassphrase(plaintext: ByteArray, passphrase: CharArray): EncryptedPayload {
        require(passphrase.isNotEmpty()) { "Backup passphrase is empty." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Unexpected AES-GCM IV length." }
        val ciphertext = cipher.doFinal(plaintext)
        val encoder = Base64.getEncoder()
        return EncryptedPayload(
            saltBase64 = encoder.encodeToString(salt),
            ivBase64 = encoder.encodeToString(iv),
            ciphertextBase64 = encoder.encodeToString(ciphertext),
        )
    }

    fun decryptWithPassphrase(payload: EncryptedPayload, passphrase: CharArray): ByteArray {
        if (passphrase.isEmpty()) throw IllegalArgumentException("Enter the backup passphrase.")
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(payload.saltBase64) }
            .getOrElse { throw IllegalArgumentException("Backup salt is corrupted.") }
        val iv = runCatching { decoder.decode(payload.ivBase64) }
            .getOrElse { throw IllegalArgumentException("Backup IV is corrupted.") }
        val ciphertext = runCatching { decoder.decode(payload.ciphertextBase64) }
            .getOrElse { throw IllegalArgumentException("Backup data is corrupted.") }
        if (iv.size != IV_BYTES) throw IllegalArgumentException("Backup IV is corrupted.")
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
