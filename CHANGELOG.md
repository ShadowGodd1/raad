# Changelog

All notable changes to Raad are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and this project adheres to
[Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.0.0] - 2026-12-20

First public release. Package `com.adnan.akos`, version code 1, minSdk 29, target/compile 36.
Developed by Adnan Ahmed Mohamud.

### Added

- Offline-only Android app: no `INTERNET` permission, no account, cloud, analytics, ads or remote AI.
- **Home:** contextual greeting, reflection prompt, Today at a glance (prayer progress with
  five-segment bar, Habits and Journal compact rows), Next prayer feature card with sunrise artwork,
  prayer summary rows, priority tasks, today's habits, journal shortcut, separate streak cards,
  activity preview, customizable section visibility and order, and a "Built by Adnan Mohamud" footer.
- **Journal:** timeline, fragments, collections, Markdown-style editor with toolbar and preview,
  autosaved encrypted drafts, checkpoints, templates, 60 prompts, tags, moods, private entries with
  re-authentication gate, version history, encrypted attachments, links, archive, trash, duplicate,
  export and FTS5 search with diacritic folding.
- **Spiritual:** five obligatory prayers with local Adhan calculations, statuses (on time, late,
  missed, excused, not applicable), Qada, Qasr/Jam', Jumu'ah, Sunnah, voluntary and special prayers,
  timetables, history, location profiles, calculation settings, travel prompt, ongoing countdown,
  alerts and quiet hours.
- **Tasks, habits, routines and goals:** inbox/today/upcoming/overdue/completed/cancelled views,
  subtasks, priorities, categories, tags, projects, reminders, recurrence, bulk actions, saved
  filters, shared calendar; measurable habits with backfill and versioned targets; persistent
  routine sessions; goals with milestones, lifecycle history and recurring measurable targets with
  streaks.
- **Progress:** heatmap with day sheet, streaks, 11 achievements, personal records, category
  statistics and written weekly/monthly/yearly reviews.
- **Security:** SQLCipher encrypted database, Argon2id passcode KDF with emulator fallback,
  Android Keystore envelopes, HKDF-SHA256 recovery-key envelopes, biometric unlock, optional App
  Lock (off by default in onboarding), lockout and lock triggers, screenshot protection (FLAG_SECURE),
  private-entry re-authentication.
- **Backup and data:** encrypted `.akos` backup with Argon2id and AES-256-GCM, verification,
  restore Replace or Merge with conflict review, safety copy, plaintext JSON/CSV/Markdown exports,
  Markdown/text and JSON import with preview, Trash retention, maintenance worker and data wipe.
- **Design System 2.0:** warm neutral light and deep neutral dark themes, brand orange `#F47A1F`,
  accessible palette across five accents, typography-led hierarchy, 20dp cards, 24dp feature
  surfaces, 12dp controls, no circular progress rings, segmented and linear progress, custom AK
  OS/Raad icon set (42 icons) and corrected Lucide utility vectors.
- **Branding:** Raad Horizon logo pack (launcher, adaptive icon, in-app mark, notification icon).
- **Fonts:** Geist, IBM Plex Mono, Noto Naskh Arabic, Noto Sans Arabic, and user-selectable OLSC
  Osma display font with live preview.
- **Languages:** English and Somali (Soomaali) onboarding and Settings language selection; offline
  dictionary with 1,751 exact entries, 242 templates, runtime value tokens and Somali dates.
- **System integration:** three widgets, Quick Settings Capture tile, launcher shortcuts, share
  intake, boot/time-zone re-arming, catch-up summary, notification actions.
- **Quality:** 49 JVM unit tests (core logic, contrast, goal recurring targets, prayer reference
  vectors, backup safety/fuzzing, localization integrity), 9 instrumentation tests (Compose UI and
  schema/migration), Android Lint clean, GitHub Actions CI workflow, SBOM generation.

### Fixed

- **Biometric unlock now works.** `MainActivity` extended `ComponentActivity`, so every `as? FragmentActivity` cast used by the biometric flow returned null and the system BiometricPrompt was never shown. `MainActivity` now extends `FragmentActivity`; the enable switch, lock-screen unlock and re-authentication dialogs receive the real activity. Enabling also recreates the authentication-bound Keystore key so a key invalidated by a fingerprint enrolment change (or left from a cancelled attempt) no longer blocks the prompt, and native BiometricPrompt strings are localized.

### Known limitations

- Somali dictionary follows a researched glossary but awaits native-speaker review for flagged
  terms; long-form content (Help, privacy policy, prompts, reflections, seeded templates) and
  OS-level notification/widget text remain English in 1.0.0.
- Architectural notes and trade-offs are documented in `docs/ARCHITECTURE.md`.

[Unreleased]: https://github.com/ShadowGodd1/raad/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/ShadowGodd1/raad/releases/tag/v1.0.0
