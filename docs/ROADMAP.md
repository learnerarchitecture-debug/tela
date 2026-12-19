# Roadmap

Status legend: ✅ done · 🟡 partial / alpha · 🔴 planned

## 1. Preview + updater — shipped (`v0.1.0-alpha01`)

- ✅ Brand system, launcher icons, splash and Compose launch animation
- ✅ Onboarding, inbox, conversation, Shield, Settings and Clean Slate UI
- ✅ Tela Shield deterministic on-device rule engine with unit tests
- ✅ GitHub Releases updater: check, auto-download, SHA-256, Android-confirmed install
- ✅ CI workflow (tests, lint, debug APK) and signed release workflow
- ✅ Documentation set and public repository

## 2. Real SMS core — current (`v0.2.0-alpha01`)

- ✅ Default SMS role onboarding via `RoleManager.ROLE_SMS` (Android 10+) and the legacy
  `ACTION_CHANGE_DEFAULT` flow on Android 8–9
- ✅ Runtime permissions: `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`, plus optional
  `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, `READ_PHONE_STATE`, `READ_CONTACTS` and
  `POST_NOTIFICATIONS` (Android 13+)
- ✅ Telephony provider repository: read conversations/messages from `content://sms`,
  thread grouping, contact names when allowed, SIM labels
- ✅ Sending via `SmsManager`: single/multipart SMS, dual-SIM subscription selection where
  available, sent and delivery reports while the app process is alive, failure states
- ✅ Default-SMS-app manifest components: `SMS_DELIVER` receiver, `WAP_PUSH_DELIVER`
  receiver, `RESPOND_VIA_MESSAGE` service and `sms:`/`smsto:`/`mms:`/`mmsto:` handlers
- ✅ Incoming SMS inserted into the Telephony provider; incoming notifications with
  hide-preview and OTP lock-screen masking; notification taps open the thread
- ✅ Real conversation list, unread counts, local trust/block overrides and permanent
  thread/message deletion
- ✅ `ShieldEngine` wired into real incoming SMS and existing inbox rows
- ✅ Clean Slate permanently deletes SMS and MMS from Android's Telephony store, with
  optional unencrypted JSON backup first, or resets the app
- ✅ Intent handling for `sms:` links, shared text and quick replies
- 🟡 MMS download, viewing and sending are **not implemented**; `WAP_PUSH_DELIVER` shows
  an honest "not supported yet" notification, and inbound MMS is not stored or rendered
- 🟡 Delivery reports are tracked in process memory; after a restart outgoing messages
  show as Sent rather than Delivered
- 🟡 Block/trust overrides are local to Tela and managed by resetting the app for now

**Remaining exit criteria:** MMS pipeline, persisted delivery-report state, device test
matrix on Android 8–15 and dual-SIM devices.

## 3. Tela Vault and privacy controls

- 🔴 App lock enforcement (biometric/PIN) on launch and resume
- 🔴 Encrypted local storage for settings, classifier decisions and backups (Android
  Keystore-backed keys)
- 🔴 Encrypt Clean Slate backups and add restore/import with integrity checks
- 🔴 Privacy review of permissions, logs and backups

**Exit criteria:** no plaintext message/backup data at rest outside the system Telephony
provider, app lock enforced, documented threat model.

## 4. Tela Flow and updater refinements

- 🔴 Optional automation rules (for example OTP copy, quick replies, rules)
- 🔴 Optional periodic background update checks (WorkManager) with user control
- 🟡 Updater maintained; consider certificate pinning / signature verification reporting
- 🔴 In-app release notes and update history

## 5. On-device ML classifier

- 🔴 Compact model for ambiguous messages behind the existing `ShieldEngine` API
- 🔴 Bundled/updatable model artifact with integrity checks
- 🔴 Preserve explainable reasons and low false-positive behavior for transactional and
  OTP messages
- 🔴 Evaluation dataset of Indian SMS patterns; on-device inference only

## 6. Release and licensing

- 🔴 Complete v1.0 private pre-release validation
- 🔴 Confirm **GPL-3.0** adoption and add `LICENSE` before the v1.1 open-source release
- 🟡 Public release notes, contribution guidelines and issue templates
- 🟡 First signed public release tag/APK (signing secrets still need to be configured)

> Tela is an independent project and is not affiliated with TRAI, DoT, any bank, carrier
> or government body.
