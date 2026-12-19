package app.tela.sms.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted PBKDF2-HMAC-SHA256 PIN hashing for Tela's local app lock. */
object PinHasher {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun encodeSalt(salt: ByteArray): String = Base64.getEncoder().encodeToString(salt)

    fun decodeSalt(value: String): ByteArray = Base64.getDecoder().decode(value)

    fun hash(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = factory.generateSecret(spec).encoded
            Base64.getEncoder().encodeToString(bytes)
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        return runCatching {
            val salt = decodeSalt(saltBase64)
            val actual = Base64.getDecoder().decode(hash(pin, salt))
            val expected = Base64.getDecoder().decode(expectedHashBase64)
            MessageDigest.isEqual(actual, expected)
        }.getOrDefault(false)
    }

    fun isValidPin(pin: String): Boolean = pin.length in 4..6 && pin.all { it.isDigit() }
}
