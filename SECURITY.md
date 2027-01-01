# Security Policy

## Supported versions

Tela **3.1.0** is the current stable release: real SMS/MMS, on-device encryption
(including Vault key rotation), an adaptive Shield, encrypted backup export/import,
app lock with biometric unlock, notification preview masking and the Tela Ledger.
Security fixes are applied to the `main` branch and the latest published release.

## Reporting a vulnerability

Please **do not open a public issue** for security problems.

Use GitHub's private vulnerability reporting:

1. Go to the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Describe the issue, affected version, reproduction steps and impact.

Direct link:
<https://github.com/learnerarchitecture-debug/tela/security/advisories/new>

Please include only the minimum data needed to reproduce the issue. Do not include real
SMS content, phone numbers or personal data from anyone else's device.

This is a volunteer project, so responses are best-effort. There is no bug bounty
program.

## Security model (alpha)

What the app does today:

- **Local encryption (Tela Vault):** blocked/trusted sender lists, per-sender drafts,
  thread pin/mute/secure/archived preferences, the Shield learning profile, Flow
  templates/scheduled sends/reminders/contact DND/rules/category overrides, budget alert
  state, ledger corrections, the app-lock PIN hash/salt and Clean Slate backups are
  encrypted at rest with an Android Keystore AES-256-GCM key via `SecureStore`. The key
  never leaves Keystore and is not exported. **Vault key rotation** re-encrypts every
  stored value (and every device-bound backup saved inside the app) under a fresh key,
  atomically, with the active key alias recorded beside the data.
- **App lock:** PINs are stored as salted PBKDF2-HMAC-SHA256 hashes (120k iterations).
  Five wrong attempts trigger a 30-second lockout; auto-lock can fire instantly or after
  1/5/15 minutes in the background, plus opt-in lock-on-minimize and
  lock-when-a-notification-opens timing. While lock is enabled, `FLAG_SECURE` blocks
  screenshots and recents previews; `filterTouchesWhenObscured` mitigates tapjacking at
  all times. Biometric (fingerprint/face) unlock and per-thread/per-category locks are
  available. Sensitive actions (backup export/import, PIN change/disable, key rotation,
  Ledger open when locked) re-authenticate with PIN or biometric. Wrong attempts are
  recorded locally as counts and times only (never what was typed). A "Lock Tela" panic
  action on notifications locks Tela, clears the clipboard and cancels notifications.
- **Notification privacy:** per-category and per-thread preview masking (default, sender
  only or fully hidden); hidden mode uses `VISIBILITY_SECRET`, skips inline reply and
  OTP-copy actions, and blocks recents/screenshot previews while a hidden conversation is
  open. Clipboard lifecycle controls can clear copied message text after a delay, on
  leave, or on demand.
- **Encrypted backups:** Clean Slate backups are AES-256-GCM `.tela` envelopes. By
  default they use a device-bound Keystore key (`DeviceKeyCrypto`); an optional
  passphrase mode uses PBKDF2-HMAC-SHA256 (120k iterations) + random salt. Legacy
  plain-JSON backups from 0.1/0.2 are deleted on upgrade. Internal backups stay in
  `files/backups/`; a Settings card can also **export** an encrypted `.tela` to a
  user-chosen file (device-bound, or passphrase-protected for portability) and
  **import**/restore from one, skipping duplicates.
- **Clipboard OTP guard:** optionally clears copied one-time codes from the clipboard
  after a user-chosen delay (15s–2min). This is best-effort because Android restricts
  background clipboard writes.
- **Security Health Dashboard:** a Settings snapshot of app lock, notification hiding,
  OTP masking, clipboard guard, Shield and encrypted-backup state, with one-tap fixes.
- **Adaptive Shield learning:** the on-device profile stores bounded per-sender counters
  and token weights derived from the user's Trust / Not spam / Block / reply behaviour —
  never full message bodies, never uploaded. Learnable adjustments are capped, and hard
  fraud signals (OTP-sharing requests, APK/shortened links) always outrank learned trust.
- **Updater transport:** the update channel API and asset downloads are HTTPS-only; the
  updater refuses non-HTTPS URLs and redirects. The manifest disables cleartext traffic.
- **Update integrity:** optional SHA-256 verification of the release asset digest;
  Android's package installer independently enforces package name and signing-certificate
  matching before updating an installed app.
- **Install confirmation:** Tela never installs an APK silently. It opens Android's
  package installer via a FileProvider restricted to `files/updates/`.
- **No telemetry:** no analytics, ads or cloud sync; update requests send only standard
  HTTP headers including the app version in the User-Agent.
- **Real SMS on-device:** Tela reads, sends, receives and deletes SMS only through
  Android's Telephony provider while it is the default SMS app and has the required
  runtime permissions. Message text is not uploaded by Tela.
- **Notifications:** incoming SMS notifications respect Tela's hide-preview and OTP
  lock-screen masking preferences (subject to Android's notification permission and
  channel settings), and quick actions (Mark read / Delete / Archive / Not spam) run
  through a non-exported receiver. OTP and transaction alerts use their own channels.

What is **not** implemented or enforced yet (do not rely on it):

- Incoming MMS retrieval from the carrier — the WAP push only carries a retrieve URL, so
  Tela posts a notification; MMS sending (including multi-photo) is implemented.
- Encryption of Android's system Telephony store — messages themselves are not covered
  by Tela Vault; app lock protects the Tela UI, not the provider database.
- On-device translation of regional-language SMS, duress/secondary PIN and a Wear OS
  companion — all planned.
- Certificate pinning for the update channel's API hosts.
- A trained compact ML classifier (deterministic rules plus bounded adaptive learning
  are the only classifiers).

## Out of scope

- Issues in Android itself, the hosting platform, carrier networks, or third-party apps.
- Social engineering or physical access attacks against an unlocked device.
- Reports that only restate the known alpha limitations listed above.

## Safe testing

Only test on devices you own or have explicit permission to use. Clean Slate backups
contain SMS content; although they are encrypted at rest, keep them private and avoid
shared devices for sensitive messages.
