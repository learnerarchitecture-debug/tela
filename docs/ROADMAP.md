# Roadmap

Status legend: ✅ done · 🟡 in progress / preview · 🔴 planned

## 1. Preview + updater — current

- ✅ Brand system, launcher icons, splash and Compose launch animation
- ✅ Onboarding, inbox, conversation, Shield, Settings and Clean Slate UI (sample data)
- ✅ Tela Shield deterministic on-device rule engine with unit tests
- ✅ Clean Slate permanent deletion with `DELETE` confirmation and optional plain-JSON backup
- ✅ GitHub Releases updater: check, auto-download, SHA-256, Android-confirmed install
- ✅ CI workflow (tests, lint, debug APK) and signed release workflow
- ✅ Documentation set and public preview repository

**Exit criteria:** build, tests and lint pass; preview limitations are clearly stated in
the app and docs; updater is verified with a real release-signed install.

## 2. Telephony engine — next

- 🔴 Default SMS role onboarding via `RoleManager.ROLE_SMS` (Android 10+) and the legacy
  `ACTION_CHANGE_DEFAULT` flow on Android 8–9
- 🔴 Runtime permissions: `READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `RECEIVE_MMS`,
  `RECEIVE_WAP_PUSH`, `READ_PHONE_STATE`, `POST_NOTIFICATIONS` (Android 13+), optional
  `READ_CONTACTS`
- 🔴 Telephony provider repository: read conversations/messages, thread grouping, contact
  names, MMS metadata
- 🔴 Sending via `SmsManager`: single/dual-SIM selection, multipart SMS, sent and
  delivery reports, failure states
- 🔴 MMS download/send pipeline and Wi-Fi-only auto-download setting
- 🔴 Default-SMS-app manifest components (SMS/MMS/WAP-push receivers)
- 🔴 Notifications with OTP lock-screen masking and hide-preview setting
- 🔴 Real conversation list, unread counts, archive/block and permanent deletion
- 🔴 Wire `ShieldEngine` into incoming messages and persist category decisions

**Exit criteria:** Tela can be set as the default SMS app, send/receive/delete real
SMS/MMS on dual-SIM devices, and pass a device test matrix on Android 8–15.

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
- 🔴 Public release notes, contribution guidelines and issue templates (partially ready)
- 🔴 First public release tag and signed APK

> Tela is an independent project and is not affiliated with TRAI, DoT, any bank, carrier
> or government body.
