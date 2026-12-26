package app.tela.sms.security

import android.content.Context
import app.tela.sms.data.Conversation
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds and writes sealed `.tela` backup envelopes from conversations. Shared by
 * the user-initiated Clean Slate export and the optional scheduled backup, so both
 * produce byte-identical envelopes (device key or passphrase scope).
 */
object BackupSnapshot {

    fun buildEnvelope(context: Context, snapshot: List<Conversation>, passphrase: String?): String {
        val app = context.applicationContext
        val encryptedBackup = snapshot
            .filter { it.threadId != null }
            .map { conversation ->
                BackupConversation(
                    name = conversation.name,
                    address = conversation.address,
                    simLabel = conversation.simLabel,
                    messages = conversation.messages.map { message ->
                        BackupMessage(
                            body = message.body,
                            isOutgoing = message.isOutgoing,
                            timestamp = message.timestamp,
                            category = message.category.name,
                            flagReason = message.flagReason,
                        )
                    },
                )
            }
        val payload = BackupFormat.encodePayload(encryptedBackup)
        return if (!passphrase.isNullOrEmpty()) {
            BackupCodec.sealWithPassphrase(payload, passphrase.toCharArray())
        } else {
            BackupCodec.sealWithDeviceKey(app, payload)
        }
    }

    /** Writes `tela-backup-<stamp>.tela` into the app's backups directory. */
    fun writeSnapshot(context: Context, snapshot: List<Conversation>, passphrase: String? = null): File {
        val app = context.applicationContext
        val dir = BackupCodec.backupsDir(app).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "tela-backup-$stamp.tela")
        val envelope = buildEnvelope(app, snapshot, passphrase)
        try {
            file.writeText(envelope)
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
        runCatching { BackupCodec.deleteLegacyPlaintextBackups(app) }
        return file
    }
}