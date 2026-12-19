# Security Policy

## Supported versions

Tela is currently a **preview build** (`0.1.0-alpha01`). There is no production or stable
release yet. Security fixes are applied to the `main` branch and the latest published
pre-release.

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

This is a volunteer preview project, so responses are best-effort. There is no bug bounty
program.

## Security model (preview)

What the preview does today:

- **Updater transport:** GitHub Releases API and asset downloads are HTTPS-only; the
  updater refuses non-HTTPS URLs and redirects. The manifest disables cleartext traffic.
- **Update integrity:** optional SHA-256 verification of GitHub's release asset digest;
  Android's package installer independently enforces package name and signing-certificate
  matching before updating an installed app.
- **Install confirmation:** Tela never installs an APK silently. It opens Android's
  package installer via a FileProvider restricted to `files/updates/`.
- **No telemetry:** no analytics, ads or cloud sync; update requests send only standard
  HTTP headers including the app version in the User-Agent.
- **Preview data:** sample conversations are in memory; Clean Slate backups are plain
  JSON in app-private storage.

What is **not** implemented or enforced yet (do not rely on it):

- Real SMS/MMS sending, receiving, reading or deletion.
- Default SMS app role handling.
- App lock (biometric/PIN) enforcement.
- Tela Vault encrypted storage or encrypted backups.
- OTP masking in notifications (there are no SMS notifications yet).
- Certificate pinning for GitHub API hosts.

## Out of scope

- Issues in Android itself, GitHub, carrier networks, or third-party apps.
- Social engineering or physical access attacks against an unlocked device.
- Reports that only restate the known preview limitations listed above.

## Safe testing

Only test on devices you own or have explicit permission to use. Do not use real
sensitive SMS content in preview backups.
