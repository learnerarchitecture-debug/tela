package app.tela.sms.updates

/**
 * Which release stream a user follows.
 *
 * [STABLE] offers final releases only; [EARLY] also offers alpha and beta
 * builds. The default follows the installed build: pre-release builds start on
 * Early access, final builds start on Stable.
 */
enum class UpdateChannel(
    val key: String,
    val label: String,
    val description: String,
) {
    STABLE(
        key = "stable",
        label = "Stable",
        description = "Final releases only.",
    ),
    EARLY(
        key = "early",
        label = "Early access",
        description = "Also offers alpha and beta builds.",
    ),
    ;

    companion object {
        fun fromKey(key: String?): UpdateChannel? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }

        /** Pre-release builds default to Early access; final builds default to Stable. */
        fun defaultFor(currentVersion: String): UpdateChannel =
            if (UpdateManager.isPreReleaseVersion(currentVersion)) EARLY else STABLE
    }
}

/**
 * Decides when the new-release popup is shown, which releases a channel may
 * see, and how release notes are summarised. Kept free of Android types so the
 * rules are unit tested without a device.
 */
object UpdatePromptPolicy {

    private const val DEFAULT_SUMMARY_CHARS = 600

    /** The release that can be offered in the popup for [state], if any. */
    fun releaseFor(state: UpdateState): UpdateRelease? = when (state) {
        is UpdateState.Available -> state.release.takeIf { state.installable }
        is UpdateState.Downloading -> state.release
        is UpdateState.Paused -> state.release
        is UpdateState.ReadyToInstall -> state.release
        else -> null
    }

    /**
     * Identifies the current popup phase. Dismissing a popup hides only that
     * phase: if a background download later finishes, the "ready to install"
     * popup can appear once more.
     */
    fun promptKey(state: UpdateState): String? {
        val release = releaseFor(state) ?: return null
        val phase = when (state) {
            is UpdateState.Available -> "available"
            is UpdateState.Downloading -> "downloading"
            is UpdateState.Paused -> "paused"
            is UpdateState.ReadyToInstall -> "ready"
            else -> return null
        }
        return "${release.tagName}:$phase"
    }

    /**
     * The release the popup should offer right now, or null when it must stay
     * quiet: not installable, skipped, snoozed, or already dismissed for this
     * phase.
     */
    fun promptRelease(
        state: UpdateState,
        skippedTag: String?,
        snoozedUntilMs: Long,
        nowMs: Long,
        hiddenKey: String?,
    ): UpdateRelease? {
        val release = releaseFor(state) ?: return null
        if (release.tagName == skippedTag) return null
        if (snoozedUntilMs > nowMs) return null
        if (hiddenKey != null && hiddenKey == promptKey(state)) return null
        return release
    }

    /** True only for releases a channel may offer. */
    fun channelAllows(release: UpdateRelease, channel: UpdateChannel): Boolean =
        channel == UpdateChannel.EARLY || !release.prerelease

    /** True when the background auto-download may run on the current network. */
    fun shouldAutoDownload(wifiOnly: Boolean, metered: Boolean, hasNetwork: Boolean): Boolean =
        hasNetwork && (!wifiOnly || !metered)

    /**
     * "What's new" appears once after an update. A null last-seen version means
     * the app upgraded from a build that did not track it, which also deserves
     * the notes. Fresh installs store the current version during onboarding.
     */
    fun shouldShowWhatsNew(lastSeenVersion: String?, currentVersion: String): Boolean {
        if (lastSeenVersion.isNullOrBlank()) return true
        return UpdateManager.compareVersions(currentVersion, lastSeenVersion) > 0
    }

    /** Shortens release notes to a calm popup-sized summary at a word boundary. */
    fun summarizeNotes(notes: String, maxChars: Int = DEFAULT_SUMMARY_CHARS): String {
        val trimmed = notes.trim()
        if (maxChars <= 0) return ""
        if (trimmed.length <= maxChars) return trimmed
        val cut = trimmed.take(maxChars)
        val boundary = maxOf(cut.lastIndexOf('\n'), cut.lastIndexOf(' '))
        val base = if (boundary > maxChars / 2) cut.substring(0, boundary) else cut
        return base.trimEnd() + "..."
    }
}
