@file:Suppress("ExifInterface")

package app.tela.sms.telephony

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream

/**
 * Prepares a photo picked from the device for an MMS part.
 *
 * Everything happens on this phone: the bytes are read through the content
 * resolver, optionally down-scaled and re-encoded as JPEG so the message fits
 * inside the size a carrier MMSC will accept, and handed to [MmsPdu] for upload
 * through the system MMS service. Nothing is uploaded anywhere by Tela itself.
 */
object MmsAttachmentPrep {

    /**
     * Per-attachment ceiling. Most Indian carriers accept roughly 300 KB per
     * MMS, so Tela keeps a little headroom for headers and the text part.
     */
    const val MAX_ATTACHMENT_BYTES = 280 * 1024

    /**
     * Photo ceiling per MMS. The combined message must also fit inside
     * [MmsPdu.MAX_PDU_BYTES]; oversized combinations fail with a plain-English
     * reason instead of silently dropping photos.
     */
    const val MAX_ATTACHMENTS = 10

    /** Refuse to decode anything larger than this; it is never a sendable photo. */
    private const val HARD_SOURCE_BYTES = 20L * 1024 * 1024

    private const val MAX_DECODE_DIMENSION = 1600

    /** Formats that can ride unchanged when they already fit the cap. */
    private val PASS_THROUGH_TYPES = setOf("image/jpeg", "image/png", "image/gif")

    private val EXTENSION_FOR_TYPE = mapOf(
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/gif" to "gif",
        "image/webp" to "webp",
        "image/bmp" to "bmp",
    )

    private val TYPE_FOR_EXTENSION = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "pjpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "bmp" to "image/bmp",
        "heic" to "image/heif",
        "heif" to "image/heif",
    )

    private val TYPE_ALIASES = mapOf(
        "image/jpg" to "image/jpeg",
        "image/pjpeg" to "image/jpeg",
        "image/xpng" to "image/png",
        "imagejpg" to "image/jpeg",
    )

    /** A photo chosen in the composer, before any bytes are read. */
    data class Pick(
        val uri: Uri,
        val displayName: String? = null,
        val mimeType: String? = null,
        val sizeBytes: Long? = null,
    )

    /** Attachment bytes ready to become one MMS part. */
    data class Prepared(
        val bytes: ByteArray,
        val contentType: String,
        val name: String,
    ) {
        override fun equals(other: Any?): Boolean = other is Prepared &&
            contentType == other.contentType &&
            name == other.name &&
            bytes.contentEquals(other.bytes)

        override fun hashCode(): Int = 31 * (bytes.contentHashCode() + contentType.hashCode()) + name.hashCode()
    }

    /**
     * Reads [Pick] and returns sendable bytes. Throws [IllegalArgumentException]
     * with a plain-English reason when the photo cannot be sent.
     */
    /**
     * Prepares every picked photo for one MMS. Throws [IllegalArgumentException]
     * with a plain-English reason when there are too many photos or any single
     * photo cannot be sent; no photo is ever dropped silently.
     */
    fun prepareAll(context: Context, picks: List<Pick>): List<Prepared> {
        rejectionForCount(picks.size)?.let { throw IllegalArgumentException(it) }
        return picks.map { prepare(context, it) }
    }

    fun prepare(context: Context, pick: Pick): Prepared {
        val app = context.applicationContext
        val declaredType = normalizeContentType(pick.mimeType, pick.displayName)
        if (!declaredType.startsWith("image/")) {
            throw IllegalArgumentException(
                "Tela can send photos in MMS for now. Audio, vCard and location " +
                    "attachments are not supported yet.",
            )
        }
        val sourceSize = pick.sizeBytes ?: querySize(app, pick.uri)
        if (sourceSize != null && sourceSize > HARD_SOURCE_BYTES) {
            throw IllegalArgumentException("That photo is too large to send. Try a smaller one.")
        }
        val sourceBytes = runCatching {
            app.contentResolver.openInputStream(pick.uri)?.use { it.readBytes() }
        }.getOrNull() ?: throw IllegalArgumentException("Tela couldn't read that photo.")
        if (sourceBytes.isEmpty()) {
            throw IllegalArgumentException("That photo is empty.")
        }
        if (sourceBytes.size > HARD_SOURCE_BYTES) {
            throw IllegalArgumentException("That photo is too large to send. Try a smaller one.")
        }
        if (canPassThrough(declaredType, sourceBytes.size.toLong())) {
            return Prepared(
                bytes = sourceBytes,
                contentType = declaredType,
                name = safeFileName(pick.displayName, declaredType),
            )
        }
        return recompressToFit(app, pick, sourceBytes, declaredType)
    }

    /** Decodes a small preview bitmap for the composer chip; null when unreadable. */
    fun loadPreview(context: Context, pick: Pick, maxDimension: Int = 320): Bitmap? {
        return runCatching {
            val app = context.applicationContext
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            app.contentResolver.openInputStream(pick.uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSample(bounds.outWidth, bounds.outHeight, maxDimension)
            }
            app.contentResolver.openInputStream(pick.uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        }.getOrNull()
    }

    // ---- Pure helpers (unit tested without a device) ----

    /**
     * Plain-English reason when [count] photos cannot ride in one MMS, or null
     * when the count is fine. The combined size cap is checked later by
     * [MmsPdu.compose], which reports its own reason.
     */
    fun rejectionForCount(count: Int): String? = when {
        count > MAX_ATTACHMENTS ->
            "Tela can send up to $MAX_ATTACHMENTS photos in one MMS. " +
                "Remove ${count - MAX_ATTACHMENTS} and try again."
        else -> null
    }

    /** Best-effort MIME type: declared type first, then the file extension. */
    fun normalizeContentType(mimeType: String?, fileName: String?): String {
        val declared = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        TYPE_ALIASES[declared]?.let { return it }
        if (declared.contains('/')) return declared
        val extension = fileName?.substringAfterLast('.', "")?.trim()?.lowercase().orEmpty()
        TYPE_FOR_EXTENSION[extension]?.let { return it }
        return "application/octet-stream"
    }

    /** A safe, short part name that keeps the real extension for the final type. */
    fun safeFileName(displayName: String?, contentType: String): String {
        val extension = EXTENSION_FOR_TYPE[contentType] ?: "jpg"
        val cleaned = displayName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            ?.trim('.')
            .orEmpty()
        val withoutExtension = cleaned.substringBeforeLast('.', cleaned).take(48)
        val base = withoutExtension.ifBlank { "photo" }
        return "$base.$extension"
    }

    /** True when the original file can be sent untouched. */
    fun canPassThrough(contentType: String, sizeBytes: Long?): Boolean =
        contentType in PASS_THROUGH_TYPES &&
            sizeBytes != null &&
            sizeBytes in 1L..MAX_ATTACHMENT_BYTES.toLong()

    /**
     * JPEG quality / longest-edge pairs tried in order, best fidelity first.
     * The last step is small enough that ordinary photos always fit.
     */
    fun compressionLadder(): List<Pair<Int, Int>> = listOf(
        85 to 1600,
        70 to 1280,
        55 to 1024,
        45 to 800,
        35 to 640,
    )

    /** Power-of-two decode sample so huge photos never land in memory at full size. */
    fun calculateSample(width: Int, height: Int, maxDimension: Int): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sample = 1
        while ((width / (sample * 2)) >= maxDimension || (height / (sample * 2)) >= maxDimension) {
            sample *= 2
        }
        return sample
    }

    // ---- Android-backed compression ----

    private fun recompressToFit(
        context: Context,
        pick: Pick,
        sourceBytes: ByteArray,
        declaredType: String,
    ): Prepared {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalArgumentException("Tela couldn't read that photo format. Try a JPEG or PNG.")
        }
        val sample = calculateSample(bounds.outWidth, bounds.outHeight, MAX_DECODE_DIMENSION)
        val decoded = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, decoded)
            ?: throw IllegalArgumentException("Tela couldn't read that photo format. Try a JPEG or PNG.")
        val oriented = applyExifOrientation(context, pick.uri, bitmap)
        compressionLadder().forEach { (quality, dimension) ->
            val target = scaleIfLarger(oriented, dimension)
            val bytes = jpegBytes(target, quality)
            if (bytes != null && bytes.size <= MAX_ATTACHMENT_BYTES) {
                return Prepared(
                    bytes = bytes,
                    contentType = "image/jpeg",
                    name = safeFileName(pick.displayName, "image/jpeg"),
                )
            }
        }
        throw IllegalArgumentException("This photo is too detailed for MMS. Try a smaller one.")
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        if (orientation == ExifInterface.ORIENTATION_NORMAL) return bitmap
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleIfLarger(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        return runCatching {
            Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                matrix,
                true,
            )
        }.getOrDefault(bitmap)
    }

    private fun jpegBytes(bitmap: Bitmap, quality: Int): ByteArray? = runCatching {
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) return@runCatching null
        out.toByteArray()
    }.getOrNull()

    private fun querySize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) cursor.getLong(index) else null
        }
    }.getOrNull()
}