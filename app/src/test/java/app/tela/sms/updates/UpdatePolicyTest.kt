package app.tela.sms.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    private fun release(
        tag: String = "v3.1.0-alpha02",
        prerelease: Boolean = true,
    ) = UpdateRelease(
        tagName = tag,
        name = "Tela ${tag.removePrefix("v")}",
        notes = "Notes for $tag",
        htmlUrl = "https://example.invalid/$tag",
        publishedAt = "2027-01-01T00:00:00Z",
        apkUrl = "https://example.invalid/$tag.apk",
        apkName = "tela-$tag-release.apk",
        apkSize = 2_500_000L,
        apkDigest = "sha256:abc",
        prerelease = prerelease,
    )

    @Test
    fun channelDefaultsFollowInstalledBuild() {
        assertEquals(UpdateChannel.EARLY, UpdateChannel.defaultFor("3.1.0-alpha01"))
        assertEquals(UpdateChannel.EARLY, UpdateChannel.defaultFor("3.1.0-alpha01-debug"))
        assertEquals(UpdateChannel.STABLE, UpdateChannel.defaultFor("3.1.0"))
        assertEquals(UpdateChannel.STABLE, UpdateChannel.defaultFor("3.1.0-debug"))
        assertEquals(UpdateChannel.EARLY, UpdateChannel.fromKey("early"))
        assertEquals(UpdateChannel.STABLE, UpdateChannel.fromKey("STABLE"))
        assertNull(UpdateChannel.fromKey("nightly"))
    }

    @Test
    fun promptOffersOnlyInstallableRelevantStates() {
        val target = release()
        assertEquals(
            target,
            UpdatePromptPolicy.releaseFor(UpdateState.Available(target, installable = true)),
        )
        assertNull(UpdatePromptPolicy.releaseFor(UpdateState.Available(target, installable = false)))
        assertEquals(target, UpdatePromptPolicy.releaseFor(UpdateState.Downloading(target, 10L, 100L)))
        assertEquals(target, UpdatePromptPolicy.releaseFor(UpdateState.Paused(target, 10L, 100L)))
        assertEquals(
            target,
            UpdatePromptPolicy.releaseFor(UpdateState.ReadyToInstall(target, "/tmp/a.apk", false)),
        )
        assertNull(UpdatePromptPolicy.releaseFor(UpdateState.Idle))
        assertNull(UpdatePromptPolicy.releaseFor(UpdateState.Checking))
        assertNull(UpdatePromptPolicy.releaseFor(UpdateState.UpToDate("3.1.0", null, "ok")))
        assertNull(UpdatePromptPolicy.releaseFor(UpdateState.Failed("nope")))
    }

    @Test
    fun promptStaysQuietWhenSkippedSnoozedOrHidden() {
        val target = release()
        val state = UpdateState.Available(target)
        val now = 1_000_000L

        assertEquals(
            target,
            UpdatePromptPolicy.promptRelease(state, skippedTag = null, snoozedUntilMs = 0L, nowMs = now, hiddenKey = null),
        )
        assertNull(
            UpdatePromptPolicy.promptRelease(state, skippedTag = target.tagName, snoozedUntilMs = 0L, nowMs = now, hiddenKey = null),
        )
        assertNull(
            UpdatePromptPolicy.promptRelease(state, skippedTag = null, snoozedUntilMs = now + 1L, nowMs = now, hiddenKey = null),
        )
        assertEquals(
            target,
            UpdatePromptPolicy.promptRelease(state, skippedTag = null, snoozedUntilMs = now - 1L, nowMs = now, hiddenKey = null),
        )
        assertNull(
            UpdatePromptPolicy.promptRelease(
                state = state,
                skippedTag = null,
                snoozedUntilMs = 0L,
                nowMs = now,
                hiddenKey = UpdatePromptPolicy.promptKey(state),
            ),
        )
        // Hiding one phase does not hide the next phase (for example "ready").
        val ready = UpdateState.ReadyToInstall(target, "/tmp/a.apk", false)
        assertEquals(
            target,
            UpdatePromptPolicy.promptRelease(
                state = ready,
                skippedTag = null,
                snoozedUntilMs = 0L,
                nowMs = now,
                hiddenKey = UpdatePromptPolicy.promptKey(state),
            ),
        )
    }

    @Test
    fun promptKeysIdentifyEachPhase() {
        val target = release()
        assertEquals("${target.tagName}:available", UpdatePromptPolicy.promptKey(UpdateState.Available(target)))
        assertEquals(
            "${target.tagName}:downloading",
            UpdatePromptPolicy.promptKey(UpdateState.Downloading(target, 1L, 2L)),
        )
        assertEquals("${target.tagName}:paused", UpdatePromptPolicy.promptKey(UpdateState.Paused(target, 1L, 2L)))
        assertEquals(
            "${target.tagName}:ready",
            UpdatePromptPolicy.promptKey(UpdateState.ReadyToInstall(target, "/tmp/a.apk", false)),
        )
        assertNull(UpdatePromptPolicy.promptKey(UpdateState.Idle))
    }

    @Test
    fun autoDownloadRespectsWifiOnlyAndNetwork() {
        assertTrue(UpdatePromptPolicy.shouldAutoDownload(wifiOnly = false, metered = true, hasNetwork = true))
        assertTrue(UpdatePromptPolicy.shouldAutoDownload(wifiOnly = true, metered = false, hasNetwork = true))
        assertFalse(UpdatePromptPolicy.shouldAutoDownload(wifiOnly = true, metered = true, hasNetwork = true))
        assertFalse(UpdatePromptPolicy.shouldAutoDownload(wifiOnly = false, metered = false, hasNetwork = false))
        assertFalse(UpdatePromptPolicy.shouldAutoDownload(wifiOnly = true, metered = false, hasNetwork = false))
    }

    @Test
    fun whatsNewShowsAfterUpgradeButNotFreshInstall() {
        assertTrue(UpdatePromptPolicy.shouldShowWhatsNew(null, "3.1.0-alpha01"))
        assertTrue(UpdatePromptPolicy.shouldShowWhatsNew("3.0.0-alpha08", "3.1.0-alpha01"))
        assertFalse(UpdatePromptPolicy.shouldShowWhatsNew("3.1.0-alpha01", "3.1.0-alpha01"))
        assertFalse(UpdatePromptPolicy.shouldShowWhatsNew("3.1.0-alpha01", "3.1.0-alpha01-debug"))
        assertFalse(UpdatePromptPolicy.shouldShowWhatsNew("3.2.0", "3.1.0-alpha01"))
    }

    @Test
    fun summarizeNotesShortensAtWordBoundary() {
        assertEquals("Short notes.", UpdatePromptPolicy.summarizeNotes("  Short notes.  "))
        assertEquals("", UpdatePromptPolicy.summarizeNotes("anything", maxChars = 0))

        val long = (1..40).joinToString(" ") { "word$it" }
        val summary = UpdatePromptPolicy.summarizeNotes(long, maxChars = 40)
        assertTrue(summary.endsWith("..."))
        assertTrue(summary.length <= 43)
        assertFalse(summary.contains("word40"))
        assertTrue(summary.startsWith("word1"))
    }

    @Test
    fun bundledWhatsNewIsAsciiAndSourceAgnostic() {
        val notes = WhatsNew.forVersion("3.1.0-alpha01")
        assertTrue(!notes.isNullOrBlank())
        assertEquals(notes, WhatsNew.forVersion("3.1.0-alpha01-debug"))
        assertEquals(notes, WhatsNew.forVersion("v3.1.0-alpha01"))
        assertNull(WhatsNew.forVersion("9.9.9"))
        assertEquals("3.1.0-alpha01", WhatsNew.baseVersion("3.1.0-alpha01-debug"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha01"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha02"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha03"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha04"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha05"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha06"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha07"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0-alpha08"))
        assertTrue(WhatsNew.bundledVersions.contains("3.1.0"))
        assertEquals(
            WhatsNew.forVersion("3.1.0"),
            WhatsNew.forVersion("v3.1.0"),
        )
        assertEquals(WhatsNew.forVersion("3.1.0-alpha02"), WhatsNew.forVersion("3.1.0-alpha02-debug"))
        WhatsNew.bundledVersions.forEach { version ->
            val bundled = WhatsNew.forVersion(version)
            assertTrue("Missing bundled notes for $version", !bundled.isNullOrBlank())
            bundled!!.forEach { character ->
                assertTrue("Non-ASCII character in bundled notes for $version: $character", character.code in 32..126 || character == '\n')
            }
            assertFalse(bundled.contains("GitHub", ignoreCase = true))
            assertFalse(bundled.contains("github.com", ignoreCase = true))
        }
    }
}
