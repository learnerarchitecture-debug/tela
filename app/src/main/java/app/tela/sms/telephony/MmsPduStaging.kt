package app.tela.sms.telephony

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.service.carrier.CarrierMessagingService
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Stages a composed MMS PDU in Tela's cache and exposes it through the app's
 * FileProvider so Android's system MMS service can read it and upload it to the
 * carrier MMSC.
 *
 * Tela never talks to the MMSC itself. The platform's `MmsServiceBroker`
 * (system_server) checks the SEND_SMS permission, grants the phone package read
 * access to the URI and forwards the send to `com.android.mms.service`. The
 * grants below are defence in depth for devices whose MMS service lives in a
 * carrier package; they are best-effort and never fail the send.
 */
object MmsPduStaging {

    private const val DIRECTORY = "mms_outbox"
    private const val STALE_AFTER_MS = 60 * 60 * 1000L

    /** AOSP packages that can end up reading a staged PDU. */
    private val FALLBACK_PACKAGES = listOf("com.android.phone", "com.android.mms.service")

    private val counter = AtomicLong(0)

    /** A staged PDU file plus its content URI. */
    data class Staged(
        val file: File,
        val uri: Uri,
    )

    /**
     * Writes [pdu] into the cache, hands out a FileProvider URI and grants read
     * access to every package that may read it. Callers should follow up with
     * [verifyReadable] so an unreadable staging file fails before the platform
     * ever sees it.
     */
    fun stage(context: Context, pdu: ByteArray): Staged {
        val app = context.applicationContext
        cleanupStale(app)
        val dir = File(app.cacheDir, DIRECTORY).apply { mkdirs() }
        val file = File(
            dir,
            "send-${System.currentTimeMillis()}-${counter.incrementAndGet()}.pdu",
        )
        file.writeBytes(pdu)
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        grantRead(app, uri)
        return Staged(file = file, uri = uri)
    }

    /**
     * Opens [staged]'s URI the same way the system MMS service will. Throws when
     * the file cannot be read back, because the platform could not read it either.
     */
    fun verifyReadable(context: Context, staged: Staged): Long {
        val size = runCatching {
            context.applicationContext.contentResolver
                .openFileDescriptor(staged.uri, "r")?.use { it.statSize }
        }.getOrNull()
        if (size == null || size <= 0L) {
            throw IllegalStateException("The phone could not read the staged MMS. Try again.")
        }
        return size
    }

    /** Revokes the read grants and deletes the staged file. Safe to call twice. */
    fun release(context: Context, staged: Staged) {
        val app = context.applicationContext
        runCatching {
            app.revokeUriPermission(staged.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { staged.file.delete() }
    }

    /** Cleanup variant used by [MmsStatusReceiver], which only knows the file path. */
    fun releasePath(context: Context, path: String) {
        val app = context.applicationContext
        val file = File(path)
        runCatching {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            app.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { file.delete() }
    }

    /**
     * Packages that may read a staged PDU: every carrier messaging service on
     * the device plus every package sharing the telephony uid (where the AOSP
     * MMS service lives). Falls back to the two AOSP names when the platform
     * resolves nothing.
     */
    fun grantTargets(context: Context): List<String> {
        val pm = context.applicationContext.packageManager
        val carrierServices = runCatching {
            pm.queryIntentServices(
                Intent(CarrierMessagingService.SERVICE_INTERFACE),
                PackageManager.MATCH_ALL,
            ).mapNotNull { it.serviceInfo?.packageName }
        }.getOrDefault(emptyList())
        val telephony = runCatching {
            pm.getPackagesForUid(Process.PHONE_UID)?.toList().orEmpty()
        }.getOrDefault(emptyList())
        val resolved = (carrierServices + telephony).distinct()
        return if (resolved.isEmpty()) FALLBACK_PACKAGES else resolved
    }

    private fun grantRead(context: Context, uri: Uri) {
        grantTargets(context).forEach { packageName ->
            runCatching {
                context.grantUriPermission(packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    /** Deletes staged PDU files left behind by a killed process or a lost report. */
    fun cleanupStale(context: Context, maxAgeMs: Long = STALE_AFTER_MS) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, DIRECTORY)
            val cutoff = System.currentTimeMillis() - maxAgeMs
            dir.listFiles()?.forEach { file ->
                runCatching { if (file.lastModified() < cutoff) file.delete() }
            }
        }
    }
}