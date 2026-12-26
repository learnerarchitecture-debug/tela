# Tela v3.0 — Feature Proposals

> **Status: in progress.** `3.0.0-alpha08` adds MMS send (text plus one photo,
> composed on-device and uploaded through Android's system MMS service),
> per-message MMS delete, instrumented/UI test sources and a Settings/Ledger
> simplification pass. Incoming MMS download is still not implemented.
> `3.0.0-alpha07` is a combined everyday-power release
> covering four bundles: Inbox Mastery (Saved messages, multi-select actions,
> message details, forward as a new SMS, custom quick replies, inbox search
> filters, swipe pin/archive and thread export), the Shield evidence pack
> (redacted evidence export and share with trusted contact), Ledger bills and
> subscriptions (bill due-date reminders, refund and failed-payment matches,
> search and filters, optional count-only monthly summary) and Vault health
> (screenshot-protection presets, scheduled encrypted backups with retention and
> Security Health 2.0 checks). Real on-device SMS is unchanged.
> `3.0.0-alpha06` shipped Shield sensitivity (Low / Balanced / Strict), a
> count-only weekly Shield digest, inline UPI payment-request warnings,
> report-fraud access on spam threads, message reminders, a count-only
> home-screen widget, one-tap OTP copy from notifications and an emergency-lock
> Quick Settings tile.
> `3.0.0-alpha05` was an update-channel release: an
> available update can no longer nag or pile up - you can skip a version, dismiss a
> failed check, and automatic checks are throttled to at most once every 6 hours.
> `3.0.0-alpha04` was a setup-flow hardening release: the permission and
> default-SMS-app buttons can no longer crash the app, a new "Open Android Default
> apps" fallback opens Android's own settings screen when the in-app role dialog is
> unavailable or silently ignored, and every remaining unguarded preference write
> and background job is failure-isolated.
> `3.0.0-alpha03` hardened default-SMS-app crash paths end to end (stores,
> receivers, inbox loading, notifications are failure-isolated) and separated
> debug/release update channels ("Tela debug" label, no misleading silent-check
> warnings). `3.0.0-alpha02` was a startup-crash hotfix for `3.0.0-alpha01`
> (Compose state properties declared before `TelaViewModel.init`).
> `3.0.0-alpha01` ships:
> Shield 3.0 signals (sender verification,
> coordinated-scam waves, duplicate-sender detection, scam education cards, sender reputation
> recorded from trust/block choices and shown in the contact card); Ledger 2.0 (editable
> monthly budgets, merchant normalization, recurring charges, unusual-spend alerts, CSV
> export); Flow 3.0 (rule packs, per-category DND, time-window rule engine support — editor
> UI for windows still planned — and an encrypted rule/template transfer codec without file
> UI yet); privacy locks (per-category app-lock gate, hidden conversations, clipboard vault);
> outgoing SMS signature; and Material You dynamic colour. The message-reminder store is
> groundwork only (no reminders UI or alarms yet). MMS send (text plus one photo) and
> per-message MMS delete shipped in `3.0.0-alpha08`. The remaining items below are still
> planned; the hardware/training-dependent ones (on-device ML model, incoming MMS WAP
> retrieval/download, voice transcription, translation, Wear OS) are explicitly **not** implemented and
> are never presented as shipped. Each future increment ships as `3.0.0-alphaNN` with tests and
> an updated changelog.

**Effort tags:** S = days · M = 1–2 weeks · L = 3–6 weeks · XL = weeks+.

**Non-negotiables (same DNA as v2.0):**

- On-device by default: no cloud, no ads, no analytics, no telemetry, no hidden network calls.
- India-first, English-first UI with a clear path to regional languages.
- Honest labels: never claim encryption, ML, RCS, read receipts or cloud features that the
  platform or the implementation cannot actually provide.
- Same release signing key so v2.0 → v3.0 updates in place.
- Finish and stabilise v2.0 before starting v3.0 work.

---

## 1. Messaging core 3.0 (everyday use) — Effort: M

The small things a daily SMS app needs once MMS and core v2 features are in.

| Idea | What it does | Effort |
|---|---|---|
| Conversation search upgrades | Date range, "has link", "has attachment", "has OTP" and category filters in addition to sender/body search | S |
| Pinned / starred messages | Pin an important message inside a thread or star it for a saved-messages view | S |
| Message details sheet | Show SIM, timestamp, encoding, SMS parts, delivery status and reason for one message | S |
| Multi-select actions | Select several messages in a thread to copy, forward, star or delete | M |
| Forward as new SMS | Forward a received message to another number (MMS forward for attachments once MMS exists) | S |
| Custom quick replies | User-editable quick-reply phrases in the notification and conversation menu | S |
| Per-contact notification sound | Pick a notification tone for a contact/thread; mute stays separate | S |
| Conversation export | Export a single thread to plain text or JSON via Android's file picker (user-initiated, no cloud) | M |
| Full backup portability | Export/import the encrypted `.tela` backup to a user-chosen file/location (SAF) for moving phones; still encrypted | M |
| Draft and send resume | Restore drafts across backups and let scheduled sends resume after reboot | S |
| Message reminders | "Remind me about this SMS" — local notification at a chosen time; on-device only | M |
| Swipe actions | Configurable swipe on inbox rows (archive, delete, mark read) | S |

**Honest limit:** SMS is stored in Android's Telephony provider; Tela can only add
convenience on top of it, not change what the carrier or other SMS apps see.

---

## 2. Tela Shield 3.0 (fraud protection) — Effort: L–XL

Builds on the v2.0 link checker, adaptive profile and planned Phase 4 ML/blocklist/reporting.

| Idea | What it does | Effort |
|---|---|---|
| On-device ML classifier | Compact bundled model (TFLite/ExecuTorch) for ambiguous messages, sitting behind `ShieldEngine` with explainable reasons; inference only on the phone | XL |
| Curated offline scam blocklist | Bundled scam-number/pattern data shipping inside app updates or signed offline data packs; no cloud lookup | M |
| Sender-spoofing detection | Flag DLT header/brand mismatches, lookalike sender IDs and first-seen high-risk senders | M |
| Link checker 2.0 | Optional offline model-assisted scoring for lookalike domains, plus better handling of redirects — **still without fetching the URL** | L |
| Scam campaign clustering | On-device grouping of similar scam wording/senders so a new wave is flagged across threads without uploading anything | M |
| Guided fraud reporting | One-tap 1909 SMS prefill; deep links to 1930 / cybercrime.gov.in / Chakshu (Sanchar Saathi) with a suggested complaint summary copied to clipboard | S |
| Evidence export | Export a redacted text summary of a flagged thread to share with cybercrime authorities or family | S |
| Safety check for UPI requests | Detect UPI collect/pay links in SMS and warn before opening; never initiates a payment | M |
| Trusted-contact "is this real?" helper | Share a suspicious message text with a trusted contact for a second opinion (user-initiated share sheet only) | S |
| Shield weekly digest | Count-only on-device summary of blocked/flagged/spam messages; no message contents in notifications by default | S |
| Rule customisation | Let users tune sensitivity (Low / Balanced / Strict) and review why a message was flagged | S |

**Not promised:** knowing whether a website is truly safe, resolving shorteners offline, or
blocking calls/SMS at the network level (only local filtering + reporting to 1909/TRAI).

---

## 3. Tela Vault 3.0 (privacy and security) — Effort: L

Builds on app lock, `SecureStore`, per-thread secure and encrypted backups.

| Idea | What it does | Effort |
|---|---|---|
| Per-category lock | Require auth to open OTP, Transactions, Spam or other categories (optional per-category toggle) | L |
| Biometric re-auth for sensitive actions | Require fingerprint/face before revealing a locked thread or exporting a backup | M |
| Emergency lock | A quick lock-everything action (notification/Quick Settings tile) that relocks Tela and hides previews immediately | S |
| Duress / secondary PIN idea (optional) | A secondary PIN that opens a clean-looking state — must be designed carefully so it never deletes real data unexpectedly | L |
| Secure key rotation | Rotate the `SecureStore` data-encryption key and re-encrypt local stores safely | L |
| Scheduled encrypted backups | Periodic local `.tela` backups to a user-chosen folder via SAF, with a retention count | M |
| Hidden previews everywhere | Per-thread/category control over lock-screen, notification shade and recents previews | S |
| Secure clipboard lifecycle | Auto-clear copied OTPs (already in v2.0), plus a manual "clear clipboard" action and optional clearing of copied message text | S |
| Security health 2.0 | Expand the Health Dashboard with backup freshness, lock-screen exposure, notification previews and update status | S |
| Screenshot protection presets | One-tap mode to protect all threads or selected categories with `FLAG_SECURE` | S |

**Honest limit:** Tela cannot encrypt Android's system Telephony database or protect
against a rooted/compromised device, and "secure erase" of provider rows cannot be
guaranteed on flash storage. App lock protects the Tela UI and Tela's own local stores.

---

## 4. Tela Ledger 2.0 (money insights) — Effort: L

Builds on the planned Phase 4 Tela Ledger parser.

| Idea | What it does | Effort |
|---|---|---|
| Bank/UPI SMS parsing expansion | Better coverage of Indian bank, card, UPI and wallet alert formats with a confidence marker | M |
| Monthly budgets | Set category budgets and see on-device progress from parsed transaction SMS | M |
| Bills and due-date reminders | Detect bill/EMI/card-due SMS and create local reminders; never auto-pays | M |
| Subscription detection | Spot recurring debits (OTT, recharge, subscriptions) from SMS history | M |
| Merchant and category editing | Manual recategorisation, notes and "not a transaction" correction that improves future parsing | M |
| Refund and failed-payment tracking | Match refunds/failed UPI debits with the original transaction where wording allows | M |
| Ledger search and filters | Search by merchant, amount range, account, month and category | S |
| Export | Export the user's own ledger to CSV via the system file picker | S |
| Privacy lock | Require auth to open Ledger (respecting per-category lock) | S |
| Monthly summary notification | Optional count/amount-only local summary; no details on lock screen | S |

**Honest limit:** Ledger reads SMS text only; it cannot see bank accounts, verify
transactions with a bank, or make payments. Parsing varies by bank and wording.

---

## 5. India-first extras — Effort: M–L

| Idea | What it does | Effort |
|---|---|---|
| On-device translation (if not already shipped in v2) | Translate incoming regional-language SMS to English using bundled ML Kit models; clearly label translated text | L |
| Regional UI languages | Externalise strings and add Hindi first, then Marathi, Tamil, Telugu, Bengali, Gujarati and Kannada | L |
| OTP quick actions | One-tap copy OTP chip in notifications and thread, auto-clear clipboard, and OTP auto-delete controls | S |
| Event and travel extraction | Offer "Add to calendar" for detected travel/bill/appointment SMS using the system calendar intent (user confirms) | M |
| Smart dual-SIM routing | Remember per-contact SIM and suggest the SIM used last time with clear labels | S |
| Festival-aware quiet hours | Suggested quiet-hours profiles around festivals/night hours (user opt-in, on-device) | S |
| Regional SMS templates | Editable templates with Indian-language samples for common replies | S |
| UPI / payment link awareness | Inline caution badge for payment-request links plus the Shield warning dialog | M |
| Number lookup helper | Optional "search this number on the web" button that opens the browser **only when the user taps it**; Tela itself never uploads the number | S |

**Honest limit:** On-device translation quality depends on the bundled model; event,
bill and transaction extraction is heuristic and always asks for confirmation.

---

## 6. Tela Flow 3.0 (automation) — Effort: M–L

| Idea | What it does | Effort |
|---|---|---|
| Rule simulator | "Test this rule on the last 50 messages" before enabling it | M |
| Rule priorities and conflicts | Clear ordering when several rules match, with an explanation of which action won | M |
| More actions | Star, forward, label, add reminder, play a custom notification sound | M |
| Recurring schedules | Daily/weekly scheduled messages for repeating reminders; still best-effort alarms | M |
| Template variables | Placeholders like contact name, date and last received message snippet | S |
| Flow history | Local, privacy-safe log of what rules did (counts and actions, no message bodies by default) | M |
| Rule and template export/import | Move rules and templates inside the encrypted `.tela` backup | S |
| Improved auto-reply | Richer loop guards, per-contact limits and clearer "auto-reply sent" labels | M |
| Quiet-hours exceptions | Trusted contacts, repeat-caller style rules and one-tap "allow for 1 hour" | S |

**Honest limit:** Android alarm/Doze rules still apply; auto-replies cost carrier SMS and
remain rate-limited; Tela never auto-replies with AI-generated content.

---

## 7. Platform and polish — Effort: S–L

| Idea | What it does | Effort |
|---|---|---|
| Material You dynamic colour | Follow Android 12+ wallpaper palette with Tela brand colours as fallback | S |
| Home-screen widgets (Glance) | Unread count / recent messages / OTP widget without exposing previews by default | M |
| Quick Settings tiles | Toggle Shield, Quiet hours or Emergency lock | S |
| Accessibility audit | TalkBack labels, font scaling, touch targets and colour contrast across every screen | M |
| Tablet and foldable layout | Two-pane inbox/conversation layout for large screens | M |
| Search from launcher | App shortcuts for New message, Search and Shield | S |
| Notification channels refinement | Separate channels for OTP, transactional, personal and Shield alerts | S |
| Baseline Profiles and startup work | Faster cold start and smoother inbox scrolling | M |
| Wear OS companion (optional) | View notifications/quick replies on watch; explicitly not a standalone SMS sender | L |
| Localisation framework | Strings externalised and RTL-ready, setting up regional languages | M |

---

## 8. Not in v3.0 — honest non-goals

These sound good in a feature list but cannot be delivered honestly by a third-party
Android SMS app:

- **RCS chat** — RCS user experience is controlled by the carrier/Google Messages stack;
  a third-party default SMS app cannot ship full RCS features. Tela can only handle SMS/MMS
  and should say so.
- **SMS read receipts** — standard SMS has no read-receipt protocol. Delivery reports are
  carrier-dependent; "Read" must never be faked.
- **Cloud sync or multi-device sync** — conflicts with Tela's no-cloud DNA. A user-managed
  encrypted file export/import is the honest alternative.
- **End-to-end encryption for carrier SMS/MMS** — incoming bank/OTP messages come through
  carrier infrastructure in plaintext; Tela cannot make SMS itself end-to-end encrypted.
  Tela encrypts only its own local data and backups.
- **Reading or deleting SMS behind the app's back** — Android grants SMS access only to the
  default SMS app (plus the user's permission); Tela cannot scan messages handled solely by
  another app.
- **Bank API or payment integration** — Tela should not become a payment app. Ledger only
  parses SMS text the user already received.
- **Cloud blocklists / URL reputation lookups** — would leak links to a server. v3.0 stays
  offline; blocklist updates can ship inside signed releases/data packs.
- **Guaranteed security** — no app can protect a rooted/compromised device, recover SMS
  deleted from the Telephony provider, or guarantee that a website is safe.
- **Silent updates** — Android always requires user confirmation for APK installation.
- **iOS app** — out of scope for this Android-first project.

---

## 9. Suggested order if v3.0 is implemented

1. **Stabilise v2.0** and ship `2.0.0` stable (MMS, Phase 4, polish).
2. **Platform polish + messaging core quick wins** (Material You, widgets, search filters,
   starred messages, export) — low risk, visible value.
3. **Tela Shield 3.0** — offline ML classifier, blocklist, sender-spoofing checks and
   guided 1909/1930 reporting (highest unique value).
4. **Tela Ledger 2.0** — budgets, bills, subscriptions and CSV export on top of Phase 4.
5. **Tela Vault 3.0** — per-category lock, key rotation and scheduled local backups.
6. **India-first extras** — regional UI, translation, OTP/event shortcuts.
7. **Tela Flow 3.0** — rule simulator, priorities, history and recurring schedules.
8. **Stabilise and ship `3.0.0`** with a device test matrix, updated security/privacy docs
   and the GPL-3.0 license in place.
