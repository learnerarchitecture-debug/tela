# Tela v3.1 — Roadmap

> **Status: shipped as `3.1.0`.** `3.1.0-alpha01` ships section 1, **Updates and release
> notes**: new-release popup, opt-in automatic downloads with a Wi-Fi-only default,
> pause/resume/cancel downloads, one-tap install, what's new after updating, update
> channel choice and the installed build number. `3.1.0-alpha02` ships section 4,
> **Selection, bulk actions and safe delete**: local Trash with Undo and restore,
> inbox multi-select bulk actions, smart conversation selection, clear delete
> confirmations, duplicate cleanup, encrypted category tags and auto-clean for any
> category. `3.1.0-alpha03` ships UI refresh pass 1: denser inbox rows, system contact
> photo avatars, sticky day separators, a full-screen zoomable MMS photo viewer with
> share/save, quick-reply strip and emoji row in the composer, and an unread badge on
> the Messages tab. `3.1.0-alpha04` ships the section 3 security core: secure key
> rotation, lock-on-minimize and lock-on-notification-open timing, per-category and
> per-conversation notification preview masking, a Ledger privacy lock, re-auth for
> sensitive actions, clipboard lifecycle controls, a panic lock notification action,
> a count-only failed-unlock log and an expanded Security health dashboard.
> `3.1.0-alpha05` ships section 5, **Messaging, MMS and scheduling**: multi-photo
> MMS (up to 10 photos, each compressed on this phone), editable scheduled sends
> with daily/weekly recurrence, reboot re-arm for scheduled sends, group
> picture-message labelling and an honest MMS status pass. Within section 5,
> incoming MMS retrieval (the platform does not hand incoming MMS content to
> third-party default SMS apps), audio/vCard/location attachment types and
> contact-card notes remain planned. Correction: the guided 1909/1930
> reporting links already shipped in v2.0.0-alpha07; earlier 3.1 notes
> mislabelled them as planned.
> `3.1.0-alpha06` ships the notifications, platform and accessibility
> increment: split OTP/transaction notification channels with independent
> Android controls, an Archive notification action, launcher shortcuts for New
> message and Search messages, reboot re-arm for reminders, digests and
> scheduled backups, reduced-motion support and an accessibility label audit.
> Within section 6, notification grouping and per-category quiet-hours remain
> planned. `3.1.0-alpha07` ships the section 7 Shield/Ledger increment:
> spending trends, opt-in budget threshold alerts and ledger corrections
> (category overrides and "not a transaction" fixes with undo); the offline
> blocklist, spoofing signals, recurring detection, bills and refunds already
> shipped in earlier increments and are unchanged. Per-category Shield
> sensitivity tuning remains planned. `3.1.0-alpha08` starts the India-first
> increment: bundled regional reply samples (Hindi, Marathi, Tamil, Telugu,
> Bengali, Gujarati, Kannada) importable into Templates, and an opt-in
> national-holiday quiet mode for the three fixed national holidays.
> The rest of section 2 (two-pane, settings search/reorg, customisable inbox,
> empty-state/onboarding refresh, accent theming, iconography polish), the
> section 3 duress PIN, and section 8's full UI localisation and on-device
> translation are still planned, not started.
> This is the next minor after `3.0.x`. It picks up
> where `3.0.0-alpha08` left off (MMS send + delete, instrumented tests, Settings and
> Ledger simplification) and turns the themes users keep asking for — a clearer update
> flow, a fresher UI, deeper security and powerful "select to delete" — into a concrete
> plan. Each item lands as a `3.1.0-alphaNN` increment with tests and an updated
> changelog. Real on-device SMS stays the backbone throughout:
> default SMS role, real inbox and threads, `SmsManager` sending, incoming SMS and
> notifications, deletion and dual-SIM basics keep working in every increment.

**Effort tags:** S = days · M = 1–2 weeks · L = 3–6 weeks · XL = weeks+.

**Non-negotiables (same DNA as v2.0 / v3.0):**

- On-device by default: no cloud, no ads, no analytics, no telemetry, no hidden network calls.
- India-first, English-first UI with a clear path to regional languages.
- Honest labels: never claim encryption, ML, RCS, read receipts or cloud features that the
  platform or the implementation cannot actually provide.
- Same release signing key so every v3.x updates in place.
- Destructive actions are always confirmable and, where the platform allows, reversible.
- Updates are never silent, never nagging and always skippable.

---

## 1. Updates and release notes — Effort: M

The next-build priority: make updating Tela obvious, quick and informative, and make sure
people actually see what changed.

| Idea | What it does | Effort |
|---|---|---|
| New-release popup | When a newer version is available, open a clear popup with the version, APK size and a short "what's new" summary, with **Update**, **Skip this version** and **Remind me later** choices | M |
| Auto-download | An opt-in setting to download the update APK in the background (Wi-Fi only or always, user choice) so it is ready the moment the user taps install | M |
| One-tap install | Hand the downloaded APK straight to Android's package installer with a single tap; the user confirms the install because Android requires confirmation for every APK | S |
| What's new after updating | On the first launch after an update, show the release notes for the version just installed so the changes are impossible to miss | S |
| Bundled what's-new | Ship a short local "what's new" for the installed version (shown in Settings and after update) so it works even offline | S |
| Honest update states | Clear, calm states for checking, available, downloading (with progress), downloaded, up to date and failed; never nag, always skippable | M |
| Update channel choice | Let users pick a stable or early-access channel and see the current version and build number in Settings | S |
| Download controls | Pause/cancel a download, retry a failed one, and respect metered-data warnings before any background download | S |

**Honest limit:** Android requires the user to confirm every APK installation, so
"auto-install" here means the update is downloaded and prepared automatically and installed
with one tap — Tela cannot install silently and will not pretend otherwise. Background
downloads are strictly opt-in and never happen without a clear notice.

---

## 2. UI refresh and navigation — Effort: L

The headline "changing in UI" work: a cleaner, denser, more modern Tela without losing a
single feature.

| Idea | What it does | Effort |
|---|---|---|
| Material 3 expressive pass | Refresh type scale, shape, elevation and colour roles across inbox, conversation, Ledger, Shield and Settings on the existing Material 3 base | L |
| Denser inbox rows | Tighter conversation rows: clearer sender line, preview, time, SIM chip, category dot and unread/star badges in less vertical space | M |
| Conversation polish | Refined bubble spacing, sticky date separators, better attachment previews, inline reply affordances and clearer outgoing status | M |
| Full-screen attachment viewer | Tap an MMS photo or video to open a full-screen viewer with pinch-zoom, swipe and share/save actions | M |
| Two-pane layout | Inbox + conversation side by side on tablets and foldables; single pane on phones | M |
| Navigation refresh | Rework the bottom navigation / tab structure so Messages, Ledger, Shield and Settings are faster to reach; consistent top-level headers | M |
| Settings reorganisation | Continue the alpha08 simplification: group remaining advanced rows and add a settings search box | M |
| Customisable inbox | Reorder, hide or collapse categories (OTP, Transactions, Spam) and pin favourite filters at the top | M |
| Contact avatars | Use the system contact photo (when available) as the conversation avatar, with a clean monogram fallback | S |
| Richer composer | Template and quick-reply row, emoji affordance and an attachment preview strip above the message box | M |
| Empty and error states | Friendly, honest empty states for inbox, search, Ledger and Shield, each with a clear next action | S |
| Onboarding refresh | Shorter, visual first-run that explains real SMS, Shield, Vault and the no-cloud promise | M |
| Theming | Polished light/dark schedules, better Material You fallbacks and optional accent choices | S |
| Iconography and motion | Consistent icon set, subtle purposeful transitions and full reduced-motion support | M |

**Honest limit:** a UI refresh changes presentation only. It never changes what Android's
Telephony provider stores or what the carrier sees, and it must not hide an honest limit
behind a nicer screen.

---

## 3. Security and privacy 3.1 (Tela Vault) — Effort: L

> **Status:** shipped in `3.1.0-alpha04` except the duress / secondary PIN, which
> stays planned pending careful design. Shipped: biometric/PIN re-auth for sensitive
> actions (backup export/import, PIN change/disable, key rotation; locked threads
> already gated, Ledger now gated by its own lock), app-lock timing controls
> (lock on minimize, lock when a notification opens), secure key rotation with
> alias-tracked envelopes, per-thread and per-category notification preview masking
> plus recents/screenshot blocking for hidden conversations, clipboard lifecycle
> controls (manual clear, clear message text, clear on leave), redacted sharing
> (OTP + long digit runs), the panic lock notification action, the count-only
> break-in log and Security Health 3.0. The passphrase-protected `.tela` export was
> already first-class in Backup and Clean Slate.

Builds on the existing app lock, `SecureStore`, `PrivacyLocks`, encrypted backups and
screenshot protection.

| Idea | What it does | Effort |
|---|---|---|
| Biometric re-auth for sensitive actions | Require fingerprint/face (or PIN) before exporting a backup, opening a locked thread, revealing the Ledger or changing security settings | M |
| App lock timing controls | Configurable auto-lock timeout, "lock on minimize", and optional lock when a notification is opened | S |
| Secure key rotation | Rotate the `SecureStore` data-encryption key and safely re-encrypt local stores and backups | L |
| Duress / secondary PIN (careful design) | An optional secondary PIN that opens a clean-looking state; designed so it can never silently delete or reveal real data | L |
| Hidden previews everywhere | Per-thread and per-category control over lock-screen, notification-shade and recents previews | S |
| Secure clipboard lifecycle | Auto-clear copied OTPs (exists), plus a manual "clear clipboard" action and optional clearing of copied message text | S |
| Redacted sharing | Auto-redact OTP codes and long digit runs before any share-sheet export of a message or thread | S |
| Panic / shred action | A quick action (notification or Quick Settings) that locks Tela, hides previews and optionally clears the clipboard in one tap | S |
| Break-in attempt log | Local, count-only log of failed unlock attempts shown in the Security Health dashboard; no message contents | S |
| Security Health 3.0 | Expand the dashboard: backup freshness, lock-screen exposure, notification previews, update status and clipboard state | M |
| Encrypted export option | Surface passphrase-protected `.tela` export (already used by Clean Slate) as a first-class choice | S |

**Honest limit:** Tela cannot encrypt Android's system Telephony database or protect a
rooted/compromised device, and "secure erase" of provider rows cannot be guaranteed on
flash storage. App lock and Vault protect the Tela UI and Tela's own local stores.

---

## 4. Selection, bulk actions and safe delete — Effort: M–L

Expands the alpha07 multi-select into a real "select to delete" workflow. Selection today
exists per conversation (`selectedIds`); v3.1 makes it powerful and reversible.

| Idea | What it does | Effort |
|---|---|---|
| Select all and select smart | Select-all, plus "select by sender", "select by category", "select by date range" and "select by type" (OTP, links, attachments, MMS) | M |
| Safe delete with undo | Move selected messages to a local trash with an undo window before permanent provider deletion; permanent delete stays an explicit confirm | L |
| Inbox-level multi-select | Long-press an inbox row to start a selection that spans conversations, not just one thread | M |
| Bulk actions | Bulk star/save, archive, mark read and category tag on the current selection | M |
| Select similar | "Select all from this sender" and "select all in this category" from a message or contact card | S |
| Delete confirmation clarity | A precise summary before delete: how many SMS, how many MMS, and what else is removed (parts, addresses, stars) | S |
| Trash review screen | A local Trash view to restore or permanently delete trashed messages | M |
| Scheduled cleanup rules | Auto-delete OTPs or messages older than N days on a schedule, extending the existing OTP auto-delete to any category | M |
| Duplicate cleanup | Find and offer to remove duplicate copies of the same message across threads | S |

**Honest limit:** Android's Telephony provider has no native recycle bin, so "trash" is a
Tela-local soft-delete layer over provider rows. Permanent deletion still removes the real
row, and a message deleted from the provider cannot be recovered by Tela.

---

## 5. Messaging, MMS and scheduling — Effort: M–L

Finishes the messaging story started in alpha08.

| Idea | What it does | Effort |
|---|---|---|
| Multi-photo MMS | Attach more than one photo per MMS through the same on-device compress-to-fit pipeline | M |
| Incoming MMS viewing | Investigate and, if the platform allows for the default SMS app, retrieve and display incoming MMS instead of only notifying; honestly label whatever is achievable | L |
| MMS status honesty | Clear Sending / Sent / Failed labels with reasons; never show Delivered or Read for MMS (no carrier delivery report exists) | S |
| Group MMS awareness | Detect and label group picture messages; per-contact SIM stays the routing rule | S |
| Attachment types beyond photos | Decide honestly which extra attachment types (audio, vCard, location) are worth supporting vs. refusing with a clear message | M |
| Scheduled message upgrades | Recurring scheduled sends, edit/cancel a scheduled message, and resume scheduled sends after reboot | M |
| Delivery report clarity | Plain-language sent/delivered/failed reasons for SMS, with a retry that never duplicates a message | S |
| Contact card improvements | Richer contact card: name, per-contact SIM, Shield reputation, notes and quick block/trust actions | M |
| Block and report improvements | One-tap block, plus guided reporting deep links to 1909 / 1930 / cybercrime.gov.in with a suggested summary | M |
| Smart dual-SIM routing | Remember per-contact SIM, suggest the SIM used last time and label every send clearly | S |

**Honest limit:** incoming MMS retrieval depends on carrier and platform behaviour for the
default SMS app; if it cannot be done reliably, Tela says so rather than faking it. MMS
needs mobile data and a carrier MMS plan.

---

## 6. Notifications, OTP and quick actions — Effort: M

| Idea | What it does | Effort |
|---|---|---|
| Notification channels refinement | Separate channels for OTP, transactional, personal and Shield alerts, each independently controllable | S |
| Smarter OTP handling | Detect verification codes more reliably and offer one-tap copy from the notification and the thread | S |
| Actionable notifications | Reply, mark read, archive and copy-OTP actions directly from the notification shade | M |
| Notification grouping | Group noisy senders and show a calm summary instead of a pile of alerts | S |
| Quiet-hours enhancements | Per-category DND, trusted-contact exceptions and a one-tap "allow for 1 hour" | M |
| Preview masking controls | Per-thread control over whether the notification shows sender only, preview or nothing | S |
| Heads-up control | Choose which categories can heads-up and which stay silent | S |

---

## 7. Shield and Ledger incremental — Effort: M

Low-risk value on top of the shipped Shield and Ledger.

| Idea | What it does | Effort |
|---|---|---|
| Offline scam blocklist | Bundled, signed scam-number/pattern data shipped inside app updates; no cloud lookup | M |
| Sender-spoofing signals | Flag DLT header/brand mismatches, lookalike sender IDs and first-seen high-risk senders | M |
| Shield reason tuning | Let users see why a message was flagged and tune sensitivity per category | S |
| Ledger merchant editing | Manual recategorisation, notes and "not a transaction" corrections that improve future parsing | M |
| Ledger privacy lock | Require auth to open Ledger (respects per-category lock) | S |
| Spending trends | On-device month-over-month trends and category insights from parsed transaction SMS | M |
| Budget alerts | Notify when a category budget crosses a chosen threshold | S |
| Subscription detection | Spot recurring debits (OTT, recharge, subscriptions) and surface them in one place | M |

**Honest limit:** Ledger reads SMS text only; it cannot see bank accounts or make payments.
Blocklists are offline data packs, never a live reputation service.

---

## 8. India-first and localisation — Effort: L

| Idea | What it does | Effort |
|---|---|---|
| Regional UI languages | Externalise strings and add Hindi first, then Marathi, Tamil, Telugu, Bengali, Gujarati and Kannada | L |
| On-device translation | Translate incoming regional-language SMS to English with bundled ML Kit models; clearly label translated text | L |
| Regional templates | Editable reply templates with Indian-language samples | S |
| Festival-aware quiet hours | Suggested quiet-hours profiles around festivals and night hours (user opt-in, on-device) | S |
| UPI and payment-link awareness | Inline caution badge for payment-request links plus the Shield warning dialog; never starts a payment | M |

**Honest limit:** on-device translation quality depends on the bundled model; translated
text is always labelled as machine translation.

---

## 9. Performance, accessibility and platform — Effort: M

| Idea | What it does | Effort |
|---|---|---|
| Baseline Profiles and startup | Faster cold start and smoother inbox scrolling | M |
| Accessibility audit | TalkBack labels, font scaling, touch targets and colour contrast across every screen | M |
| Launcher shortcuts | App shortcuts for New message, Search and Shield | S |
| Widget improvements | Count-only home-screen widget refinements without exposing previews by default | S |
| Wear OS companion (optional) | View notifications and quick replies on a watch; explicitly not a standalone SMS sender | L |
| Battery-friendly alarms | Make reminders, digests and scheduled sends resilient to Doze and reboots | M |

---

## 10. Honest non-goals for v3.1

Carried over from v3.0 and reaffirmed — these cannot be delivered honestly by a
third-party Android SMS app:

- **RCS chat** — controlled by the carrier/Google Messages stack; Tela handles SMS/MMS only.
- **SMS read receipts** — standard SMS has no read-receipt protocol; "Read" is never faked.
- **Cloud sync or multi-device sync** — conflicts with the no-cloud DNA; user-managed
  encrypted file export/import is the honest alternative.
- **End-to-end encryption for carrier SMS/MMS** — incoming messages arrive through carrier
  infrastructure in plaintext; Tela encrypts only its own local data and backups.
- **Reading or deleting SMS behind the app's back** — Android grants SMS access only to the
  default SMS app plus the user's permission.
- **Bank API or payment integration** — Tela is not a payment app; Ledger only parses SMS text.
- **Cloud blocklists / URL reputation lookups** — would leak links; blocklists ship as signed
  offline data packs.
- **Silent or fully automatic APK installation** — Android always requires the user to confirm
  an install; the closest honest version is auto-download plus one-tap install.
- **Guaranteed security** — no app protects a rooted/compromised device or recovers SMS
  deleted from the Telephony provider.

---

## 11. Suggested order for v3.1

1. **Updates and release notes** — the next-build priority: new-release popup, opt-in
   auto-download, one-tap install and "what's new" after updating. *(Shipped,
   `3.1.0-alpha01`.)*
2. **Selection and safe delete** — the most requested everyday power feature; reversible
   trash + smart select builds directly on alpha07 multi-select. *(Shipped,
   `3.1.0-alpha02`.)*
3. **UI refresh pass 1** — inbox density, conversation polish and navigation; visible value
   early and de-risks the larger redesign. *(Shipped, `3.1.0-alpha03`.)*
4. **Security 3.1 core** — biometric re-auth for sensitive actions, app-lock timing and
   hidden previews; pairs naturally with the UI work. *(Shipped, `3.1.0-alpha04`,
   except the duress PIN.)*
5. **Messaging completion** — multi-photo MMS and honest incoming-MMS investigation.
   *(Shipped, `3.1.0-alpha05`; incoming-MMS retrieval is platform-blocked and stays
   an honest notification.)*
6. **UI refresh pass 2 + accessibility** — two-pane layout, onboarding, TalkBack and contrast.
   *(Reduced motion and the label audit shipped, `3.1.0-alpha06`; two-pane, onboarding
   refresh, settings search and theming remain planned.)*
7. **Shield and Ledger incremental** — offline blocklist, spoofing signals, merchant editing.
   *(Trends, budget alerts and corrections shipped, `3.1.0-alpha07`; the blocklist and
   spoofing signals already shipped in earlier increments; per-category sensitivity
   tuning remains planned.)*
8. **India-first localisation** — regional languages and on-device translation.
   *(Regional reply samples and national-holiday quiet mode shipped,
   `3.1.0-alpha08`; full UI localisation and translation remain planned.)*
9. **Stabilise and ship `3.1.0`** with a device test matrix, updated security/privacy docs
   and the license in place. *(Shipped as `3.1.0`: matrix in
   `docs/DEVICE_TEST_MATRIX.md`, README/SECURITY.md refreshed, GPL-3.0 `LICENSE`
   added.)*