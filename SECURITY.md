# Security Policy

## Supported versions

Tela is currently an **alpha build** (`0.2.0-alpha01`) with real SMS support. There is no
production or stable release yet. Security fixes are applied to the `main` branch and the
latest published pre-release.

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

- **Updater transport:** GitHub Releases API and asset downloads are HTTPS-only; the
  updater refuses non-HTTPS URLs and redirects. The manifest disables cleartext traffic.
- **Update integrity:** optional SHA-256 verification of GitHub's release asset digest;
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
  channel settings).
- **Local overrides:** blocked/trusted sender lists live in app-private SharedPreferences.
- **Backups:** Clean Slate backups are **plain unencrypted JSON** in app-private storage
  (`files/backups/`), written only when the user leaves backup-first enabled.

What is **not** implemented or enforced yet (do not rely on it):

- MMS download, viewing or sending; the WAP-push receiver only posts a notification.
- App lock (biometric/PIN) enforcement.
- Tela Vault encrypted storage or encrypted backups.
- Certificate pinning for GitHub API hosts.
- A compact ML classifier (the deterministic rule engine is the only classifier).

## Out of scope

- Issues in Android itself, GitHub, carrier networks, or third-party apps.
- Social engineering or physical access attacks against an unlocked device.
- Reports that only restate the known alpha limitations listed above.

## Safe testing

Only test on devices you own or have explicit permission to use. Clean Slate backups
contain plaintext SMS content in app-private storage; do not share backups or use shared
devices for sensitive messages.
