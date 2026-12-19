# Security Policy

## Supported versions

Tela is currently an **alpha build** (`2.0.0-alpha01`) with real SMS support, on-device
encryption, an adaptive Shield and encrypted backup export/import. There is no production
or stable release yet. Security fixes are applied to the `main` branch and the latest
published pre-release.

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

This is a volunteer alpha project, so responses are best-effort. There is no bug bounty
program.

## Security model (alpha)

What the app does today:

- **Local encryption (Tela Vault):** blocked/trusted sender lists, per-sender drafts,
  thread pin/mute preferences, the Shield learning profile and the app-lock PIN hash/salt
  are encrypted at rest with an Android Keystore AES-256-GCM key via `SecureStore`. The
  key never leaves Keystore and is not exported.
- **App lock:** PINs are stored as salted PBKDF2-HMAC-SHA256 hashes (120k iterations).
  Five wrong attempts trigger a 30-second lockout; auto-lock can fire instantly or after
  1/5/15 minutes in the background. While lock is enabled, `FLAG_SECURE` blocks
  screenshots and recents previews; `filterTouchesWhenObscured` mitigates tapjacking at
  all times. An optional unlock delegates to Android's own device-credential screen.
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
  channel settings), and quick actions (Mark read / Delete / Not spam) run through a
  non-exported receiver.

What is **not** implemented or enforced yet (do not rely on it):

- MMS download, viewing or sending; the WAP-push receiver only posts a notification.
- Encryption of Android's system Telephony store — messages themselves are not covered
  by Tela Vault; app lock protects the Tela UI, not the provider database.
- Biometric (fingerprint/face) app-lock unlock and per-thread/per-category lock — Phase 1
  of v2.0 is in progress; PIN + device-credential unlock is what ships today.
- Full-text search across the inbox (planned for Phase 1).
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
