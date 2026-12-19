# Tela Updates

Tela ships updates through **GitHub Releases** in the public repository
[`learnerarchitecture-debug/tela`](https://github.com/learnerarchitecture-debug/tela).
This document explains how the updater works, what it protects against, and how to
test it.

## TL;DR

- Check endpoint: `GET https://api.github.com/repos/learnerarchitecture-debug/tela/releases?per_page=20`
- Version source: `BuildConfig.VERSION_NAME` (`versionName` in `app/build.gradle.kts`)
- Release asset: `tela-<tag>-release.apk` (attached by `.github/workflows/release.yml`)
- Install step: Android's own package installer, always confirmed by the user
- Install permission: `REQUEST_INSTALL_PACKAGES` + the per-app "install unknown apps" toggle
- File sharing: `androidx.core.content.FileProvider` scoped to `files/updates/`

## Components

| File | Responsibility |
| --- | --- |
| `app/src/main/java/app/tela/sms/updates/UpdateManager.kt` | GitHub API request, release parsing, semantic version comparison, APK channel matching, HTTPS download, digest check, FileProvider install intent |
| `app/src/main/java/app/tela/sms/ui/TelaViewModel.kt` | `UpdateState` state machine, silent launch check, manual check, auto-download, install permission flow |
| `app/src/main/java/app/tela/sms/ui/settings/UpdatesCard.kt` | Settings UI for every updater state, automatic-updates toggle, release notes, repository links. The UI uses neutral wording ("signed update channel", "View release page") without naming the hosting platform |
| `app/src/main/AndroidManifest.xml` | `INTERNET`, `REQUEST_INSTALL_PACKAGES`, FileProvider declaration |
| `app/src/main/res/xml/file_paths.xml` | Restricts the FileProvider to `files/updates/` |
| `app/src/test/java/app/tela/sms/updates/UpdateManagerTest.kt` | Version ordering, release parsing, channel compatibility tests |

## Update flow

1. **Trigger** — once per app process after onboarding when *Automatic updates* is on, again on a later app resume when more than 6 hours have passed since the last successful check (and Tela is unlocked/onboarded), or when the user taps **Check for updates** in Settings.
2. **Fetch** — `UpdateManager` requests the newest 20 releases from GitHub over HTTPS. Draft releases are skipped; pre-releases are included, so alpha and beta builds use the same channel.
3. **Select** — every release is parsed, APK assets are chosen for the running build channel, and the highest semantic version is selected. GitHub's ordering is not trusted for version priority.
4. **Compare** — `compareVersions(current, latest)` compares numeric components first and then pre-release identifiers using SemVer rules. A `-debug` suffix and `+build` metadata are ignored. A final release is newer than any pre-release with the same core version.
5. **Compatibility** — debug builds (`app.tela.sms.debug`, debug signing key) cannot install production APKs, and release builds should not install debug APKs. Such releases are shown with an explanation and a link to the release page instead of an install button.
6. **Skip or reuse** — if the release is not newer, Tela shows "up to date". If an APK for that tag already exists in `files/updates/`, Tela skips straight to "Ready to install".
7. **Download** — the APK is streamed over HTTPS into `files/updates/tela-<tag>.apk.part`, then renamed to `tela-<tag>.apk`. Redirects are followed manually, HTTPS is required on every hop, and the partial file is deleted on failure. Other old downloads are removed.
8. **Integrity** — if GitHub reports a `sha256:` asset digest, Tela hashes the downloaded file and deletes it on mismatch. Even when no digest is present, Android refuses to install an APK unless the package name and signing certificate match the installed app.
9. **Install** — Tela hands a `FileProvider` URI to Android's package installer. If the "install unknown apps" permission is missing, Tela opens the system settings screen first. The user always confirms the install in Android's UI.

```mermaid
sequenceDiagram
    autonumber
    participant UI as Settings / launch
    participant VM as TelaViewModel
    participant UM as UpdateManager
    participant GH as GitHub
    participant PM as Android installer

    UI->>VM: checkForUpdates() / autoCheckForUpdates()
    VM->>UM: fetchLatestRelease() (Dispatchers.IO)
    UM->>GH: GET /releases?per_page=20 (HTTPS)
    GH-->>UM: releases JSON
    UM-->>VM: highest compatible UpdateRelease?
    alt newer and compatible
        alt automatic updates enabled
            VM->>UM: downloadReleaseApk()
            UM->>GH: GET browser_download_url (HTTPS)
            GH-->>UM: APK bytes
            UM->>UM: optional SHA-256 check
            UM-->>VM: app-private APK file
            VM-->>UI: ReadyToInstall
        else manual download
            VM-->>UI: Available
            UI->>VM: downloadUpdate()
        end
        UI->>VM: installUpdate()
        VM->>PM: ACTION_VIEW FileProvider URI
        PM-->>UI: Android install confirmation
    else up to date / no releases
        VM-->>UI: UpToDate
    end
```

## Version rules

Tags must look like `vMAJOR.MINOR.PATCH` with an optional pre-release, for example:

- `v0.1.0-alpha01`
- `v0.1.0-alpha02`
- `v0.1.0-beta01`
- `v0.1.0`
- `v0.2.0`

Rules implemented in `UpdateManager.compareVersions`:

- Numeric identifiers are compared as integers, so `alpha10` is newer than `alpha2`.
- A final release is newer than a pre-release of the same core (`0.1.0 > 0.1.0-rc01`).
- Numeric pre-release identifiers sort before text identifiers (`1.0.0-1 < 1.0.0-alpha`).
- A longer pre-release list is newer when all preceding identifiers are equal.
- Build metadata after `+` is ignored.
- The debug suffix `-debug` is ignored, so `0.1.0-alpha01-debug` compares as `0.1.0-alpha01`.

The release workflow rejects a tag that does not match `versionName` in
`app/build.gradle.kts`, so the installed app version and the release tag stay in sync.

## Release asset selection

`parseRelease` collects every asset whose name ends in `.apk`, then prefers:

1. a `tela...` APK matching the running build channel (debug or production),
2. any APK matching the channel,
3. a `tela...` APK,
4. any APK.

Channel detection is based on the file name containing `debug`. The release workflow
always publishes `tela-<tag>-release.apk`; debug APKs are not published from CI because
each runner would generate a different debug signing key.

## State machine

`UpdateState` in `UpdateManager.kt`:

| State | Meaning | UI actions |
| --- | --- | --- |
| `Idle` | Nothing checked yet this process, or a silent check failed | Check for updates |
| `Checking` | Manual GitHub request in flight | Spinner |
| `UpToDate` | On newest release, or repository has no releases yet | Check again |
| `Available` | Newer release exists. `installable = false` explains channel mismatch | Download update (if installable) / View release |
| `Downloading` | APK download in progress with byte counts | Progress bar |
| `ReadyToInstall` | APK stored in `files/updates/`; may need install permission | Install update / Release notes |
| `Failed` | Network, API, disk, digest or installer error | Try again |

The **Automatic updates** toggle is stored in `SharedPreferences` under
`auto_download_updates` (default `true`). When off, launch performs no automatic check
and a manual check leaves a newer release in `Available` so the user can choose to
download it. When on, Tela also rechecks automatically after 6 hours on a later app
resume (recorded via `last_update_check_ms`), as long as onboarding is complete and the
app is unlocked.

## Security properties

- **HTTPS only** — `UpdateManager` refuses non-HTTPS URLs and non-HTTPS redirects.
  `android:usesCleartextTraffic="false"` is also set in the manifest.
- **No silent installs** — only `Intent.ACTION_VIEW` with an APK MIME type is used;
  Android's package installer always asks the user.
- **Narrow file exposure** — FileProvider exposes only `files/updates/`, not backups or
  other app data.
- **Signature enforcement by Android** — an APK signed with a different key (or with a
  different package id) cannot update an installed app.
- **Optional digest check** — GitHub's `sha256:` release asset digest is verified when
  present.
- **No message or device data sent** — update requests contain only standard HTTP
  headers (including the app version in `User-Agent`). Tela has no server of its own.

### Known limitations

- No certificate pinning for `api.github.com`; the updater relies on Android's system
  TLS trust store plus APK signature verification.
- Checks happen on app launch and on demand; there is no background job while Tela is
  closed.
- Unauthenticated GitHub API requests are limited to 60 per hour per IP. Tela makes at
  most one automatic request per process plus a 6-hour-interval resume recheck, and
  surfaces the rate-limit error for manual checks.
- There are no delta/patched updates; each release downloads a full APK.
- If the release signing key changes, Android blocks the update and users must
  uninstall/reinstall manually. Back up the keystore securely.
- GitHub Actions is the trusted build path. A compromised GitHub account or release
  token could publish a malicious release; protect the repository with 2FA and
  environment protection rules if needed.

## Manual test plan

1. With no releases published, open **Settings → Updates & source** and tap **Check for
   updates**. Expect "No updates have been published yet. New builds will appear here."
2. Publish a release with a tag newer than the installed build. On a debug build, expect
   the release card with the "debug build cannot install" note and a **View release**
   button.
3. Install the release-signed APK from the previous release (same signing key). On
   launch with **Automatic updates** on, expect the download to start automatically and
   finish at **Ready to install**.
4. Tap **Install update**. If Android has not allowed installs from Tela, the system
   settings screen opens. Enable the toggle, return to Tela, and tap **Install update**
   again; Android's installer opens. Confirm and verify the new version in Settings.
5. Turn **Automatic updates** off, publish another newer release, and restart the app.
   Expect no download. Tap **Check for updates**: the release is shown in `Available`
   with a **Download update** button.
6. Disable network and tap **Check for updates**. Expect a readable error and **Try
   again**; a silent launch check with no network should leave the updater idle.
7. Verify the downloaded APK is stored at `files/updates/tela-<tag>.apk` and that no
   file outside `files/updates/` is exposed by the FileProvider.

See [TESTING.md](TESTING.md) for the full device checklist and [RELEASING.md](RELEASING.md)
for publishing steps.
