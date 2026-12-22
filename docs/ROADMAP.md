# Roadmap

Status legend: ✅ done · 🟡 partial / alpha · 🔴 planned

> **v2.0 is the current focus.** The full phased plan for the major v2.0 update (Vault 2.0
> security, Flow 2.0 automation, MMS, on-device ML Shield, Tela Ledger and platform polish)
> lives in **[V2_ROADMAP.md](V2_ROADMAP.md)**. The phases below are the shipped history that
> v2.0 builds on.

## 1. Preview + updater — shipped (`v0.1.0-alpha01`)

- ✅ Brand system, launcher icons, splash and Compose launch animation
- ✅ Onboarding, inbox, conversation, Shield, Settings and Clean Slate UI
- ✅ Tela Shield deterministic on-device rule engine with unit tests
- ✅ GitHub Releases updater: check, auto-download, SHA-256, Android-confirmed install
- ✅ CI workflow (tests, lint, debug APK) and signed release workflow
- ✅ Documentation set and public repository

## 2. Real SMS core — shipped (`v0.2.0-alpha01`)

- ✅ Default SMS role onboarding via `RoleManager.ROLE_SMS` (Android 10+) and the legacy
  `ACTION_CHANGE_DEFAULT` flow on Android 8–9
- ✅ Runtime permissions: `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`, plus optional
  `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, `READ_PHONE_STATE`, `READ_CONTACTS` and
  `POST_NOTIFICATIONS` (Android 13+)
- ✅ Telephony provider repository: read conversations/messages from `content://sms`,
  thread grouping, contact names when allowed, SIM labels
- ✅ Sending via `SmsManager`: single/multipart SMS, dual-SIM subscription selection where
  available, failure states
- ✅ Delivery status persisted encrypted across restarts (`v2.0.0-alpha05`): Sending…,
  Sent · awaiting delivery report, Delivered · time, Not delivered with reason + Resend,
  Not sent with reason + Retry. Read receipts are **not possible** for standard SMS
- ✅ Offline link checker (Tela Shield, `v2.0.0-alpha06`): links in incoming SMS are
  checked on-device before opening (Likely phishing / Looks like spam / Looks genuine)
  with reasons, an inline verdict badge and a warning dialog; never fetches the site and
  has no cloud blocklist
- ✅ Default-SMS-app manifest components: `SMS_DELIVER` receiver, `WAP_PUSH_DELIVER`
  receiver, `RESPOND_VIA_MESSAGE` service and `sms:`/`smsto:`/`mms:`/`mmsto:` handlers
- ✅ Incoming SMS inserted into the Telephony provider; incoming notifications with
  hide-preview and OTP lock-screen masking; notification taps open the thread
- ✅ Real conversation list, unread counts, local trust/block overrides and permanent
  thread/message deletion
- ✅ `ShieldEngine` wired into real incoming SMS and existing inbox rows
- ✅ Clean Slate permanently deletes SMS and MMS from Android's Telephony store, with
  optional backup first, or resets the app
- ✅ Intent handling for `sms:` links, shared text and quick replies
- 🟡 MMS download, viewing and sending are **not implemented**; `WAP_PUSH_DELIVER` shows
  an honest "not supported yet" notification, and inbound MMS is not stored or rendered
**Remaining exit criteria:** MMS pipeline, device test matrix on Android 8–15 and dual-SIM
devices.

## 3. Tela Vault and privacy controls — shipped (`v0.3.0-alpha01`)

- ✅ App lock (PIN + optional Android device screen lock) enforced on launch/resume, with
  lockout and auto-lock; `FLAG_SECURE` and tapjacking protection while enabled
- ✅ Encrypted local storage (`SecureStore`, Android Keystore AES-256-GCM) for sender
  overrides, drafts, thread preferences, Shield learning and the PIN hash/salt; legacy
  plaintext prefs migrated and cleared
- ✅ Encrypted Clean Slate backups (`.tela`, device key or PBKDF2 passphrase) with restore
  and duplicate skipping; legacy plain-JSON backups removed on upgrade
- ✅ Privacy review reflected in README/SECURITY: no telemetry, no cloud, encrypted at rest
- 🔴 Biometric (fingerprint/face) unlock via `androidx.biometric` (device screen lock is the
  current fallback path)
- 🔴 Backup export/import across devices from the UI

**Exit criteria (met for alpha):** no plaintext app data or backups at rest outside the
system Telephony provider, app lock enforced, documented threat model.

## 4. Tela Flow and updater refinements — largely shipped (`v0.3.0-alpha01`)

- ✅ Automation: encrypted drafts, OTP auto-delete (alarms + app-open catch-up), quiet hours
  with trusted-sender override, notification quick actions, thread pin/mute, retry failed
- ✅ Updater: neutral wording, 6-hour resume recheck, auto check/download, SHA-256,
  Android-confirmed install
- 🔴 Optional WorkManager periodic background update checks with user control
- 🟡 Consider certificate pinning / signature verification reporting
- ✅ In-app release notes and update history

## 5. MMS pipeline

- 🔴 MMS download, viewing and sending; Wi-Fi-only auto-download
- 🔴 `WAP_PUSH_DELIVER` decoding beyond the honest "not supported yet" notification

## 6. On-device ML classifier

- 🔴 Compact trained model for ambiguous messages behind the existing `ShieldEngine` API
- 🔴 Bundled/updatable model artifact with integrity checks
- 🔴 Preserve explainable reasons and low false-positive behavior for transactional and
  OTP messages
- 🔴 Evaluation dataset of Indian SMS patterns; on-device inference only

## 7. Release and licensing

- 🔴 Complete v1.0 private pre-release validation
- 🔴 Confirm **GPL-3.0** adoption and add `LICENSE` before the v1.1 open-source release
- 🟡 Public release notes, contribution guidelines and issue templates
- 🟡 First signed public release tag/APK (signing secrets still need to be configured)

> Tela is an independent project and is not affiliated with TRAI, DoT, any bank, carrier
> or government body.
