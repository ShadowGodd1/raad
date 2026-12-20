# Localization (English and Somali)

Raad ships with two interface languages: **English** (source language) and **Soomaali** (Somali). The
language can be chosen on the first onboarding step and changed at any time in **Settings → Appearance**.
The choice is stored in the encrypted settings and in device-local DataStore preferences so the onboarding,
lock screen and all screens use it before and after unlocking.

## What is localized

- Every screen, sheet, dialog, chip, button, placeholder, empty state, snackbar and content description
  that is rendered by the Compose UI.
- Onboarding, lock screen, recovery flow and security explanations.
- Home, Journal, Cibaado (prayer tracking), Tasks/Habits/Routines/Goals, Progress, Settings, Archive,
  Trash, Notification Centre, Help and About screens.
- Greetings, relative days, time-ago labels, prayer names and statuses, and formatted dates (Somali
  weekday and month names).
- Runtime values captured inside templates (for example `today`, `days`, `week`, status labels) through
  a reviewed value-token table.

## What stays as entered

- Anything the user writes: journal entries, fragments, task, project, habit, routine and goal titles,
  notes, tags, collection names, preferred name and backups.
- Technical identifiers and product names: Raad (package and data identifiers keep the legacy `akos` prefix), Adnan Ahmed Mohamud, OLSC Osma, Geist, Android, JSON, CSV,
  Markdown, PDF, SQLCipher, Argon2id, HKDF-SHA256, FLAG_SECURE, POST_NOTIFICATIONS, UUID, etc.
- Long-form offline documents bundled as data: Help articles, the privacy policy, writing prompts,
  reflection messages and seeded template bodies remain in English in 1.0.0. These are content, not
  interface chrome, and are listed as a known limitation below.

## Architecture

- `core/Localization.kt`: `AppLanguage`, `L10n` (exact lookup, template rules, placeholder-value
  localization, date localization, LRU-style cache) and `SomaliRule`.
- `core/SomaliDictionary.kt`: generated Kotlin maps split into three parts:
  - `exact`: static UI strings (English → Somali).
  - `templates`: sentences with `{0}`, `{1}` placeholders. Rules are compiled once and sorted by
    specificity; very short anchors (for example `{0}k`) are never compiled as rules.
  - `valueTokens`, `months`, `weekdays`: runtime tokens and Somali date names.
- `ui/AkText.kt`: the app's `Text` composable (drop-in replacement for Material 3 `Text`) localizes copy
  at render time using `LocalAppLanguage`, provided by `AKOSRoot`.
- Components localize accessibility labels (`AkIconButton`), snackbars (`AKOSRoot` and `LocalSnack`) and
  button state descriptions.
- `AppViewModel.chooseLanguage` applies onboarding choices immediately; `setLanguage` persists changes
  from Settings (`Settings.appLanguage` + `AppPrefs`).

Example:

```kotlin
// Static string
Text("Settings")                     // English: "Settings"  Somali: "Dejinta"

// Template with runtime values
Text("${done} of ${total}")          // matched by template "{0} of {1}"

// Explicit formatting helper
L10n.format("{0} of {1}", 2, 5)
```

## Translation process and review

1. A researched glossary (`docs/SOMALI_GLOSSARY.md`) was built first from 15 primary sources: Microsoft's
   Somali localization style guide, Somali–English dictionaries (Zorc, Qaamuus Dugsiyeedka), the
   University of Kansas dictionary, the NCA/AGA cybersecurity terminology book, Jaantus digital-rights
   lexicon, Qaamuus.net technology dictionary, real Somali app/help pages, and Somali prayer-time and
   fiqh references.
2. English UI strings were extracted from the Compose source into a manifest (1,792 strings, including
   229 sentences with runtime placeholders). Each string was translated with its source context
   (`File.kt:line`) available, in 12 batches, against the working glossary.
3. Each batch was checked mechanically: all ids present, every `{n}` placeholder appears exactly once,
   no empty strings, and English only retained for proper names and technical identifiers.
4. A thirteenth batch covered strings that the component-level extractor missed (keys containing `&`,
   standalone runtime tokens such as `day`, `days`, `week`, `month`, and new Design System 2.0 copy).
5. Outputs were normalized to one spelling for high-visibility terms (for example `Qada`, status labels),
   and runtime values/date names were added.
6. `LocalizationTest` enforces dictionary integrity (no blank entries, placeholder parity, template
   matching, format helper, date and value-token localization, English fall-through) on every build.

## Honest status and known limitations

The glossary marks terms that lack an authoritative app-context attestation as **needs review** (see
section 6 of `docs/SOMALI_GLOSSARY.md`). The app uses the recommended forms consistently, but a native
Somali speaker (and, for fiqh terms, a knowledgeable reviewer) should review the dictionary before a
public release. In particular:

- `Joogte` (streak) was recommended in the glossary; the shipped dictionary uses the descriptive
  `silsilad` (chain/series) and `silsilado` consistently for user comprehension. Both are candidates
  for reviewer preference.
- Prayer names follow common Somali usage `Fajr, Duhur, Casr, Maqrib, Cisho` (the glossary also lists
  `Subax, Duhur, Casar, Maqrib, Cisha`).
- `Jajab` is used for a quick note ("fragment") as a short label; the glossary suggests the longer
  `Qoraal gaaban`.
- Long-form content (Help, privacy policy, writing prompts, motivational reflections, seeded templates)
  is not translated in 1.0.0 and displays in English.
- System-generated OS notifications and widgets use English in 1.0.0; in-app notification history rows
  display the stored notification text as generated.

These limitations are documented rather than hidden; the dictionary can be corrected without touching
screen code because all lookups go through one file.
