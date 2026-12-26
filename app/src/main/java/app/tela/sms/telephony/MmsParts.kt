package app.tela.sms.telephony

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.annotation.SuppressLint
import android.provider.Telephony
import androidx.core.content.FileProvider
import app.tela.sms.data.MessageAttachment
import java.io.File

/**
 * Reads attachment parts that the system MMS provider already stores on the phone.
 * Tela never downloads a missing MMS from the carrier; if a part is unavailable,
 * callers show an honest fallback instead of pretending it exists.
 */
object MmsParts {

    private const val MAX_DECODE_DIMENSION = 1600

    @SuppressLint("NewApi")
    fun partUri(partId: Long): Uri =
        Uri.withAppendedPath(Telephony.Mms.Part.CONTENT_URI, partId.toString())

    fun loadBitmap(context: Context, partId: Long): Bitmap? {
        return runCatching {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(partUri(partId))?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
            val sample = calculateSample(
                width = options.outWidth,
                height = options.outHeight,
                maxDimension = MAX_DECODE_DIMENSION,
            )
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(partUri(partId))?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            }
        }.getOrNull()
    }

    /**
     * Copies a stored MMS part into Tela's cache and returns a FileProvider URI the
     * user can open in another app. The copy only happens after an explicit tap.
     */
    fun openableUri(context: Context, attachment: MessageAttachment): Uri? {
        return runCatching {
            val app = context.applicationContext
            val dir = File(app.cacheDir, "mms_parts").apply { mkdirs() }
            val safeName = (attachment.name ?: "attachment")
                .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .take(80)
                .ifBlank { "attachment" }
            val extension = safeName.substringAfterLast('.', "")
            val target = File(
                dir,
                "${attachment.partId}-$safeName".let { name ->
                    if (extension.isNotEmpty() && !name.endsWith(".$extension", ignoreCase = true)) {
                        "$name.$extension"
                    } else {
                        name
                    }
                },
            )
            if (!target.exists() || target.length() == 0L) {
                app.contentResolver.openInputStream(partUri(attachment.partId))?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return null
            }
            FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", target)
        }.getOrNull()
    }

    /**
     * Deletes the local copies Tela made of specific stored parts. Called when
     * those messages are deleted so no attachment copy outlives its message.
     */
    fun clearPartCache(context: Context, partIds: Collection<Long>) {
        val ids = partIds.filter { it > 0L }.distinct()
        if (ids.isEmpty()) return
        runCatching {
            val dir = File(context.applicationContext.cacheDir, "mms_parts")
            dir.listFiles()?.forEach { file ->
                if (ids.any { file.name.startsWith("$it-") }) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    /** Clean Slate: deletes every local part copy Tela made. */
    fun clearAll(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, "mms_parts")
            dir.listFiles()?.forEach { file -> runCatching { file.delete() } }
        }
    }

    private fun calculateSample(width: Int, height: Int, maxDimension: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width / (sample * 2)) >= maxDimension || (height / (sample * 2)) >= maxDimension) {
            sample *= 2
        }
        return sample
    }
}