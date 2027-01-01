package app.tela.sms.security

import android.content.Context
import java.io.File

/**
 * Rotates Tela's local encryption keys:
 * - SecureStore values are decrypted with the active vault key, re-encrypted under a
 *   fresh Android Keystore key, and saved in one atomic preference commit.
 * - App-private device-key backup files are decrypted and re-encrypted under a fresh
 *   backup key; each envelope records its key alias so an interrupted rotation never
 *   leaves a local backup unreadable.
 *
 * Backups the user exported outside app storage cannot be reached or rewritten. A
 * device-bound export without a passphrase will stop opening after rotation, which is
 * stated in the confirmation UI. Passphrase-protected backups are unaffected.
 */
object KeyRotation {

    data class Result(
        val ok: Boolean,
        val message: String,
        val rotatedStoreEntries: Int = 0,
        val rotatedBackups: Int = 0,
    )

    fun rotateAll(context: Context): Result {
        val app = context.applicationContext
        val store = SecureStore.rotateKey(app)
        if (!store.ok) {
            return Result(ok = false, message = store.message)
        }
        val backup = rotateBackupKey(app)
        return if (backup.ok) {
            Result(
                ok = true,
                message = "${store.message} ${backup.message}",
                rotatedStoreEntries = store.rotatedEntries,
                rotatedBackups = backup.rotatedBackups,
            )
        } else {
            Result(
                ok = false,
                message = "${store.message} ${backup.message}",
                rotatedStoreEntries = store.rotatedEntries,
                rotatedBackups = backup.rotatedBackups,
            )
        }
    }

    private data class BackupRotation(
        val ok: Boolean,
        val message: String,
        val rotatedBackups: Int,
    )

    private fun rotateBackupKey(context: Context): BackupRotation {
        val app = context.applicationContext
        val oldAlias = DeviceKeyCrypto.activeAlias(app)
        val files = BackupCodec.backupsDir(app)
            .listFiles { file -> file.isFile && file.name.startsWith("tela-backup-") && file.name.endsWith(".tela") }
            ?.toList()
            .orEmpty()
        val rewrites = mutableListOf<Pair<File, String>>()
        var deviceBackups = 0
        for (file in files) {
            val raw = runCatching { file.readText() }.getOrNull()
                ?: return BackupRotation(false, "Backup rotation stopped: ${file.name} could not be read.", 0)
            val envelope = runCatching { BackupCodec.parse(raw) }.getOrNull()
            if (envelope == null || envelope.scope != "device") continue
            deviceBackups++
            val sourceAlias = envelope.keyAlias?.takeIf { it.isNotBlank() } ?: DeviceKeyCrypto.LEGACY_ALIAS
            val plaintext = runCatching {
                DeviceKeyCrypto.decryptWithAlias(app, envelope.iv, envelope.ciphertext, sourceAlias)
            }.getOrNull() ?: return BackupRotation(
                false,
                "Backup rotation stopped: ${file.name} could not be decrypted, so no backup was changed.",
                0,
            )
            rewrites += file to plaintext.toString(Charsets.UTF_8)
        }
        if (deviceBackups == 0) {
            return BackupRotation(true, "Backup key unchanged: no device-bound backups on this phone.", 0)
        }
        val newAlias = DeviceKeyCrypto.nextAlias(oldAlias)
        if (!DeviceKeyCrypto.createKey(newAlias)) {
            return BackupRotation(false, "Backup rotation could not create a new backup key.", 0)
        }
        val replacements = mutableListOf<Pair<File, String>>()
        for ((file, plaintext) in rewrites) {
            val encrypted = runCatching {
                DeviceKeyCrypto.encryptWithAlias(app, plaintext.toByteArray(Charsets.UTF_8), newAlias)
            }.getOrNull() ?: return BackupRotation(
                false,
                "Backup rotation could not re-encrypt ${file.name}. Existing backups were left as they were.",
                0,
            )
            val existing = BackupCodec.parse(file.readText())
            val updated = BackupCodec.toJson(
                existing.copy(
                    iv = encrypted.ivBase64,
                    ciphertext = encrypted.ciphertextBase64,
                    keyAlias = newAlias,
                ),
            )
            replacements += file to updated
        }
        var written = 0
        for ((file, content) in replacements) {
            val temp = File(file.parentFile, "${file.name}.rotating")
            val ok = runCatching {
                temp.writeText(content)
                if (file.exists()) file.delete()
                temp.renameTo(file)
            }.getOrDefault(false)
            if (!ok) {
                return BackupRotation(
                    false,
                    "Backup rotation stopped after $written ${if (written == 1) "backup" else "backups"}; " +
                        "remaining backups still use their recorded key.",
                    written,
                )
            }
            written++
        }
        if (!DeviceKeyCrypto.setActiveAlias(app, newAlias)) {
            return BackupRotation(
                true,
                "Device-bound backups were re-encrypted and still name their key; new backups keep the previous key until retried.",
                written,
            )
        }
        if (oldAlias != newAlias) DeviceKeyCrypto.deleteKey(oldAlias)
        return BackupRotation(
            true,
            "$written device-bound ${if (written == 1) "backup" else "backups"} re-encrypted under a new backup key.",
            written,
        )
    }
}
