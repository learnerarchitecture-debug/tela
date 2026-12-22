# Architecture

Tela is a single-activity Jetpack Compose Android app. It keeps Telephony and network
work out of composables behind a small repository/state-holder boundary.

## High-level view

```mermaid
%%{init: {'theme':'base','themeVariables':{'primaryColor':'#292EA6','primaryTextColor':'#ffffff','primaryBorderColor':'#101A4E','lineColor':'#10948E','secondaryColor':'#2FE3C8','tertiaryColor':'#FF9A3D'}}}%%
flowchart TD
    MA["MainActivity"] --> ROOT["TelaRoot (TelaApp.kt)"]
    ROOT --> LAUNCH["TelaLaunchScreen"]
    ROOT --> ONB["OnboardingScreen"]
    ROOT --> LOCK["AppLockScreen"]
    ROOT --> MAIN["TelaMain / MainTabs"]
    MAIN --> INBOX["InboxScreen + SMS setup card"]
    MAIN --> CHAT["ConversationScreen"]
    MAIN --> SHIELD["ShieldScreen"]
    MAIN --> SETTINGS["SettingsScreen"]
    SETTINGS --> UPDATES["UpdatesCard"]
    ONB --> VM["TelaViewModel (AndroidViewModel)"]
    INBOX --> VM
    CHAT --> VM
    SHIELD --> VM
    SETTINGS --> VM
    UPDATES --> VM
    VM --> REPO["TelephonyRepository"]
    REPO --> SMS["Android Telephony provider (content://sms, content://mms)"]
    REPO --> SEND["SmsManager"]
    VM --> SHIELDENG["ShieldEngine + AdaptiveShieldProfile"]
    VM --> OVERRIDES["SenderOverrides / DraftStore / ThreadPrefs / ShieldLearning"]
    OVERRIDES --> VAULT["SecureStore (Keystore AES-256-GCM)"]
    VM --> BACKUP["Clean Slate encrypted .tela backup"]
    BACKUP --> VAULT
    VM --> FLOW["FlowAutomation (OTP alarms, catch-up)"]
    VM --> LOCKSTORE["AppLockStore (PBKDF2 PIN hash)"]
    LOCKSTORE --> VAULT
    VM --> UPD["UpdateManager"]
    UPD --> GH["Signed update channel API (HTTPS)"]
    UPD --> FP["FileProvider → Android installer"]
    RCV["SmsDeliverReceiver / MmsWapPushReceiver / SmsStatusReceiver"] --> REPO
    RCV --> NOTIF["NotificationHelper"]
    RCV --> EVENTS["TelephonyEvents"] --> VM
    RCV --> TRACK["SmsDeliveryTracker"] --> REPO
    RCV --> FLOW
    ACTIONS["NotificationActionReceiver / OtpCleanupReceiver"] --> REPO
    ACTIONS --> EVENTS
    MA --> ROUTER["TelaIntentRouter"] --> VM

    classDef brand fill:#292EA6,color:#ffffff,stroke:#101A4E,stroke-width:2px;
    classDef teal fill:#10948E,color:#ffffff,stroke:#0A6E69,stroke-width:2px;
    classDef signal fill:#2FE3C8,color:#04302B,stroke:#10948E,stroke-width:2px;
    classDef saffron fill:#FF9A3D,color:#2E1700,stroke:#A6530A,stroke-width:2px;
    classDef ink fill:#101A4E,color:#ffffff,stroke:#090F2E,stroke-width:2px;
    class MA,ROOT,VM,LOCK ink;
    class MAIN,INBOX,CHAT,SHIELD,SETTINGS,UPDATES brand;
    class UPD,FP,REPO,SEND teal;
    class GH,BACKUP,SMS,VAULT signal;
    class LAUNCH,ONB,SHIELDENG,RCV,NOTIF,ROUTER,EVENTS,TRACK,OVERRIDES,FLOW,LOCKSTORE,ACTIONS saffron;
```

## Package map

```text
app.tela.sms
├── MainActivity.kt              splash, edge-to-edge, tapjacking filter, intent routing, sets TelaRoot
├── data/
│   ├── Models.kt                Conversation, Message, TelaCategory, DeliveryState, ThemeMode, CleanSlate*
│   ├── ShieldEngine.kt          on-device classifier (rules + adaptive profile) + explanation signals
│   ├── AdaptiveShield.kt        bounded sender/token learning profile (encode/decode, feedback)
│   ├── LinkRiskAnalyzer.kt      shortened/raw-IP/punycode/TLD/APK link risk scoring
│   ├── LinkShield.kt            offline phishing/spam/genuine link checker for pre-open warnings
│   ├── DltHeader.kt             DLT header parsing, entity codes and brand hints
│   └── SmsEncoder.kt            GSM-7 vs Unicode encoding analysis and parts/segment math
├── security/
│   ├── SecureStore.kt           Android Keystore AES-256-GCM encrypted key/value storage
│   ├── DeviceKeyCrypto.kt       device-bound AES-256-GCM for backups (Keystore key)
│   ├── BackupCrypto.kt          PBKDF2 + AES-256-GCM passphrase backup encryption
│   ├── BackupCodec.kt           .tela envelope (device/passphrase scopes) + legacy cleanup
│   ├── BackupFormat.kt          backup payload encode/decode (v2 + legacy plain-json)
│   ├── PinHasher.kt             salted PBKDF2-HMAC-SHA256 PIN hashing
│   └── AppLockStore.kt          PIN hash/salt persistence via SecureStore
├── telephony/
│   ├── TelephonyPermissions.kt  default-SMS role checks, runtime permissions, default subscription
│   ├── TelephonyRepository.kt   provider read/insert/send/mark-read/delete/restore, contacts, SIM labels
│   ├── TelephonyEvents.kt       process-local change signal + intent router (sms: links, share, notifications)
│   ├── TelephonyFormatting.kt   thread/message/date time formatting
│   ├── SenderOverrides.kt       encrypted blocked/trusted sender lists (legacy migration)
│   ├── DraftStore.kt            encrypted per-sender drafts (debounced by the ViewModel)
│   ├── ThreadPrefs.kt           encrypted thread pin/mute preferences
│   ├── ShieldLearning.kt        encrypted adaptive-profile persistence + stats
│   ├── FlowAutomation.kt        OTP deletion alarms and app-open catch-up cleanup
│   ├── QuietHours.kt            quiet-hours logic (overnight ranges) + hour formatting
│   ├── DeliveryReports.kt       pure delivery state machine, reason mapping and JSON codec
│   ├── DeliveryReportStore.kt   encrypted per-row delivery persistence (SecureStore)
│   ├── SmsDeliveryTracker.kt    in-process multipart sent/delivery state (+ hydration)
│   ├── SmsDeliverReceiver.kt    SMS_DELIVER: insert incoming SMS, notify, trigger refresh
│   ├── SmsStatusReceiver.kt     sent/delivery report receiver; persists encrypted status
│   ├── MmsWapPushReceiver.kt    WAP_PUSH_DELIVER: honest MMS-not-supported notification
│   ├── NotificationActionReceiver.kt  Mark read / Delete / Not spam quick actions
│   ├── OtpCleanupReceiver.kt    deletes an OTP row after the Flow interval
│   ├── RespondViaMessageService.kt  handles quick-reply RESPOND_VIA_MESSAGE intents
│   ├── NotificationHelper.kt    channels, hide-preview, OTP masking and quick actions
│   └── TelaPrefs.kt             shared preference names/keys
├── ui/
│   ├── TelaApp.kt               root composition, launch overlay, lock branch, tab shell, conversation nav
│   ├── TelaViewModel.kt         state holder: setup, inbox, send/receive, lock, Flow, Shield, Clean Slate, updater
│   ├── SmsSetup.kt              default-SMS-role and permission launchers + setup card
│   ├── theme/                   brand palette, light/dark Material 3 schemes, typography
│   ├── components/              Tela logo paths, shared pills/avatars/category badges
│   ├── launch/                  Compose launch animation and wordmark
│   ├── onboarding/              first-run pager and developer credit
│   ├── inbox/                   conversation list, search/filter, new-message dialog
│   ├── chat/                    thread bubbles, delivery ticks, safety banner, composer, pin/mute menu
│   ├── shield/                  Shield dashboard, adaptive-learning stats, reporting guidance
│   ├── security/
│   │   └── AppLockScreen.kt     PIN unlock + optional device screen-lock path
│   └── settings/
│       ├── SettingsScreen.kt    cards, security/Flow controls, sender manager, Clean Slate dialog
│       └── UpdatesCard.kt       signed update channel UI and state rendering (neutral wording)
└── updates/
    └── UpdateManager.kt         update channel API, semver comparison, APK download, digest, installer intent
```

## State and data flow

- `TelaViewModel` is the single source of truth for UI state.
  - On startup it checks the default-SMS role and core SMS permissions. When ready, it
    loads real SMS from `TelephonyRepository` on `Dispatchers.IO`; while not ready the
    inbox shows a setup card instead of fake data.
  - `TelephonyEvents.changes` triggers an inbox refresh after incoming SMS, sent/failed
    reports and deletions.
  - `TelaIntentRouter` turns notification taps, `sms:`/`smsto:` links, shared text and
    `ACTION_SENDTO` into conversation navigation or composer prefills.
- Inbox state is rebuilt from the Telephony provider on refresh. Draft conversations
  (new messages not yet stored by the provider) are kept in memory and merged by
  normalized sender address.
- Incoming SMS arrives through `SmsDeliverReceiver` (only while Tela is the default SMS
  app). Blocked senders are dropped before saving. Messages are inserted into
  `content://sms`, classified with `ShieldEngine` on the next load/notification, and
  announced with a notification that respects the hide-preview and OTP lock-screen
  masking preferences.
- Outgoing SMS is first inserted into `content://sms` as `OUTBOX`, then handed to
  `SmsManager` with explicit `SmsStatusReceiver` `PendingIntent`s. `SmsDeliveryTracker`
  tracks each part in memory, the receiver updates the provider row to `SENT`/`FAILED`
  and persists the encrypted `DeliveryInfo` (SENDING/SENT/DELIVERED/NOT_DELIVERED/FAILED,
  reason, timestamps) through `DeliveryReportStore`; a manifest-registered receiver can
  cold-start the process to record a late delivery report. `loadConversations` hydrates
  the tracker from `SecureStore` and prunes records whose provider row was deleted.
  `sendSms` never sends without the default SMS role and core permissions.
- Clean Slate deletes rows from `content://sms` (and attempts `content://mms`) for the
  chosen scope: all conversations, OTP-only, spam/fraud/promotions-only, or full app
  reset. When backup-first is chosen, an AES-256-GCM encrypted `.tela` envelope is
  written to `filesDir/backups/tela-backup-<stamp>.tela` **before** deleting; if writing
  fails, nothing is deleted. Backups use the device Keystore key by default or an
  optional PBKDF2 passphrase. Restore reads the newest backup and skips messages whose
  normalized signature (sender, timestamp, direction, body) already exists. There is no
  recycle bin and no undo. App reset also clears Tela's preferences and encrypted stores.
- `ShieldEngine.classify(...)` is a pure Kotlin function returning a category plus
  explanation strings. It combines deterministic India-specific rules with an optional
  `AdaptiveShieldProfile` (bounded sender/token bias learned from user feedback). It is
  covered by JVM unit tests, along with adaptive-profile encode/decode and feedback
  effects, formatting, sender-key normalization and the delivery tracker.
- Link checking is a pure-JVM offline pass in `LinkShield.check(url, body)`. It inspects
  only the link text and message wording (structural signals, a bundled official-brand
  allowlist, risky TLDs/shorteners, sensitive/promo tokens and scam phrasing); it never
  fetches, resolves or opens the URL. `ConversationScreen` intercepts taps on links in
  incoming messages (both link annotations and the link card), shows a verdict dialog with
  reasons and opens the browser only after the user taps **Open link** / **Open anyway**.
  Outgoing message links open directly. Link cards show a compact `Tela Shield: <verdict>`
  badge.
- App lock state (`appLockEnabled`, `isLocked`, `autoLockMinutes`) lives in the
  ViewModel; `AppLockStore` keeps only the salted PBKDF2 PIN hash in `SecureStore`. The
  root composition swaps in `AppLockScreen` while locked and toggles `FLAG_SECURE` /
  `filterTouchesWhenObscured` accordingly.
- Tela Flow (`FlowAutomation`, `OtpCleanupReceiver`, `QuietHours`) runs on-device: OTP
  rows are scheduled for deletion with inexact alarms and re-swept on app resume;
  quiet hours suppress notifications (not storage) except for trusted senders.

## Updater architecture

- `UpdateManager` is an `object` with pure parsing/version helpers plus blocking network
  and install helpers. The ViewModel always calls network helpers on `Dispatchers.IO`.
- `UpdateState` models Idle, Checking, UpToDate, Available, Downloading, ReadyToInstall
  and Failed. `UpdatesCard` renders each state with explicit actions.
- Launch auto-check runs once per process after onboarding when the automatic-updates
  preference is on, and again on a later resume once 6 hours have passed. Manual checks
  are always available.
- Downloaded APKs live in `filesDir/updates/` and are exposed to the installer only
  through a FileProvider whose XML paths allow just that subdirectory.
- `REQUEST_INSTALL_PACKAGES` and the per-app "install unknown apps" user toggle are
  required before Android's installer accepts the APK. Tela never installs silently.

See [UPDATES.md](UPDATES.md) for the full flow and security notes, and
[RELEASING.md](RELEASING.md) for signing and publishing.

## Current boundaries (what is intentionally not here yet)

| Area | Current implementation | Planned |
| --- | --- | --- |
| SMS/MMS data | `TelephonyRepository` reads/writes `content://sms`; Clean Slate also clears `content://mms` | Full MMS read/store/download/view pipeline |
| Sending | `SmsManager` real send, multipart, SIM selection, retry failed, persisted delivery status (Sending / Sent / Delivered / Not delivered) across restarts | Read receipts (not possible for standard SMS) |
| Incoming SMS | `SMS_DELIVER` receiver, provider insert, notifications, quick actions | MMS WAP push decoding/download |
| Default SMS role | `RoleManager.ROLE_SMS` / `ACTION_CHANGE_DEFAULT` setup card and permission flow | — |
| Block/trust | Encrypted `SenderOverrides`; blocked SMS dropped on arrival; Manage senders UI | System-level integration |
| App lock | PIN + optional device screen lock, lockout, auto-lock, `FLAG_SECURE` | Biometric (fingerprint/face) unlock via `androidx.biometric` |
| Storage encryption | `SecureStore` AES-256-GCM for app data; encrypted `.tela` backups; legacy plaintext removed | Backup export/import across devices |
| Classifier | `ShieldEngine` rules + bounded adaptive profile (explainable, local) | Same API backed by a compact trained on-device ML model |
| Link previews / checker | On-device URL cards; incoming links get an offline `LinkShield` verdict and warning dialog before opening; no remote metadata fetch | Cloud blocklist or URL reputation (intentionally excluded; optional offline model in future) |
| Updates | Implemented with neutral UI wording and 6h resume recheck | Maintained; optional certificate pinning |

## Testing strategy

- **JVM unit tests** (`testDebugUnitTest`): Shield classification rules and adaptive
  learning effects, updater version comparison/release parsing, sender-key
  normalization, SMS time formatting, multipart delivery-state transitions and
  persistent delivery-report codec, link/DLT signal parsing, offline link-checker
  verdicts and official-domain trust, SMS encoder math, quiet hours, PIN hashing, and
  backup crypto/format/codec round-trips.
- **Lint** (`lintDebug`): Android manifest, resources, permission/API checks, accessibility.
- **Manual device checks** (`docs/TESTING.md`): real default-SMS role, permissions, inbox,
  sending, incoming SMS/notifications, Clean Slate and the updater install flow with a
  release-signed APK.

## Build, signing and release

- Gradle: AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01, JDK 17.
- `minSdk 26`, `compileSdk`/`targetSdk 35`.
- Release signing is activated only when the four `TELA_*` environment variables are
  present; otherwise release builds are unsigned.
- GitHub Actions: `ci.yml` runs tests, lint and a debug APK; `release.yml` builds and
  publishes the signed APK for `v*` tags.
