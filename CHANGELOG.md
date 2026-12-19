# Changelog

All notable changes to Tela are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow semantic
versioning with pre-release tags such as `0.1.0-alpha01`.

## [Unreleased]

### Added

- Public preview repository at `learnerarchitecture-debug/tela`.
- Documentation set: updater guide, releasing guide, architecture, testing checklist,
  roadmap, contributing, security policy and release notes.
- GitHub Actions CI (tests, lint, debug APK artifact) and signed release workflow.
- Release signing configuration driven by `TELA_*` environment variables.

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

[Unreleased]: https://github.com/learnerarchitecture-debug/tela/compare/v0.1.0-alpha01...HEAD
[0.1.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.1.0-alpha01
