# Release guide

This document describes how to build, verify and publish a Raad release. It is written for
maintainers and works on Windows, macOS and Linux with JDK 21 and Android SDK platform 36.

## 1. One-time signing setup

Raad is distributed with the package id `com.adnan.akos` (kept for compatibility so existing
installs upgrade and backups remain compatible). Release signing credentials are **never**
stored in the repository. Choose one of:

**Environment variables (used by CI and suitable for local shells):**

```powershell
$env:AKOS_KEYSTORE_PATH = 'C:\secure\raad-release.jks'
$env:AKOS_STORE_PASSWORD = '...'
$env:AKOS_KEY_ALIAS = 'akos'
$env:AKOS_KEY_PASSWORD = '...'
```

```bash
export AKOS_KEYSTORE_PATH="$HOME/secure/raad-release.jks"
export AKOS_STORE_PASSWORD='...'
export AKOS_KEY_ALIAS='akos'
export AKOS_KEY_PASSWORD='...'
```

**Or a local, untracked `keystore.properties` in the project root:**

```properties
storeFile=keystore/akos-release.jks
storePassword=...
keyAlias=akos
keyPassword=...
```

Start from `keystore.properties.example`. If you build a release task without credentials, Gradle
fails with a message pointing to this guide. Generate a fresh keystore with:

```bash
keytool -genkeypair -v -keystore keystore/akos-release.jks -alias akos \
  -keyalg RSA -keysize 4096 -validity 10000
```

Back up the keystore and passwords offline. Losing the keystore means you cannot publish updates
to the same app listing; the repository intentionally does not contain one.

## 2. Pre-release checks

Run from the repository root:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon --max-workers=1
./gradlew :app:connectedDebugAndroidTest --no-daemon --max-workers=1   # needs an emulator/device
```

Expected on 1.0.0: 49 JVM unit tests pass, Lint reports 0 errors, 9 instrumentation tests pass.

On the emulator, smoke test at least: onboarding in both languages with App Lock off, language and
font switch in Settings → Appearance, Home (light and dark), recording a prayer and closing the
sheet, FTS search, backup creation and an update install over the previous release.

## 3. Build signed artifacts

```bash
./gradlew testDebugUnitTest assembleRelease bundleRelease --no-daemon --max-workers=1
mkdir -p dist
cp app/build/outputs/apk/release/app-release.apk dist/Raad-1.0.0.apk
cp app/build/outputs/bundle/release/app-release.aab dist/Raad-1.0.0.aab
```

Verify signing:

```bash
apksigner verify --print-certs dist/Raad-1.0.0.apk
apksigner verify --print-certs dist/Raad-1.0.0.aab
```

## 4. Checksums and SBOM

```bash
sha256sum dist/Raad-1.0.0.apk dist/Raad-1.0.0.aab > dist/SHA256SUMS.txt
./gradlew :app:dependencies --configuration releaseRuntimeClasspath > deps.log
python scripts/gen_sbom.py --version 1.0.0
```

`scripts/gen_sbom.py` reads `deps.log` (UTF-16 from PowerShell or UTF-8 from bash), resolves
licences from the Gradle cache POMs, and writes `dist/raad-<version>-sbom.cdx.json` (CycloneDX 1.5)
recording the APK SHA-256 and filename. Delete `deps.log` afterwards. Normalize the checksum file
to uppercase hex if you follow the Windows style used by the 1.0.0 release. Update hashes, sizes
and link targets in `README.md` and `CHANGELOG.md` if the version changed.

## 5. Publish on GitHub

1. Commit the documentation/version changes (never the keystore, `keystore.properties`, `dist/` or
   logs — all ignored by `.gitignore`).
2. Tag: `git tag -a v1.0.0 -m "Raad 1.0.0" && git push origin v1.0.0`.
3. Create a GitHub Release for the tag and attach:
   - `dist/Raad-1.0.0.apk`
   - `dist/Raad-1.0.0.aab`
   - `dist/raad-1.0.0-sbom.cdx.json`
   - `dist/SHA256SUMS.txt`
4. Paste the matching `CHANGELOG.md` section into the release notes.
5. If the CI workflow is configured with the signing secrets, download and compare the CI-built
   artifacts, or let the workflow produce them as workflow artifacts.

## 6. Version bump checklist

- `app/build.gradle.kts`: increment `versionCode` and update `versionName`.
- `core/Content.kt` (`APP_VERSION`), `core/Models.kt`/settings defaults if needed, What's New copy.
- `CHANGELOG.md`: move "Unreleased" entries under the new version and date.
- `README.md`: release table (version, size, SHA-256, AAB hash) and links.
- Re-run tests, lint, instrumentation and the emulator smoke test.
- Rebuild `dist/` artifacts, hashes and SBOM; never commit them.

## App Bundle (AAB) notes

`Raad-1.0.0.aab` is the Google Play publishing format, not an installable APK. Upload it in Play
Console; Play generates device-specific APKs and signs them with Play App Signing. The local APK
is for direct installation and GitHub Releases.
