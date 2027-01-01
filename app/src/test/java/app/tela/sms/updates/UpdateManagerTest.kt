package app.tela.sms.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {

    @Test
    fun newerVersionsAreDetected() {
        assertTrue(UpdateManager.isUpdateAvailable("0.1.0-alpha01", "v0.1.0-alpha02"))
        assertTrue(UpdateManager.isUpdateAvailable("0.1.0", "v0.2.0"))
        assertTrue(UpdateManager.isUpdateAvailable("0.9.9", "v1.0.0"))
        assertTrue(UpdateManager.isUpdateAvailable("1.2.3", "v1.2.4"))
    }

    @Test
    fun sameAndOlderVersionsAreNotUpdates() {
        assertFalse(UpdateManager.isUpdateAvailable("0.1.0-alpha01", "v0.1.0-alpha01"))
        assertFalse(UpdateManager.isUpdateAvailable("0.2.0", "v0.1.9"))
        assertFalse(UpdateManager.isUpdateAvailable("1.0.0", "v1.0.0"))
        assertEquals(0, UpdateManager.compareVersions("v1.2.3", "1.2.3"))
    }

    @Test
    fun compareVersionsFollowsComparatorSign() {
        assertTrue(UpdateManager.compareVersions("0.2.0", "v0.1.9") > 0)
        assertTrue(UpdateManager.compareVersions("0.1.0-alpha01", "0.1.0-alpha02") < 0)
        assertEquals(0, UpdateManager.compareVersions("v1.2.3", "1.2.3"))
    }

    @Test
    fun preReleaseOrderingFollowsSemver() {
        val ordered = listOf(
            "0.1.0-alpha01",
            "0.1.0-alpha02",
            "0.1.0-alpha10",
            "0.1.0-beta01",
            "0.1.0-rc01",
            "0.1.0",
            "0.1.1",
            "0.2.0",
        )
        for (index in 0 until ordered.lastIndex) {
            assertTrue(
                "${ordered[index]} should be older than ${ordered[index + 1]}",
                UpdateManager.isUpdateAvailable(ordered[index], ordered[index + 1]),
            )
            assertFalse(
                "${ordered[index + 1]} should not be older than ${ordered[index]}",
                UpdateManager.isUpdateAvailable(ordered[index + 1], ordered[index]),
            )
        }
    }

    @Test
    fun numericPreReleaseIdentifiersSortBeforeText() {
        assertTrue(UpdateManager.isUpdateAvailable("1.0.0-1", "1.0.0-alpha"))
        assertFalse(UpdateManager.isUpdateAvailable("1.0.0-alpha", "1.0.0-1"))
    }

    @Test
    fun debugSuffixAndBuildMetadataAreIgnored() {
        assertTrue(UpdateManager.isUpdateAvailable("0.1.0-alpha01-debug", "v0.1.0-alpha02"))
        assertFalse(UpdateManager.isUpdateAvailable("0.1.0-debug", "v0.1.0"))
        assertEquals(0, UpdateManager.compareVersions("0.2.0+42", "v0.2.0"))
        assertEquals(0, UpdateManager.compareVersions("0.2.0+41", "0.2.0+42"))
        assertFalse(UpdateManager.isUpdateAvailable("0.2.0+41", "0.2.0+42"))
    }

    @Test
    fun parseReleasePrefersMatchingApkChannel() {
        val json = releaseJson(
            tag = "v0.2.0",
            assets = listOf(
                asset("notes.txt", "https://example.invalid/notes.txt"),
                asset("tela-0.2.0-release.apk", "https://example.invalid/release.apk", size = 12_000_000),
                asset("tela-0.2.0-debug.apk", "https://example.invalid/debug.apk", size = 13_000_000),
            ),
        )

        val releaseBuild = UpdateManager.parseRelease(json, preferDebug = false)
        assertEquals("v0.2.0", releaseBuild.tagName)
        assertEquals("tela-0.2.0-release.apk", releaseBuild.apkName)
        assertEquals("https://example.invalid/release.apk", releaseBuild.apkUrl)
        assertEquals(12_000_000L, releaseBuild.apkSize)
        assertFalse(releaseBuild.apkIsDebug)

        val debugBuild = UpdateManager.parseRelease(json, preferDebug = true)
        assertEquals("tela-0.2.0-debug.apk", debugBuild.apkName)
        assertEquals("https://example.invalid/debug.apk", debugBuild.apkUrl)
        assertTrue(debugBuild.apkIsDebug)
    }

    @Test
    fun parseReleaseReadsNotesDigestAndFallsBackWhenNoMatchingChannel() {
        val json = releaseJson(
            tag = "v0.3.0",
            notes = "Shield rules and updater fixes.",
            assets = listOf(
                asset(
                    name = "tela-0.3.0.apk",
                    url = "https://example.invalid/tela.apk",
                    digest = "sha256:abc123",
                ),
            ),
        )

        val release = UpdateManager.parseRelease(json, preferDebug = false)
        assertEquals("Tela 0.3.0", release.name)
        assertEquals("Shield rules and updater fixes.", release.notes)
        assertEquals("https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.3.0", release.htmlUrl)
        assertEquals("sha256:abc123", release.apkDigest)
        assertEquals("2026-12-19T10:00:00Z", release.publishedAt)

        val debugRelease = UpdateManager.parseRelease(json, preferDebug = true)
        assertEquals("tela-0.3.0.apk", debugRelease.apkName)
    }

    @Test
    fun parseReleaseTreatsJsonNullDigestAsAbsent() {
        val release = UpdateManager.parseRelease(
            releaseJson(
                tag = "v0.4.0",
                assets = listOf(asset("tela-0.4.0.apk", "https://example.invalid/tela.apk", digest = null)),
            ),
            preferDebug = false,
        )
        assertEquals("https://example.invalid/tela.apk", release.apkUrl)
        assertNull(release.apkDigest)
    }

    @Test
    fun parseReleaseWithNoApkAssetHasNullDownload() {
        val noApk = UpdateManager.parseRelease(releaseJson(tag = "v0.4.0", assets = emptyList()), preferDebug = false)
        assertNull(noApk.apkUrl)
        assertNull(noApk.apkName)
        assertNotNull(UpdateManager.compatibilityNote(noApk, isDebugBuild = false))
        assertNotNull(UpdateManager.compatibilityNote(noApk, isDebugBuild = true))
    }

    @Test
    fun compatibilityBlocksCrossChannelInstalls() {
        val productionApk = UpdateManager.parseRelease(
            releaseJson(
                tag = "v0.2.0",
                assets = listOf(asset("tela-0.2.0.apk", "https://example.invalid/tela.apk")),
            ),
            preferDebug = false,
        )
        assertNull(UpdateManager.compatibilityNote(productionApk, isDebugBuild = false))
        assertNotNull(UpdateManager.compatibilityNote(productionApk, isDebugBuild = true))

        val debugApk = UpdateManager.parseRelease(
            releaseJson(
                tag = "v0.2.0",
                assets = listOf(asset("tela-0.2.0-debug.apk", "https://example.invalid/tela-debug.apk")),
            ),
            preferDebug = false,
        )
        assertNotNull(UpdateManager.compatibilityNote(debugApk, isDebugBuild = false))
        assertNull(UpdateManager.compatibilityNote(debugApk, isDebugBuild = true))
    }

    @Test
    fun selectLatestReleasePicksHighestVersionNotNewestEntry() {
        fun release(tag: String, name: String) = UpdateRelease(
            tagName = tag,
            name = name,
            notes = "",
            htmlUrl = "https://example.invalid/$tag",
            publishedAt = null,
            apkUrl = "https://example.invalid/$tag.apk",
            apkName = "tela-$tag.apk",
            apkSize = 1L,
            apkDigest = null,
        )

        // The list mirrors GitHub's newest-created-first order, with an old patch
        // created after a newer minor pre-release.
        val selected = UpdateManager.selectLatestRelease(
            listOf(
                release("v0.1.0-alpha03", "Alpha 3 hotfix"),
                release("v0.2.0-alpha01", "Alpha 2.0"),
                release("v0.1.5", "Older patch made later"),
            ),
        )
        assertEquals("v0.2.0-alpha01", selected?.tagName)
        assertNull(UpdateManager.selectLatestRelease(emptyList()))
    }

    @Test
    fun debugApkNamesAreRecognised() {
        assertTrue(UpdateManager.isDebugApkName("tela-0.2.0-debug.apk"))
        assertTrue(UpdateManager.isDebugApkName("TELA-DEBUG-0.2.0.APK"))
        assertFalse(UpdateManager.isDebugApkName("tela-0.2.0.apk"))
        assertFalse(UpdateManager.isDebugApkName("tela-device-release.apk"))
    }

    @Test
    fun parseReleaseReadsPrereleaseFlagAndTagShape() {
        val finalRelease = UpdateManager.parseRelease(
            releaseJson(tag = "v1.2.0", assets = emptyList(), prerelease = false),
            preferDebug = false,
        )
        assertFalse(finalRelease.prerelease)

        val flaggedPrerelease = UpdateManager.parseRelease(
            releaseJson(tag = "v1.3.0", assets = emptyList(), prerelease = true),
            preferDebug = false,
        )
        assertTrue(flaggedPrerelease.prerelease)

        // A pre-release tag is still treated as early access if the API flag is missing.
        val tagShape = UpdateManager.parseRelease(
            releaseJson(tag = "v1.4.0-beta01", assets = emptyList(), prerelease = false),
            preferDebug = false,
        )
        assertTrue(tagShape.prerelease)
    }

    @Test
    fun stableChannelSkipsPrereleases() {
        fun release(tag: String, prerelease: Boolean) = UpdateRelease(
            tagName = tag,
            name = "Tela $tag",
            notes = "",
            htmlUrl = "https://example.invalid/$tag",
            publishedAt = null,
            apkUrl = "https://example.invalid/$tag.apk",
            apkName = "tela-$tag.apk",
            apkSize = 1L,
            apkDigest = null,
            prerelease = prerelease,
        )

        val releases = listOf(
            release("v3.1.0", prerelease = false),
            release("v3.2.0-alpha01", prerelease = true),
            release("v3.0.1", prerelease = false),
        )
        assertEquals(
            "v3.2.0-alpha01",
            UpdateManager.selectLatestRelease(releases, UpdateChannel.EARLY)?.tagName,
        )
        assertEquals(
            "v3.1.0",
            UpdateManager.selectLatestRelease(releases, UpdateChannel.STABLE)?.tagName,
        )

        val onlyPrereleases = listOf(release("v3.2.0-alpha01", prerelease = true))
        assertNull(UpdateManager.selectLatestRelease(onlyPrereleases, UpdateChannel.STABLE))
        assertNotNull(UpdateManager.selectLatestRelease(onlyPrereleases, UpdateChannel.EARLY))
    }

    @Test
    fun preReleaseDetectionCoversSuffixes() {
        assertTrue(UpdateManager.isPreReleaseTag("v3.1.0-alpha01"))
        assertTrue(UpdateManager.isPreReleaseTag("3.1.0-beta02"))
        assertFalse(UpdateManager.isPreReleaseTag("v3.1.0"))
        assertFalse(UpdateManager.isPreReleaseTag("v3.1.0+build5"))

        assertTrue(UpdateManager.isPreReleaseVersion("3.1.0-alpha01"))
        assertTrue(UpdateManager.isPreReleaseVersion("3.1.0-alpha01-debug"))
        assertFalse(UpdateManager.isPreReleaseVersion("3.1.0"))
        assertFalse(UpdateManager.isPreReleaseVersion("3.1.0-debug"))
    }

    private fun releaseJson(
        tag: String,
        notes: String = "",
        assets: List<JSONObject>,
        prerelease: Boolean = true,
    ): JSONObject = JSONObject().apply {
        put("tag_name", tag)
        put("name", "Tela ${tag.removePrefix("v")}")
        put("body", notes)
        put("html_url", "https://github.com/learnerarchitecture-debug/tela/releases/tag/$tag")
        put("published_at", "2026-12-19T10:00:00Z")
        put("draft", false)
        put("prerelease", prerelease)
        put("assets", JSONArray(assets))
    }

    private fun asset(
        name: String,
        url: String,
        size: Long = 1_000L,
        digest: String? = null,
    ): JSONObject = JSONObject().apply {
        put("name", name)
        put("browser_download_url", url)
        put("size", size)
        put("digest", digest ?: JSONObject.NULL)
    }
}
