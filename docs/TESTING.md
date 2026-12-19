# Testing Tela

The project has JVM unit tests, Android lint and a manual device checklist. No Android
device or emulator is assumed by CI.

## Automated checks

```powershell
$env:JAVA_HOME = "<path-to-jdk-17>"
$env:ANDROID_HOME = "<path-to-android-sdk>"

.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

What is covered:

- **ShieldEngineTest** — fraud, OTP, delivery codes, bank alerts, spam, promotions,
  personal messages and DLT-style header detection.
- **UpdateManagerTest** — semantic version ordering (including pre-releases, numeric
  identifiers, debug suffix and build metadata), APK channel selection, JSON parsing
  (including JSON `null` digest handling), compatibility notes, highest-release
  selection and debug-file-name detection.
- **lintDebug** — manifest, resource, API-level and accessibility lint checks. The
  preview has zero lint errors; warnings are limited to the oversized splash vector,
  "newer dependency available" notices and similar advisories.

CI runs the same three commands on every push to `main` and every pull request.

## Manual device checklist

Install either a release-signed APK (needed for the full updater flow) or a debug APK
(`app\build\outputs\apk\debug\app-debug.apk`).

### Launch and onboarding

- [ ] Cold launch shows the branded splash and 2.6 s Compose launch animation, then
      reveals onboarding on first run.
- [ ] Onboarding has three pages; the last page contains the exact credit
      "Developed by Ayush Gupta."
- [ ] Finishing onboarding opens the inbox; relaunching skips onboarding.
- [ ] Light, dark and system themes all render readable text and status-bar icons.

### Inbox, chat and Shield

- [ ] Inbox shows sample conversations, unread badges, SIM labels and category badges.
- [ ] Search and filter chips narrow the list; empty states are readable.
- [ ] New-message sheet creates a conversation and opens it.
- [ ] Opening a conversation marks it read; sending a message appends a demo bubble.
- [ ] Attachment tap shows the preview note (no real MMS is sent).
- [ ] Fraud/spam threads show the plain-language safety banner, reasons and trust/block
      actions.
- [ ] Shield tab shows category counts, flagged threads and reporting guidance
      (1930, cybercrime.gov.in, Chakshu / Sanchar Saathi).

### Settings and Clean Slate

- [ ] Settings cards render without clipping in light and dark themes.
- [ ] Developer credit reads exactly "Developed by Ayush Gupta."
- [ ] Theme chips switch the app theme.
- [ ] Toggles change state visually (preview-only, not system-enforced).
- [ ] Clean Slate: deleting all conversations requires typing `DELETE`; cancel does
      nothing; backup-first writes a file and reports its name; turning backup off
      deletes without a backup; deletion is permanent.
- [ ] Reset app clears onboarding/settings and returns to onboarding.
- [ ] **Only for testing:** backups are plain JSON in app-private storage; do not store
      sensitive real messages in this preview.

### GitHub updater

Prerequisite: a release must exist on
[`learnerarchitecture-debug/tela`](https://github.com/learnerarchitecture-debug/tela/releases).

- [ ] **No releases:** with an empty Releases page, **Check for updates** shows a
      friendly "no releases yet" message rather than an error.
- [ ] **Manual check:** with an older installed version, **Check for updates** finds the
      newest non-draft release (including pre-releases).
- [ ] **Debug build:** the release card appears, explains that this debug build cannot
      install the production-signed APK, and offers **View release on GitHub** instead
      of an install button.
- [ ] **Release build, automatic updates on:** on app launch after onboarding, the
      update checks and downloads automatically over HTTPS, ending at **Ready to
      install**.
- [ ] **Release build, automatic updates off:** relaunching does not trigger a check;
      tapping **Check for updates** shows **Update available** with a **Download
      update** button, and does not download until tapped.
- [ ] **Install permission:** on first install, tapping **Install update** opens the
      system "install unknown apps" screen for Tela. After enabling it and returning,
      tapping **Install update** opens Android's package installer.
- [ ] **Confirmation:** Android asks for confirmation; cancelling leaves the installed
      version unchanged and Tela still offers **Install update**.
- [ ] **Install succeeds:** confirming updates the app in place; Settings shows the new
      version and a subsequent check reports up to date.
- [ ] **Signature mismatch:** a release APK signed with a different key is rejected by
      Android, not silently replaced.
- [ ] **Offline:** with network disabled, a manual check shows a readable error and
      **Try again**; an automatic launch check leaves the updater idle.
- [ ] **Reuse:** if the APK for the latest tag is already downloaded, a new check goes
      straight to **Ready to install**.
- [ ] **Storage:** the downloaded APK is under app-private `files/updates/`; no other
      app data is exposed by the FileProvider.

### Regression checks

- [ ] `testDebugUnitTest`, `lintDebug` and `assembleDebug` pass locally.
- [ ] The release workflow successfully produces `tela-<tag>-release.apk` for a test tag
      (see [RELEASING.md](RELEASING.md)).
- [ ] README and in-app copy do not claim real SMS/MMS, encryption or app-lock
      enforcement that is not implemented yet.
