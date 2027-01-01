package app.tela.sms.updates

/**
 * Bundled "what's new" notes for the installed build.
 *
 * The notes ship inside the APK so the after-update screen and the Settings
 * entry work offline. Only describe changes that are actually in the build.
 */
object WhatsNew {

    private val notesByVersion: Map<String, String> = mapOf(
        "3.1.0-alpha01" to """
            Updates and release notes
            - A new-release popup shows what changed, the version and the download size, with Update, Remind me later and Skip version.
            - Automatic downloads are opt-in. When enabled they wait for Wi-Fi by default, and you can pause, resume or cancel any download.
            - One-tap install hands the downloaded update to Android's installer. Android always asks you to confirm the install.
            - "What's new" appears once after an update and is always available in Settings, even offline.
            - Choose the Stable or Early access update channel, and see the installed version and build number in Settings.
            - Update checks still run at most every 6 hours, never block the app, and never nag.
        """.trimIndent(),
    )

    /** Version name without a leading "v" or the debug "-debug" suffix. */
    fun baseVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").removeSuffix("-debug")

    /** Bundled notes for [version], or null when this build has none. */
    fun forVersion(version: String): String? = notesByVersion[baseVersion(version)]

    /** Versions that have bundled notes; used by tests and diagnostics. */
    val bundledVersions: Set<String> get() = notesByVersion.keys
}
