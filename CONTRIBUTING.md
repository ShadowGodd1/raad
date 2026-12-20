# Contributing to Raad

Thank you for considering a contribution. Raad is an offline, privacy-first Android app, and
contributions are welcome: bug reports, design improvements, accessibility fixes, translations,
tests and documentation.

## Ground rules

1. **Stay offline.** Do not add network permissions, analytics, crash reporting, ads, cloud sync,
   WebViews or remote AI. The app must build and work with airplane mode on.
2. **Protect user data.** Never weaken encryption, authentication, lockout, backup limits or the
   private-entry gate. Do not add logging that could expose journal content, passcodes or keys.
3. **Keep existing functionality and data compatibility.** The package id `com.adnan.akos`, database
   schema, preference names and backup formats need careful migration tests when changed.
4. **Respect the design system.** Follow `docs/design/DESIGN_SYSTEM.md`: color tokens from
   `core/Palette.kt`, no circular progress rings or gauges, shared components from `ui/Components.kt`,
   custom icons for product-specific concepts, sentence-case copy without uppercase kickers or em
   dashes.
5. **Keep both languages working.** Every new user-facing string must be added to the English UI
   and to `core/SomaliDictionary.kt` (or flagged in the pull request if you need help with Somali),
   and `LocalizationTest` must pass.
6. **No secrets.** Never commit keystores, `keystore.properties`, `.env` files, real signing
   passwords, tokens or personal data.

## Development setup

Requirements: JDK 21 (Android Studio JBR works), Android SDK platform 36, build-tools 36.0.0.
The Gradle wrapper is included.

```bash
# JVM unit tests, Android Lint and debug APK
./gradlew testDebugUnitTest lintDebug assembleDebug

# Instrumentation tests (needs a running emulator or device, API 29+)
./gradlew :app:connectedDebugAndroidTest
```

On Windows use `gradlew.bat`. Release builds need your own signing configuration; see
`docs/RELEASE.md` and `keystore.properties.example`.

## Code style and architecture

- Native Kotlin + Jetpack Compose in a single `:app` module. Manual dependency container through
  `AppViewModel`; direct SQLCipher SQL through the repositories; string routes in `ui/AppNav.kt`.
- The architectural choices are documented in `docs/ARCHITECTURE.md`. Do not reintroduce Hilt, Room or Glance without prior discussion.
- Match the surrounding style: 4-space indentation, compact composables, shared components, no
  unrelated refactors in a bug-fix pull request.
- UI copy is shown through `ui/AkText.kt`'s `Text` wrapper, which localizes strings at render time.
  Templates with runtime values use `{0}`, `{1}` placeholders in the dictionary.

## Tests

- Every bug fix should come with a regression test where practical.
- Run at minimum: `testDebugUnitTest lintDebug assembleDebug`. Lint errors fail CI.
- Changes to UI components or the database schema should also run `connectedDebugAndroidTest`.
- Useful test locations: `app/src/test/java/com/adnan/akos/core/` (JVM unit tests, including
  `LocalizationTest`, `ContrastTest`, `BackupSafetyTest`, `PrayerReferenceTest`) and
  `app/src/androidTest/java/com/adnan/akos/` (Compose UI and schema/migration tests).

## Localization contributions

Somali corrections from native speakers are very welcome. The dictionary is generated from source
translation batches; if you edit `core/SomaliDictionary.kt` directly, keep keys unchanged, keep every
`{n}` placeholder exactly once in the translation, and run `LocalizationTest`. See
`docs/LOCALIZATION.md` and `docs/SOMALI_GLOSSARY.md`.

## Reporting bugs and proposing features

Use the GitHub issue templates. For bugs, include:

- app version and Android version/device;
- exact steps to reproduce and what you expected;
- whether it happens in English, Somali, or both;
- logs or screenshots only if they contain no personal content (the app protects screenshots by
  default).

Do not report security vulnerabilities in public issues. Follow `SECURITY.md` instead.

## Pull requests

1. Fork the repository and create a topic branch (`fix/...`, `feature/...`, `docs/...`).
2. Keep changes focused and commits readable. Explain what changed and why.
3. Complete the pull request template checklist: tests run, localization updated, design notes,
   no new permissions, no secrets.
4. Update documentation (`README.md`, `docs/...`, `CHANGELOG.md` under "Unreleased") when behavior
   or setup changes.

By contributing you agree that your contributions are licensed under the MIT License in `LICENSE`
and that you will not add third-party code or assets without a compatible license and an entry in
`NOTICE.md`.
