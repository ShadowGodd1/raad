# Raad

**My life. My space. My OS.** Raad is a private, offline Android app for journaling, prayer tracking, tasks, habits, routines, goals and personal progress. Everything stays on the phone: no account, no cloud sync, no ads, no analytics, no remote AI and no `INTERNET` permission.

**Built by Adnan Mohamud.** Package `com.adnan.akos` · Version 1.0.0 (version code 1) · Android 10+ (minSdk 29, target/compile 36) · Kotlin + Jetpack Compose.

> **Status:** 1.0.0 is built and verified locally (49 JVM tests, 9 instrumentation tests, Android Lint clean). See [Verification](#verification) and [Known limitations](#known-limitations).

---

## Download and install

Release builds are attached to **[GitHub Releases](../../releases/latest)**:

| Asset | Use |
|---|---|
| `Raad-1.0.0.apk` | Direct install on a phone (sideload). 19.4 MB. SHA-256 `E268005AB840CA872794C480834046BA454026F1CD6F38D0F34F65111F5414DE` |
| `Raad-1.0.0.aab` | Android App Bundle for Google Play publishing (not installable directly). SHA-256 `5C52F9A17A78CDFA961CCCDA8EA20A07688B463D0C801C305D40158570CF289D` |
| `raad-1.0.0-sbom.cdx.json` | CycloneDX SBOM of the 143 runtime components |
| `SHA256SUMS.txt` | Checksums for the APK and AAB |

1. Download `Raad-1.0.0.apk` to the phone (or build from source).
2. Open it and allow **Install unknown apps** for the file manager if Android asks.
3. The first launch walks through ten setup steps: language, welcome, appearance, privacy, modules, optional App Lock, prayer location and method, optional reminders, personal setup and backup reminder. **App Lock is off by default**; enable it whenever you want in Settings → Privacy & Security.
4. If you enable App Lock, save the recovery key somewhere safe. Raad does not keep a copy, and without the recovery key or an encrypted backup the data cannot be recovered.

Updates install over the existing app when signed with the same key. The package id and data prefixes remain `com.adnan.akos` / `akos*`, so existing installs upgrade and keep their data.

### Build from source

Requirements: JDK 21, Android SDK platform 36 and build-tools 36.0.0. The Gradle wrapper (9.3.1) is included.

```bash
# Linux / macOS
./gradlew testDebugUnitTest lintDebug assembleDebug

# Windows
gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

Release APK and AAB need your own signing credentials (never committed); see **[docs/RELEASE.md](docs/RELEASE.md)** and `keystore.properties.example`.

---

## What is in the app

- **Home.** Greeting and reflection prompt, a "Today at a glance" card (prayer progress as a large number with a five-segment bar, then Habits and Journal rows), the Next prayer feature card (sunrise artwork, prayer name and time, countdown, current window, View prayer times), clean prayer summary rows, pinned priorities, today's habits, journal shortcut, separate streak cards, 10-week activity preview and a "Built by Adnan Mohamud" footer. Sections can be hidden or reordered with accessible move buttons.
- **Journal.** Timeline, quick fragments, collections, a Markdown-style editor with toolbar and preview, autosaved encrypted drafts and checkpoints, eight templates, 60 writing prompts, tags, moods, private entries behind re-authentication, version history, encrypted attachments, links, archive, trash, duplicate, export and offline FTS5 search with diacritic folding.
- **Spiritual (Cibaado).** The five obligatory prayers calculated locally with Adhan 1.2.1, per-prayer status records (on time, late, missed, excused, not applicable), Qada, Qasr/Jam', Jumu'ah, Sunnah, voluntary and special prayers, timetables, history, location profiles, calculation settings, travel prompt, ongoing countdown, alerts and quiet hours.
- **Tasks, habits, routines and goals.** Inbox/Today/Upcoming/Overdue/Completed/Cancelled views, subtasks, priorities, categories, tags, projects, reminders (up to five per task, fixed or relative), recurrence, bulk actions, saved filters and a shared calendar. Measurable or boolean habits with backfill and versioned targets; persistent routine sessions; goals with milestones, lifecycle history and optional recurring measurable targets with streaks.
- **Progress.** Overview ranges, heatmap with selected-day sheet, separate streaks, 11 achievements, personal records, category statistics and written weekly/monthly/yearly reviews.
- **More.** Archive and On This Day, Trash with re-authentication before permanent deletion, Notification Centre, global search, offline Help, About, privacy policy, licences, What's New and local diagnostics.
- **Backup and data.** Encrypted `.akos` backup (Argon2id + AES-256-GCM) with verification, restore summary, Replace or Merge with conflict review, automatic safety copy, plaintext JSON/CSV/Markdown export, Markdown/text and JSON import with preview, Trash retention, maintenance worker and full data wipe.
- **System integration.** Three home-screen widgets (Daily Overview, Prayer, Quick Capture), a Quick Settings Capture tile, three launcher shortcuts, share intake, boot/time-zone re-arming, catch-up summary and notification actions (Snooze, Mark complete).

### Design

Raad follows its own Design System 2.0: warm paper neutrals and deep charcoals, brand orange `#F47A1F` used sparingly, typography-led hierarchy, 20dp cards, 24dp feature surfaces and sheets, 12dp controls, 10dp chips, and **no circular progress rings or gauges**. Progress uses large tabular numbers, five-segment prayer bars and thin linear bars. Every colour pair is contrast-tested against WCAG 2.2 AA for light, dark, high-contrast and all five accents.

- 42 original custom icons for navigation, prayer, journaling, tasks, habits, goals, streaks and security, plus utility glyphs from Lucide.
- Raad Horizon logo (rising sun and road) across launcher, adaptive icon, in-app mark and notification icon.
- Fonts: **Geist** for interface and reading text, **IBM Plex Mono** for times and numbers, **Noto Naskh/Sans Arabic** for Arabic script, and optional **OLSC Osma** (Somali display typeface by Open Library of Somali Community) selectable in Settings → Appearance with a live preview.
- Full light and dark themes, reduced motion, high contrast, font scale up to 200%, localized content descriptions and 48dp touch targets.

Details: **[docs/design/DESIGN_SYSTEM.md](docs/design/DESIGN_SYSTEM.md)** · **[docs/design/CONTRAST_MATRIX.md](docs/design/CONTRAST_MATRIX.md)** · **[docs/design/SCREEN_INVENTORY.md](docs/design/SCREEN_INVENTORY.md)**.

### Languages

English and Somali (**Soomaali**) are available on the first onboarding step and in Settings → Appearance. The interface is localized at render time from an offline dictionary (`core/SomaliDictionary.kt`, about 2,000 exact and template entries, runtime value tokens and Somali date names). See **[docs/LOCALIZATION.md](docs/LOCALIZATION.md)** and **[docs/SOMALI_GLOSSARY.md](docs/SOMALI_GLOSSARY.md)**.

Long-form reading content (Help articles, privacy policy, writing prompts, daily reflections, seeded templates) and OS notification/widget text remain in English in 1.0.0. The Somali dictionary awaits native-speaker review for the terms flagged in the glossary.

---

## Screenshots

| Home (light) | Home (dark) | Home (Soomaali) |
|---|---|---|
| ![Home light](docs/design/screens/home_light_en.png) | ![Home dark](docs/design/screens/home_dark_en.png) | ![Home Somali](docs/design/screens/home_light_so.png) |

| Journal | Spiritual | Tasks | Progress |
|---|---|---|---|
| ![Journal](docs/design/screens/journal_light_en.png) | ![Spiritual](docs/design/screens/spiritual_light_en.png) | ![Tasks](docs/design/screens/tasks_light_en.png) | ![Progress](docs/design/screens/progress_light_en.png) |

| Settings | Appearance (OLSC Osma) | Privacy & Security |
|---|---|---|
| ![Settings](docs/design/screens/settings_light_en.png) | ![Appearance](docs/design/screens/appearance_osma_en.png) | ![Security](docs/design/screens/security_light_en.png) |

More screenshots are in [`docs/design/screens/`](docs/design/screens/).

---

## Security and privacy

- **Offline only.** No `INTERNET` permission, no analytics, ads, WebView, accounts or remote services. Android backup and device transfer are disabled.
- **Encrypted at rest.** SQLCipher database with WAL, foreign keys, `secure_delete` and `synchronous=FULL`; each attachment encrypted separately.
- **Key handling.** Random 32-byte database key wrapped with Argon2id (128 MiB, 3 iterations, 1 lane; configurable fallback on constrained devices) through Android Keystore. Optional biometric unlock with an authentication-bound Keystore envelope (BIOMETRIC_STRONG, invalidated on fingerprint enrolment changes; verified end-to-end on the API 36 emulator). Optional HKDF-SHA256 recovery-key envelopes (legacy PBKDF2 envelopes still open), optional strong-biometric envelope, lockout counters.
- **App Lock is optional** and off by default in onboarding. Database encryption stays on either way, and the UI copy explains the difference honestly.
- **Private entries** are re-authentication-gated inside the same encrypted database; the app says so rather than claiming a separate vault.
- **Screenshot protection** (`FLAG_SECURE`) on by default; lock screen, private views and recents preview are protected.
- **Safe backups.** Encrypted `.akos` container with bounded KDF parameters, size limits, magic/version checks, re-read verification, conflict review for merge and an automatic safety copy before Replace. Flash storage cannot guarantee forensic erasure; exports are not affected by in-app deletion.

Security reports: please follow **[SECURITY.md](SECURITY.md)** (private vulnerability reporting), not public issues.

---

## Tech stack

Kotlin 2.x · Jetpack Compose + Material 3 · Navigation Compose · SQLCipher for Android · AndroidX Security Crypto/Biometric · Adhan 1.2.1 · BouncyCastle · WorkManager · DataStore Preferences · Coroutines/Flow. Single `:app` module with a manual dependency container (`AppViewModel`), direct SQLCipher SQL repositories, RemoteViews widgets and string routes — see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the architecture and its trade-offs.

```
app/src/main/java/com/adnan/akos/
  MainActivity.kt, AKOSApp.kt
  core/       models, content, database, security, prayer engine, repositories,
              notifications, backup/crypto, localization + Somali dictionary, ViewModel
  ui/         theme, components, localizing Text, custom icons, screens, navigation, lock/onboarding
  widgets/    widget updater, providers, Quick Settings tile
app/src/main/res/      fonts, custom icons, Lucide vectors, layouts, widget info, shortcuts
app/src/main/assets/licenses/  font and icon licence texts
brand/raad_horizon/    final Raad Horizon mobile logo pack (masters, icons, manifest)
docs/                  design system, screen inventory, contrast matrix, localization, CI, release, publishing
scripts/gen_sbom.py    CycloneDX SBOM generator for release builds
.github/               CI workflow, issue templates, PR template, Dependabot
```

---

## Verification

Verified on an Android 16 / API 36 emulator (Google Play x86_64) and by automated tests:

| Check | Result |
|---|---|
| JVM unit tests (`testDebugUnitTest`) | **49 passed** — core logic (11), contrast matrix (7), goal recurring targets (12), prayer reference vectors (4), backup safety/fuzz (8), localization integrity (7) |
| Instrumentation tests (`connectedDebugAndroidTest`) | **9 passed** — Compose component tests (6) and encrypted-database schema/migration tests (3) |
| Android Lint (`lintDebug`) | **0 errors** (71 warnings, 4 hints) |
| Release build | Signed APK and AAB built with R8 minification and resource shrinking; release smoke test passed (upgrade install, existing PIN unlock, preserved data, Raad branding and new Home) |
| Biometric unlock | Verified end-to-end on the API 36 emulator: fingerprint enrolled in system Settings, enabled from Settings ? Privacy & Security (BiometricPrompt with BIOMETRIC_STRONG), then unlocked from the lock screen with the fingerprint sensor only (no passcode typed); `acceptCrypto=2, rejectCrypto=0` recorded by `dumpsys fingerprint` |
| Manual emulator passes | Biometric unlock enable and lock-screen fingerprint unlock; onboarding in English and Somali with App Lock off; live language switch; OLSC Osma font and dark theme; journal entries, drafts, versions, templates, prompts, attachments; FTS5 search; tasks, subtasks, recurrence, reminders with notification actions; habits, routines, goals and recurring targets; prayer recording, Qada, timetable, travel prompt, countdown; widgets, shortcuts, share intake; encrypted backup export/verify/restore/merge; plaintext exports; catch-up summary and WorkManager job |


---

## Continuous integration

[`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) runs on pushes, pull requests and manual dispatch:

1. **build-and-test** (Ubuntu, JDK 21): unit tests, `lintDebug`, debug APK, and signed release APK + AAB when keystore secrets are configured; uploads reports and artifacts.
2. **instrumentation** (Ubuntu with KVM, API 36 emulator): `connectedDebugAndroidTest` with the Compose UI and schema/migration tests.

The workflow runs on GitHub Actions for every push and pull request; see **[docs/CI.md](docs/CI.md)**.

---

## Documentation

| Document | Contents |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Code layout, data model, security design, prayer calculations, notifications, testing and limitations |
| [docs/design/DESIGN_SYSTEM.md](docs/design/DESIGN_SYSTEM.md) | Design System 2.0 tokens, typography, geometry, components, icons, motion |
| [docs/design/SCREEN_INVENTORY.md](docs/design/SCREEN_INVENTORY.md) | Every screen, route, state and component for design review |
| [docs/design/CONTRAST_MATRIX.md](docs/design/CONTRAST_MATRIX.md) | WCAG contrast ratios for every palette and accent |
| [docs/LOCALIZATION.md](docs/LOCALIZATION.md) | English/Somali architecture, translation process, coverage and limitations |
| [docs/SOMALI_GLOSSARY.md](docs/SOMALI_GLOSSARY.md) | Researched Somali terminology glossary, sources and review checklist |
| [docs/PRAYER_REFERENCE_VECTORS.md](docs/PRAYER_REFERENCE_VECTORS.md) | Prayer-time reference comparisons and test vectors |
| [docs/CI.md](docs/CI.md) | CI workflow, secrets and local equivalents |
| [docs/RELEASE.md](docs/RELEASE.md) | Signing, release build, checksums, SBOM and publishing checklist |
| [CHANGELOG.md](CHANGELOG.md) | Release history |

---

## Known limitations

- **Somali review:** the dictionary follows a researched glossary and passes structural tests, but native-speaker (and fiqh-aware for prayer terms) review is recommended; section 6 of `docs/SOMALI_GLOSSARY.md` lists the terms. Long-form content and OS-level notifications/widgets stay English in 1.0.0.
- **Architecture:** a single module with manual dependency injection, direct SQLCipher SQL, RemoteViews widgets and string routes. Details and rationale are in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).
- **Offline city list:** a curated subset of cities with GeoNames attribution; manual coordinates and IANA time zones are supported for any location.
- **Islamic content:** prayer-time calculations follow the selected method, coordinates, elevation and high-latitude rule; users should confirm with their local mosque or trusted authority. The app is not a religious authority or a fatwa source.
- **No multi-device sync or cloud backup** by design. Encrypted `.akos` backups move data to a new phone.
- **Play Store packaging:** the AAB is ready for Play Console; publishing also requires a Play developer account, store listing, privacy policy URL and Play App Signing enrolment.

---

## Contributing

Contributions are welcome: bug reports, accessibility and design improvements, tests, docs and Somali translations. Read **[CONTRIBUTING.md](CONTRIBUTING.md)** and **[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)** first. Good first issues are labelled `good first issue` once the repository is public.

- Keep the app offline: no network libraries or permissions.
- Never weaken encryption, authentication, backup limits or the private-entry gate.
- Follow the design system: shared tokens and components, no circular progress rings, sentence-case copy.
- Add new UI strings to both English and the Somali dictionary.
- Never commit keystores, `keystore.properties`, `.env` files or personal data.

## License

Source code and documentation are released under the **[MIT License](LICENSE)**. Brand assets (the Raad name and Raad Horizon logo pack) are brand assets of Adnan Ahmed Mohamud and are not covered by the MIT license for creating a confusing or competing product identity. Third-party components, fonts, icons and data attributions are listed in **[NOTICE.md](NOTICE.md)**; bundled licence texts ship in `app/src/main/assets/licenses/`.

Raad is a general personal productivity and journaling tool. It is not a religious authority, clinical or therapeutic product, or an emergency service.
