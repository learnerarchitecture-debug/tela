# Architecture

Tela is a single-activity Jetpack Compose Android app. This preview deliberately keeps
the architecture small so the Telephony and security milestones can slot in behind
clear boundaries.

## High-level view

```mermaid
%%{init: {'theme':'base','themeVariables':{'primaryColor':'#292EA6','primaryTextColor':'#ffffff','primaryBorderColor':'#101A4E','lineColor':'#10948E','secondaryColor':'#2FE3C8','tertiaryColor':'#FF9A3D'}}}%%
flowchart TD
    MA["MainActivity"] --> ROOT["TelaRoot (TelaApp.kt)"]
    ROOT --> LAUNCH["TelaLaunchScreen"]
    ROOT --> ONB["OnboardingScreen"]
    ROOT --> MAIN["TelaMain / MainTabs"]
    MAIN --> INBOX["InboxScreen"]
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
    VM --> DATA["DemoData + ShieldEngine"]
    VM --> BACKUP["Clean Slate JSON backup"]
    VM --> UPD["UpdateManager"]
    UPD --> GH["GitHub Releases API (HTTPS)"]
    UPD --> FP["FileProvider → Android installer"]

    classDef brand fill:#292EA6,color:#ffffff,stroke:#101A4E,stroke-width:2px;
    classDef teal fill:#10948E,color:#ffffff,stroke:#0A6E69,stroke-width:2px;
    classDef signal fill:#2FE3C8,color:#04302B,stroke:#10948E,stroke-width:2px;
    classDef saffron fill:#FF9A3D,color:#2E1700,stroke:#A6530A,stroke-width:2px;
    classDef ink fill:#101A4E,color:#ffffff,stroke:#090F2E,stroke-width:2px;
    class MA,ROOT,VM ink;
    class MAIN,INBOX,CHAT,SHIELD,SETTINGS,UPDATES brand;
    class UPD,FP teal;
    class GH,BACKUP signal;
    class LAUNCH,ONB,DATA saffron;
```

## Package map

```text
app.tela.sms
├── MainActivity.kt              installs splash screen, edge-to-edge, sets TelaRoot
├── data/
│   ├── Models.kt                Conversation, Message, TelaCategory, DeliveryState, ThemeMode, CleanSlate*
│   ├── DemoData.kt              sample Indian conversations used by the preview inbox
│   └── ShieldEngine.kt          deterministic on-device classifier + explanation signals
├── ui/
│   ├── TelaApp.kt               root composition, launch overlay, tab shell, conversation navigation
│   ├── TelaViewModel.kt         screen state, onboarding flag, Shield actions, Clean Slate, updater flow
│   ├── theme/                   brand palette, light/dark Material 3 schemes, typography
│   ├── components/              Tela logo paths, shared pills/avatars/category badges
│   ├── launch/                  Compose launch animation and wordmark
│   ├── onboarding/              first-run pager and developer credit
│   ├── inbox/                   conversation list, search/filter, new-message sheet
│   ├── chat/                    thread bubbles, safety banner, composer
│   ├── shield/                  Shield dashboard and reporting guidance
│   └── settings/
│       ├── SettingsScreen.kt    cards, Clean Slate dialog, shared settings components
│       └── UpdatesCard.kt       GitHub Releases updater UI and state rendering
└── updates/
    └── UpdateManager.kt         GitHub API, semver comparison, APK download, digest, installer intent
```

## State and data flow

- `TelaViewModel` is the single source of truth for UI state during the preview.
  - Conversations start from `DemoData.buildDemoConversations()`.
  - Settings toggles live in memory for the session, except `auto_download_updates`,
    which is stored in `SharedPreferences` (`tela_prefs`).
  - `onboarded_v1` is also persisted in `tela_prefs`.
- Compose observes `mutableStateOf` / `mutableStateListOf` properties in the ViewModel.
- Clean Slate writes a plain JSON snapshot to `filesDir/backups/tela-backup-<stamp>.json`
  **only when the user leaves the backup-first checkbox on**. If writing fails, nothing
  is deleted. There is no recycle bin and no undo.
- `ShieldEngine.classify(...)` is a pure Kotlin rule engine. It returns a category plus
  optional explanation strings and is covered by JVM unit tests.

## Updater architecture

- `UpdateManager` is an `object` with pure parsing/version helpers plus blocking network
  and install helpers. The ViewModel always calls network helpers on `Dispatchers.IO`.
- `UpdateState` models Idle, Checking, UpToDate, Available, Downloading, ReadyToInstall
  and Failed. `UpdatesCard` renders each state with explicit actions.
- Launch auto-check runs once per process after onboarding when the automatic-updates
  preference is on. Manual checks are always available.
- Downloaded APKs live in `filesDir/updates/` and are exposed to the installer only
  through a FileProvider whose XML paths allow just that subdirectory.
- `REQUEST_INSTALL_PACKAGES` and the per-app “install unknown apps” user toggle are
  required before Android's installer accepts the APK. Tela never installs silently.

See [UPDATES.md](UPDATES.md) for the full flow and security notes, and
[RELEASING.md](RELEASING.md) for signing and publishing.

## Preview boundaries (what is intentionally not here yet)

| Area | Preview implementation | Planned replacement |
| --- | --- | --- |
| SMS/MMS data | `DemoData` in memory | Telephony provider repository (system SMS/MMS database) |
| Sending | Local demo bubble | `SmsManager` with dual-SIM selection and delivery reports |
| Default SMS role | Settings card says "Next milestone" | `RoleManager.ROLE_SMS` / `ACTION_CHANGE_DEFAULT` onboarding + permission flow |
| Incoming messages | None | `SMS_RECEIVED` / MMS receivers, notifications, OTP lock-screen masking |
| App lock | Session-only toggle | Biometric/PIN gate enforced on launch/resume |
| Storage encryption | Plain preview data | Tela Vault encrypted storage and encrypted backups |
| Classifier | Deterministic `ShieldEngine` rules | Same API backed by a compact on-device ML model for ambiguous messages |
| Updates | ✅ Implemented | Maintained; optional periodic background checks may be added later |

## Planned Telephony milestone shape

The next milestone should add a repository boundary rather than putting Telephony code
in composables:

- `telephony/TelephonyAccess.kt` — permission and default-SMS-role status, role request
  intents, optional contact permission.
- `telephony/TelephonyRepository.kt` — read conversations/messages from
  `content://sms` and `content://mms`, write outgoing messages, delete threads.
- `telephony/SmsSender.kt` — `SmsManager` sending, subscription selection, sent and
  delivery `PendingIntent`s.
- `telephony/SmsReceiver.kt` / `MmsReceiver.kt` — incoming SMS/MMS/WAP push handling
  (required for the default SMS role), notifications and OTP masking.
- ViewModel switches from `DemoData` to repository flows; `TelaViewModel` is split if it
  becomes too large (for example `UpdatesController`).

## Testing strategy

- **JVM unit tests** (`testDebugUnitTest`): Shield classification rules and updater
  version comparison, release parsing, channel matching and latest-release selection.
- **Lint** (`lintDebug`): Android manifest, resources, accessibility and API checks.
- **Manual device checks** (`docs/TESTING.md`): Compose UI interactions, launch animation,
  Clean Slate, and the updater install flow with a release-signed APK.
- Instrumented Compose UI tests are scaffolded as an Android test dependency but no UI
  tests have been added yet.

## Build, signing and release

- Gradle: AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01, JDK 17.
- `minSdk 26`, `compileSdk`/`targetSdk 35`.
- Release signing is activated only when the four `TELA_*` environment variables are
  present; otherwise release builds are unsigned.
- GitHub Actions: `ci.yml` runs tests, lint and a debug APK; `release.yml` builds and
  publishes the signed APK for `v*` tags.
