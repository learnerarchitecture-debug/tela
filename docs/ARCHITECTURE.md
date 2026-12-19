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
    VM --> SHIELDENG["ShieldEngine"]
    VM --> OVERRIDES["SenderOverrides (app-private prefs)"]
    VM --> BACKUP["Clean Slate JSON backup"]
    VM --> UPD["UpdateManager"]
    UPD --> GH["GitHub Releases API (HTTPS)"]
    UPD --> FP["FileProvider → Android installer"]
    RCV["SmsDeliverReceiver / MmsWapPushReceiver / SmsStatusReceiver"] --> REPO
    RCV --> NOTIF["NotificationHelper"]
    RCV --> EVENTS["TelephonyEvents"] --> VM
    RCV --> TRACK["SmsDeliveryTracker"] --> REPO
    MA --> ROUTER["TelaIntentRouter"] --> VM

    classDef brand fill:#292EA6,color:#ffffff,stroke:#101A4E,stroke-width:2px;
    classDef teal fill:#10948E,color:#ffffff,stroke:#0A6E69,stroke-width:2px;
    classDef signal fill:#2FE3C8,color:#04302B,stroke:#10948E,stroke-width:2px;
    classDef saffron fill:#FF9A3D,color:#2E1700,stroke:#A6530A,stroke-width:2px;
    classDef ink fill:#101A4E,color:#ffffff,stroke:#090F2E,stroke-width:2px;
    class MA,ROOT,VM ink;
    class MAIN,INBOX,CHAT,SHIELD,SETTINGS,UPDATES brand;
    class UPD,FP,REPO,SEND teal;
    class GH,BACKUP,SMS signal;
    class LAUNCH,ONB,SHIELDENG,RCV,NOTIF,ROUTER,EVENTS,TRACK,OVERRIDES saffron;
```

## Package map

```text
app.tela.sms
├── MainActivity.kt              splash, edge-to-edge, intent routing, sets TelaRoot
├── data/
│   ├── Models.kt                Conversation, Message, TelaCategory, DeliveryState, ThemeMode, CleanSlate*
│   └── ShieldEngine.kt          deterministic on-device classifier + explanation signals
├── telephony/
│   ├── TelephonyPermissions.kt  default-SMS role checks, runtime permissions, default subscription
│   ├── TelephonyRepository.kt   provider read/insert/send/mark-read/delete, contacts, SIM labels
│   ├── TelephonyEvents.kt       process-local change signal + intent router (sms: links, share, notifications)
│   ├── TelephonyFormatting.kt   thread/message/date time formatting
│   ├── SenderOverrides.kt       local blocked/trusted sender preferences
│   ├── SmsDeliveryTracker.kt    in-process multipart sent/delivery state
│   ├── SmsDeliverReceiver.kt    SMS_DELIVER: insert incoming SMS, notify, trigger refresh
│   ├── SmsStatusReceiver.kt     sent/delivery report PendingIntent receiver
│   ├── MmsWapPushReceiver.kt    WAP_PUSH_DELIVER: honest MMS-not-supported notification
│   ├── RespondViaMessageService.kt  handles quick-reply RESPOND_VIA_MESSAGE intents
│   ├── NotificationHelper.kt    channels, hide-preview and OTP lock-screen masking
│   └── TelaPrefs.kt             shared preference names/keys
├── ui/
│   ├── TelaApp.kt               root composition, launch overlay, tab shell, conversation navigation
│   ├── TelaViewModel.kt         state holder: setup status, inbox, send/receive, Shield, Clean Slate, updater
│   ├── SmsSetup.kt              default-SMS-role and permission launchers + setup card
│   ├── theme/                   brand palette, light/dark Material 3 schemes, typography
│   ├── components/              Tela logo paths, shared pills/avatars/category badges
│   ├── launch/                  Compose launch animation and wordmark
│   ├── onboarding/              first-run pager and developer credit
│   ├── inbox/                   conversation list, search/filter, new-message dialog
│   ├── chat/                    thread bubbles, delivery ticks, safety banner, composer
│   ├── shield/                  Shield dashboard and reporting guidance
│   └── settings/
│       ├── SettingsScreen.kt    cards, status, persisted toggles, Clean Slate dialog
│       └── UpdatesCard.kt       GitHub Releases updater UI and state rendering
└── updates/
    └── UpdateManager.kt         GitHub API, semver comparison, APK download, digest, installer intent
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
  `SmsManager` with explicit `SmsStatusReceiver` `PendingIntent`s. The receiver updates
  the provider row to `SENT`/`FAILED` and `SmsDeliveryTracker` records multipart sent and
  delivery receipts for the current process. `sendSms` never sends without the default
  SMS role and core permissions.
- Clean Slate deletes all rows from `content://sms` and attempts `content://mms`. When
  backup-first is chosen, a plain JSON snapshot is written to
  `filesDir/backups/tela-backup-<stamp>.json` **before** deleting; if writing fails,
  nothing is deleted. There is no recycle bin and no undo. App reset also clears Tela's
  preferences, including onboarding and local sender overrides.
- `ShieldEngine.classify(...)` is a pure Kotlin rule engine returning a category plus
  explanation strings. It is covered by JVM unit tests, along with formatting, sender-key
  normalization and the delivery tracker.

## Updater architecture

- `UpdateManager` is an `object` with pure parsing/version helpers plus blocking network
  and install helpers. The ViewModel always calls network helpers on `Dispatchers.IO`.
- `UpdateState` models Idle, Checking, UpToDate, Available, Downloading, ReadyToInstall
  and Failed. `UpdatesCard` renders each state with explicit actions.
- Launch auto-check runs once per process after onboarding when the automatic-updates
  preference is on. Manual checks are always available.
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
| Sending | `SmsManager` real send, multipart, SIM selection where available | Persisted delivery-report state across restarts |
| Incoming SMS | `SMS_DELIVER` receiver, provider insert, notifications | MMS WAP push decoding/download |
| Default SMS role | `RoleManager.ROLE_SMS` / `ACTION_CHANGE_DEFAULT` setup card and permission flow | — |
| Block/trust | Local Tela preferences; blocked SMS dropped on arrival | Manage/unblock UI, system-level integration |
| App lock | Not enforced; Settings says Planned | Biometric/PIN gate enforced on launch/resume |
| Storage encryption | Settings/overrides in private prefs; backups plain JSON | Tela Vault encrypted storage and encrypted backups |
| Classifier | Deterministic `ShieldEngine` rules | Same API backed by a compact on-device ML model |
| Updates | Implemented | Maintained; optional periodic background checks may be added later |

## Testing strategy

- **JVM unit tests** (`testDebugUnitTest`): Shield classification rules, updater version
  comparison/release parsing, sender-key normalization, SMS time formatting and
  multipart delivery-state transitions.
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
