# Changelog

All notable changes to Tela are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow semantic
versioning with pre-release tags such as `0.2.0-alpha01`.

## [Unreleased]

### Added

- Public preview repository at `learnerarchitecture-debug/tela`.
- Documentation set: updater guide, releasing guide, architecture, testing checklist,
  roadmap, contributing, security policy and release notes.
- GitHub Actions CI (tests, lint, debug APK artifact) and signed release workflow.
- Release signing configuration driven by `TELA_*` environment variables.

## [0.2.0-alpha01] — 2026-12-19

First alpha with **real SMS**. Tela must be set as the default SMS app and granted SMS
permissions before the inbox loads.

### Added

- **Default SMS role setup:** `RoleManager.ROLE_SMS` request on Android 10+ and
  `ACTION_CHANGE_DEFAULT` on Android 8–9, plus runtime permission request for SMS,
  MMS/WAP-push receive, phone state, contacts and notifications (Android 13+).
- **SMS setup card** in Inbox and Settings with role/permission status, request buttons
  and an App settings fallback.
- **Real SMS inbox:** reads Android's `content://sms` provider on a background thread,
  groups threads, resolves contact names when allowed, shows SIM labels, unread counts,
  search, filters and real empty/loading states.
- **Real sending:** `SmsManager` single and multipart send, dual-SIM subscription
  selection where available, sent/failed provider status, in-process sent/delivery
  reports with Sending/Sent/Delivered/Failed ticks, and clear failure notices.
- **Real receiving:** exported `SMS_DELIVER` receiver (`BROADCAST_SMS`) saves incoming
  SMS to the Telephony provider, applies local blocked senders, triggers UI refresh and
  posts notifications.
- **Notifications:** SMS and MMS channels, hide-preview and OTP lock-screen masking
  settings persisted in app-private preferences, and thread-opening notification taps.
- **Required default-SMS-app components:** `WAP_PUSH_DELIVER` receiver with an honest
  MMS-not-supported notification, `RESPOND_VIA_MESSAGE` quick-reply service, and
  `SENDTO`/`SEND` intent filters for `sms:`/`smsto:`/`mms:`/`mmsto:` links and shared text.
- **Tela Shield on real SMS:** deterministic on-device classification of incoming
  messages and existing inbox rows, with local trust/block overrides (blocked senders
  are dropped on arrival; trust suppresses spam/fraud flags).
- **Real Clean Slate:** permanently deletes all SMS and MMS rows from the Telephony
  provider, with optional unencrypted plain-JSON backup first, typed `DELETE`
  confirmation and app reset of preferences/overrides. Asynchronous result handling
  prevents blocking the UI.
- **Unit tests** for sender-key normalization, SMS time/date formatting and multipart
  delivery-state transitions (29 tests total).
- **Docs:** README, architecture, roadmap, testing, security and changelog updated for
  real SMS and current limitations.

### Known limitations

- MMS download, viewing and sending are **not implemented**; incoming MMS only shows a
  notification, and MMS is not rendered in the inbox.
- Delivery reports are kept in process memory; after a process restart outgoing messages
  show as Sent.
- Block/trust overrides are local to Tela and there is no unblock UI yet (app reset
  clears them).
- Clean Slate backups are plain unencrypted JSON in app-private storage.
- App lock and Tela Vault encryption are not implemented.
- The classifier remains a deterministic rule engine; the ML model is planned.
- No open-source license file yet; GPL-3.0 is planned from v1.1.
- Debug builds can check updates but cannot install production-signed release APKs.

## [0.1.0-alpha01] — 2026-12-19

First runnable preview slice. **Not a working SMS app yet.**

### Added

- **Brand system** in `branding/`: vector logo, icon exports, brand sheet, 2.6 s launch
  animation GIF and storyboard frames.
- **Android app scaffold**: Kotlin 2.0.21, Jetpack Compose BOM 2024.12.01, Material 3,
  AGP 8.7.3, Gradle 8.9, `minSdk 26`, `targetSdk 35`, package `app.tela.sms`.
- **Adaptive launcher icon** with foreground/background, monochrome layer and legacy PNG
  mipmaps.
- **Splash + Compose launch animation** with animated bubble, tail, threaded `t`,
  crossbar, saffron signal dot and wordmark.
- **Onboarding** with three pages covering cellular-first SMS/MMS and dual-SIM, Tela
  Shield, and the local-first preview/security plan.
- **Preview inbox** with sample Indian conversations, search, filter chips, unread
  badges, SIM labels and new-message sheet.
- **Conversation screen** with bubbles, delivery ticks, OTP copy action, explainable
  spam/fraud safety banner, trust/block actions and composer.
- **Tela Shield** on-device deterministic rule engine for Personal, OTP, Transactions,
  Promotions, Spam and Fraud, with DLT-style header handling, Indian scam patterns,
  explanation reasons and reporting guidance (1930, cybercrime.gov.in, Chakshu / Sanchar
  Saathi).
- **Clean Slate** permanent deletion flow: choose all conversations or reset app, optional
  backup-first JSON snapshot in app-private storage, type `DELETE` to confirm, no undo.
- **GitHub Releases updater**: checks the public repository, selects non-draft releases
  and highest semantic version, supports pre-releases, auto-downloads over HTTPS, verifies
  optional SHA-256 digest, and opens Android's package installer through a scoped
  FileProvider. Android always asks the user to confirm installation.
- **Settings** with theme choice, Shield/notification/MMS/app-lock preview toggles,
  updater card, repository links, developer credit and Clean Slate.
- **Unit tests** for the Shield rule engine and updater version/release parsing logic.
- **Documentation**: README with preview scope, build steps, roadmap and honest
  limitations; plus `docs/` guides.

### Known limitations

- Real SMS/MMS read, send, receive and delete are **not implemented**. The inbox uses
  sample data.
- Tela cannot become the default SMS app yet.
- App lock and notification masking toggles are not enforced.
- Tela Vault encryption and encrypted backups are planned; Clean Slate backups are plain
  JSON in app-private storage.
- The classifier is a deterministic rule engine; an on-device ML model is planned.
- No open-source license file yet; GPL-3.0 is planned from v1.1.
- Debug builds can check updates but cannot install production-signed release APKs.

[Unreleased]: https://github.com/learnerarchitecture-debug/tela/compare/v0.2.0-alpha01...HEAD
[0.2.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.2.0-alpha01
[0.1.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.1.0-alpha01
