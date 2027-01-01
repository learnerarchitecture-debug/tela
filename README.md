<div align="center">

<img src="branding/tela-icon-512.png" alt="Tela app icon" width="132" />

# Tela

**Private texting, made for India.**

[![CI](https://github.com/learnerarchitecture-debug/tela/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/learnerarchitecture-debug/tela/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/learnerarchitecture-debug/tela?include_prereleases&sort=semver&display_name=tag&style=for-the-badge&label=release&color=292EA6)](https://github.com/learnerarchitecture-debug/tela/releases)
[![Status](https://img.shields.io/badge/status-3.1.0-2FE3C8?style=for-the-badge)](https://github.com/learnerarchitecture-debug/tela/releases)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-10948E?style=for-the-badge&logo=android&logoColor=white)](#-build-and-run)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-292EA6?style=for-the-badge&logo=kotlin&logoColor=white)](#-tech-stack)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-10948E?style=for-the-badge&logo=jetpackcompose&logoColor=white)](#-tech-stack)
[![License](https://img.shields.io/badge/license-GPL--3.0-10948E?style=for-the-badge&logo=gnu&logoColor=white)](#-license)
[![Stars](https://img.shields.io/github/stars/learnerarchitecture-debug/tela?style=for-the-badge&color=2FE3C8)](https://github.com/learnerarchitecture-debug/tela/stargazers)
[![Issues](https://img.shields.io/github/issues/learnerarchitecture-debug/tela?style=for-the-badge&color=FF9A3D)](https://github.com/learnerarchitecture-debug/tela/issues)

**Developed by Ayush Gupta.**

</div>

---

> [!IMPORTANT]
> **Tela 3.1.0 with real SMS.** After you set Tela as your **default SMS app** and allow SMS permissions, Tela reads your real inbox, sends and receives SMS, sends picture messages (MMS) with up to 10 photos, and permanently deletes SMS/MMS from Android's Telephony store. **Incoming MMS cannot be fetched from your carrier** — the WAP push only carries a retrieve URL — so Tela posts an honest notification, and MMS already stored on the phone displays. There is no trained ML model. **App lock (PIN + biometric), Vault key rotation, per-category and per-conversation notification masking, Tela Vault encryption, encrypted Clean Slate backups, adaptive on-device Shield learning, Flow automation (rules, templates, editable recurring scheduled sends, archiving, per-contact DND, auto-clean, digests), persistent SMS delivery status, the offline link checker, multi-photo MMS, scheduled-send reboot re-arm, launcher shortcuts, spending trends, budget alerts, ledger corrections, regional reply samples and national-holiday quiet mode are implemented** — SMS history itself still lives in Android's system Telephony store, which Tela does not encrypt. Clean Slate backups are AES-256-GCM encrypted `.tela` files in app-private storage. The **signed update channel is implemented** and can update release-signed builds from this repository's releases. See [Current status](#-current-status) for the exact scope.

## ✨ What is Tela?

**Tela** is an India-first, English-language Android SMS/MMS app in the making. It is designed around four ideas:

- **Tela Shield** — explainable, on-device spam and fraud checks with India-specific scam patterns, bounded behavioural learning from your own Trust / Not spam / Block / reply choices, and an offline link checker that warns you (Likely phishing / Looks like spam / Looks genuine) before an incoming SMS link opens. No cloud and no message-text logging.
- **Tela Vault** — app lock (PIN + optional device screen lock), Android Keystore AES-256-GCM encryption for local app data and Clean Slate backups, and an unlock lockout for repeated wrong PINs.
- **Tela Flow** — fast Compose SMS messaging with dual-SIM labels, multipart encoding counters, encrypted drafts, conversation pin/mute/archive, persistent delivery status (Sending / Sent / Delivered / Not delivered), retry failed sends, OTP auto-cleanup, quiet hours, notification quick actions and inline reply; Flow 2.0 adds templates, scheduled send, per-contact DND, auto-clean by age, a daily digest and user-defined if/then rules (including optional auto-reply).
- **Clean Slate** — permanent deletion with strong confirmation, selective cleanup scopes, an encrypted backup-first step and restore with duplicate skipping; no fake undo.

Tela is cellular-first: native SMS over the phone's own network, no Tela account, no cloud inbox and no ads. Updates come from the project's signed release channel through the update card in Settings.

## 🚦 Current status

| Area | Status | What is true today |
| --- | :---: | --- |
| Brand, adaptive launcher icons, splash and 2.6 s launch animation | ✅ Done | Vector logo, PNG mipmaps, monochrome themed icon, animated launch overlay |
| Default SMS role setup + runtime permissions | ✅ Implemented | `RoleManager.ROLE_SMS` on Android 10+, `ACTION_CHANGE_DEFAULT` on Android 8–9; SMS, contacts, phone-state and notification permissions |
| Real SMS inbox | ✅ Implemented | Reads `content://sms`, groups threads, contact names when allowed, SIM labels, unread state, search and filters |
| Real SMS sending | ✅ Implemented | `SmsManager` single/multipart send, dual-SIM selection where available, encoding/parts counter |
| SMS delivery status | ✅ Implemented (v2.0.0-alpha05) | Outgoing bubbles show **Sending…**, **Sent · awaiting delivery report**, **Delivered · time**, **Not delivered** (carrier reason + Resend) or **Not sent** (reason + Retry). Carrier sent/delivery reports are persisted encrypted across restarts, multipart-aware, pruned with deleted messages |
| Read receipts | 🔴 Not possible for SMS | Standard SMS has no read-receipt protocol; Tela never shows a fake "Read" status |
| Real SMS receiving + notifications | ✅ Implemented | `SMS_DELIVER` receiver saves incoming SMS to the provider; MessagingStyle notifications with hide-preview, OTP lock-screen masking and Mark read / Delete / Not spam actions; inline Reply appears only for numeric phone numbers with Personal messages |
| Link previews (on-device) | ✅ Implemented (v2.0.0-alpha04) | Detects `http(s)://`, `www.` and common bare domains inside message bubbles; links are tappable and the first link shows a domain/URL card. No remote metadata is fetched |
| Link checker (Tela Shield) | ✅ Implemented (v2.0.0-alpha06) | Incoming SMS links are checked offline before opening: Likely phishing / Looks like spam / Looks genuine with reasons and a warning dialog (Stay safe / Open anyway). Brand impersonation against official domains, raw IP, punycode, `@` disguise, `.apk`/`.exe`, shorteners, risky TLDs, sensitive URL words and scam/promo wording. Never fetches the site; no cloud blocklist |
| Tela Shield rules + adaptive learning | ✅ Implemented | Explainable on-device rules, link/DLT risk analysis, and a bounded encrypted behavioural profile learned from Trust / Not spam / Block / reply choices; no trained ML model yet |
| Tela Vault encryption | ✅ Implemented (app data) | Blocked/trusted senders, drafts, thread preferences, Shield learning, PIN hash/salt and Clean Slate backups are encrypted at rest with Android Keystore AES-256-GCM; SMS history stays in the system Telephony store, unencrypted by Tela |
| App lock | ✅ Implemented | 4–6 digit salted PBKDF2 PIN hash, 5-attempt 30s lockout, instant/1/5/15 min auto-lock, optional Android device screen-lock unlock, `FLAG_SECURE` while enabled |
| Tela Flow | ✅ Implemented | Encrypted drafts, OTP auto-delete after 5/15/30/60 min, quiet hours with trusted-sender override, thread pin/mute, failed-message retry |
| Flow 2.0 automation | ✅ Implemented (v2.0.0-alpha04) | Encrypted templates (composer insert + Settings CRUD), scheduled send with inexact alarms and resume catch-up, archiving + Archived filter, per-contact DND with trusted bypass, auto-clean by age/category (Personal never touched), daily count-only digest, and if/then rules (relabel, archive, mute, block, trust, notify, auto-reply, delete) with cooldowns. Auto-reply is off by default, waits ≥60 min, skips company headers/blocked/STOP/auto-reply text, and requires default-SMS role |
| Clean Slate | ✅ Implemented | Delete all, OTP-only, spam/fraud/promotions-only or reset app; encrypted backup-first; restore latest backup with duplicate skip; type `DELETE` to confirm |
| Encrypted backup export / import | ✅ Implemented (v2.0) | Export an AES-256-GCM `.tela` to a user-chosen file (device-bound, or passphrase-protected for portability); import/restore with duplicate skip |
| Security health + clipboard guard | ✅ Implemented (v2.0) | Settings dashboard audits app lock, notification hiding, OTP masking, Shield and backup state with a score and one-tap fixes; clipboard OTP guard auto-clears copied codes |
| Signed update channel | ✅ Implemented | Automatic check + download on launch, 6-hour resume recheck, manual check, optional SHA-256 verification, Android-confirmed install; update UI uses neutral wording without naming the hosting platform |
| Release signing + release workflow | ✅ Local manual releases | CI runs tests/lint and builds a debug APK; signed releases are built and published manually with the project keystore (the tag workflow exists but needs `TELA_*` signing secrets and is not relied on) |
| MMS sending | ✅ Implemented (v3.1.0-alpha05) | Real MMS composed on-device (WAP PDU) and uploaded through the system MMS service: up to 10 photos, each compressed to fit carrier limits; Sending / Sent / Failed only — never Delivered or Read; failed MMS can be retried from stored parts |
| Incoming MMS | 🟡 Notification only | The WAP push carries a retrieve URL, not content, so Tela cannot fetch incoming MMS from the carrier; an honest notification is posted and MMS already stored on the phone displays |
| Group MMS labelling | ✅ Implemented (v3.1.0-alpha05) | An MMS with more than one participant is labelled "Group picture message"; per-contact SIM stays the routing rule |
| Blocked/trusted sender overrides | ✅ Encrypted local only | Stored in encrypted app-private storage with a Manage senders dialog (unblock/remove trust); blocked senders are dropped before saving and hidden from the inbox |
| Security core 3.1 | ✅ Implemented (v3.1.0-alpha04) | Vault key rotation, lock-on-minimize and lock-on-notification-open, per-category/per-thread notification preview masking, Ledger privacy lock, re-auth for sensitive actions, clipboard lifecycle controls, "Lock Tela" panic action, count-only break-in log |
| UI refresh + accessibility | ✅ Implemented (v3.1.0-alpha03/06) | Denser inbox rows, contact-photo avatars, sticky date separators, full-screen photo viewer, richer composer, split OTP/transaction notification channels, Archive notification action, launcher shortcuts, reduced-motion support |
| Messaging completion | ✅ Implemented (v3.1.0-alpha05) | Multi-photo MMS, editable scheduled messages with daily/weekly recurrence, reboot re-arm for scheduled sends, reminders, digests and backups |
| Tela Ledger | ✅ Implemented (v3.0+, extended v3.1.0-alpha07) | SMS-parsed spending view with budgets, recurring charges, bills, refunds, unusual spends, spending trends, opt-in budget alerts and reversible corrections; never links banks or moves money |
| India-first extras | ✅ Implemented (v3.1.0-alpha08) | Regional reply samples (Hindi, Marathi, Tamil, Telugu, Bengali, Gujarati, Kannada) importable into Templates; opt-in national-holiday quiet mode for the three fixed national holidays |
| On-device ML classifier | 🔴 Planned | Adaptive token/sender scoring is statistical and explainable; a trained compact model behind `ShieldEngine` is still planned |
| Open-source license | ✅ GPL-3.0 | `LICENSE` (GNU GPL v3) added with 3.1.0, as documented since the early alpha line |

**Current limitations in plain words**

- **MMS is send-only from the carrier's point of view:** Tela composes and sends real MMS (up to 10 photos, compressed on this phone), but incoming MMS cannot be fetched from the carrier — the WAP push only carries a retrieve URL — so Tela posts an honest notification, and MMS already stored on the phone displays. Non-photo attachments (audio, vCard, location) are refused with a clear reason.
- **Default SMS app required:** Android only lets the default SMS app read, send and delete real SMS. Until setup is complete, Tela shows a setup card instead of your inbox.
- **System SMS store is not Tela-encrypted:** messages stay in Android's Telephony provider so other default-SMS swaps keep working. Tela encrypts its own settings, drafts, learning profile, thread preferences, PIN material and backups.
- **Delivery status needs your carrier's report:** Tela shows Sending…, Sent (awaiting delivery report), Delivered with the time, or Not delivered with the carrier's reason, and keeps that status encrypted across restarts. Confirmation only happens when your carrier/network returns a delivery report; if it does not, the message stays "Sent". **Read receipts are not possible for standard SMS** — SMS has no read-receipt signal, so Tela never claims a message was read. Older outgoing messages from before this update show "Sent" because no report was tracked for them.
- **Backups are device-bound by default:** `.tela` backups use this phone's Keystore key unless you set a passphrase (PBKDF2 + AES-256-GCM). You can now **export** an encrypted backup to a file you choose and **import** it back; internal Clean Slate backups and restore stay inside Tela's app-private storage.
- **App lock scope:** a local Tela PIN, optional fingerprint/face unlock through `androidx.biometric` when enrolled, and optional Android device screen-lock confirmation. While enabled, screenshots and recents previews are blocked with `FLAG_SECURE`; marking one thread "secure" additionally hides its inbox preview. Forgetting the PIN requires clearing app data.
- **Automation timing is best-effort:** scheduled sends, daily digest, OTP auto-delete and auto-clean use inexact Android alarms, so Doze or a reboot can delay them; Tela catches up when it next opens. Rules act only on SMS delivered to Tela while it is the default SMS app, and rules/templates never sync anywhere.
- **Auto-reply is a real SMS:** off unless enabled on a rule, can incur carrier charges, waits at least 60 minutes between replies per rule, skips company headers, blocked senders, STOP and auto-reply text, and does not retry failures.
- **Link cards are URL-only:** they show the domain and URL; Tela does not fetch remote page titles or images.
- **Link check is offline heuristics, not a guarantee:** Tela Shield inspects the link text and message wording on your phone without opening, resolving or fetching the website, and has no cloud blocklist. "Looks genuine" means no strong phishing or spam signals were found, not that the site is proven safe. Shortened links cannot be resolved offline; brand impersonation covers only the bundled official-domain list. Links in messages you sent yourself open directly.
- **Behavioural learning is not ML:** Shield adjusts bounded sender/token weights from your feedback and explains them; hard fraud signals still win. A trained model is planned.
- **Debug builds** can check the update channel and inspect releases, but **cannot install** the production-signed APK in place (Android requires matching package id and signing key).

## 🔄 Updates

The updater points at this repository's signed release channel.

```mermaid
%%{init: {'theme':'base','themeVariables':{'primaryColor':'#292EA6','primaryTextColor':'#ffffff','primaryBorderColor':'#101A4E','lineColor':'#10948E','secondaryColor':'#2FE3C8','tertiaryColor':'#FF9A3D'}}}%%
flowchart LR
    A["Tela launch, resume or Settings"] --> B["Signed update channel API"]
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

- **Checks** the signed update channel for non-draft releases, including alpha/beta pre-releases.
- **Compares** semantic versions, ignoring the `-debug` build suffix, and picks the highest version tag.
- **Downloads automatically** on launch when *Automatic updates* is enabled, rechecks after 6 hours on resume when unlocked, and after a manual check when you have it on. You can turn automatic checks/downloads off in **Settings → Updates & source**.
- **Downloads over HTTPS only**, enforces HTTPS on redirects, saves into app-private `filesDir/updates`, and deletes partial files on failure.
- **Verifies integrity** with the release asset's `sha256:` digest when present. Even without a digest, Android refuses an APK signed by a different key.
- **Never installs silently.** Tela opens Android's package installer via `FileProvider` and asks for the "install unknown apps" permission only when needed.
- **Respects build channels.** Debug builds use `app.tela.sms.debug` and the debug key, so they can check releases but not install production APKs in place. Release builds signed with the same release key can update in place.
- **Neutral update wording:** the in-app update card says "signed update channel" and "View release page" without naming the hosting provider; the backend transport is documented in [docs/UPDATES.md](docs/UPDATES.md).

Full details, security notes and a manual test checklist: **[docs/UPDATES.md](docs/UPDATES.md)** · How to sign and publish: **[docs/RELEASING.md](docs/RELEASING.md)**.

## 🖼️ What is in 3.1.0

The 3.1 line shipped as eight increments (`3.1.0-alpha01` … `alpha08`) and is stabilised as `3.1.0`:

- **Updates and release notes** (alpha01): new-release popup with version/size/notes, opt-in automatic downloads with a Wi-Fi-only default, pause/resume/cancel, one-tap install (Android always confirms), bundled offline what's new, Stable/Early-access channels.
- **Safe delete** (alpha02): local Trash with Undo and restore, inbox multi-select bulk actions, smart selection (all/from-sender/by-category/by-type/by-date), clear delete confirmations, duplicate cleanup, encrypted category tags, auto-clean for any category.
- **UI refresh pass 1** (alpha03): denser inbox rows, system contact-photo avatars, sticky date separators, full-screen zoomable MMS photo viewer with share/save, quick-reply strip and emoji row in the composer, unread badge on the Messages tab.
- **Security core** (alpha04): Vault key rotation, lock-on-minimize and lock-on-notification-open, per-category/per-thread notification preview masking, Ledger privacy lock, re-auth for sensitive actions, clipboard lifecycle controls, "Lock Tela" panic action, count-only break-in log, expanded Security health.
- **Messaging completion** (alpha05): multi-photo MMS (up to 10 photos, on-device compress-to-fit), editable scheduled messages with daily/weekly recurrence, reboot re-arm for scheduled sends, group picture-message labelling, honest MMS status (Sent/Failed only).
- **Notifications, platform and accessibility** (alpha06): split OTP/transaction notification channels, Archive notification action, launcher shortcuts (New message, Search messages), full boot re-arm for reminders/digests/backups, reduced-motion support, accessibility label audit.
- **Shield and Ledger incremental** (alpha07): spending trends, opt-in budget threshold alerts (80%/100%, once per state per month), reversible ledger corrections (category override, "not a transaction").
- **India-first** (alpha08): regional reply samples in seven Indian languages importable into Templates; opt-in national-holiday quiet mode for the three fixed national holidays.
- **License**: GPL-3.0 adopted with 3.1.0.
- **Tests**: 384 JVM unit tests covering Shield rules and adaptive learning, link/DLT signals, link checker, SMS encoder and signature, quiet hours, PIN/backup crypto and rotation, backup format, updater and channel policy, delivery status, inline-reply policy, Telephony helpers, MMS PDU composition and routing, scheduled-send recurrence and JSON compatibility, notification routing, trends, budget alerts, ledger corrections, holidays and sample data. Instrumented tests compile; real-device runs are tracked in [docs/DEVICE_TEST_MATRIX.md](docs/DEVICE_TEST_MATRIX.md).

## 🛡️ Tela Shield (on-device rules + adaptive learning)

`ShieldEngine.kt` classifies every message on-device into one of six categories:

`Personal` · `OTP` · `Transactions` · `Promotions` · `Spam` · `Fraud`

Signals include:

- DLT-style sender headers (for example `JD-BNBANK`, `AD-KALAKRT`), brand hints and promotional prefixes such as `AD-`.
- Indian scam patterns: KYC update threats, electricity-bill disconnection, parcel/customs lures, digital arrest/CBI impersonation, loan/processing-fee fraud, part-time job and investment lures, lottery winnings.
- Link risk analysis: shortened links, unencrypted HTTP links, raw IP hosts, punycode domains, risky TLDs and `.apk` install links.
- Requests to share an OTP, PIN or CVV.
- Doorstep delivery codes from registered headers are kept in **Transactions** rather than being flagged as OTP theft.

On top of the rules, `AdaptiveShieldProfile` stores bounded on-device sender counters and token weights derived from your **Trust**, **Not spam**, **Block**, reply and send behaviour. The profile contains no full message bodies, lives encrypted in `SecureStore`, and produces plain-English reasons such as "You trust this sender" or "Matches language you marked as spam". A single choice cannot mark every message as spam, and hard fraud signals such as shortened links, APK links or OTP-sharing requests still override learned trust. You can clear learned behaviour from the Shield tab.

The classifier runs locally and does not log or upload message text. A trained compact ML model for ambiguous messages remains planned behind the same `ShieldEngine` API; behavioural learning is statistical and rule-based, not ML.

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
│       │   │   ├── data/          # models, categories, ShieldEngine, AdaptiveShield, LinkRiskAnalyzer, LinkShield, DltHeader, SmsEncoder
│       │   │   ├── security/      # SecureStore, DeviceKeyCrypto, BackupCrypto, BackupCodec, BackupFormat, PinHasher, AppLockStore
│       │   │   ├── telephony/     # TelephonyRepository, receivers, notifications, permissions, FlowAutomation, DraftStore, ThreadPrefs, QuietHours, ShieldLearning
│       │   │   ├── ui/            # theme, components, launch, onboarding, SMS setup, inbox, chat, shield, settings, security (AppLockScreen)
│       │   │   └── updates/       # UpdateManager (signed update channel + APK install)
│       │   └── res/               # drawables, notification icon, adaptive icons, splash theme, FileProvider paths, strings
│       └── test/                  # Shield/adaptive tests, crypto/backup/PIN tests, encoder/quiet-hours tests, updater and Telephony helpers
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

# Unit tests (Shield + adaptive learning + security + updater + Telephony helpers)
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

1. Bump `versionName` (for example `0.3.0-alpha01`) **and** `versionCode` in [`app/build.gradle.kts`](app/build.gradle.kts).
2. Commit and push to `main`; wait for **CI** to pass.
3. Push a matching tag:

   ```bash
   git tag v0.3.0-alpha01
   git push origin v0.3.0-alpha01
   ```

4. The **Release** workflow validates that the tag matches `versionName`, builds a release-signed APK, and publishes it to the release channel as `tela-<tag>-release.apk` (plus a `.sha256` file).
5. Installed release builds check for updates on next launch (or via **Settings → Updates & source**) and offer the update. Android always shows the final install confirmation.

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
| [docs/V2_ROADMAP.md](docs/V2_ROADMAP.md) | v2.0 master plan, shipped increments and remaining phases (MMS, AI Shield, Tela Ledger, polish) |
| [docs/V3_ROADMAP.md](docs/V3_ROADMAP.md) | v3.0 feature proposals: core messaging, Shield 3.0, Vault 3.0, Ledger 2.0, India-first extras, platform polish and honest non-goals |
| [docs/V3_1_ROADMAP.md](docs/V3_1_ROADMAP.md) | v3.1 plan: increments, shipped status and honest limits |
| [docs/DEVICE_TEST_MATRIX.md](docs/DEVICE_TEST_MATRIX.md) | Real-device test matrix for carrier SMS/MMS, notifications, scheduling, shortcuts and security |
| [CHANGELOG.md](CHANGELOG.md) | Release history and notable changes |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Build, coding conventions, pull-request checklist |
| [SECURITY.md](SECURITY.md) | Reporting vulnerabilities and the current security model |

## 🗺️ Roadmap

1. **Preview + updater (shipped, v0.1.0-alpha01)** — brand, launch animation, Compose UI slice, sample inbox, Shield rule engine, Clean Slate preview, updater, CI/release workflows.
2. **Real SMS core (shipped, v0.2.0-alpha01)** — default SMS role, runtime permissions, real Telephony provider inbox, `SmsManager` sending with multipart and dual-SIM selection, incoming SMS receiver, notifications with OTP lock-screen masking, intent handling, permanent SMS/MMS deletion.
3. **Security + adaptive Shield + Flow (shipped, v0.3.0-alpha01/02)** — Tela Vault encryption, app lock, encrypted Clean Slate backups and restore, adaptive on-device Shield learning, link/DLT risk analysis, encrypted drafts, OTP auto-delete, quiet hours, notification quick actions, thread pin/mute, retry failed sends, sender management, neutral updater wording and periodic resume checks.
4. **v2.0 (in progress)** — a phased major update (see [docs/V2_ROADMAP.md](docs/V2_ROADMAP.md)):
   - **Phase 1 — Vault 2.0 + search (complete):** encrypted backup export/import, clipboard OTP guard and Security Health Dashboard in `2.0.0-alpha01`; biometric app lock and per-thread secure in `2.0.0-alpha02`; per-category lock remains an optional future item.
   - **Phase 2 — Flow 2.0 automation (complete, `2.0.0-alpha04`):** if/then rules, rule-based auto-reply, templates, scheduled send, archiving, per-contact DND, auto-clean by age and daily digest. `2.0.0-alpha03` shipped modern MessagingStyle notifications; `2.0.0-alpha04` also adds inline reply (phone numbers only) and on-device link previews.
   - **Delivery status (complete, `2.0.0-alpha05`):** persistent encrypted sent/delivery reports under each outgoing bubble — Sending…, Sent · awaiting delivery report, Delivered · time, Not delivered with reason + Resend, Not sent with reason + Retry. Read receipts are not possible for standard SMS and are never faked.
   - **Tela Shield link checker (complete, `2.0.0-alpha06`):** offline phishing/spam/genuine check with warning dialog and reasons before any incoming SMS link opens; inline Shield badge on link cards; official-domain trust list; never fetches the website.
   - **Phase 3 — MMS + core (`2.0.0-alpha07`):** real MMS send/receive/view/group, contact cards, per-contact SIM, on-device translation.
   - **Phase 4 — AI Shield + Ledger (`2.0.0-alpha08`):** on-device ML model, offline scam blocklist, one-tap 1930 reporting, sender-spoofing checks, **Tela Ledger** spending insights.
   - **Phase 5 — polish (2.0.0):** Material You, widget, Quick Settings tiles, accessibility, localization.
5. **v2.0.0 stable + v3.x** — v2.0 shipped through its alpha line; **v3.0** added the Ledger, Shield 3.0 and Vault 3.0 work; **v3.1.0 (this release)** ships updates and release notes, secure delete, UI refresh, the security core, messaging completion, notifications/platform/accessibility, the Ledger incremental and India-first extras. **GPL-3.0 is adopted with 3.1.0.** The v3.1 plan and its honest limits live in [docs/V3_1_ROADMAP.md](docs/V3_1_ROADMAP.md).

## 🔐 Security and privacy (today)

- Real SMS is read from and written to Android's Telephony provider on the device; Tela has no server and no cloud sync. That system store is not encrypted by Tela.
- Tela's own local sensitive data — blocked/trusted senders, drafts, thread pin/mute/secure/archived preferences, Shield learning profile, app-lock PIN hash/salt, Flow templates/scheduled sends/reminders/contact DND/rules/category overrides, budget alert state, ledger corrections, SMS delivery records and Clean Slate backups — is encrypted with Android Keystore AES-256-GCM via `SecureStore`/`DeviceKeyCrypto`. Vault key rotation re-encrypts everything under a fresh key. Legacy plaintext sender prefs and legacy plain-JSON backups are removed/migrated on upgrade.
- Clean Slate backups use AES-256-GCM `.tela` envelopes; choose an optional passphrase (PBKDF2-HMAC-SHA256 + random salt) instead of the device-bound Keystore key. Clean Slate backups stay in app-private `files/backups/`; you can also export an encrypted `.tela` copy to a file you choose and import it back from Settings → Backup & restore.
- App lock uses a salted PBKDF2-HMAC-SHA256 PIN hash with a 5-attempt/30-second lockout, optional auto-lock timer and optional Android device screen-lock confirmation. While enabled, `FLAG_SECURE` blocks screenshots and recents previews; `filterTouchesWhenObscured` mitigates tapjacking.
- Shield's adaptive profile stores only sender counters and word weights derived from feedback, never full message bodies, and nothing is uploaded.
- The updater talks only to `api.github.com` and the release asset URLs over HTTPS; cleartext traffic is disabled in the manifest. Downloaded APKs stay in app-private storage and are shared only through a narrow `FileProvider` path (`files/updates/`). The updater does not upload message content or device identifiers; the hosting service receives standard HTTP request metadata.
- Tela has **no analytics, ads or cloud sync**.
- **Not yet true:** incoming MMS retrieval from the carrier, a trained ML classifier, on-device translation, duress PIN, Wear OS, certificate pinning, read receipts (standard SMS has no read-receipt protocol), and protection against a compromised or rooted device. MMS sending is implemented; incoming MMS is notification-only. Link previews and the Tela Shield link checker never fetch remote metadata or open the website. App lock protects the Tela UI; it does not encrypt the system SMS database.

## 📄 License

**GNU General Public License v3.0.** Tela 3.1.0 is released under the **GPL-3.0** — see [LICENSE](LICENSE). This adopts the license documented since the early alpha line. Copyright (C) 2027 Ayush Gupta. Tela is distributed in the hope that it will be useful, but **WITHOUT ANY WARRANTY**; see the license for the exact terms.

## 🙏 Credits

- Designed and developed by **Ayush Gupta**.
- Built with [Jetpack Compose](https://developer.android.com/jetpack/compose), [Kotlin](https://kotlinlang.org/) and [Material 3](https://m3.material.io/).
- Brand assets generated with Python + Pillow by `branding/generate_brand_assets.py`.

---

<div align="center">

**Tela — Private texting, made for India.**

**Developed by Ayush Gupta.**

</div>
