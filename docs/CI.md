# Continuous integration

The repository ships a GitHub Actions workflow at `.github/workflows/android-ci.yml`. It runs on pushes to `main` or `master`, on every pull request, and on manual dispatch (`workflow_dispatch`).

## Jobs

### 1. Unit tests, lint, debug APK and signed release

Runs on `ubuntu-latest` with JDK 21 and the Gradle wrapper (Gradle 9.3.1):

1. `./gradlew testDebugUnitTest lintDebug assembleDebug` runs the 49 JVM unit tests, Android Lint with the `debug` variant, and builds the debug APK. Any test or lint error fails the job.
2. If the optional release-signing secrets are configured, the workflow decodes the keystore and runs `./gradlew assembleRelease bundleRelease` with the same signing key used for local releases.
3. Uploads unit-test and lint HTML/XML reports, the debug APK, and (when built) the signed release APK and AAB as workflow artifacts.

Secrets used only by the signed-release step:

| Secret | Meaning |
|---|---|
| `AKOS_KEYSTORE_BASE64` | Base64 of your release keystore (`base64 -w0 keystore/akos-release.jks`) |
| `AKOS_STORE_PASSWORD` | Keystore password (`AKOS_STORE_PASSWORD` env read by `app/build.gradle.kts`) |
| `AKOS_KEY_ALIAS` | Key alias (for example `akos`) |
| `AKOS_KEY_PASSWORD` | Key password (`AKOS_KEY_PASSWORD` env read by `app/build.gradle.kts`) |

Without `AKOS_KEYSTORE_BASE64` the signed-release steps are skipped and the rest of the pipeline still passes, so forks and pull requests from external contributors work without secrets. Locally, release credentials can also come from an untracked `keystore.properties` file (see `keystore.properties.example` and `docs/RELEASE.md`). No signing password is stored in this repository; a release build without credentials fails with a clear message.

### 2. Compose UI and schema instrumentation tests

Runs on `ubuntu-latest` with KVM enabled and boots an API 36 `google_apis` x86_64 Pixel 6 emulator using `reactivecircus/android-emulator-runner@v2` (`-no-window -gpu swiftshader_indirect -noaudio -no-boot-anim`). It executes `./gradlew :app:connectedDebugAndroidTest`, which covers the Compose UI component/theme tests and the encrypted-database schema/migration tests, then uploads the instrumentation reports.

## Local equivalents

```powershell
# JVM unit tests, lint and debug APK
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug

# Release APK and AAB (needs keystore/akos-release.jks or AKOS_KEYSTORE_PATH)
.\gradlew.bat assembleRelease bundleRelease

# Instrumentation tests (needs a running emulator or device)
.\gradlew.bat :app:connectedDebugAndroidTest
```

On macOS/Linux use `./gradlew` instead of `.\gradlew.bat`.

## Not covered by CI yet

- Launcher-level visual checks of home-screen widgets and the Quick Settings tile (instrumentation tests cover the shared Compose components and database schema, not a real launcher).
- Release artifact publication (the workflow uploads artifacts to the GitHub run; tagging and publishing are manual).
- Dependency vulnerability and licence scanning beyond the generated CycloneDX SBOM in `dist/`.

Gradle downloads are cached by `gradle/actions/setup-gradle`, and Android dependencies by the runner's Gradle cache.


## Local validation status

The workflow tasks were run locally on Windows against the same project:

- `testDebugUnitTest` - 49 tests passed (including 7 localization integrity tests).
- `lintDebug` - passed with 0 errors (71 warnings, 4 hints, mostly dependency-version and hardcoded widget-layout strings).
- `assembleDebug`, `assembleRelease`, `bundleRelease` - all succeeded; release artifacts are signed with the maintainer's local keystore (`keystore/akos-release.jks`, not committed).
- `connectedDebugAndroidTest` - 9/9 tests passed on the API 36 `akos_test` emulator (6 Compose UI tests, 3 schema/migration tests).

The workflow runs automatically on GitHub for every push and pull request (with the optional keystore secrets configured for signed release artifacts).
