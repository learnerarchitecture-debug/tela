# Tela v2.0 — Master Plan

**Goal:** a major, private, India-first update that keeps Tela's DNA — on-device, no cloud,
no telemetry, no ads — while closing the biggest gaps (MMS), adding real automation, deepening
security, and introducing on-device AI and a unique India feature.

**Versioning:** v2.0 ships as `2.0.0-alphaNN` across phases, then `2.0.0` stable. Same release
signing key as 0.3.x, so in-place auto-update works from 0.3.0 onward. Shipped slots so far:
`alpha01`–`alpha02` Phase 1, `alpha03` MessagingStyle notifications + inline reply/link
previews foundation, `alpha04` Phase 2 Flow 2.0, `alpha05` persistent delivery status,
`alpha06` Tela Shield link checker. Phase 3 is slotted as `alpha07` and Phase 4 as `alpha08`.

**Effort tags:** S = days · M = 1–2 weeks · L = 3–6 weeks · XL = weeks+.

**Honesty rule:** nothing is claimed until it is implemented and tested. Planned items below are
clearly marked and never presented as shipped.

---

## Phase 1 — Vault 2.0 Security + Search (COMPLETE: `2.0.0-alpha01` + `2.0.0-alpha02`)

Builds directly on `SecureStore`, `BackupCodec`, `AppLockStore`, `InboxScreen`. High value,
low risk, no new heavy dependencies except `androidx.biometric`.

| Feature | What it does | Tags | Effort | Status |
|---|---|---|---|---|
| Encrypted export / import | Passphrase-protected `.tela` export to a file; import/restore on any device (PBKDF2 mode already exists) | Security + Portability | M | ✅ `2.0.0-alpha01` |
| Clipboard OTP guard | Auto-clear copied OTP from clipboard after a user-chosen delay | Security | S | ✅ `2.0.0-alpha01` |
| Security Health Dashboard | One-screen audit + score: lock on? backups encrypted? notifications hidden? one-tap fixes | Security | M | ✅ `2.0.0-alpha01` |
| Biometric app lock | Fingerprint/face unlock via `androidx.biometric`, on top of PIN + device credential | Security | M | ✅ `2.0.0-alpha02` |
| Per-thread secure (`FLAG_SECURE` + hidden preview) | Block screenshots/recents and hide the inbox preview for a marked thread | Security | M | ✅ `2.0.0-alpha02` |
| Full-text search + filters | Search by sender/body already ships; date/has-OTP filter chips are an optional refinement | Essential | S | ✅ core shipped |
| Per-category lock | Gate whole categories (OTP/Transactions) behind auth | Security | L | 🔴 optional / future |

**Phase 1 is essentially complete** (`2.0.0-alpha02`): encrypted export/import, clipboard OTP
guard, Security Health Dashboard, biometric app lock and per-thread secure. Full-text search
(name/address/body + category filters) already ships; date/has-OTP chips and per-category lock
are optional refinements.

**Phase 1 exit criteria:** biometric + PIN lock enforced; export/import round-trips an
encrypted backup; health dashboard reflects real state; search filters real inbox; unit tests
green; lint clean.

---

## Phase 2 — Flow 2.0 Automation Engine (COMPLETE: `2.0.0-alpha04`)

> **Detailed implementation spec:** [V2_PHASE2_FLOW_AUTOMATION.md](V2_PHASE2_FLOW_AUTOMATION.md)
> — data models, storage keys, function signatures, UI, edge cases, acceptance criteria and tests.

The strongest automation story. Builds on `FlowAutomation`, `QuietHours`, `DraftStore`,
`ThreadPrefs`, `SenderOverrides`.

> **Version note:** this phase was originally slotted as `2.0.0-alpha03`. That version slot
> shipped modern MessagingStyle notifications instead (plus the foundation for inline reply and
> link previews), so Phase 2 shipped as **`2.0.0-alpha04`** and later phases moved down one slot.

| Feature | What it does | Tags | Effort | Status |
|---|---|---|---|---|
| User-defined rules (if/then) | "if sender X and body contains Y → label/archive/mute/block/trust/notify/auto-reply/delete" | Automation | L | ✅ `2.0.0-alpha04` |
| Auto-reply (rules) | Preset template or custom text via `SmsManager`; off by default, 60-min minimum cooldown, loop guards, default-SMS required (no AI-generated replies) | Automation | M | ✅ `2.0.0-alpha04` |
| Scheduled send + templates | Composer Send later (best-effort inexact alarms + resume catch-up); encrypted template CRUD and composer insert | Automation | S | ✅ `2.0.0-alpha04` |
| Auto-labeling | Shield category plus rule relabels stored per thread in encrypted storage; Fraud can never be downgraded (still no trained ML) | Automation | M | ✅ `2.0.0-alpha04` |
| Per-contact DND + archiving | Contact silence window with trusted bypass; archive hides from main inbox without deleting SMS | Automation | M | ✅ `2.0.0-alpha04` |
| Auto-clean by age/category | OTP, Transactions, Promotions, Spam older than 7/30/90 days; Personal never touched | Automation | S | ✅ `2.0.0-alpha04` |
| Daily digest | Count-only once-a-day notification (unread, Shield-flagged, OTPs waiting) at a chosen hour | Automation | M | ✅ `2.0.0-alpha04` |

**Status (`2.0.0-alpha04`):** complete. Encrypted stores for templates, schedules, contact DND
and rules; `FlowEngine` hooked into `SmsDeliverReceiver`; `FlowActionReceiver` for scheduled
sends and digest; Settings → Automation, composer and inbox surfaces; 88 JVM unit tests green.

**Exit criteria:** a user rule fires end-to-end; auto-reply and scheduled send work; archive
hides without deleting; digest summarizes; tests green. — **Met.**

**Honest limitations:** alarms are inexact (Doze/reboot can delay, catch-up runs on app open);
auto-reply costs carrier SMS and is rate-limited; rules only act on SMS delivered while Tela is
the default SMS app; no cloud sync; link previews are on-device URL cards only.

---

## Increment — `2.0.0-alpha05`: Persistent SMS Delivery Status (COMPLETE)

A focused messaging upgrade that landed before Phase 3:

| Feature | What it does | Status |
|---|---|---|
| Plain-language delivery labels | Outgoing bubbles show Sending…, Sent · awaiting delivery report, Delivered · time, Not delivered (reason + Resend) or Not sent (reason + Retry) | ✅ `2.0.0-alpha05` |
| Encrypted persistence | Sent/delivery reports stored per SMS row in `SecureStore` (`delivery_reports_v1`, max 500 newest) so status survives process death, restarts and reboots; pruned with deleted messages | ✅ `2.0.0-alpha05` |
| Multipart + reason mapping | Every part must be sent and carrier-confirmed; error/TP-Status codes map to plain English | ✅ `2.0.0-alpha05` |
| Read receipts | **Not possible for standard SMS** — no read-receipt protocol exists; never faked | 🔴 N/A (SMS limit) |

**Honest limitations:** delivery confirmation depends on the carrier returning a delivery
report; otherwise the message stays "Sent · awaiting delivery report". Older outgoing messages
sent before tracking (or by another app) show "Sent". Force-stopping Tela blocks its delivery
broadcast until the app is opened again. `alpha05` shifted later phases down one slot.

---

## Increment — `2.0.0-alpha06`: Tela Shield Link Checker (COMPLETE)

A focused security increment that landed before Phase 3:

| Feature | What it does | Status |
|---|---|---|
| Pre-open link check | Before a link in an incoming SMS opens, `LinkShield` checks it offline and shows Likely phishing / Looks like spam / Looks genuine with a score, plain-English reasons and a warning dialog (Stay safe / Open anyway) | ✅ `2.0.0-alpha06` |
| Inline link badge | Incoming link cards show `Tela Shield: <verdict>` before tapping; links in messages you sent open directly | ✅ `2.0.0-alpha06` |
| Phishing heuristics | Official-brand allowlist impersonation, raw IP host, punycode lookalike, `@` user-info disguise, `.apk`/`.exe` downloads, unusual port, unencrypted `http://`, sensitive URL words and scam wording in the message | ✅ `2.0.0-alpha06` |
| Spam heuristics | Link shorteners, risky domain endings, promotional URL words and prize/offer wording | ✅ `2.0.0-alpha06` |
| Official-domain trust | Official bank/company domains, subdomains and listed official short links (for example `amzn.to`) stay "Looks genuine" with an "Official … domain" reason | ✅ `2.0.0-alpha06` |

**Honest limitations:** the check is offline text analysis of the link and message wording —
it never opens, resolves or fetches the website and has no cloud blocklist, so "Looks
genuine" means no strong phishing or spam signals were found, not a guarantee. Shortened
links cannot be resolved offline and are treated as spam/caution (or phishing when combined
with scam wording). Brand coverage is limited to the bundled list. Outgoing messages are not
checked. `alpha06` shifted Phase 3 and Phase 4 down one slot to `alpha07` and `alpha08`.

---

## Phase 3 — `2.0.0-alpha07`: MMS + Messaging Core

> **Detailed implementation spec:** [V2_PHASE3_MMS_CORE.md](V2_PHASE3_MMS_CORE.md)
> — MMS receive/view/send architecture, carrier-config handling, contact cards, per-contact SIM
> and on-device translation, with an honest risk assessment.

Closes the #1 honest gap. The heaviest phase.

| Feature | What it does | Tags | Effort |
|---|---|---|---|
| Real MMS | Send/receive/view/group MMS + Wi-Fi auto-download; `WAP_PUSH_DELIVER` decoding beyond the honest notice | Essential | XL |
| Contact cards | Thread history + actions per contact | Essential | M |
| Per-contact default SIM | Remember chosen SIM per contact | Essential | S |
| On-device translation | Translate incoming regional-language SMS to English (ML Kit) | Unique | L |

**Exit criteria:** MMS round-trips with another device; group MMS renders; translation runs
offline; no regression to SMS; tests green.

---

## Phase 4 — `2.0.0-alpha08`: AI Shield + Tela Ledger

The AI and unique-India story. Builds on `ShieldEngine`, `AdaptiveShield`, `LinkRiskAnalyzer`.

| Feature | What it does | Tags | Effort |
|---|---|---|---|
| On-device ML model | Trained compact model (ExecuTorch/TFLite) behind `ShieldEngine` for ambiguous messages; offline, explainable | AI | XL |
| Curated offline scam blocklist | Bundled known-scam patterns/numbers, refreshed via releases; no cloud | Unique | M |
| One-tap fraud reporting | Pre-fill 1909 SMS; deep-link 1930 / cybercrime.gov.in / Chakshu with detected reasons | Essential | S |
| Sender-spoofing heuristics | Flag DLT-header mismatches and first-seen high-risk senders | Security | M |
| Tela Ledger | Parse bank/transaction SMS into private on-device spending insights, categories, budgets | Unique | L |

**Exit criteria:** ML model improves on ambiguous cases without uploading; Ledger categorizes
real bank SMS offline; blocklist ships; tests green.

---

## Phase 5 — `2.0.0`: Polish + Platform

| Feature | What it does | Tags | Effort |
|---|---|---|---|
| Material You dynamic color | Android 12+ themed UI | Polish | S |
| Home-screen widget | Recent messages / OTP widget | Platform | M |
| Quick Settings tiles | Toggle Shield / app lock | Platform | S |
| Accessibility | TalkBack + font scaling audit | Essential | M |
| Localization framework | String externalization for future regional languages | Platform | M |
| Wear OS companion (optional) | SMS on watch | Platform | L |

**v2.0.0 stable exit criteria:** all phases integrated, device test matrix (Android 8–15,
dual-SIM), privacy review, **GPL-3.0 license decision + `LICENSE` file**, signed release.

---

## Cross-cutting commitments

- **Privacy:** every feature is on-device; no new network calls except MMS transport (carrier)
  and optional ML Kit translation (bundled model). No analytics, ads, or cloud sync — ever.
- **Honesty:** each phase's docs/README state exactly what is implemented vs planned.
- **Quality:** every phase ships with unit tests, lint clean, a built APK, and updated docs.
- **Compatibility:** same signing key; auto-update works across 0.3.x → 2.0.0.
