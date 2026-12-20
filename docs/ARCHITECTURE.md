# Raad architecture

Raad is a native Android app written in Kotlin with Jetpack Compose. It is a single `:app` module
that keeps everything on the device: encrypted SQLite storage, local notifications and widgets, and
no network code or `INTERNET` permission.

## Modules and packages

```
app/src/main/java/com/adnan/akos/
  MainActivity.kt        single Activity (FragmentActivity) hosting all Compose content
  AKOSApp.kt             Application class: notification channels, WorkManager configuration
  core/
    Models.kt            settings, tasks, habits, routines, goals, journal models, date helpers
    Content.kt           offline content: cities, prompts, templates, reflections, achievements, Help, policy
    Db.kt                SQLCipher database helper, schema, migrations
    Security.kt          Android Keystore envelopes, Argon2id/PBKDF2/HKDF, biometrics, recovery keys
    PrayerEngine.kt      Adhan 1.2.1 wrapper: prayer times, windows, high-latitude rules, methods
    Repository.kt        journal, settings, dashboard, notifications, diagnostics queries
    JournalRepo.kt       entries, fragments, collections, tags, moods, templates, prompts, versions
    TasksRepo.kt         tasks, subtasks, projects, categories, filters, calendar
    HabitsRepo.kt        habits, schedules, occurrences, increments, backfills, routine sessions
    GoalRecurring.kt     recurring goal targets, period keys, goal streaks
    ProgressRepo.kt      activity events, heatmap counts, streaks, achievements, reviews
    SpiritualRepo.kt     prayer records, location profiles, prayer config, Sunnah/voluntary types
    FtsSearch.kt         FTS5 indexing and search with LIKE fallback
    Notifications.kt     channels, AlarmManager scheduling, boot/time-zone re-arming, catch-up summary
    Backup.kt            encrypted .akos container, exports, import, merge/replace, safety copies
    BackupLimits.kt      pure container/zip/size validation helpers
    AppPrefs.kt          DataStore preferences for theme, accent, language before the database opens
    Localization.kt      language state, exact/template lookup, value tokens, Somali dates
    SomaliDictionary.kt  generated English→Somali dictionary data
    AppViewModel.kt      manual dependency container, lifecycle, lock state, settings, navigation events
    MaintenanceWorker.kt daily WorkManager job for device-protected reminder caches
  ui/
    Theme.kt             palettes, typography (Geist, Plex Mono, Noto, OLSC Osma), AkTheme
    Components.kt        shared controls, cards, sheets, dialogs, progress, markdown, custom icon map
    AkText.kt            Text wrapper that localizes UI copy at render time
    Lucide.kt            utility icon name → drawable mapping
    AppNav.kt            root shell, bottom navigation, string-route NavHost, quick-create sheet
    HomeScreen.kt, JournalScreens.kt, SpiritualScreens.kt, TasksScreens.kt,
    ProductivityScreens.kt, ProgressScreens.kt, MoreScreens.kt, SettingsScreens.kt,
    OnboardingLock.kt, PrivateGate.kt
  widgets/Widgets.kt     widget updater/providers, Quick Settings Capture tile
```

## Architectural choices

- **Single module, manual dependency container.** `AppViewModel` owns the repositories, security
  manager, scheduler and app state. There is no dependency-injection framework; this keeps the
  object graph explicit and easy to audit for a small team.
- **Direct SQLCipher repositories.** Each repository wraps the encrypted `SQLiteDatabase` with
  parameterized SQL. There is no ORM. Schema changes are versioned in `Db.kt` and covered by
  `SchemaMigrationTest`.
- **String routes.** `AppNav.kt` declares every screen as a route string with arguments. Notifications,
  widgets, shortcuts, share intents and the lock screen all funnel through `PendingNav`, so every
  entry point passes the same lock gate.
- **RemoteViews widgets.** The three home-screen widgets render static layouts updated from
  `WidgetUpdater` whenever data changes, on prayer boundaries, at midnight and on boot.
- **Compose UI with an app-specific design system.** Colours come from `core/Palette.kt` tokens
  (verified by `ContrastTest`), typography from `ui/Theme.kt`, and shared controls from
  `ui/Components.kt`. UI copy is localized at render time rather than through Android resource
  qualifiers, which lets runtime values participate in sentence templates.
- **State.** `AppViewModel` exposes `StateFlow` state (`stage`, `settings`, `lock`, `version`,
  `toast`, etc.). Screens collect state and trigger repository operations.

## Local storage and data model

The database is opened with SQLCipher using a random 32-byte key. Tables include:

- `app_settings` (one JSON settings row), `journal_entries`, `journal_fragments`,
  `journal_entry_versions`, `drafts`, `collections`, `tags`, `entry_types`, `moods`, `templates`,
  `writing_prompts`, `attachments`, `record_links`, `activity_events`;
- `tasks`, `task_subtasks`, `projects`, `task_categories`, `task_category_links`, `saved_filters`,
  `task_recurrence_exceptions`;
- `habits`, `habit_versions`, `habit_occurrences`, `habit_increments`, `routines`, `routine_steps`,
  `routine_sessions`, `routine_session_steps`, `routine_completions`;
- `goals`, `goal_milestones`, `goal_progress_log`, `goal_links`, `goal_state_history`;
- `prayer_records`, `prayer_record_history`, `prayer_config`, `location_profiles`,
  `prayer_notification_config`, `prayer_time_cache`, `voluntary_prayer_types`,
  `voluntary_prayer_records`;
- `reviews`, `achievements`, `notifications`, `diagnostics`.

`search_fts` is an FTS5 virtual table kept in sync by repository writes; search falls back to LIKE
when FTS is unavailable. Deleted records use Trash with retention, tombstones and re-authentication
for permanent deletion. Seeded prompts, templates, reflections, achievements, cities, Help articles
and the privacy policy are bundled in `Content.kt` and the app seed step.

## Security model

- **Device-bound bootstrap file.** A small file in app-private storage stores wrapped key envelopes
  and lockout state. It holds no plaintext database key.
- **Passcode envelope (P).** The database key is wrapped with an Argon2id-derived key (128 MiB,
  3 iterations, parallelism 1 by default with a benchmarked lower-memory fallback for constrained
  devices) and encrypted with AES-256-GCM inside an Android Keystore-protected layer. Legacy PBKDF2
  envelopes still unlock and are upgraded on successful unlock.
- **Device envelope (D).** Used when App Lock is off: the database key is encrypted directly with a
  non-exportable Android Keystore AES key bound to the device.
- **Recovery envelope (R).** Optional; the key is wrapped with a key derived via HKDF-SHA256 from a
  one-time 256-bit recovery code shown once (13 Crockford Base32 groups plus a checksum group).
- **Biometric envelope (B).** Optional; an authentication-bound Keystore key with
  `BIOMETRIC_STRONG`, invalidated by biometric enrolment changes. Enabling always creates a fresh
  key so a stale or invalidated key cannot block the prompt.
- **Lockout.** Failed passcode attempts increase delays through a monotonic-clock lockout. Recovery
  with the recovery key or an encrypted backup resets access without revealing the old passcode.
- **App Lock is optional** and off by default in onboarding. Encryption at rest is always on. The
  UI explains that the passcode and optional biometrics gate access to the app; private entries are
  re-authentication-gated within the same encrypted database rather than a separate vault.
- **Screenshot protection.** `FLAG_SECURE` is applied to every screen by default and can be turned
  off in Settings with explicit copy; recent-apps previews stay neutral while protected.
- **Backups.** `.akos` files are AES-256-GCM encrypted with an Argon2id-derived key and bounded
  headers (KDF memory/iterations, salt length, version and magic checks, zip and size limits).
  The app re-reads and verifies each backup after writing. Restore offers Replace (after an
  encrypted safety copy is written and verified) or Merge with a conflict review. Exports to JSON,
  CSV, Markdown and ZIP are plaintext and labelled as such. Import paths validate magic bytes,
  limits and types before creating anything.
- **No network.** The manifest does not request `INTERNET`; no networking libraries are bundled.
  Diagnostic logs are local, bounded and redacted; they leave the device only when the user exports
  them.

## Prayer calculations

`PrayerEngine.kt` wraps Adhan 1.2.1. It stores the active location profile (city or manual
coordinates, time zone, elevation), calculation method, high-latitude rule, Isha rule and per-prayer
minute offsets. Times are computed locally for the stored date and zone and cached. The app stores
windows and user decisions separately: recording a prayer is always an explicit user action, an
unrecorded prayer is never shown as missed, and Qada never retroactively completes a day.
Reference comparisons live in `docs/PRAYER_REFERENCE_VECTORS.md` and `PrayerReferenceTest`.

## Search

`FtsSearch.kt` maintains an FTS5 table (`unicode61 remove_diacritics 2`) for journal entries,
fragments, tasks, projects, habits, routines, goals, prayer notes and reviews. Queries use prefix
matching and respect archived/trash/private flags. If FTS is unavailable the repository falls back
to escaped LIKE queries.

## Notifications, reminders and widgets

- Channels are created at startup; notification privacy can replace content with generic text.
- Alarms are scheduled through `AlarmManager` with exact/inexact fallback, rebuilt into a
  device-protected cache, and re-armed on boot and time-zone changes.
- A catch-up summary is posted after the device was off when multiple reminders expired.
- A WorkManager job runs daily to keep device-protected reminder caches current without opening
  the encrypted database.
- Task notifications can offer Snooze and Mark complete; completion actions are processed when
  the app next opens.
- The Daily Overview, Prayer and Quick Capture widgets read only the minimum needed data; widget
  privacy can hide details behind a neutral placeholder. All widget taps open the app through the
  lock gate.

## Testing and quality

- `app/src/test/` — JVM unit tests: core logic, contrast matrix for all theme/accent palettes, goal
  recurring targets and streaks, prayer reference vectors, backup container safety/fuzz tests and
  localization dictionary integrity.
- `app/src/androidTest/` — instrumentation tests: shared Compose component behavior and
  encrypted-database schema/migration tests.
- Android Lint runs in CI with zero errors; the GitHub Actions workflow also builds debug and
  (when signing secrets exist) signed release artifacts and runs the instrumentation suite on an
  API 36 emulator.
- Release artifacts are minified with R8 and resource shrinking, with keep rules for WorkManager's
  generated Room database and reflective worker constructors. A CycloneDX SBOM is generated from
  the release runtime classpath by `scripts/gen_sbom.py`.

## Known limitations

- Long-form content (Help articles, privacy policy, writing prompts, reflections, seeded templates)
  and OS-level notification/widget text remain in English in 1.0.0; the interface itself is fully
  available in English and Somali.
- The Somali dictionary follows the researched glossary in `docs/SOMALI_GLOSSARY.md`; terms flagged
  there still need native-speaker review.
- Architecture choices favour a small auditable codebase over framework abstraction: one module,
  manual DI, direct SQL, RemoteViews widgets and string routes.
- The offline city list is a curated subset; any location can be added with manual coordinates and
  an IANA time zone.
- Prayer times follow the selected method and settings; users should confirm with their local
  mosque or trusted authority.
