# Releasing Tela

Tela releases are built and published by
[`.github/workflows/release.yml`](../.github/workflows/release.yml) when a `v*` tag is
pushed. Every release is a signed release APK attached to a GitHub Release so installed
release builds can update themselves through **Settings → Updates & source**.

## 1. One-time setup

### Create a release keystore

Keep this file outside the repository and back it up in at least two safe places. If
you lose it or change it, existing installs cannot update in place.

```bash
keytool -genkeypair -v \
  -keystore tela-release.jks \
  -alias tela \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "<strong-store-password>" \
  -keypass "<strong-key-password>" \
  -dname "CN=Ayush Gupta, O=Tela, C=IN"
```

`keypass` must match `storepass` for PKCS12 keystores (the default in modern JDKs).

### Add GitHub Actions secrets

In the repository, go to **Settings → Secrets and variables → Actions → New repository
secret** and add:

| Secret | Value |
| --- | --- |
| `TELA_KEYSTORE_BASE64` | Base64 encoding of `tela-release.jks` |
| `TELA_KEYSTORE_PASSWORD` | Keystore password |
| `TELA_KEY_ALIAS` | Key alias (for example `tela`) |
| `TELA_KEY_PASSWORD` | Key password |

Encode the keystore as a single line:

```powershell
# PowerShell (Windows)
[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\keys\tela-release.jks"))
```

```bash
# macOS / Linux
base64 -w 0 tela-release.jks
```

With the GitHub CLI:

```bash
gh secret set TELA_KEYSTORE_BASE64 < tela-release.jks.b64
gh secret set TELA_KEYSTORE_PASSWORD
gh secret set TELA_KEY_ALIAS
gh secret set TELA_KEY_PASSWORD
```

Never commit the keystore, passwords, or `keystore.properties`. The `.gitignore`
already excludes `*.jks`, `*.keystore`, and `keystore.properties`.

## 2. Version bump

Edit [`app/build.gradle.kts`](../app/build.gradle.kts):

```kotlin
versionCode = 2                    // must increase for every published release
versionName = "0.2.0-alpha01"      // tag must be v0.2.0-alpha01
```

The release workflow checks that `v${versionName}` equals the pushed tag and fails
otherwise. This keeps the version inside the APK aligned with the GitHub release tag
that the updater compares against.

Update [`CHANGELOG.md`](../CHANGELOG.md) and add optional release notes at
`docs/releases/<tag>.md` (for example `docs/releases/v0.2.0-alpha01.md`). The workflow
appends that file to the generated release notes if it exists.

## 3. Push code and tag

```bash
git add .
git commit -m "Release v0.2.0-alpha01"
git push origin main

git tag v0.2.0-alpha01
git push origin v0.2.0-alpha01
```

The tag push starts **Release**. CI (`ci.yml`) also runs on every push to `main` and on
pull requests.

## 4. What the workflow does

1. Checks out the tagged commit.
2. Installs JDK 17 and Android SDK Platform 35 / Build-Tools 35.0.0.
3. Validates that the tag matches `versionName`.
4. Validates and base64-decodes the keystore into `$RUNNER_TEMP`.
5. Runs `./gradlew assembleRelease` with the four `TELA_*` environment variables, which
   activates the release signing config in `app/build.gradle.kts`.
6. Copies `app-release.apk` to `release/tela-<tag>-release.apk` and writes
   `release/tela-<tag>-release.apk.sha256`.
7. Creates the GitHub Release with `gh release create`, attaching the APK and checksum
   and using the generated notes plus `docs/releases/<tag>.md` when present. Tags with
   a pre-release suffix (for example `v0.2.0-alpha01`) are marked as pre-releases on
   GitHub; Tela's updater intentionally includes pre-releases.

If any `TELA_*` secret is missing, the workflow fails instead of publishing an
unsigned APK.

## 5. Verify the release

1. Open the **Releases** page and confirm `tela-<tag>-release.apk` and
   `tela-<tag>-release.apk.sha256` are attached.
2. Optionally verify the checksum locally:

   ```powershell
   Get-FileHash .\tela-0.2.0-alpha01-release.apk -Algorithm SHA256
   ```

3. Install the release APK on an Android 8.0+ device. The first release has no prior
   release build to update from; later releases should be tested as an in-place update
   over the previous release signed with the same key.
4. On the previous release build, open **Settings → Updates & source** and confirm the
   update appears, downloads, and opens Android's installer. Confirm the install and
   check the new version in Settings.
5. Check that `versionCode` increased and the release tag matches the installed
   `versionName`.

## Local signed release build

```powershell
$env:TELA_KEYSTORE_FILE = "C:\keys\tela-release.jks"
$env:TELA_KEYSTORE_PASSWORD = "<store password>"
$env:TELA_KEY_ALIAS = "tela"
$env:TELA_KEY_PASSWORD = "<key password>"
.\gradlew.bat assembleRelease
# app\build\outputs\apk\release\app-release.apk
```

Without those environment variables, `assembleRelease` still builds an
`app-release-unsigned.apk` for testing R8/resource shrinking, but Android cannot install
it or use it as an update.

## Debug builds and updates

Debug builds use `applicationIdSuffix = ".debug"` and the local debug signing key. They
can check GitHub Releases and inspect release info, but they cannot install a
production-signed APK in place. Use a release-signed build when testing the full
download → install flow.

If you want to test the updater end-to-end without publishing publicly, temporarily
point `UpdateManager.REPO_OWNER` / `REPO_NAME` at a private test repository in a local
branch, publish pre-releases there, and revert before merging.

## Rollback and hotfixes

- Android does not allow downgrading to a lower `versionCode` through the updater.
  Publish a new higher version with the fix instead.
- Never delete or rewrite a published release tag/asset that users may have downloaded;
  publish a new tag and mark the bad release notes clearly.
- If a signing key is exposed, rotate it and document that users must uninstall and
  reinstall manually.

## CI workflow

[`ci.yml`](../.github/workflows/ci.yml) runs on pushes to `main` and pull requests:

- `./gradlew testDebugUnitTest`
- `./gradlew lintDebug`
- `./gradlew assembleDebug`
- uploads `app-debug.apk` as the `tela-debug-apk` artifact

The README CI badge reflects the latest run on `main`.
