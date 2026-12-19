<div align="center">

<img src="branding/tela-icon-512.png" alt="Tela app icon" width="132" />

# Tela

**Private texting, made for India.**

[![CI](https://github.com/learnerarchitecture-debug/tela/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/learnerarchitecture-debug/tela/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/learnerarchitecture-debug/tela?include_prereleases&sort=semver&display_name=tag&style=for-the-badge&label=release&color=292EA6)](https://github.com/learnerarchitecture-debug/tela/releases)
[![Status](https://img.shields.io/badge/status-alpha%20build-FF9A3D?style=for-the-badge)](https://github.com/learnerarchitecture-debug/tela/releases)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-10948E?style=for-the-badge&logo=android&logoColor=white)](#-build-and-run)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-292EA6?style=for-the-badge&logo=kotlin&logoColor=white)](#-tech-stack)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-10948E?style=for-the-badge&logo=jetpackcompose&logoColor=white)](#-tech-stack)
[![License](https://img.shields.io/badge/license-GPL--3.0%20planned-FF9A3D?style=for-the-badge&logo=gnu&logoColor=white)](#-license)
[![Stars](https://img.shields.io/github/stars/learnerarchitecture-debug/tela?style=for-the-badge&color=2FE3C8)](https://github.com/learnerarchitecture-debug/tela/stargazers)
[![Issues](https://img.shields.io/github/issues/learnerarchitecture-debug/tela?style=for-the-badge&color=FF9A3D)](https://github.com/learnerarchitecture-debug/tela/issues)

**Developed by Ayush Gupta.**

</div>

---

> [!IMPORTANT]
> **This is an alpha build with real SMS.** After you set Tela as your **default SMS app** and allow SMS permissions, Tela reads your real inbox, sends and receives SMS, and permanently deletes SMS/MMS from Android's Telephony store. **MMS is not supported yet** (an incoming MMS only shows a notification), and app lock, Tela Vault encryption and the ML classifier are **not implemented yet**. Clean Slate backups are plain unencrypted JSON in app-private storage. The **GitHub Releases updater is implemented** and can update release-signed builds published on this repository. See [Current status](#-current-status) for the exact scope.

## ✨ What is Tela?

**Tela** is an India-first, English-language Android SMS/MMS app in the making. It is designed around four ideas:

- **Tela Shield** — explainable, on-device spam and fraud checks with India-specific scam patterns, run on real incoming SMS.
- **Tela Vault** — app lock and encrypted local storage/backups (planned with the security milestone; not built yet).
- **Tela Flow** — fast, modern Compose SMS messaging with dual-SIM labels, multipart sending and OTP copy handling.
- **Clean Slate** — permanent deletion with strong confirmation, an optional backup-first step, and no fake undo.

Tela is cellular-first: native SMS over the phone's own network, no Tela account, no cloud inbox and no ads. Updates come straight from this public GitHub repository through GitHub Releases.

## 🚦 Current status

| Area | Status | What is true today |
| --- | :---: | --- |
| Brand, adaptive launcher icons, splash and 2.6 s launch animation | ✅ Done | Vector logo, PNG mipmaps, monochrome themed icon, animated launch overlay |
| Default SMS role setup + runtime permissions | ✅ Implemented | `RoleManager.ROLE_SMS` on Android 10+, `ACTION_CHANGE_DEFAULT` on Android 8–9; SMS, contacts, phone-state and notification permissions |
| Real SMS inbox | ✅ Implemented | Reads `content://sms`, groups threads, contact names when allowed, SIM labels, unread state, search and filters |
| Real SMS sending | ✅ Implemented | `SmsManager` single/multipart send, dual-SIM selection where available, sent/delivery reports while the app process is alive, failed state |
| Real SMS receiving + notifications | ✅ Implemented | `SMS_DELIVER` receiver saves incoming SMS to the provider; notifications with hide-preview and OTP lock-screen masking |
| Tela Shield rule engine | ✅ Done (rules) | Deterministic on-device classifier for the six categories; ML model still planned |
| Clean Slate | ✅ Implemented (SMS/MMS store) | Scope choice, type `DELETE`, optional plain-JSON backup, permanent SMS/MMS deletion from the Telephony provider, app reset |
| GitHub Releases updater | ✅ Implemented | Check, auto-download, optional SHA-256 verification, Android-confirmed install; see [Updater](#-github-releases-updater) |
| Release signing + GitHub Actions | ✅ Configured | CI builds/tests every push; tag workflow builds and publishes the signed APK |
| MMS sending, download and viewing | 🔴 Planned | `WAP_PUSH_DELIVER` receiver shows an honest "not supported yet" notification; MMS is deleted by Clean Slate |
| Blocked/trusted sender overrides | ✅ Local only | Stored in Tela's app-private preferences; blocked senders are dropped before saving and hidden from the inbox |
| Tela Vault encryption and app-lock enforcement | 🔴 Planned | Not built yet; nothing in Settings claims otherwise |
| On-device ML classifier | 🔴 Planned | Will sit behind the existing `ShieldEngine` API |
| Open-source license | 🟡 Planned | Public alpha repository; GPL-3.0 planned from v1.1 (no `LICENSE` file yet) |

**Current limitations in plain words**

- **SMS only:** MMS cannot be downloaded, viewed, sent or auto-downloaded on Wi-Fi yet. Attachment taps explain this.
- **Default SMS app required:** Android only lets the default SMS app read, send and delete real SMS. Until setup is complete, Tela shows a setup card instead of your inbox.
- **Delivery reports are in-process:** sent/delivery ticks come from Android's SMS reports and are remembered while the app process is alive; after a restart, sent messages show as Sent.
- **Plain backups:** Clean Slate backups are unencrypted JSON inside the app's private storage; use backup-first only if you accept that.
- **App lock and Tela Vault encryption are not enforced yet**, and block/trust is local to Tela (other SMS apps will not know about it; unblock by resetting the app for now).
- **Debug builds** can check GitHub Releases and inspect release details, but **cannot install** the production-signed APK in place (Android requires matching package id and signing key).

## 🔄 GitHub Releases updater

The updater is live and points at **[`learnerarchitecture-debug/tela`](https://github.com/learnerarchitecture-debug/tela)**.

```mermaid
%%{init: {'theme':'base','themeVariables':{'primaryColor':'#292EA6','primaryTextColor':'#ffffff','primaryBorderColor':'#101A4E','lineColor':'#10948E','secondaryColor':'#2FE3C8','tertiaryColor':'#FF9A3D'}}}%%
flowchart LR
    A["Tela launch or Settings"] --> B["GET GitHub Releases API"]
    B --> C{"Newer compatible version?"}
    C -- "No" --> D["Up to date / no releases yet"]
    C -- "Yes" --> E["Download APK over HTTPS"]
    E --> F{"SHA-256 present?"}
    F -- "Mismatch" --> G["Delete file and show error"]
    F -- "Matches or absent" --> H["Ready to install"]
    H --> I["Android package installer"]
    I --> J["User confirms install"]

    classDef brand fill:#292EA6,color:#ffffff,stroke:#101A4E,stroke-width:2px;
    classDef teal fill:#10948E,color:#ffffff,stroke:#0A6E69,stroke-width:2px;
    classDef signal fill:#2FE3C8,color:#04302B,stroke:#10948E,stroke-width:2px;
    classDef saffron fill:#FF9A3D,color:#2E1700,stroke:#A6530A,stroke-width:2px;
    class A,B brand;
    class E,H teal;
    class C,F,I signal;
    class D,G,J saffron;
```

- **Checks** the public GitHub Releases API for non-draft releases, including alpha/beta pre-releases.
- **Compares** semantic versions, ignoring the `-debug` build suffix, and picks the highest version tag.
- **Downloads automatically** on launch when *Automatic updates* is enabled, and after a manual check when you have it on. You can turn automatic checks/downloads off in **Settings → Updates & source**.
- **Downloads over HTTPS only**, enforces HTTPS on redirects, saves into app-private `filesDir/updates`, and deletes partial files on failure.
- **Verifies integrity** with GitHub's `sha256:` asset digest when present. Even without a digest, Android refuses an APK signed by a different key.
- **Never installs silently.** Tela opens Android's package installer via `FileProvider` and asks for the "install unknown apps" permission only when needed.
- **Respects build channels.** Debug builds use `app.tela.sms.debug` and the debug key, so they can check releases but not install production APKs in place. Release builds signed with the same release key can update in place.

Full details, security notes and a manual test checklist: **[docs/UPDATES.md](docs/UPDATES.md)** · How to sign and publish: **[docs/RELEASING.md](docs/RELEASING.md)**.

## 🖼️ What is in this increment

- **Brand system** in `branding/`: vector logos, 1024/512/192 px icon exports, brand sheet, 2.6 s / 20 fps launch animation preview, and five storyboard frames.
- **Launcher icon**: adaptive foreground/background, monochrome layer for Android 13+ themed icons, legacy PNG mipmaps.
- **Splash + Compose launch animation**: bubble, tail, threaded `t`, signal dot and wordmark timed to the brand storyboard, handing off to onboarding or the inbox.
- **First-run onboarding** (3 pages): real cellular SMS and dual-SIM, Tela Shield, local-first privacy and source plan.
- **SMS setup**: setup card in Inbox and Settings with default-SMS-app request, runtime permission request and app-settings fallback.
- **Real inbox**: reads `content://sms`, groups messages by thread, shows contact names when allowed, SIM labels, unread badges, category badges, search, filter chips and a new-message dialog.
- **Conversation screen**: real incoming/outgoing SMS bubbles with date/time, delivery ticks (Sending, Sent, Delivered, Failed), OTP copy action, spam/fraud safety banner with reasons, trust/block actions and composer.
- **Sending**: real `SmsManager` send with multipart support, dual-SIM subscription selection where available, default SIM fallback and optimistic status updates.
- **Receiving + notifications**: `SMS_DELIVER` receiver stores incoming SMS in the Telephony provider and posts notifications with hide-preview and OTP lock-screen masking; `WAP_PUSH_DELIVER` shows an honest MMS-not-supported notification.
- **Intent support**: `sms:`/`smsto:` links, share-to-Tela text, and notification taps open the right conversation; quick replies via `RESPOND_VIA_MESSAGE` are handled too.
- **Tela Shield**: on-device rule engine classifies real incoming SMS, with category breakdown, flagged threads, plain-English reasons and reporting guidance (call **1930**, report at **cybercrime.gov.in** or on Chakshu / Sanchar Saathi).
- **Settings**: app card, theme choice, persisted Shield and notification toggles, default-SMS/permission status, **live GitHub updater**, repository links, developer credit and **Clean Slate**.
- **Clean Slate**: delete all conversations from Android's SMS/MMS store or reset the app, optional plain-JSON backup first, type `DELETE` confirmation, no recycle bin and no undo. A failed backup aborts the deletion.
- **Tests**: JVM unit tests for Shield rules, updater logic, sender-key normalization, SMS time formatting and multipart delivery state.

## 🛡️ Tela Shield (on-device rule engine)

`ShieldEngine.kt` classifies every message on-device into one of six categories:

`Personal` · `OTP` · `Transactions` · `Promotions` · `Spam` · `Fraud`

Signals include:

- DLT-style sender headers (for example `JD-BNBANK`, `AD-KALAKRT`) and promotional prefixes such as `AD-`.
- Indian scam patterns: KYC update threats, electricity-bill disconnection, parcel/customs lures, digital arrest/CBI impersonation, loan/processing-fee fraud, part-time job and investment lures, lottery winnings.
- Shortened links and `.apk` install links.
- Requests to share an OTP, PIN or CVV.
- Doorstep delivery codes from registered headers are kept in **Transactions** rather than being flagged as OTP theft.

The classifier is deterministic and runs locally on real incoming SMS each time Tela loads or classifies a message; it does not log or upload message text. A compact on-device ML model for ambiguous messages is planned behind the same API.

## 🇮🇳 India focus

- English UI built for Indian users, `+91` formatting, dual-SIM labels and DLT-style header hints.
- Scam patterns drawn from current Indian fraud reports: KYC/electricity disconnection, parcel/customs, digital arrest, fake loans/jobs, lottery lures.
- Reporting guidance for the national cyber-fraud helpline **1930**, **cybercrime.gov.in**, and **Chakshu** on Sanchar Saathi.
- Tela is an independent app and is not affiliated with TRAI, DoT, or any bank, carrier or government body.

## 🎨 Brand

| Colour | Hex | Use |
| --- | --- | --- |
| ![Midnight](https://img.shields.io/badge/Midnight-101A4E-101A4E?style=flat-square) | `#101A4E` | Deep surfaces, launch backdrop |
| ![Indigo](https://img.shields.io/badge/Indigo-292EA6-292EA6?style=flat-square) | `#292EA6` | Primary brand, logo gradient start |
| ![Teal](https://img.shields.io/badge/Teal-10948E-10948E?style=flat-square) | `#10948E` | Secondary brand, logo gradient end |
| ![Signal](https://img.shields.io/badge/Signal-2FE3C8-2FE3C8?style=flat-square) | `#2FE3C8` | Signal dot, highlights |
| ![Saffron](https://img.shields.io/badge/Saffron-FF9A3D-FF9A3D?style=flat-square) | `#FF9A3D` | Accent, updates, signals |
| ![Paper](https://img.shields.io/badge/Paper-F4F6FC-F4F6FC?style=flat-square) | `#F4F6FC` | Light surfaces |

<div align="center">
  <img src="branding/tela-brand-sheet.png" alt="Tela brand sheet and motion storyboard" width="720" />
  <br />
  <sub>Logo, palette and launch-animation storyboard. Preview GIF: <a href="branding/tela-launch-animation.gif">branding/tela-launch-animation.gif</a></sub>
</div>

## 🧱 Tech stack

- **Language:** Kotlin 2.0.21, JDK 17
- **UI:** Jetpack Compose (BOM `2024.12.01`), Material 3, Compose Animation
- **Architecture:** single-activity Compose app, `AndroidViewModel` state holder, Telephony repository + broadcast receivers/services, GitHub Releases updater
- **Networking:** `HttpURLConnection` over HTTPS only (no third-party HTTP client needed for the updater)
- **Build:** AGP 8.7.3, Gradle 8.9, `minSdk 26` (Android 8.0), `compileSdk` / `targetSdk 35`
- **Package:** `app.tela.sms` (release), `app.tela.sms.debug` (debug)
- **CI/CD:** GitHub Actions — tests, lint and debug APK on every push; signed release APK on `v*` tags

## 🗂️ Project structure

```text
Tela/
├── .github/
│   └── workflows/
│       ├── ci.yml                 # tests, lint, debug APK artifact
│       └── release.yml            # signed APK → GitHub Release on v* tags
├── app/
│   ├── build.gradle.kts           # Compose, signing config, version
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/app/tela/sms/
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/          # models, TelaCategory and ShieldEngine
│       │   │   ├── telephony/     # TelephonyRepository, receivers, notifications, permissions, delivery tracker
│       │   │   ├── ui/            # theme, components, launch, onboarding, SMS setup, inbox, chat, shield, settings
│       │   │   └── updates/       # UpdateManager (GitHub Releases + APK install)
│       │   └── res/               # drawables, notification icon, adaptive icons, splash theme, FileProvider paths, strings
│       └── test/                  # ShieldEngine, UpdateManager and Telephony helper unit tests
├── branding/                      # logo, brand sheet, launch GIF, generator
├── docs/                          # updater, releasing, architecture, testing, roadmap, release notes
├── CHANGELOG.md
├── CONTRIBUTING.md
├── SECURITY.md
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## 🔨 Build and run

Requirements: **JDK 17**, **Android SDK Platform 35** and **Build-Tools 35.0.0**. `local.properties`, `.tooling/` and build outputs are ignored by git.

```powershell
$env:JAVA_HOME = "<path-to-jdk-17>"
$env:ANDROID_HOME = "<path-to-android-sdk>"

# Unit tests (Shield + updater + Telephony helpers)
.\gradlew.bat testDebugUnitTest

# Debug APK -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat assembleDebug

# Android lint
.\gradlew.bat lintDebug
```

Open the `Tela` folder in Android Studio (Ladybug or newer) to run on a device or emulator. The debug build uses application ID `app.tela.sms.debug` so it can sit beside a release install.

**Signed release build (for the updater):**

```powershell
$env:TELA_KEYSTORE_FILE = "C:\keys\tela-release.jks"
$env:TELA_KEYSTORE_PASSWORD = "<store password>"
$env:TELA_KEY_ALIAS = "tela"
$env:TELA_KEY_PASSWORD = "<key password>"
.\gradlew.bat assembleRelease
# -> app\build\outputs\apk\release\app-release.apk
```

Never commit your keystore or passwords. In GitHub Actions, store them as repository secrets — see **[docs/RELEASING.md](docs/RELEASING.md)**.

## 🚀 Publishing an update

1. Bump `versionName` (for example `0.2.0-alpha01`) **and** `versionCode` in [`app/build.gradle.kts`](app/build.gradle.kts).
2. Commit and push to `main`; wait for **CI** to pass.
3. Push a matching tag:

   ```bash
   git tag v0.2.0-alpha01
   git push origin v0.2.0-alpha01
   ```

4. The **Release** workflow validates that the tag matches `versionName`, builds a release-signed APK, and publishes it to GitHub Releases as `tela-<tag>-release.apk` (plus a `.sha256` file).
5. Installed release builds check GitHub on next launch (or via **Settings → Updates & source**) and offer the update. Android always shows the final install confirmation.

> [!NOTE]
> The signing key must stay the same across releases. If the key changes, Android will refuse to update over the old install, and users must uninstall/reinstall manually.

## 📚 Documentation

| Document | What it covers |
| --- | --- |
| [docs/UPDATES.md](docs/UPDATES.md) | Updater design, version rules, channels, security properties, manual test plan |
| [docs/RELEASING.md](docs/RELEASING.md) | Signing key creation, GitHub secrets, tagging, release workflow, verification |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Package layout, Telephony and SMS state flow, current boundaries and roadmap architecture |
| [docs/TESTING.md](docs/TESTING.md) | Device checklist for real SMS setup, inbox, sending, Clean Slate and the updater |
| [docs/ROADMAP.md](docs/ROADMAP.md) | Milestones from alpha SMS to v1.1 open source |
| [CHANGELOG.md](CHANGELOG.md) | Release history and notable changes |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Build, coding conventions, pull-request checklist |
| [SECURITY.md](SECURITY.md) | Reporting vulnerabilities and the current security model |

## 🗺️ Roadmap

1. **Preview + updater (shipped, v0.1.0-alpha01)** — brand, launch animation, Compose UI slice, sample inbox, Shield rule engine, Clean Slate preview, GitHub Releases updater, CI/release workflows.
2. **Real SMS core (current, v0.2.0-alpha01)** — default SMS role, runtime permissions, real Telephony provider inbox, `SmsManager` sending with multipart and dual-SIM selection, incoming SMS receiver, notifications with OTP lock-screen masking, intent handling, permanent SMS/MMS deletion, GitHub Releases updater.
3. **MMS + Tela Vault** — MMS download/view/send and Wi-Fi-only auto-download; encrypted local storage and backups, app lock enforcement (biometric/PIN), secure key handling.
4. **Tela Flow** — optional automation rules and quick actions.
5. **On-device ML** — compact classifier for ambiguous messages behind `ShieldEngine`, with explainable reasons preserved.
6. **v1.0** — private pre-release. **v1.1** — open source under GPL-3.0 (license file to be added after confirmation).

## 🔐 Security and privacy (today)

- Real SMS is read from and written to Android's Telephony provider on the device; Tela has no server and no cloud sync.
- The updater talks only to `api.github.com` and GitHub release asset URLs over HTTPS; cleartext traffic is disabled in the manifest.
- Downloaded APKs stay in app-private storage and are shared only through a narrow `FileProvider` path (`files/updates/`).
- The updater does not upload message content or device identifiers; GitHub receives standard HTTP request metadata.
- Tela has **no analytics, ads or cloud sync**. OTP lock-screen masking and hide-preview notifications are implemented for SMS notifications.
- **Not yet true:** MMS download/viewing/sending, app lock, Tela Vault encrypted storage, encrypted backups, ML classification. Clean Slate backups are plain unencrypted JSON in app-private storage, and blocked/trusted sender lists are local app-private preferences. Do not treat this alpha as a hardened secure messenger yet.

## 📄 License

**No license file has been added yet.** The repository is publicly visible as an alpha pre-release, but no open-source license is granted until **GPL-3.0** is adopted for **v1.1**. Until then, all rights are reserved. Tela v1.0 remains a pre-release.

## 🙏 Credits

- Designed and developed by **Ayush Gupta**.
- Built with [Jetpack Compose](https://developer.android.com/jetpack/compose), [Kotlin](https://kotlinlang.org/) and [Material 3](https://m3.material.io/).
- Brand assets generated with Python + Pillow by `branding/generate_brand_assets.py`.

---

<div align="center">

**Tela — Private texting, made for India.**

**Developed by Ayush Gupta.**

</div>
