# Contributing to Tela

Thanks for your interest in Tela — an India-first, English-language SMS app in the making.
The project is currently an **alpha build** with real SMS; please read the README status
table and avoid describing MMS, planned Vault/app-lock features or other unimplemented
capabilities as already working.

## Development setup

Requirements:

- JDK 17
- Android SDK Platform 35 and Build-Tools 35.0.0
- Android Studio Ladybug or newer (optional; Gradle CLI works)

```powershell
$env:JAVA_HOME = "<path-to-jdk-17>"
$env:ANDROID_HOME = "<path-to-android-sdk>"

.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

CI runs these same checks. Please make sure they pass before opening a pull request.

## Guidelines

- **Honesty first:** if a feature is partial or planned (for example MMS, encryption or
  app lock), say so in UI copy, docs and PR descriptions. Never claim a capability until
  it is implemented and tested.
- **Kotlin style:** follow the official Kotlin style (`kotlin.code.style=official`) and the
  existing Compose/Material 3 patterns.
- **UI:** keep screens responsive and accessible, support light/dark themes, avoid
  hard-coded strings where resources already exist, and keep the brand palette
  (`docs/ARCHITECTURE.md` / `ui/theme/Color.kt`).
- **Architecture:** keep network and Telephony work out of composables. Use the
  ViewModel/repository boundaries described in `docs/ARCHITECTURE.md`.
- **Tests:** add or update JVM unit tests for Shield rules and updater logic when you
  change them. See `app/src/test/java/app/tela/sms/`.
- **Dependencies:** prefer AndroidX/Compose libraries already in the BOM; avoid adding
  heavy dependencies without discussion.
- **Secrets:** never commit keystores, passwords, tokens or `keystore.properties`. Release
  signing is configured through `TELA_*` environment variables and GitHub Actions
  secrets.
- **Updater:** do not bypass HTTPS enforcement, digest checks, channel compatibility or
  Android's install confirmation. Do not add silent installation.
- **Docs:** update README and relevant files in `docs/` when behavior changes.

## Pull request checklist

- [ ] `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` passes.
- [ ] New behavior has tests or a documented manual test step.
- [ ] No false claims about MMS, encryption, app lock or updates in UI/docs; real SMS
      limitations are stated honestly.
- [ ] Screenshots or a short screen recording for UI changes when possible.
- [ ] No secrets or build artifacts committed.
- [ ] Changelog entry added under `[Unreleased]` for user-visible changes.

## Commit messages

Short imperative summaries are preferred, for example:

- `Add Telephony permission and default-SMS role helpers`
- `Fix OTP masking in lock-screen notifications`
- `Document updater release process`

## Reporting bugs and security issues

- Functional bugs and feature requests: open a GitHub issue using the templates in
  `.github/ISSUE_TEMPLATE/`.
- Security vulnerabilities: follow [SECURITY.md](SECURITY.md) and report privately via
  GitHub security advisories instead of opening a public issue.

## License

No license file has been added yet. Tela is planned to be released under **GPL-3.0 from
v1.1**; see the README License section. By contributing, you agree that your
contributions may be distributed under that license when adopted.
