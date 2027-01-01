package app.tela.sms.security

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Encrypted Tela backup envelope.
 *
 * Clean Slate backups are sealed on-device before touching disk. The default
 * "device" scope uses Android Keystore AES-256-GCM via [DeviceKeyCrypto]; the
 * optional "passphrase" scope uses PBKDF2-HMAC-SHA256 + AES-256-GCM via
 * [BackupCrypto] so a backup can be restored on another phone if exported.
 */
object BackupCodec {

    const val FORMAT = "tela-backup-encrypted-v1"
    private const val SCOPE_DEVICE = "device"
    private const val SCOPE_PASSPHRASE = "passphrase"
    private const val ALGORITHM = "AES-256-GCM"

    data class Envelope(
        val scope: String,
        val iv: String,
        val ciphertext: String,
        val salt: String? = null,
        val createdAt: Long = System.currentTimeMillis(),
        val keyAlias: String? = null,
    )

    fun sealWithDeviceKey(context: Context, plaintext: String): String {
        val encrypted = DeviceKeyCrypto.encrypt(context, plaintext.toByteArray(Charsets.UTF_8))
        val envelope = Envelope(
            scope = SCOPE_DEVICE,
            iv = encrypted.ivBase64,
            ciphertext = encrypted.ciphertextBase64,
            keyAlias = encrypted.keyAlias,
        )
        return toJson(envelope)
    }

    fun openWithDeviceKey(context: Context, envelopeJson: String): String {
        val envelope = parse(envelopeJson)
        require(envelope.scope == SCOPE_DEVICE) { "This backup needs its passphrase, not the device key." }
        val alias = envelope.keyAlias?.takeIf { it.isNotBlank() } ?: DeviceKeyCrypto.LEGACY_ALIAS
        val plain = DeviceKeyCrypto.decryptWithAlias(context, envelope.iv, envelope.ciphertext, alias)
        return String(plain, Charsets.UTF_8)
    }

    fun sealWithPassphrase(plaintext: String, passphrase: CharArray): String {
        val payload = BackupCrypto.encryptWithPassphrase(plaintext.toByteArray(Charsets.UTF_8), passphrase)
        val envelope = Envelope(
            scope = SCOPE_PASSPHRASE,
            iv = payload.ivBase64,
            ciphertext = payload.ciphertextBase64,
            salt = payload.saltBase64,
        )
        return toJson(envelope)
    }

    fun openWithPassphrase(envelopeJson: String, passphrase: CharArray): String {
        val envelope = parse(envelopeJson)
        require(envelope.scope == SCOPE_PASSPHRASE) { "This backup is encrypted with this device's key." }
        val salt = envelope.salt ?: throw IllegalArgumentException("Backup salt is missing.")
        val plain = BackupCrypto.decryptWithPassphrase(
            BackupCrypto.EncryptedPayload(
                saltBase64 = salt,
                ivBase64 = envelope.iv,
                ciphertextBase64 = envelope.ciphertext,
            ),
            passphrase,
        )
        return String(plain, Charsets.UTF_8)
    }

    fun toJson(envelope: Envelope): String = JSONObject().apply {
        put("app", "Tela")
        put("format", FORMAT)
        put("alg", ALGORITHM)
        put("scope", envelope.scope)
        put("iv", envelope.iv)
        put("ciphertext", envelope.ciphertext)
        if (envelope.salt != null) put("salt", envelope.salt)
        if (envelope.keyAlias != null) put("keyAlias", envelope.keyAlias)
        put("createdAtEpochMs", envelope.createdAt)
    }.toString()

    fun parse(envelopeJson: String): Envelope {
        val root = runCatching { JSONObject(envelopeJson) }
            .getOrElse { throw IllegalArgumentException("This file is not an encrypted Tela backup.") }
        if (root.optString("app") != "Tela") {
            throw IllegalArgumentException("This file is not a Tela backup.")
        }
        val format = root.optString("format")
        if (format == "tela-backup-v2" || root.optString("format") == "plain-json") {
            throw IllegalArgumentException("This backup is not encrypted and cannot be imported.")
        }
        if (format != FORMAT) {
            throw IllegalArgumentException("Unsupported backup format.")
        }
        if (root.optString("alg") != ALGORITHM) {
            throw IllegalArgumentException("Unsupported backup cipher.")
        }
        val scope = root.optString("scope")
        if (scope != SCOPE_DEVICE && scope != SCOPE_PASSPHRASE) {
            throw IllegalArgumentException("Unknown backup encryption scope.")
        }
        val iv = root.optString("iv")
        val ciphertext = root.optString("ciphertext")
        if (iv.isBlank() || ciphertext.isBlank()) {
            throw IllegalArgumentException("The backup is incomplete or corrupted.")
        }
        return Envelope(
            scope = scope,
            iv = iv,
            ciphertext = ciphertext,
            salt = root.optString("salt").takeIf { it.isNotBlank() && !root.isNull("salt") },
            createdAt = root.optLong("createdAtEpochMs", 0L),
            keyAlias = root.optString("keyAlias")
                .takeIf { it.isNotBlank() && !root.isNull("keyAlias") },
        )
    }

    /** True when the envelope is passphrase-protected and needs a passphrase to open. */
    fun needsPassphrase(envelopeJson: String): Boolean =
        runCatching { parse(envelopeJson).scope == SCOPE_PASSPHRASE }.getOrDefault(false)

    fun backupsDir(context: Context): File = File(context.applicationContext.filesDir, "backups")

    /** Newest encrypted backup file, or null when none exists. */
    fun latestBackupFile(context: Context): File? =
        backupsDir(context).listFiles { file ->
            file.isFile && file.name.startsWith("tela-backup-") && file.name.endsWith(".tela")
        }?.maxByOrNull { it.lastModified() }

    /**
     * Removes plaintext backups created by 0.1/0.2 alpha builds so no unencrypted
     * message snapshot lingers after upgrading to encrypted backups.
     */
    fun deleteLegacyPlaintextBackups(context: Context) {
        backupsDir(context).listFiles { file ->
            file.isFile && file.name.startsWith("tela-backup-") && file.name.endsWith(".json")
        }?.forEach { runCatching { it.delete() } }
    }
}
