# Changelog

All notable changes to Tela are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow semantic
versioning with pre-release tags such as `0.2.0-alpha01`.

## [3.1.0] - 2027-01-01

The stable 3.1.0 release: everything from the `3.1.0-alpha01` … `alpha08`
increments, stabilised, plus the GPL-3.0 license. Real on-device SMS is the
backbone throughout: default SMS role, real inbox and threads, SmsManager
sending, incoming SMS and notifications, deletion and dual-SIM basics all keep
working. Everything runs on the phone; 0 sent to cloud by Tela.

### Added

- **The full 3.1 line** (details in the per-increment sections below and in
  [docs/V3_1_ROADMAP.md](docs/V3_1_ROADMAP.md)): updates and release notes,
  safe delete with local Trash, UI refresh pass 1, the security core (key
  rotation, lock timing, preview masking, Ledger lock, re-auth, clipboard
  controls, panic lock, break-in log), messaging completion (multi-photo MMS,
  editable recurring scheduled sends, reboot re-arm, group MMS labelling),
  notifications/platform/accessibility (split channels, Archive action,
  launcher shortcuts, boot re-arm, reduced motion), the Ledger incremental
  (trends, budget alerts, corrections) and India-first extras (regional reply
  samples, national-holiday quiet mode).
- **GPL-3.0 license** adopted, as documented since the early alpha line.
- **Device test matrix** (`docs/DEVICE_TEST_MATRIX.md`) — the real-hardware
  checklist; nothing in it was executed on a device in the 3.1.0 build
  environment and the document says so.

### Changed

- README status, security model and license sections refreshed for 3.1.0;
  SECURITY.md updated (Vault rotation, biometric/per-category locks, preview
  masking, incoming-MMS honesty).
- `versionCode` 27 -> 28, `versionName` `3.1.0-alpha08` -> `3.1.0`.

### Honest limits

- Incoming MMS retrieval, full UI localisation, on-device translation, duress
  PIN, contact-card notes, notification grouping, the section 2 UI remainder
  (two-pane, settings search, customisable inbox, onboarding refresh, accent
  theming), per-category Shield sensitivity tuning and Wear OS remain planned.
- MMS status stays Sent/Failed only; no Delivered or Read is ever shown for
  MMS, and read receipts are impossible for standard SMS.
- Real-carrier MMS behaviour is unverified in this environment (no attached
  device); PDU composition is unit tested against the WAP layout rules and the
  device checklist lives in docs/DEVICE_TEST_MATRIX.md.

## [3.1.0-alpha08] - 2027-01-01

India-first increment: bundled regional reply samples in seven Indian
languages and an opt-in national-holiday quiet mode. Real on-device SMS is
unchanged. Everything runs on the phone; 0 sent to cloud by Tela.

### Added

- **Regional reply samples.** Hindi, Marathi, Tamil, Telugu, Bengali,
  Gujarati and Kannada reply samples (on the way / running late / agreed)
  importable into Templates from Settings > Tela Flow > Automation; duplicate
  bodies are skipped. Nothing is sent until the user sends it.
- **National holiday mode (opt-in).** All-day notification silence on
  Republic Day, Independence Day and Gandhi Jayanti; trusted senders still
  alert; SMS always saved. Fixed national holidays only - festivals are never
  guessed.
- **Tests.** Holiday detection and sample data unit tested; 384 total unit
  tests pass.

### Changed

- Roadmap correction: the guided 1909/1930/cybercrime.gov.in reporting links
  already shipped in v2.0.0-alpha07; earlier 3.1 notes mislabelled them as
  planned.
- `versionCode` 26 -> 27, `versionName` `3.1.0-alpha07` -> `3.1.0-alpha08`.

### Honest limits

- Not UI localisation: the interface remains English-only; regional-language
  UI and on-device translation remain planned.
- Only the three fixed national holidays are bundled; festival dates move
  every year and are not guessed.
- Holiday silencing affects incoming SMS notifications only.
- Incoming MMS retrieval, duress PIN, contact-card notes, notification
  grouping and the section 2 UI remainder remain planned.

## [3.1.0-alpha07] - 2027-01-01

Shield and Ledger incremental: spending trends, opt-in budget threshold
alerts, and ledger corrections with an undo path. Real on-device SMS is
unchanged. Everything runs on the phone; 0 sent to cloud by Tela.

### Added

- **Spending trends.** Month-by-month money in/out from parsed SMS, top
  category per month, change versus last month and a three-month average.
- **Budget alerts (opt-in).** One notification per category when spend
  crosses 80% or 100% of its monthly limit; once per category per state per
  month; amounts come from the user's own SMS; encrypted alert state.
- **Ledger corrections.** Tap a transaction to set its category or mark it
  "not a transaction"; a Corrections card with Undo keeps every fix
  reversible. The original SMS is never changed.
- **Tests.** Trend analysis, budget alert policy and ledger corrections unit
  tested; 376 total unit tests pass.

### Changed

- Budgets, recurring charges, bills, refunds, unusual spends and CSV export
  read the corrected ledger.
- `versionCode` 25 -> 26, `versionName` `3.1.0-alpha06` -> `3.1.0-alpha07`.

### Honest limits

- Per-category Shield sensitivity tuning remains planned; Shield keeps its
  global sensitivity and per-message flag reasons.
- Budget alerts are checked when Tela is opened (best effort), not instantly.
- Notification grouping, settings search, incoming MMS retrieval, on-device
  translation, duress PIN and Wear OS remain planned.

## [3.1.0-alpha06] - 2027-01-01

Notifications, platform and accessibility: split notification channels with
independent Android controls, an Archive notification action, launcher shortcuts
for New message and Search messages, reboot re-arm for reminders, digests and
scheduled backups, reduced-motion support and an accessibility label audit.
Real on-device SMS is unchanged. Everything runs on the phone; 0 sent to cloud
by Tela.

### Added

- **Notification channel split.** OTP and transaction alerts get their own
  channels (heads-up by default); everything else stays in the quieter messages
  channel. Each channel is independently controllable in Android's notification
  settings.
- **Archive notification action.** Hides the conversation from the inbox
  without deleting anything, next to Mark read and Delete.
- **Launcher shortcuts.** "New message" and "Search messages" via a long press
  on the Tela icon; registered dynamically so release and debug both resolve.
- **Full boot re-arm.** Pending scheduled sends, reminders, the daily digest,
  the weekly Shield digest, the monthly Ledger summary and scheduled backups
  are re-armed after a reboot or app update. The receiver never sends an SMS.
- **Reduced motion.** The system "Remove animations" setting makes the launch
  fade and screen transitions instant.
- **Tests.** Notification channel routing and heads-up policy unit tested; 364
  total unit tests pass.

### Changed

- The messages channel is created with DEFAULT importance instead of HIGH on
  fresh installs; existing installs keep Android's current channel state.
- `versionCode` 24 -> 25, `versionName` `3.1.0-alpha05` -> `3.1.0-alpha06`.

### Honest limits

- Notification grouping and per-category quiet-hours enhancements remain
  planned; Android's person-level grouping is the only grouping in this build.
- Settings search/reorganisation, the two-pane tablet layout and the
  customisable inbox remain planned.
- Launcher shortcut rendering and a real reboot cycle are unverified in this
  environment (no attached device).
- Incoming MMS retrieval, on-device translation, duress PIN and Wear OS remain
  planned.

## [3.1.0-alpha05] - 2027-01-01

Messaging, MMS and scheduling: multi-photo MMS with an on-device compress-to-fit
pipeline, editable scheduled sends with daily/weekly recurrence, reboot re-arm for
scheduled sends, group picture-message labelling and an honest MMS status pass.
Real on-device SMS is unchanged. Everything runs on the phone; 0 sent to cloud by
Tela.

### Added

- **Multi-photo MMS.** Up to 10 photos per picture message: multi-select photo
  picker where available, a composer photo strip with a remove badge per photo,
  per-photo compression on this phone and a plain-English failure when the
  combination cannot fit the phone network's MMS ceiling. No photo is ever
  dropped silently.
- **Editable scheduled messages.** Pending scheduled messages can be edited from
  Settings > Tela Flow > Automation - text, send time and repeat - with the old
  alarm cancelled and a fresh one registered in the same step.
- **Recurring scheduled sends.** Daily or weekly repeats: the next occurrence is
  queued at the same wall-clock time only after the current send succeeds; a
  failed send is marked Failed and never retried; missed past occurrences are
  never fired retroactively.
- **Reboot re-arm.** A boot receiver re-registers pending scheduled-send alarms
  after a reboot or app update. It never sends; a send that came due while the
  phone was off goes out the next time Tela is opened.
- **Group picture-message labelling.** MMS with more than one distinct
  participant is labelled "Group picture message" and message details list the
  participants. Labeling only; per-contact SIM stays the routing rule.
- **Tests.** Recurrence math, scheduled JSON backward compatibility for the new
  repeat field, the multi-photo count cap, multi-part PDU composition and group
  MMS detection; 361 total unit tests pass.

### Changed

- MMS status honesty pass: message details state that MMS delivery status is
  carrier-dependent and shown as Sent or Failed only - never Delivered or Read.
- Non-photo attachments are refused with a clearer reason (audio, vCard and
  location MMS parts are not supported yet).
- Scheduled-send notes describe the real behaviour: inexact alarms, reboot
  re-arm, catch-up on next open, no automatic retry of failed sends.
- `versionCode` 23 -> 24, `versionName` `3.1.0-alpha04` -> `3.1.0-alpha05`.

### Honest limits

- Incoming MMS retrieval is not shipped: Android does not hand incoming MMS
  content to third-party default SMS apps (only a retrieve URL), and a WSP
  retrieval stack cannot be verified here. An honest notification is posted;
  provider-stored MMS already on the phone displays.
- Scheduled sends remain SMS-only; alarms stay best-effort under Doze.
- Real-carrier MMS end-to-end behaviour is unverified in this environment (no
  attached device); PDU composition is unit tested against the WAP layout rules.
- Contact-card notes, guided 1909/1930 reporting links, on-device translation,
  duress PIN and Wear OS remain planned.

## [3.1.0-alpha04] - 2027-01-01

Security and privacy core (Tela Vault): secure key rotation, app-lock timing
controls, per-category and per-conversation notification preview masking, a
Ledger privacy lock, re-authentication for sensitive actions, clipboard
lifecycle controls, a panic lock action on notifications, a local failed-unlock
log and an expanded Security health dashboard. Real on-device SMS is unchanged.
Everything runs on the phone; 0 sent to cloud by Tela.

### Added

- **Secure key rotation.** Settings > Privacy & security > "Vault key rotation"
  re-encrypts every value in Tela's encrypted store, and every device-bound
  backup saved inside the app, under a fresh Android Keystore key. The active
  key alias is recorded beside the data; each backup envelope records the key
  that sealed it, so an interrupted rotation never leaves a local backup
  unreadable. If anything cannot be read or the commit fails, nothing changes.
  Backups exported outside the app without a passphrase will stop opening after
  rotation; the confirmation dialog says so. Passphrase-protected backups are
  unaffected.
- **App-lock timing controls.** "Lock on minimize" locks Tela the moment you
  leave it; "Lock when a notification opens Tela" asks for your PIN when you
  tap a message notification from outside the app. Both sit next to the
  existing auto-lock delay (instant / 1 / 5 / 15 minutes).
- **Notification preview masking.** Per category and per conversation choices:
  default (follow the global hide-content setting), sender only (name, never
  text) or hidden (only "Tela" and "New message", and the notification is
  hidden entirely on the lock screen). A secured conversation defaults to
  sender-only. Hidden-preview conversations also block recents and screenshot
  previews while open. Hidden notifications skip the inline reply and OTP-copy
  actions so they cannot leak the sender or code.
- **Ledger privacy lock.** An encrypted toggle in Settings > Privacy locks:
  opening the Ledger tab then asks for the app-lock PIN, with an optional
  fingerprint/face path. The unlock lasts until Tela locks again.
- **Re-authentication for sensitive actions.** Backup export, backup import,
  changing or turning off the PIN and key rotation ask for the app-lock PIN or
  fingerprint/face when app lock is on. When no screen lock exists at all, the
  dialog says so plainly instead of pretending to verify.
- **Clipboard lifecycle controls.** "Clear copied message text" wipes message
  text copied from a conversation after the OTP-guard delay; "Clear clipboard
  when leaving Tela" empties the system clipboard on background (best effort);
  a "Clear clipboard now" button clears it immediately.
- **Panic action on notifications.** Message notifications gain a "Lock Tela"
  action (when app lock is on): one tap locks Tela, closes the open
  conversation, clears the clipboard and cancels Tela's notifications. The
  Quick Settings tile keeps working as before.
- **Failed unlock attempts log.** Wrong PINs (lock screen, category gate,
  Ledger gate, sensitive-action prompts) and biometric mismatches are recorded
  in encrypted storage as counts and times only - never what was typed. The
  log is shown in Security health and in Settings, and can be cleared.
- **Security health expansion.** The dashboard now also covers lock-on-minimize
  state, notification preview exposure, clear-clipboard-on-leave, backup
  freshness (age of the latest encrypted backup), update-check recency and
  failed unlock attempts.
- **Tests.** Unit tests for preview resolution and masking encode/decode,
  failed-unlock log codec, key-alias rotation and backup key aliases; 348 total
  unit tests passing.

### Changed

- Conversation export redaction now masks long digit runs (account/card
  numbers keep only their last four digits) in addition to OTP codes; amount
  figures are never treated as OTPs.
- Emergency/panic lock now also cancels Tela's notifications, not just the
  clipboard and the open conversation.
- `versionCode` 22 -> 23, `versionName` `3.1.0-alpha03` -> `3.1.0-alpha04`.

### Not in this release (honest status)

- Duress / secondary PIN: still planned, needs careful design; not shipped.
- Incoming MMS retrieval, on-device translation and Wear OS remain planned.
- MMS status stays carrier-dependent (Sent / Failed only); no Delivered or
  Read is ever shown.

## [3.1.0-alpha03] - 2027-01-01

UI refresh pass 1: denser inbox rows, system contact photos as avatars, sticky
day separators, a full-screen MMS photo viewer with zoom and share/save, a
richer composer with quick-reply strip and emoji row, and an unread badge on
the Messages tab. Real on-device SMS is unchanged. Everything runs on the
phone; 0 sent to cloud by Tela.

### Added

- **Contact photo avatars.** When Android Contacts permission is granted and
  the sender is a saved contact with a photo, Tela shows that photo in the
  inbox row, conversation header and contact card, decoded locally at a small
  size. Without a photo, permission or on decode failure, the monogram
  fallback stays.
- **Sticky date separators.** Conversation messages are grouped by calendar day
  with Today, Yesterday or date labels that stay pinned while scrolling.
- **Full-screen MMS photo viewer.** Tap a stored MMS photo to open it
  full-screen with pinch-zoom (1x-5x), drag while zoomed, double-tap zoom and
  swipe between the conversation's photos. Share opens Android's share sheet
  with a local cache copy; Save a copy writes to the location you choose.
- **Richer composer.** Quick replies appear as a horizontal strip above the
  message box when available, an emoji button toggles a local emoji row that
  appends to the draft, and the queued photo preview stays above the box.
- **Unread badge on Messages tab.** The bottom navigation shows an unread
  count badge on Messages.
- **Tests.** Unit tests for calendar-day grouping and labels; 330 total unit
  tests passing; lint stays at the 2 pre-existing warnings; instrumented test
  sources compile.

### Changed

- **Denser inbox rows.** Shorter rows with compact spacing, clearer sender
  line, single-line preview, category dot and label, SIM chip and unread/star
  badges.
- Conversation date separator becomes a compact pill over an opaque strip so
  messages do not show through pinned headers.
- `versionCode` 21 -> 22, `versionName` `3.1.0-alpha02` -> `3.1.0-alpha03`.

## [3.1.0-alpha02] - 2027-01-01

Selection, bulk actions and safe delete release: delete moves messages to a
local Trash with Undo first, Trash restores or permanently deletes them, the
inbox gets multi-select with bulk actions, conversations get smart selection,
duplicates can be moved to Trash, senders can be tagged, and auto-clean covers
every category. Real on-device SMS is unchanged. Everything runs on the phone;
0 sent to cloud by Tela.

### Added

- **Local Trash and Undo.** Deleting messages from a conversation, the inbox
  selection or duplicate cleanup moves them to Tela's encrypted local Trash.
  Provider rows are untouched until Trash is emptied, so Restore and Undo work
  losslessly. The snackbar offers Undo for the last batch. A dedicated Trash
  screen lists trashed messages with Restore and Delete forever, plus Empty
  trash, and Settings links to it.
- **Inbox multi-select and bulk actions.** Long-press an inbox row or choose
  Select conversations from the inbox menu. Select all, mark read, archive,
  save the latest message, tag the sender or move the selected conversations
  to Trash. Swipe actions pause while selecting.
- **Smart selection in conversations.** The selection bar adds a menu to select
  all messages, all from this sender, all in the conversation's category, by
  type (OTP, links, attachments, MMS, SMS) and by date range (last 7 days, last
  30 days, older than 30 days).
- **Clearer delete confirmations.** Every move-to-Trash and permanent-delete
  prompt counts SMS, MMS, MMS attachment parts, address rows and stars, and
  explains what permanent delete removes. Trash keeps the exact provider
  behavior: no recycle bin exists in Android's SMS store.
- **Duplicate cleanup.** Finds copies with the same normalized sender,
  direction, text and timestamp in the loaded inbox, keeps the first copy and
  moves the extras to Trash for review.
- **Category tags.** Tag selected senders with any Tela category to override
  Shield's automatic label in the inbox and filters; remove the tag to return
  to automatic classification. Stored encrypted on the phone.
- **Auto-clean any category.** Scheduled cleanup rules now offer every
  category, including Personal, all off by default. When enabled, Personal is
  only deleted if the user turns it on explicitly.

### Changed

- Clean Slate now clears the local Trash layer too and notes that it skips
  Trash and cannot be undone.
- Auto-clean copy no longer says Personal is never touched; it explains that
  Personal is only touched when enabled.
- `versionCode` 20 -> 21, `versionName` `3.1.0-alpha01` -> `3.1.0-alpha02`.

### Tested

- Unit tests for smart selection, selection summaries, duplicate grouping and
  normalized addresses, and Trash encoding/decoding with corrupt-data limits.
- Existing unit tests remain green (327 total); lint stays at the 2
  pre-existing warnings; instrumented test sources compile.

## [Unreleased]

### Added

- Documentation set: updater guide, releasing guide, architecture, testing checklist,
  roadmap, contributing, security policy and release notes.
- GitHub Actions CI (tests, lint, debug APK artifact) and signed release workflow.
- Release signing configuration driven by `TELA_*` environment variables.

## [3.1.0-alpha01] - 2027-01-01

Updates and release notes release: a new-release popup, opt-in automatic
downloads with Wi-Fi-only default, pause/resume/cancel, one-tap install,
after-update "What's new", update channel choice and installed build number.
Real on-device SMS is unchanged. Everything new runs on the phone; 0 sent to
cloud by Tela.

### Added

- **New-release popup.** Shows the version, download size and a short "What's
  new" summary with Update, Remind me later and Skip version. A running
  download shows progress with Pause and Cancel; a ready file offers one-tap
  Install update. Closing the popup during a download keeps it going.
- **Opt-in automatic downloads.** Automatic checking stays on; automatic
  downloading is off by default and waits for Wi-Fi by default. A waiting
  download starts on its own when Wi-Fi becomes available; manual downloads
  work on mobile data when tapped.
- **Pause, resume, cancel and retry.** Paused and failed downloads keep their
  partial file and resume with an HTTP Range request (restarting cleanly if
  the server ignores it); cancel removes the partial file.
- **What's new after updating.** Bundled notes appear once after an update and
  are always available in Settings, offline.
- **Update channel choice.** Stable (final releases only) or Early access
  (also alpha and beta builds); pre-release builds default to Early access.
  Settings shows the installed version and build number.
- **Tests.** Unit tests for prerelease parsing, channel filtering, popup
  rules, Wi-Fi-only gating, post-update notes and bundled note hygiene; Compose
  UI test sources for the popup states and What's new dialog.

### Changed

- Update settings grouped as check automatically, download automatically
  (opt-in), Wi-Fi only, update channel and What's new.
- Update cards and popups describe the source only as Tela's signed update
  channel.
- `versionCode` 19 -> 20, `versionName` `3.0.0-alpha08` -> `3.1.0-alpha01`.

## [3.0.0-alpha08] - 2026-12-26

MMS release: send picture messages and delete individual MMS, plus a test and
polish pass. Real on-device SMS is unchanged. Everything new runs on the phone;
0 sent to cloud by Tela.

### Added

- **Send MMS (text plus one photo).** The conversation composer gains an attach
  button. A picked photo is read, downscaled and re-encoded as JPEG on this
  phone so the message fits inside the size a carrier MMSC accepts (about 280 KB
  per photo). Tela composes the MMS SendReq PDU itself and hands it to Android's
  system MMS service, which uploads it over the carrier's MMS APN. Tela never
  talks to the MMSC and never uploads your photo or message itself.
- **MMS send status and retry.** An outgoing MMS shows Sending, then Sent, or
  Failed with a Retry action. When Tela is the default SMS app, Android's MMS
  service writes the outgoing row (sent or failed) once the upload finishes. MMS
  has no carrier delivery report, so Tela never claims Delivered or Read for an
  MMS. A failed MMS is resent by rebuilding it from the parts the provider still
  stores.
- **Delete individual MMS.** Multi-select delete now removes MMS messages too:
  the row, its stored parts and part files, its address rows and any local copy
  Tela made of a part, plus any stars on it. Thread delete, category delete and
  Clean Slate reuse the same cleanup.
- **Instrumented and UI tests.** New `androidTest` sources cover MMS staging
  (FileProvider round-trip, grant targets, stale-file cleanup) and the composer
  (attach button present, send disabled until there is text or a photo). They
  compile with the app and run with `connectedDebugAndroidTest`.
- **MMS unit tests.** A test-only WAP/WSP parser round-trips the composed PDU
  byte-for-byte (headers, parts, long names, large attachments); attachment
  preparation and the MMS message-box to delivery-state mapping and delete-id
  parsing are unit tested without a device.

### Changed

- **Settings simplification.** App lock, security health, screenshot protection
  and privacy locks share one "Privacy & security" heading; manual and scheduled
  backups share one "Backup & restore" section; spacing is tighter. No feature
  removed.
- **Ledger simplification.** The monthly-summary toggle and CSV export merge into
  one compact controls card; list spacing is tighter. Every feature is unchanged.
- **Honest strings.** Settings, onboarding and setup text now say MMS sending is
  supported while incoming MMS download is not.
- `versionCode` 18 -> 19, `versionName` `3.0.0-alpha07` -> `3.0.0-alpha08`.

### Honest limits

- MMS send supports text plus one photo per message; a photo that cannot fit the
  cap is refused with a plain message rather than sent broken.
- MMS delivery status is carrier-dependent (Sent or Failed only); Tela never
  shows Delivered or Read for MMS and never fakes SMS "Read" receipts.
- Sending MMS needs mobile data and a carrier MMS plan; with either off, the send
  fails and Tela says so.
- Incoming MMS download and viewing (WAP push retrieval) is still not implemented;
  an incoming MMS shows a notification only.
- Real carrier MMS end-to-end behavior could not be verified in this build
  environment (no attached device or carrier); it relies on Android's documented
  `SmsManager.sendMultimediaMessage` API and the system MMS service.

## [3.0.0-alpha07] - 2026-12-26

One combined "everyday power" release covering four bundles: Inbox Mastery, a
Shield evidence pack, Ledger bills and subscriptions, and Vault health. Real
on-device SMS is unchanged. Everything new runs on the phone; 0 sent to cloud.

### Added

- **Saved messages and inbox polish.** Long-press any message in a conversation
  to enter multi-select, then star, view details, forward (as a new SMS), copy
  or delete selected messages. Starred messages are stored as encrypted ids on
  this phone and surface under the inbox's new Saved chip with a star badge on
  their conversation. Multi-select delete removes SMS rows through Android's
  provider; MMS messages cannot be deleted individually yet and are kept.
- **Message details.** A multi-select Details action shows SIM, full timestamp,
  estimated encoding (GSM-7 or Unicode) and SMS parts, category, delivery status
  and reason, MMS attachment info and Shield reason.
- **Inbox search refinement and swipe actions.** Search adds Has link, Has OTP,
  Has money and Any time / Today / Last 7 days / Last 30 days chips. Swipe a
  conversation right to pin/unpin it or left to archive/unarchive it; the row
  snaps back and nothing is deleted.
- **Thread export and custom quick replies.** Conversation menu -> Export
  conversation saves plain text or JSON through Android's file picker with a
  Mask OTP codes option (on by default). Quick replies are user-editable
  encrypted phrases (up to 20, 240 characters each) added in Settings, listed
  from the conversation menu and composer and inserted with one tap.
- **Shield evidence pack.** On flagged conversations the safety banner adds
  Share with trusted contact (opens Android's share sheet with a redacted
  summary) and Export evidence (saves a redacted plain-text summary via the file
  picker). OTP codes are replaced with [OTP hidden] and long digit runs keep
  only their last four digits; rupee amounts survive for the report. Tela never
  sends or files anything itself; official channels remain 1930,
  cybercrime.gov.in and 1909.
- **Bills, dues and refund matches.** Ledger surfaces bill, EMI, rent and
  recharge style debits with a due day parsed from the SMS, plus a Remind
  action that sets a local reminder for the parsed due date or tomorrow 9:00 am
  when no future date is known. A second card lists heuristic refund-to-debit
  matches and failed or declined payment messages.
- **Ledger search, filters and optional monthly summary.** The transaction list
  gains text search over merchant and sender, direction chips (All, Money in,
  Money out) and category chips. An off-by-default Monthly summary switch posts
  at most one count-only notification a month (how many spends and credits were
  seen; no amounts, merchants or message text) after an inexact alarm or the
  next app open.
- **Screenshot protection presets.** Settings adds one-tap OTP, Transactions,
  Spam & fraud and All chats protection (plus Turn off all) using Android's
  secure-window flag, with a count of protected conversations; each chat can
  still be toggled from its menu.
- **Scheduled encrypted backups.** Optional every 7, 14 or 30 days (off by
  default), Tela seals a device-key encrypted backup into the app's backups
  folder, keeps the newest 3 and trims older copies. A Back up now button and
  last-run label are included; alarms are inexact and missed runs catch up the
  next time Tela opens.
- **Security health 2.0.** The dashboard adds Screenshot protection and
  Scheduled backups checks alongside the existing items, with a one-tap Protect
  fix for sensitive conversations.

### Changed

- Backup snapshot building moved into a shared helper used by manual export,
  Clean Slate's safety backup and scheduled backups.
- `OtpExtractor` gained an amount-aware variant so fraud evidence never masks
  rupee figures as OTPs.
- `versionCode` 17 -> 18, `versionName` `3.0.0-alpha06` -> `3.0.0-alpha07`.

### Honest limits (unchanged)

- MMS send, WAP push retrieval, an on-device ML model, voice transcription,
  translation and Wear OS remain not implemented and planned. Individual MMS
  delete is not implemented.
- Delivery status is carrier-dependent; Tela never fakes "Read" receipts.
- Bill due dates, refund matches and failed-payment detection are local text
  heuristics and can miss or misread bank wording; Tela never pays, contacts a
  bank or files a dispute.
- Reminder, summary and backup alarms are inexact and may be delayed by Doze or
  a reboot; Tela catches up when opened.
- Screenshot protection relies on Android's secure-window flag and cannot stop
  a rooted or compromised device, and scheduled backups stay in app storage on
  this phone.

## [3.0.0-alpha06] - 2026-12-25

Shield smarts and everyday quick-wins release: Shield sensitivity, a count-only
weekly digest, inline UPI payment-request warnings and report-fraud access on
spam threads, plus message reminders, a count-only home-screen widget, one-tap
OTP copy from notifications and an emergency-lock Quick Settings tile.

### Added

- **Shield sensitivity (Low / Balanced / Strict).** A Shield screen card shifts
  the fraud and spam thresholds together (Low +20/+15, Balanced default, Strict
  -15/-12), applies the choice wherever messages are classified on the phone and
  re-checks stored SMS locally when changed. Nothing is uploaded.
- **Weekly Shield digest.** Optional, off by default, count-only and local: the
  Shield screen shows last-7-days counts, and when enabled Tela posts at most
  one count-only notification per ISO week after a Monday morning inexact alarm
  or the next app open. No bodies, sender names or OTP digits; 0 sent to cloud.
- **UPI payment-request warnings.** Incoming messages with a `upi://pay` link
  or payment-request wording show a read-only inline warning card with payee,
  amount and reasons. Tela never opens a `upi://` link, starts a payment app or
  approves a collect request.
- **Guided fraud reporting on spam threads.** The safety banner's "Report
  fraud" action now appears on flagged spam as well as fraud threads; the dialog
  offers a copyable complaint summary, SMS to 1909, call 1930 and
  cybercrime.gov.in, and never sends or files anything itself.
- **Message reminders.** Per-conversation reminders with an optional note and
  five presets (1 hour, 3 hours, tomorrow 9 AM, 3 days, 1 week), a thread
  banner, a managed list (max 100), encrypted storage and notifications with
  Done and Snooze 10 min actions. Alarms are inexact and catch up on app open.
- **OTP one-tap copy from notifications.** OTP notifications gain a "Copy OTP"
  action that opens Tela, copies in the foreground and arms the clipboard guard;
  it waits for unlock if Tela is locked or an auto-lock is due.
- **Emergency-lock Quick Settings tile ("Lock Tela").** One tap locks Tela
  immediately when a PIN lock is set; without a PIN it opens Tela to set one.
- **Count-only home-screen widget.** Shows unread total, flagged threads,
  waiting OTPs and reminders set - never bodies, OTP digits or sender names -
  and asks to finish SMS setup when Tela is not ready.

### Changed

- In-thread OTP copy chips and the new notification action share `OtpExtractor`,
  so nearby rupee amounts are skipped when picking the code.
- `versionCode` 16 -> 17, `versionName` `3.0.0-alpha05` -> `3.0.0-alpha06`.

## [3.0.0-alpha05] - 2026-12-24

Update-channel release: an available update can no longer nag or pile up. You can
skip a version, dismiss a failed check, and automatic checks are throttled so
opening the app never hammers the network.

### Fixed

- **Updates could not be dismissed.** When a new release was published, the silent
  auto-check found it and (with "Automatic updates" on) downloaded it into a
  "Ready to install" state that had no skip or dismiss — it sat there and
  re-offered itself. Both "Update available" and "Ready to install" now have a
  **Skip this version** action.
- **Launch check had no throttle.** Every cold start fired an update network
  request. Automatic checks (launch and resume) are now throttled to at most once
  every 6 hours.
- **Failed checks could not be cleared.** A failed update check now has a
  **Dismiss** action.

### Changed

- A skipped version stays quiet on automatic checks; any newer release is offered
  again automatically, and a manual "Check for updates" always shows what is
  available. The Settings card shows when a version is skipped and can re-offer it.
- `versionCode` 15 -> 16, `versionName` `3.0.0-alpha04` -> `3.0.0-alpha05`.

## [3.0.0-alpha04] - 2026-12-24

Setup-flow hardening release: the "Allow SMS permissions" and "Set Tela as default
SMS app" buttons can no longer take the app down, and Android's own Default apps
screen is now a first-class fallback whenever the in-app role dialog is unavailable
or ignored.

### Fixed

- **Crash after "Allow SMS permissions".** The permission callback now refreshes
  state inside a guard, so a failure in the system dialog, a revoked permission or
  an OEM permission-controller quirk shows a message instead of crashing. If the
  dialog could not be opened at all, Tela offers the app's permission screen.
- **Dead "Set Tela as default SMS app" button.** When `RoleManager` is missing,
  the role is unavailable, the request intent cannot be launched or the dialog
  closes without granting the role, Tela now falls back to Android's Default apps
  settings (and app details on older phones) and tells the user what happened. A
  new "Open Android Default apps" button gives the same route directly.
- **Launch overlay.** If the intro animation is interrupted, the overlay always
  hands off (and a hard 4.5s cap guarantees it can never block taps).
- Inbox draft merge now de-duplicates conversation ids before handing them to the
  list, so a duplicate key can never crash the inbox.
- Inbox sorting is O(n) instead of O(n²) per keystroke on large inboxes.

### Changed

- Remaining unguarded preference writes, automation jobs, update checks, clipboard
  clearing and lifecycle/resume callbacks are all failure-isolated.

## [3.0.0-alpha03] - 2026-12-23

Stability release focused on the two most reported problems: crashes around becoming the
default SMS app, and confusion between the debug and release install channels.

### Fixed

- **Default-SMS-app crash paths hardened end to end.** Every store read/write
  (`SecureStore`, `SenderOverrides`, `ShieldLearning`, `ThreadPrefs`, `AppLockStore`),
  notification setup, provider cursor access and receiver entry point is now
  failure-isolated: a damaged preference, encrypted profile or provider row can no
  longer crash the app or drop an incoming SMS.
- `SmsDeliverReceiver` now saves the SMS first and runs Shield, Flow, mute and DND
  checks as best-effort layers, so notifications can never take the message down.
- `TelephonyRepository.loadConversations` isolates each provider row and message
  mapping; one malformed row no longer breaks the whole inbox. A last-resort plain
  message renderer keeps real SMS visible even if an optional feature fails.
- Notification action, reply, OTP cleanup and delivery-status receivers, and the
  intent router, are wrapped so a bad intent cannot crash the process.
- App-lock PIN handling and Clean Slate's reset path are failure-isolated.
- Silent update checks no longer surface a confusing "Release found" warning when
  the newest APK belongs to the other install channel; the state stays idle until
  the user checks manually.

### Changed

- Debug builds are labeled **"Tela debug"** on the home screen so they are never
  mistaken for the release app (they install side by side by design).
- Settings update card explains the debug/release channel difference and package
  names plainly.
- `versionCode` 13 -> 14, `versionName` `3.0.0-alpha02` -> `3.0.0-alpha03`.

## [3.0.0-alpha02] - 2026-12-23

Hotfix for a startup crash in `3.0.0-alpha01`: `TelaViewModel`'s `init` block refreshed
the new v3.0 state (privacy locks, hidden threads, category DND, SMS signature) before
their Compose state properties were initialized, which threw a `NullPointerException`
when the app opened. The properties are now declared before `init`, so launch works.

### Changed

- Moved v3.0 Compose state properties (`lockedCategories`, `hiddenThreadIds`,
  `showHiddenThreads`, `categoryUnlocked`, `smsSignatureEnabled`, `smsSignature`,
  `mutedCategories`) above `TelaViewModel.init`.
- `versionCode` 12 -> 13, `versionName` `3.0.0-alpha01` -> `3.0.0-alpha02`.
- All `3.0.0-alpha01` features and limits are unchanged.

## [3.0.0-alpha01] - 2026-12-23

The first v3.0 increment: Tela Shield 3.0 signals, Tela Ledger 2.0 insights, Tela Flow 3.0
automation, privacy locks and Material You. Real SMS read/send/receive is unchanged. All
data stays on this phone; nothing sends, pays, installs or deletes without your confirmation.

### Added

- **Shield 3.0 - sender verification:** flags messages that claim a bank/government identity
  from a sender that does not match (integrated into Shield scoring).
- **Shield 3.0 - coordinated scam waves:** groups the same scam wording arriving from 3+
  different senders and surfaces it on the Shield tab.
- **Shield 3.0 - duplicate-sender detector:** flags the same number used under different names.
- **Shield 3.0 - scam education cards:** bundled "how this scam works / what to do" explainers
  for KYC, OTP, digital arrest, loan, job, investment, APK and parcel scams.
- **Shield 3.0 - sender reputation:** encrypted per-sender trust/block history, recorded when
  you trust or block a sender (app, notification action or Flow rule) and shown in the contact card.
- **Ledger 2.0 - budgets:** set monthly per-category limits from the Ledger tab, with on-device
  progress bars and over-budget warnings (read from parsed SMS, never a bank).
- **Ledger 2.0 - merchant normalization:** groups merchant variants (AMAZON / Amazon Pay / AMZN).
- **Ledger 2.0 - recurring-charge detection:** spots subscriptions/bills/EMIs from repeated
  similar debits.
- **Ledger 2.0 - unusual-spend alerts:** flags transactions far above your recent average.
- **Ledger 2.0 - CSV export:** user-initiated export of your own ledger via the file picker.
- **Flow 3.0 - time-window rule support:** rules can be limited to hours, including windows that
  wrap past midnight; the engine honors and stores the fields (rule-editor UI for windows is
  planned for a later alpha).
- **Flow 3.0 - rule packs:** starter rules (bank fraud guard, delivery tracker, promo cleaner,
  OTP keep-safe) that stay off until you enable them.
- **Flow 3.0 - per-category DND:** silence notifications for whole categories; the SMS is still
  saved and trusted senders still alert.
- **Flow 3.0 - rule/template transfer foundation:** encrypted encode/decode helpers for moving
  rules between phones (file import/export UI comes in a later alpha).
- **Privacy locks:** per-category app-lock gate (PIN required when opening a locked category;
  lasts until Tela locks again) and hidden conversations (hide from the conversation menu, reveal
  with "Show hidden conversations" in Settings; resets on restart).
- **Clipboard vault:** copied OTPs are kept in an encrypted local vault with auto-expiry and can
  be viewed or cleared from Settings. The existing clipboard guard still clears the system
  clipboard after its delay (best-effort, as Android allows).
- **Messaging:** optional outgoing SMS signature (stored encrypted, applied only to messages
  Tela sends).
- **Platform:** Material You dynamic colour (Android 12+, brand colours as fallback).
- **Tests:** 37 new JVM unit tests (198 total) for Shield 3.0, Ledger 2.0, Flow 3.0 and
  reputation codecs.
- `versionCode` 11 -> 12, `versionName` `2.0.0-alpha07` -> `3.0.0-alpha01`.

### Honest limits

- On-device **ML model**, **MMS send**, **WAP retrieval**, **voice transcription**,
  **translation** and a **Wear OS** companion are **not implemented** - they need real
  training or device/carrier hardware and remain planned, never faked.
- Ledger budgets/recurring/unusual-spend are heuristic readings of SMS text, not bank data.
- Sender verification and spoof signals are risk opinions, not proof.
- The message-reminder store is not wired to a reminders UI or alarms yet.
- User is god: every send, report, export and deletion requires explicit confirmation.

## [2.0.0-alpha07] — 2026-12-22

Phase 3 (MMS + Messaging Core) + Phase 4 (AI Shield + Tela Ledger) combined, plus
automation and security extras. Real SMS keeps working; MMS send/WAP retrieval remain
planned.

### Added

- **MMS read/view:** Incoming MMS already stored by the system provider appears in
  threads. Image parts decode locally (bitmap, capped at 1600px); other parts open only
  after an explicit tap via FileProvider cache copy. MMS filter chip and MMS icon on
  inbox rows. MMS send and WAP-push retrieval are **not implemented**.
- **Per-contact default SIM:** `ContactSimStore` (encrypted, Android Keystore) lets you
  choose which SIM sends new messages to a contact, from the contact card. Falls back to
  thread SIM, then system default.
- **Tela Shield — offline scam blocklist:** Curated high-confidence patterns for KYC,
  OTP, digital arrest, parcel, loan, job, investment and UPI scams. Deterministic, no
  trained model. Integrated into Shield classification.
- **Sender spoof heuristics:** Flags DLT brand/header-to-link mismatch, phone numbers
  impersonating institutions, and cross-brand link claims. Risk signals only — not proof.
- **Tela Ledger:** Private on-device parsing of bank/UPI/card/ATM messages. Month summary,
  category breakdown, transaction list. Reading aid only — no payments, no bank links.
- **Fraud reporting:** Prepare a report and explicitly open 1909 SMS, 1930 helpline,
  cybercrime.gov.in or Chakshu. Tela never sends or submits anything for you.
- **Flow history:** Encrypted local record (last 100 rule firings) with sender and short
  preview. Rule simulator to test triggers before saving.
- **Emergency lock:** Instant lock, closes open conversation, clears clipboard
  (best-effort).
- **Tests:** 18 new JVM unit tests (161 total) for blocklist, spoof, ledger, MMS mapping,
  contact SIM, Flow history/simulator.
- `versionCode` 10 → 11, `versionName` `2.0.0-alpha06` → `2.0.0-alpha07`.

### Honest limits

- MMS send and WAP-push MMS retrieval are **not implemented** in this build.
- No trained ML model is shipped; on-device ML remains planned.
- Tela Ledger is a reading aid — not accounting software. Amounts and merchants depend on
  how each bank words SMS.
- Delivery status is carrier-dependent. "Genuine" link verdicts are risk opinions, not
  guarantees.
- All data stays on this phone. User is god: every send, report and deletion requires
  explicit confirmation; nothing happens silently.

## [2.0.0-alpha06] — 2026-12-22

Tela Shield link checker. Before a link in an incoming SMS opens, Tela Shield checks it
offline and warns you with a plain-English verdict: **Likely phishing**, **Looks like spam**
or **Looks genuine**. Real SMS read/send/receive is unchanged.

### Added

- **Pre-open link checker (`LinkShield`):** every link in an incoming SMS is checked
  on-device before the browser opens — both tappable links in the bubble and the link card.
  Outgoing messages you sent yourself open directly.
- **Three verdicts:** **Likely phishing**, **Looks like spam**, **Looks genuine**, each with
  a score, plain-English reasons and an honest warning message. Phishing verdicts also
  remind you never to share OTP, PIN, CVV or UPI PIN.
- **Warning dialog before opening:** shows the destination domain and full URL, why Tela
  Shield says this, and lets you **Stay safe** / **Open anyway** (or **Cancel** /
  **Open link** for genuine links).
- **Inline Shield badge** on incoming link cards: `Tela Shield: Likely phishing`,
  `Tela Shield: Looks like spam` or `Tela Shield: Looks genuine`.
- **Offline phishing heuristics:** brand impersonation against an official-domain list
  (SBI, HDFC, ICICI, Axis, Kotak, PNB, Paytm, PhonePe, Google Pay, Amazon, Flipkart,
  Myntra, Netflix, IRCTC, Income Tax, UIDAI, NPCI, Airtel, Jio, WhatsApp, YouTube and
  more), raw IP hosts, punycode lookalikes, `@` user-info disguise, `.apk`/`.exe` download
  links, unusual ports, unencrypted `http`, sensitive URL words (kyc, login, verify, otp,
  update, account…) and scam wording in the message (KYC, share OTP, UPI PIN, digital
  arrest, refund, lottery…).
- **Offline spam heuristics:** link shorteners, risky domain endings (`.xyz`, `.top`,
  `.click`, `.shop`…), promotional URL words and prize/offer language in the message.
- **Official-domain trust:** official bank/company domains (including their subdomains and
  official short links such as `amzn.to`) are recognised as **Looks genuine** with the
  reason "Official … domain", so KYC/bank wording from a real domain is not mislabelled.
- **Tests:** 15 new JVM unit tests (119 total) for phishing, spam, genuine and official
  domain verdicts, scoring, threshold behaviour and `LinkDetector` integration.

### Changed

- `versionCode` 9 → 10, `versionName` `2.0.0-alpha05` → `2.0.0-alpha06`.
- On incoming link cards, the hint now says links are checked and opened after you tap.
- `alpha06` is a focused security increment ahead of Phase 3: Phase 3 (MMS + core) moved to
  `2.0.0-alpha07` and Phase 4 (AI Shield + Ledger) to `2.0.0-alpha08`. Added
  `docs/V3_ROADMAP.md` with v3.0 feature suggestions.

### Honest limits

- The link check is **offline heuristics on the link text and message wording** — it does
  not open, resolve or fetch the website and has no cloud blocklist, so it cannot guarantee
  a site is safe. A genuine verdict means no strong phishing/spam signals were found.
- Shortened links cannot be resolved offline; they are treated as spam/caution (or phishing
  when combined with scam wording), and official short domains are recognised only for
  brands in the bundled list.
- Brand impersonation only covers brands in the bundled list and can still be fooled by
  new phishing domains; never enter OTP, PIN, CVV or UPI PIN from a link.
- There is no link-safety warning on outgoing messages you sent yourself.

## [2.0.0-alpha05] — 2026-12-22

Persistent SMS delivery status. Every message you send now shows whether it reached the
recipient, and that status survives app restarts and reboots. Real SMS read/send/receive
is unchanged.

### Added

- **Delivery status under outgoing bubbles:** plain-language labels with icons —
  **Sending…**, **Sent · awaiting delivery report**, **Delivered · time**, **Not delivered**
  (with the carrier's reason and a **Resend** action) and **Not sent** (with the failure
  reason and a **Retry** action).
- **Persistent, encrypted delivery records:** sent and delivery reports are stored per SMS
  row in `SecureStore` (Android Keystore AES-256-GCM, key `delivery_reports_v1`, bounded
  to 500 newest entries). Status survives process death, app restarts and reboots, and is
  pruned automatically when messages are deleted or are no longer in the provider.
- **Multipart-aware tracking:** every part must be accepted by the radio and confirmed by
  the carrier; any failed part marks the message **Not sent** or **Not delivered**.
- **Human-readable failure reasons:** sent-report error codes (no network service, radio
  off, network rejected, queue limit, FDN, short-code errors) and non-zero carrier
  TP-Status delivery reports (congestion, busy, unavailable, no response, rejected, or
  carrier code) are mapped to plain English.
- **Tests:** 16 new JVM tests (104 total) for the delivery state machine, delivery-before-sent
  report ordering, multipart failures, hydration, failure-reason mapping, and JSON
  persistence codec round-trips, clamping, corruption handling and record caps.

### Changed

- `versionCode` 8 → 9, `versionName` `2.0.0-alpha04` → `2.0.0-alpha05`.
- The sent timestamp (`date_sent`) is now written when Tela sends an SMS.
- Outgoing messages loaded from the provider that Tela did not track (older messages or
  sent by another app) show **Sent** without "awaiting delivery report".
- Deleted threads/messages and Clean Slate also remove their delivery records.

### Not possible (honest limit)

- **Read receipts for standard SMS:** SMS has no read-receipt protocol, so no SMS app can
  know when the other person opens a message on their phone. Tela never shows a fake
  "Read" status. Delivery confirmation depends on the carrier returning a delivery report;
  when it does not, the message stays **Sent · awaiting delivery report**.

## [2.0.0-alpha04] — 2026-12-22

Phase 2 "Flow 2.0" automation, plus inline notification reply for people and on-device
link previews. Real SMS read/send/receive is unchanged.

### Added

- **Flow 2.0 automation engine:** user-defined if/then rules evaluated on every incoming
  SMS (while Tela is the default SMS app). Triggers cover sender substring/contact name,
  sender type (phone number vs company header), saved-contact state, body contains
  any/all terms, optional regex and Shield category; actions cover relabel, archive,
  mute, block, trust, Tela Flow alert, auto-reply and delete. Per-rule cooldown; rules
  never downgrade a Fraud flag.
- **Templates:** save, edit and delete reusable replies in Settings → Automation and
  insert them from the chat composer (encrypted, up to 100).
- **Scheduled send:** composer "Send later" presets (30 min, 1 h, 3 h, 8 PM, 9 AM),
  inexact alarm delivery via a non-exported receiver, catch-up when Tela next opens,
  and a scheduled-messages list with cancel in Settings → Automation.
- **Archiving:** archive/unarchive from the conversation menu; archived threads move to
  a new Archived filter in the inbox without deleting any SMS.
- **Per-contact DND:** choose a silence window per contact from the conversation menu
  (trusted senders still alert), with a badge in the inbox and a list in Settings.
- **Auto-clean by age:** auto-delete OTP, Transactions, Promotions or Spam older than
  7/30/90 days (Personal is never touched; non-OTP categories need Shield enabled).
- **Daily digest:** optional count-only daily notification (unread, Shield-flagged, OTPs
  waiting) at a chosen hour, caught up on next app open.
- **Inline reply in notifications:** the Reply box appears only for numeric phone
  numbers with Personal messages; company headers and OTP/Transactions/Promotions/
  Spam/Fraud messages never get one. The reply receiver re-checks the numeric address
  and the default-SMS role before sending.
- **Link previews:** on-device detection of http(s)://, www. and common bare domains.
  Links are tappable and the first link shows a compact card (domain + URL) that opens
  the default browser. No remote metadata is fetched, so no URL leaves the phone.
- **Tests:** 26 new JVM tests (88 total) for inline-reply policy, link detection and
  Flow 2.0 rule matching, cooldowns, auto-reply loop guards and encrypted-store JSON
  round-trips.

### Changed

- `versionCode` 7 → 8, `versionName` `2.0.0-alpha03` → `2.0.0-alpha04`.
- Templates, scheduled messages, contact DND windows, rules and rule category overrides
  live encrypted in `SecureStore` (Android Keystore AES-256-GCM); clearing app data
  removes them.
- Settings Tela Flow section is followed by a new Automation section; the inbox and
  conversation screens gained archived/DND/template/send-later surfaces.

### Known limitations

- Scheduled sends, digest, OTP cleanup and auto-clean use inexact Android alarms:
  Doze or a reboot can delay them; Tela catches up when you next open the app, so work
  can be late but not lost while the app stays installed.
- Auto-reply is off unless enabled per rule and sends a real SMS (carrier charges may
  apply); it waits at least 60 minutes between replies, never replies to company
  headers, blocked senders, STOP or auto-reply text, and a failed send is not retried.
- Rules act only on SMS delivered to Tela while it is the default SMS app; there is no
  cloud sync of rules/templates.
- Link cards show the domain and URL only (no remote title/image preview), and MMS
  remains planned for Phase 3.

## [2.0.0-alpha03] — 2026-12-19

Modern SMS notifications.

### Changed

- **MessagingStyle notifications:** incoming SMS now render as a modern conversational
  notification (chat bubble from the sender with timestamp, branded colour) instead of the
  plain big-text style. Quick actions (Mark read / Delete / Not spam) and OTP lock-screen
  masking are preserved.
- The existing **"Hide message previews"** option now governs the conversation preview: with
  previews on, the message body appears in the chat bubble; with previews off, only the sender
  and "New message" are shown.

### Known limitations

- Notification rendering varies by launcher/OEM; verify on-device. MMS notifications remain the
  honest "not supported yet" notice until Phase 3.

## [2.0.0-alpha02] — 2026-12-19

Phase 1 "Vault 2.0" completion: biometric app lock and per-thread security. SMS
read/send is unchanged.

### Added

- **Biometric app lock:** optional fingerprint/face unlock via `androidx.biometric`
  (`BiometricPrompt`) on the lock screen, alongside the PIN and device screen-lock paths.
  Shown only when the device has enrolled biometrics; falls back to PIN otherwise.
- **Per-thread "secure":** from a conversation menu, mark a thread secure to block
  screenshots/recents previews (`FLAG_SECURE` while it is open) and hide its message
  preview in the inbox, with a lock badge. Stored encrypted in `SecureStore`.

### Changed

- `MainActivity` now extends `FragmentActivity` (required by `androidx.biometric`).
- `versionCode` 5 → 6, `versionName` `2.0.0-alpha01` → `2.0.0-alpha02`.

### Known limitations

- Per-thread "secure" blocks screenshots and hides the inbox preview; it does not add a
  second auth gate beyond app lock. Per-category lock and full-text search filters remain
  planned (see `docs/V2_ROADMAP.md`).

## [2.0.0-alpha01] — 2026-12-19

First **v2.0** alpha — Phase 1 "Vault 2.0" security increment. Builds on the 0.3.x real-SMS
core; nothing about SMS reading/sending changed.

### Added

- **Encrypted backup export / import:** save an AES-256-GCM `.tela` backup to a file you
  control (Storage Access Framework) and restore from it. Without a passphrase the export is
  bound to this phone's Keystore key; with a passphrase (PBKDF2 + AES-256-GCM) it is portable
  to another device. Import skips duplicates already in the inbox.
- **Clipboard OTP guard:** optionally clears copied one-time codes from the clipboard after a
  short, user-chosen delay (15s–2min). Best-effort, since Android restricts background
  clipboard writes.
- **Security Health Dashboard:** a Settings card that audits app lock, notification hiding,
  OTP masking, clipboard guard, Shield and encrypted-backup state, with a score and one-tap
  fixes for what is off.

### Changed

- `versionCode` 4 → 5, `versionName` `0.3.0-alpha02` → `2.0.0-alpha01`.

### Known limitations

- Phase 1 is partial: biometric app lock, per-thread/per-category lock and full-text search are
  still in progress (see `docs/V2_ROADMAP.md`).
- MMS, on-device ML and Tela Ledger remain planned for later v2.0 phases.

## [0.3.0-alpha02] — 2026-12-19

Updater verification build. No functional changes from `0.3.0-alpha01`; published to verify
in-app auto-update end to end — a `v0.3.0-alpha01` release install detects, downloads and
confirms this newer version automatically.

### Changed

- `versionCode` 3 → 4, `versionName` `0.3.0-alpha01` → `0.3.0-alpha02`.

## [0.3.0-alpha01] — 2026-12-19

Hardening release: security, adaptive Shield, Flow automation and a cleaner updater.
Real SMS from 0.2 keeps working exactly the same.

### Added

- **Tela Vault encryption (`SecureStore`)**: Android Keystore AES-256-GCM encrypted
  storage for blocked/trusted senders, per-sender drafts, thread pin/mute preferences,
  the Shield learning profile and the app-lock PIN hash/salt. Legacy plaintext sender
  prefs from 0.1/0.2 are migrated once and cleared.
- **App lock**: 4–6 digit PIN stored as a salted PBKDF2-HMAC-SHA256 hash, 5-attempt
  lockout with 30 s cooldown, auto-lock after leaving Tela (instant/1/5/15 min),
  optional Android device screen-lock unlock, `FLAG_SECURE` screenshot/recents blocking
  while enabled and tapjacking protection (`filterTouchesWhenObscured`) always on.
- **Adaptive Shield learning**: bounded on-device sender counters and token weights
  learned from Trust / Not spam / Block / reply / send behaviour, stored encrypted in
  `SecureStore`, with plain-English adjustment reasons and a "Reset learned behaviour"
  control. Hard fraud signals (shortened links, APK links, OTP-sharing requests) still
  override learned trust.
- **Shield signal upgrades**: `LinkRiskAnalyzer` (shortened links, raw-IP hosts,
  punycode, risky TLDs, HTTP, `.apk`), `DltHeaderParser` (DLT prefixes, entity codes
  and brand hints), expanded India scam/spam/promotion rules and a doorstep-delivery
  exception so "share OTP with the delivery agent" from a registered header stays
  transactional.
- **Tela Flow**: encrypted per-sender drafts (debounced, survives restarts), OTP
  auto-delete after 5/15/30/60 min via alarms with catch-up on app open, quiet hours
  with a trusted-sender override, conversation pin/mute, retry for failed sends, and a
  composer SMS encoding/parts counter (GSM-7 vs Unicode).
- **Notification quick actions**: Mark read, Delete and (for flagged messages) Not
  spam, handled by a non-exported `NotificationActionReceiver`.
- **Sender management**: Settings dialog to review, unblock or remove trust.
- **Encrypted Clean Slate**: AES-256-GCM `.tela` backups using the device Keystore key
  by default or an optional PBKDF2 passphrase; legacy `.json` backups are deleted on
  upgrade; new OTP-only and spam/fraud/promotions-only scopes; restore from the latest
  backup with duplicate skipping.
- **Updater refinements**: neutral update wording without the hosting platform name,
  and a 6-hour periodic recheck on resume when unlocked.
- **Tests**: 33 new unit tests (adaptive Shield, link/DLT signals, SMS encoder, quiet
  hours, PIN hashing, backup crypto/format/codec, draft/thread helpers) for 62 total.

### Changed

- Settings Security card now shows real app-lock controls and encryption status; Flow
  card shows OTP cleanup and quiet hours; Shield tab shows adaptive-learning stats.
- `SenderOverrides`, `ThreadPrefs`, `DraftStore` and `ShieldLearning` moved from plain
  SharedPreferences to encrypted `SecureStore`.

### Known limitations

- MMS download, viewing and sending are **not implemented**; incoming MMS only shows a
  notification, and MMS is deleted by Clean Slate.
- App lock protects the Tela UI only; it does not encrypt Android's system Telephony
  store, and forgetting the PIN requires clearing app data.
- Backups are device-bound by default; passphrase backups can only be restored inside
  Tela's app-private storage (no export/import UI yet).
- OTP auto-delete uses inexact alarms and can be delayed by Doze; it catches up when
  Tela next opens.
- Adaptive Shield is bounded statistical learning, not a trained ML model.
- Delivery reports are kept in process memory; after a restart outgoing messages show
  as Sent.
- No open-source license file yet; GPL-3.0 is planned from v1.1.
- Debug builds can check updates but cannot install production-signed release APKs.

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

[Unreleased]: https://github.com/learnerarchitecture-debug/tela/compare/v2.0.0-alpha03...HEAD
[2.0.0-alpha03]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v2.0.0-alpha03
[2.0.0-alpha02]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v2.0.0-alpha02
[2.0.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v2.0.0-alpha01
[0.3.0-alpha02]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.3.0-alpha02
[0.3.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.3.0-alpha01
[0.2.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.2.0-alpha01
[0.1.0-alpha01]: https://github.com/learnerarchitecture-debug/tela/releases/tag/v0.1.0-alpha01
