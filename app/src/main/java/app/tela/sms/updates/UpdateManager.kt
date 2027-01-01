package app.tela.sms.updates

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import app.tela.sms.BuildConfig
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Tela updates are delivered as APK assets attached to GitHub Releases in the public
 * repository [REPO_URL].
 *
 * The app checks GitHub over HTTPS, downloads a newer APK into app-private storage and
 * then hands it to Android's package installer. Android always shows its own install
 * confirmation screen; Tela never installs anything silently.
 */
data class UpdateRelease(
    val tagName: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val publishedAt: String?,
    val apkUrl: String?,
    val apkName: String?,
    val apkSize: Long,
    val apkDigest: String?,
    val apkIsDebug: Boolean = false,
    val prerelease: Boolean = false,
)

/** Snapshot of the active network used to decide whether a background download may run. */
data class UpdateNetworkStatus(
    val available: Boolean,
    val metered: Boolean,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState

    data class UpToDate(
        val currentVersion: String,
        val latestTag: String?,
        val message: String,
    ) : UpdateState

    data class Available(
        val release: UpdateRelease,
        val installable: Boolean = true,
        val note: String? = null,
    ) : UpdateState

    data class Downloading(
        val release: UpdateRelease,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateState {
        val progress: Float?
            get() = progressOf(downloadedBytes, totalBytes)
    }

    /** The user paused a download; the partial file is kept so Resume continues it. */
    data class Paused(
        val release: UpdateRelease,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateState {
        val progress: Float?
            get() = progressOf(downloadedBytes, totalBytes)
    }

    data class ReadyToInstall(
        val release: UpdateRelease,
        val apkPath: String,
        val needsInstallPermission: Boolean,
    ) : UpdateState

    data class Failed(
        val message: String,
        val release: UpdateRelease? = null,
    ) : UpdateState
}

private fun progressOf(downloadedBytes: Long, totalBytes: Long): Float? =
    if (totalBytes > 0L) {
        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

object UpdateManager {

    const val REPO_OWNER = "learnerarchitecture-debug"
    const val REPO_NAME = "tela"
    const val REPO_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val RELEASES_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=20"
    const val RELEASE_WORKFLOW_URL = "$REPO_URL/actions/workflows/release.yml"

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val USER_AGENT = "Tela-Android/${BuildConfig.VERSION_NAME} (+$REPO_URL)"

    /**
     * Fetches the newest non-draft GitHub release for [channel]. A null release means
     * the channel has no published releases yet (for example Stable while only
     * pre-releases exist).
     *
     * Early access considers all non-draft releases, including pre-releases; Stable
     * filters pre-releases out.
     */
    fun fetchLatestRelease(channel: UpdateChannel = UpdateChannel.EARLY): Result<UpdateRelease?> {
        var connection: HttpURLConnection? = null
        return try {
            connection = openConnectionFollowingRedirects(RELEASES_API) { request ->
                request.setRequestProperty("Accept", "application/vnd.github+json")
                request.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                Result.success(null)
            } else if (code !in 200..299) {
                Result.failure(IOException(githubErrorMessage(code, body)))
            } else {
                val array = JSONArray(body)
                val releases = buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        if (item.optBoolean("draft", false)) continue
                        add(parseRelease(item, preferDebug = BuildConfig.DEBUG))
                    }
                }
                Result.success(selectLatestRelease(releases, channel))
            }
        } catch (error: Exception) {
            Result.failure(IOException(error.message ?: "Could not reach the update service.", error))
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Picks the highest semantic version from the releases [channel] allows.
     *
     * compareVersions(current, latest) returns a positive value when its first argument
     * is newer than its second, which is exactly the Comparator contract used by
     * maxWithOrNull.
     */
    fun selectLatestRelease(
        releases: List<UpdateRelease>,
        channel: UpdateChannel = UpdateChannel.EARLY,
    ): UpdateRelease? =
        releases
            .filter { UpdatePromptPolicy.channelAllows(it, channel) }
            .maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }

    /**
     * Parses one GitHub release JSON object. APK assets are preferred in this order:
     * a `tela...` APK matching the running build channel, any APK matching the channel,
     * a `tela...` APK, then any APK.
     */
    fun parseRelease(json: JSONObject, preferDebug: Boolean = BuildConfig.DEBUG): UpdateRelease {
        val tag = json.optNonBlankString("tag_name") ?: json.optNonBlankString("name").orEmpty()
        val apkAssets = buildList {
            val assets = json.optJSONArray("assets") ?: return@buildList
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optNonBlankString("name").orEmpty()
                if (name.endsWith(".apk", ignoreCase = true)) add(asset)
            }
        }
        val selected = apkAssets.firstOrNull { asset ->
            val name = asset.optNonBlankString("name").orEmpty()
            name.startsWith("tela", ignoreCase = true) && isDebugApkName(name) == preferDebug
        } ?: apkAssets.firstOrNull { asset ->
            isDebugApkName(asset.optNonBlankString("name").orEmpty()) == preferDebug
        } ?: apkAssets.firstOrNull { asset ->
            asset.optNonBlankString("name").orEmpty().startsWith("tela", ignoreCase = true)
        } ?: apkAssets.firstOrNull()
        val selectedName = selected?.optNonBlankString("name").orEmpty()

        return UpdateRelease(
            tagName = tag.ifBlank { "latest" },
            name = json.optNonBlankString("name") ?: tag.ifBlank { "Tela update" },
            notes = json.optNonBlankString("body")?.trim().orEmpty(),
            htmlUrl = json.optNonBlankString("html_url") ?: RELEASES_URL,
            publishedAt = json.optNonBlankString("published_at"),
            apkUrl = selected?.optNonBlankString("browser_download_url"),
            apkName = selected?.optNonBlankString("name"),
            apkSize = selected?.optLong("size", 0L) ?: 0L,
            apkDigest = selected?.optNonBlankString("digest"),
            apkIsDebug = isDebugApkName(selectedName),
            prerelease = json.optBoolean("prerelease", false) || isPreReleaseTag(tag),
        )
    }

    private fun JSONObject.optNonBlankString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    /** True when an APK file name marks it as a debug-channel build. */
    fun isDebugApkName(name: String): Boolean =
        name.contains("debug", ignoreCase = true)

    /**
     * Explains why a release cannot be installed over the running build, or returns
     * null when the APK channel matches.
     *
     * Android only installs an update when the package name and signing key match the
     * installed app. Debug builds use a different package id and debug key, so public
     * release APKs cannot update them in place.
     */
    fun compatibilityNote(release: UpdateRelease, isDebugBuild: Boolean): String? {
        if (release.apkUrl == null) {
            return "This release does not include an APK asset yet."
        }
        if (isDebugBuild && !release.apkIsDebug) {
            return "This debug test build (app.tela.sms.debug) uses a separate package and debug key, so the production-signed release APK cannot update it. Install the release-channel APK to receive in-app updates."
        }
        if (!isDebugBuild && release.apkIsDebug) {
            return "The latest release only contains a debug test APK, which installs as a separate app (Tela debug) and cannot update this release build."
        }
        return null
    }

    /**
     * Compares two semantic versions like a standard [Comparator]: returns a positive
     * value when [left] is newer, a negative value when [right] is newer, and zero when
     * they are equivalent. This makes [isUpdateAvailable] a simple `< 0` check and lets
     * the newest release sort last.
     */
    fun compareVersions(left: String, right: String): Int {
        val (leftNumbers, leftPre) = splitVersion(left)
        val (rightNumbers, rightPre) = splitVersion(right)

        val numericCount = maxOf(leftNumbers.size, rightNumbers.size)
        for (index in 0 until numericCount) {
            val leftPart = leftNumbers.getOrElse(index) { 0 }
            val rightPart = rightNumbers.getOrElse(index) { 0 }
            if (leftPart != rightPart) return leftPart.compareTo(rightPart)
        }

        // A final release is newer than any pre-release with the same numeric core.
        if (leftPre.isEmpty() && rightPre.isEmpty()) return 0
        if (leftPre.isEmpty()) return 1
        if (rightPre.isEmpty()) return -1

        val preCount = minOf(leftPre.size, rightPre.size)
        for (index in 0 until preCount) {
            val leftPart = leftPre[index]
            val rightPart = rightPre[index]
            val leftNumber = leftPart.toIntOrNull()
            val rightNumber = rightPart.toIntOrNull()
            val comparison = when {
                leftNumber != null && rightNumber != null -> leftNumber.compareTo(rightNumber)
                leftNumber != null -> -1 // numeric identifiers sort before text identifiers
                rightNumber != null -> 1
                else -> leftPart.compareTo(rightPart, ignoreCase = true)
            }
            if (comparison != 0) return comparison
        }
        return leftPre.size.compareTo(rightPre.size)
    }

    fun isUpdateAvailable(currentVersion: String, latestTag: String): Boolean =
        compareVersions(currentVersion, latestTag) < 0

    /** True when [version] carries a pre-release suffix such as -alpha01 or -beta02. */
    fun isPreReleaseVersion(version: String): Boolean = splitVersion(version).second.isNotEmpty()

    /** True when a release tag looks like a pre-release, even if the API flag is missing. */
    fun isPreReleaseTag(tag: String): Boolean {
        val cleaned = tag.trim().removePrefix("v").removePrefix("V")
        val withoutBuild = cleaned.substringBefore('+')
        return withoutBuild.substringAfter('-', missingDelimiterValue = "").isNotBlank()
    }

    /** Active network snapshot for the Wi-Fi-only automatic download rule. */
    fun networkStatus(context: Context): UpdateNetworkStatus {
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return UpdateNetworkStatus(available = false, metered = true)
        val network = manager.activeNetwork
            ?: return UpdateNetworkStatus(available = false, metered = true)
        val capabilities = manager.getNetworkCapabilities(network)
            ?: return UpdateNetworkStatus(available = false, metered = true)
        val available = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return UpdateNetworkStatus(available = available, metered = metered)
    }

    private fun splitVersion(version: String): Pair<List<Int>, List<String>> {
        var value = version.trim().removePrefix("v").removePrefix("V")
        value = value.removeSuffix("-debug")
        val withoutBuild = value.substringBefore('+')
        val core = withoutBuild.substringBefore('-')
        val preRelease = withoutBuild.substringAfter('-', missingDelimiterValue = "")
        val numbers = core.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
        val preParts = if (preRelease.isBlank()) {
            emptyList()
        } else {
            preRelease.split('.', '-').filter { it.isNotBlank() }
        }
        return numbers to preParts
    }

    fun downloadedApkFor(context: Context, release: UpdateRelease): File? {
        val file = updateFile(context, release)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    /** Deletes a paused, cancelled or failed partial download for [release]. */
    fun clearPartialUpdate(context: Context, release: UpdateRelease) {
        runCatching { partialApkFile(context, release).delete() }
    }

    private fun partialApkFile(context: Context, release: UpdateRelease): File {
        val target = updateFile(context, release)
        return File(target.parentFile, "${target.name}.part")
    }

    /**
     * Downloads the release APK into app-private storage. [onProgress] is invoked with
     * bytes downloaded and total bytes on the calling (background) thread.
     *
     * A partial file from an earlier attempt is kept on failure or cancellation. The
     * next call sends an HTTP Range request from its length so a paused or retried
     * download continues where it stopped. If the server ignores the range, the file
     * restarts from zero. The SHA-256 check always runs over the finished file.
     */
    suspend fun downloadReleaseApk(
        context: Context,
        release: UpdateRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File {
        val apkUrl = release.apkUrl
            ?: throw IOException("This release does not include an APK yet.")
        val directory = File(context.filesDir, "updates").apply { mkdirs() }
        val target = updateFile(context, release)
        val part = partialApkFile(context, release)

        // Keep only the update currently being downloaded.
        directory.listFiles()?.forEach { file ->
            if (file != target && file != part) file.delete()
        }
        if (part.exists() && release.apkSize > 0L && part.length() >= release.apkSize) {
            part.delete()
        }
        val resumeFrom = if (part.exists()) part.length() else 0L

        var connection: HttpURLConnection? = null
        try {
            connection = openConnectionFollowingRedirects(apkUrl) { request ->
                request.setRequestProperty("Accept", "application/octet-stream")
                if (resumeFrom > 0L) request.setRequestProperty("Range", "bytes=$resumeFrom-")
            }
            var code = connection.responseCode
            var append = code == HttpURLConnection.HTTP_PARTIAL && resumeFrom > 0L && part.exists()
            if (code == 416 && resumeFrom > 0L) {
                // The partial no longer matches the asset; restart from the beginning.
                connection.disconnect()
                part.delete()
                connection = openConnectionFollowingRedirects(apkUrl) { request ->
                    request.setRequestProperty("Accept", "application/octet-stream")
                }
                code = connection.responseCode
                append = false
            }
            if (code !in 200..299) {
                throw IOException("The update download failed with HTTP $code.")
            }
            if (!append && part.exists()) part.delete()
            val startOffset = if (append) resumeFrom else 0L
            val contentLength = connection.contentLengthLong.takeIf { it > 0L }
            val total = when {
                contentLength != null && append -> startOffset + contentLength
                contentLength != null -> contentLength
                release.apkSize > 0L -> release.apkSize
                else -> 0L
            }
            var downloaded = startOffset
            var lastReported = 0L
            onProgress(downloaded, total)
            connection.inputStream.use { input ->
                FileOutputStream(part, append).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReported > 120L) {
                            lastReported = now
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            currentCoroutineContext().ensureActive()
            if (downloaded <= 0L) throw IOException("The downloaded update file was empty.")
            onProgress(downloaded, if (total > 0L) total else downloaded)

            release.apkDigest?.let { digest ->
                val expected = digest.substringAfter("sha256:", "").trim().lowercase()
                if (expected.isNotBlank()) {
                    val actual = sha256(part)
                    if (!actual.equals(expected, ignoreCase = true)) {
                        part.delete()
                        throw IOException("The update failed its SHA-256 integrity check. Nothing was installed.")
                    }
                }
            }

            currentCoroutineContext().ensureActive()
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            return target
        } finally {
            connection?.disconnect()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Opens Android's package installer for the downloaded APK. */
    fun installApk(context: Context, apk: File) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.clipData = ClipData.newRawUri("apk", uri)
        context.startActivity(intent)
    }

    private fun updateFile(context: Context, release: UpdateRelease): File {
        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }
        return File(File(context.filesDir, "updates"), "tela-$safeTag.apk")
    }

    private fun openConnection(url: String): HttpURLConnection {
        requireHttps(url)
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", USER_AGENT)
        return connection
    }

    /**
     * Opens [url] and follows redirects manually so every hop, including GitHub's
     * release-asset redirect, is required to use HTTPS. [configure] runs before the
     * request is sent on every hop.
     */
    private fun openConnectionFollowingRedirects(
        url: String,
        configure: (HttpURLConnection) -> Unit = {},
    ): HttpURLConnection {
        var currentUrl = url
        repeat(6) {
            requireHttps(currentUrl)
            val connection = openConnection(currentUrl)
            configure(connection)
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) throw IOException("The update service returned an empty redirect.")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return connection
            }
        }
        throw IOException("Too many redirects while downloading the update.")
    }

    private fun requireHttps(url: String) {
        if (!url.startsWith("https://", ignoreCase = true)) {
            throw IOException("Tela only downloads updates over HTTPS.")
        }
    }

    private fun githubErrorMessage(code: Int, body: String): String {
        val rateLimited = code == 403 && body.contains("rate limit", ignoreCase = true)
        return when {
            rateLimited -> "The update service is busy (rate limit reached). Try again in a little while."
            code == 403 -> "The update service refused the request (HTTP 403)."
            code == 404 -> "The Tela update channel could not be found."
            else -> "The update service returned HTTP $code while checking for updates."
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
}
