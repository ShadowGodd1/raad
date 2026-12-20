# Raad screen inventory (for design review)

This file is a complete map of every screen and surface in Raad 1.0.0. It exists so an independent designer can review each screen against
Design System 2.0 without reverse-engineering the code. Every route is defined in
`app/src/main/java/com/adnan/akos/ui/AppNav.kt`.

Companion material:

- Design tokens and rules: `docs/design/DESIGN_SYSTEM.md`
- Colour contrast matrix (all themes and accents): `docs/design/CONTRAST_MATRIX.md`
- Reference screenshots of the shipped build: `docs/design/screens/` (light and dark)
- Shared components: `app/src/main/java/com/adnan/akos/ui/Components.kt`, custom icons in `res/drawable/ak_ic_*.xml`
- Design tokens in code: `core/Palette.kt` (colours), `ui/Theme.kt` (typography, custom display font)

## Global shell

| Surface | What it contains | Design notes |
|---|---|---|
| Header (`AkTopBar`) | Back button, screen title (display type), optional subtitle, up to 4 icon actions | 56dp minimum height, 20dp side margins. No uppercase kickers. |
| Primary tabs (`BottomBar`) | Home, Journal, Cibaado (Spiritual), Tasks, Progress | Selected tab = orange icon, label and 2.5dp indicator bar. Safe-area padding applied before fixed 68dp content height. |
| Create action | `+` in the top bar of each primary tab (opens the quick-create sheet) | No floating action button, so content is never covered. |
| Quick-create sheet | Fragments, journal entry, task, habit, project, routine, goal | Modal bottom sheet, 24dp top corners. |
| Sheets and dialogs | `AkSheet`, `ConfirmDialog`, `ReauthDialog`, travel-zone prompt | 24dp corners for sheets; dialogs use 20dp corners, destructive action in error colour. |
| Snackbars and undo bars | Bottom-anchored transient feedback | 12dp corners, inverse colours, 5 second undo window where relevant. |
| Lock gate | Splash → Onboarding / Lock / Ready | FLAG_SECURE is on for every screen while screenshot protection is enabled. |

## Entry and security screens

| Route / trigger | Screen | Key components and states |
|---|---|---|
| `Stage.LOADING` | Splash | Brand mark on background; no spinner; short-lived while the encrypted database opens. |
| `Stage.ONBOARDING` step 1 | Language | Two selectable cards: English and Soomaali. Switching applies immediately to the rest of onboarding and to the lock screen. |
| step 2 | Welcome | Brand mark, headline, four module rows, offline/privacy note, "Built by Adnan Mohamud". |
| step 3 | Personalisation | Theme chips (System / Light / Dark), five accent swatches with live preview, note on contrast. |
| step 4 | Privacy | Plain-language explanation of local-only storage, private entries, exports. |
| step 5 | Modules | Overview of Journal, Cibaado, Tasks/Habits/Goals, Progress. |
| step 6 | Security (optional) | App Lock switch off by default. When on: 8-digit passcode keypad (set, confirm), recovery key display with save button, recovery quiz, back navigation between stages. |
| step 7 | Prayer setup | City search with offline list, manual coordinates/time zone, calculation method, high-latitude rule, preview. |
| step 8 | Notifications | Notification permission (Android 13+), precise alerts, journal reminder + time. |
| step 9 | Personal | Preferred name (40 chars), reminder summary. |
| step 10 | Backup | Automatic backup reminder interval choices. |
| `Stage.LOCKED` | Lock screen | Clock, date, 8-dot passcode indicator, numeric keypad, biometrics button, forgot passcode, "Built by Adnan Mohamud". |
| Lock → Forgot passcode | Recovery entry | Recovery key field, new passcode + confirm, error states, "Start fresh" destructive panel (type ERASE). |
| `ReauthDialog`, `PrivateGateHost` | Re-authentication dialog | Used before disabling App Lock, clearing Trash, wiping data and opening private entries. Passcode or biometrics. |
| App background / screen off | Lock triggers | Configurable away timeout and lock-on-screen-off (Settings → Security). |

## Primary tabs

### 1. Home (`home`)

| Section | Content | Design notes |
|---|---|---|
| Header | Wordmark + search, notification centre (badge), More, create | Brand mark 30dp. |
| Greeting | Date line, large greeting with preferred name, tagline | Display type, sentence case. |
| Reflection prompt | Dismissible soft-accent row with sparkle icon and reflection text | Hidden if motivation is disabled in settings. |
| Today at a glance | Prayer progress card: label, large numerical progress ("1 of 5"), five-segment horizontal bar, caption; divider; Habits (numeric + thin bar) and Journal (status + thin bar + chevron) side by side; overdue chip when needed; "View details" opens Progress | No circular progress rings or gauges. Segment colour = brand accent. |
| Next prayer | Feature card with warm gradient, sunrise/dune illustration, orange "Next prayer" pill, large prayer name + monospaced time, countdown with timer icon, current prayer window context, "View prayer times" pill | Most prominent functional card on the screen. Tapping opens Cibaado. Empty state explains how to configure location. |
| Prayer summary | Five rows: custom prayer icon, prayer name, time, status icon + label; footnote that unrecorded is not missed | Clean rows without decorative containers. "Open" action in the section header. |
| Priority tasks | Up to three pinned tasks with completion control and undo, or an empty state with "Open Tasks" | "All tasks" action in header. |
| Habits today | Completed / expected summary, up to four habits with check or +/- controls, or empty state with "New habit" | "Manage" action in header. |
| Journal | Today's entry preview (title, excerpt, word count, updated time) or writing prompt with "Write today's entry" | "Open Journal" action in header. |
| Current streaks | Three compact cards: Journal, Tasks, Habits with custom icons and large numbers | Cards are separate; streaks are never combined. |
| Recent activity | 10-week heatmap and qualifying action count, or empty state | Tap opens Progress. |
| Footer | "Raad · offline, local-only, yours" and "Built by Adnan Mohamud" | Centred metadata line. |
| Customise Home (sheet from More) | Reorder sections up/down, show/hide, save layout, restore default | No drag-and-drop; explicit move buttons for accessibility. |

### 2. Journal (`journal`)

| Surface | Content | States |
|---|---|---|
| Header actions | Search, manage labels and templates, select entries, more (archive, delete, export, share) | Selection mode swaps to bulk bar. |
| Search strip | Local FTS search input with clear button, result list with type labels | Empty query hides results; no matches state with guidance. |
| Tabs / chips | Timeline, Fragments, Collections, plus filters (type, collection, pinned, status) | Timeline groups by date; fragments show quick notes. |
| Timeline list | Entry cards: title, excerpt, metadata row (type, mood, collection, words, private lock), draft/archived badges | Empty state for new users; private entries show lock until re-authenticated. |
| Fragments tab | Fragment cards with convert-to-entry, pin, favourite, edit actions | Empty state with "New fragment". |
| Collections tab | Collection cards with counts, hidden collection toggle, unfiled group | "Create in Manage". |
| `journal/edit` | Editor: title, Markdown toolbar (bold, italic, underline, H1/H2, quote, lists, code, undo/redo, attach, text size), body, collection/type/mood/tags, save status (Saving…, Saved, Unable to save), drafts, versions link | Private toggle; autosave draft; back with unsaved changes prompts. |
| `journal/versions/{entryId}` | Version list with timestamps, word counts, preview sheet, restore confirmation | Empty state when no versions exist. |
| `journal/fragment` | Quick fragment editor: body, tags, favourite, pin, convert to entry | Convert keeps timestamp and history. |
| `journal/manage` | Tabs for Collections, Tags, Entry types, Moods, Templates, Prompts | Add/edit/delete rows and sheets; system items marked Built-in. |

### 3. Cibaado / Spiritual (`spiritual`)

| Surface | Content | States |
|---|---|---|
| Header | Title, actions: timetable, history, locations, settings, create | — |
| Next prayer / current prayer hero | Prayer name, time, countdown, current window, progress through window as a thin linear bar | Unavailable state when location is missing. |
| Travel notice | Banner when device time zone differs from the active profile, with update / keep actions | Dismissible per zone. |
| Today's prayers | Five prayer cards with status chips, custom icons, recorded time, Qada/Sunnah entries; tap opens prayer detail sheet | Unrecorded is shown as neutral, never "Missed". |
| Prayer detail sheet | Title, current status, status options (On time, Late, Missed, Excused, Not applicable, Unrecorded), optional note, action row (Save/Update record, Record as Qada, Remove) that wraps to multiple lines | Saving closes the sheet and refreshes widgets/reminders. |
| Sunnah and voluntary | Optional prayer types list with add/record actions | Empty state when none are configured. |
| `spiritual/timetable` | Monthly timetable with prayer times, current day highlight, calculation method summary | Offline calculation. |
| `spiritual/history` | 30-day history with per-prayer status icons, streak summary, monthly totals | Empty and error states. |
| `spiritual/locations` | Saved location profiles, add city or manual coordinates, activate, delete | Active badge. |
| `spiritual/settings` | Sections: location, calculation method, minute offsets, high-latitude rule, Isha rule, per-prayer notifications, Sunnah/voluntary types, quiet hours reference | Switches, steppers, dialogs. |

### 4. Tasks (`tasks`, `tasks/filters`)

| Surface | Content | States |
|---|---|---|
| Header actions | Search, select, saved filters/sort, modules (projects, habits, routines, goals, calendar), create | Filter icon tinted when a filter is active. |
| Saved filter chips | Pinned saved filters, quick filter bar (Today, Upcoming, Overdue, Inbox, etc.) | Filter sheet with sort, group, priority, category, project. |
| Task list | Grouped rows with custom checkbox, title, due date relative label, priority colour, project, category dots, subtasks count, pinned marker | Empty state per view; bulk selection bar with complete/cancel/delete/move. |
| `tasks/detail` | Task editor: title, notes (Markdown), project, category, priority, due date/time, pin, recurrence builder, reminders (up to 5), subtasks (indented rows, complete/cancel), linked records, delete | Completion of parent with open subtasks opens a choice sheet. |
| `tasks/projects` | Project list grouped by state (Active, Paused, Completed, Archived) with counts and create button | Empty state. |
| `tasks/project` | Project detail: title, description, due date, state, progress bar, tasks in project, milestones? (project links), completion history | — |
| `tasks/habits` | Active habits with today's state, streak, cadence summary; archived toggle | Empty state with "New habit". |
| `tasks/habit` | Habit editor/detail: name, type (build/limit), measurement (boolean/count/duration/quantity), target, unit, schedule (days of week or times per week), reminders, backfill window, recurrence card, history calendar, pause/retire/delete | Completion and increments are recorded per local day. |
| `tasks/routines` | Routine list with schedule summary and active state | Empty state. |
| `tasks/routine` | Routine editor/detail: name, steps (reorder, remove, add up to 50), schedule, reminders, estimated minutes, pause/retire | Step list ordered with move buttons. |
| `tasks/routine/run/{sessionId}` | Session runner: current step, check off/complete/skip, progress counter, finish summary, pause | Finish with pending steps allowed; exiting keeps session. |
| `tasks/goals` | Goals grouped by state (Draft, Active, Paused, Achieved, Abandoned) with progress, target, streak chip | Create draft goal. |
| `tasks/goal` | Goal detail: title, description, target type/number/unit, recurring period, start/target dates, progress input ("Save progress"), milestones (add/complete/remove), linked records, lifecycle history, streak card, pause/achieve/abandon/reopen/delete | Confirmation dialogs explain history retention. |
| `tasks/calendar` | Month grid with task dots and selected-day list, previous/next month, today button | Week start follows settings. |
| `tasks/categories` | Task categories with colour and icon, add/edit/delete | System and custom categories. |

### 5. Progress (`progress`)

| Section | Content | Design notes |
|---|---|---|
| Header | Title, write a review, create | — |
| Overview controls | Range chips (7 days, This month, This year, 30 days), heatmap view toggle | — |
| Stat row | Active days, Qualifying actions, Journal words | Three compact stat tiles. |
| Text summary | Period sentence with correct singular/plural phrasing | — |
| Activity heatmap | 26-week grid with legend and day selection sheet | Colour + pattern fallback in high contrast. |
| Streak cards | Journal and Tasks cards with custom icon well, current/longest/total counts, weekly rate; Goal streak cards when goals have recurring targets | No circular gauges or rings. |
| Achievements | Grid of achievement cards with custom medal/trophy icons, unlock state, progress count, description | Unlocks are historical facts. |
| Reviews | Weekly, monthly and yearly review cards with dates, plus "Write a review" | Empty state explains cadence. |
| `progress/review` | Review editor: period, ratings (1–5), reflection prompts, wins, challenges, next steps; save and export | — |

## More, search and settings

| Route / surface | Content |
|---|---|
| More sheet (Home) | Archive, Trash, Notification Centre, Settings, Help, About Raad, Customise Home |
| `more/archive` | Tabs: Archived records and On This Day; type filter; record rows with restore/unarchive actions |
| `more/trash` | Retention explanation, type filter, trash items with days remaining, restore and delete permanently (re-auth), Empty Trash |
| `more/notifications` | Unread/all filter, notification history rows (channel, title, body, time, privacy mode), mark read |
| `search` | Universal local search with query field, include archived/trash switches, recent searches, grouped results by record type, highlights |
| `more/settings` | Search field, list of 11 sections with icon, title, description; quick-state diagnostics line |
| `settings/appearance` | Language (English / Soomaali), Font (Geist / OLSC Osma) with live preview, Theme, Accent swatches, Default start tab, Density & text, journal text size, 24-hour time, week start, day rollover, reduce motion, high contrast |
| `settings/journal` | Default entry type and collection, private by default, re-auth window, version retention, trash retention, recent searches, journal reminder, writing prompts |
| `settings/tasks` | Default task sort, habit backfill window, pause streaks when away, weekly review day, actionable/ precise reminders |
| `settings/progress` | Heatmap view, pause streaks, achievement notifications, weekly/monthly review reminders |
| `settings/notifications` | Channel summary, quiet hours and start/end, prayer alerts in quiet hours, notification privacy, catch-up summary, backup reminder |
| `settings/security` | App Lock switch (optional, with re-auth), change passcode, biometric unlock, lock triggers (timeout chips, screen off), screenshot protection, integrity status, recovery key generate/save, security status, wipe all data |
| `security/passcode` | Change passcode: current, new, confirm keypad steps |
| `security/status` | Security inspection: bootstrap state, key level, envelopes present, integrity, diagnostics export |
| `settings/backup` | Encrypted backup (.akos) create/restore/merge with conflict resolution, plaintext exports (JSON, CSV, Journal ZIP), encrypted file import, storage usage, delete all data |
| `settings/integrations` | Widget privacy, Quick Settings tile instructions, launcher shortcuts |
| `settings/accessibility` | TalkBack notes, font-size guidance, reduce motion, high contrast, haptics |
| `more/help` | Offline guide articles by topic, troubleshooting, FAQ, copy "About Raad" version info |
| `more/about` | Version and package, tagline, "Built by Adnan Mohamud", privacy policy, licences and attributions, what's new, diagnostics, feedback composer |
| `intake` | Share-intake screen for text/files shared into Raad from other apps, destination choice (fragment/entry) or discard |

## Home-screen widgets and system surfaces

| Surface | Content |
|---|---|
| Overview widget | Today's prayer count, task count, journal status; privacy placeholder when widget privacy is "hide when locked" |
| Prayer widget | Next prayer name and time, current window; neutral placeholder when privacy requires |
| Quick capture widget | Two buttons: New fragment, Today's journal |
| Quick Settings tile | "Capture" tile: tap opens fragment capture through the lock gate; long press opens the app |

## Cross-screen states checklist

- Empty: `EmptyState` with a rounded icon well, title, supportive sentence and optional action.
- Loading: inline `"Saving…"`, `"Verifying…"`, `"Setting up…"`, `"Restoring access…"` labels; no blocking spinners.
- Saving: editor status line; save buttons disable while busy.
- Error: inline error text under inputs, supporting text in error colour, snackbar for action failures.
- Locked/private: private entries show a lock and reveal only after the re-auth gate.
- Destructive: confirmation dialogs (or typed confirmation for wiping data) with re-authentication.
- Reduced motion: animations become immediate `tween(0)`.
- High contrast: stronger dividers/text and patterned heatmap fallback.
- Font: Geist by default; OLSC Osma for display/label type when chosen in Appearance. Body copy remains Geist.
- Language: English and Somali; dates use Somali weekday and month names in Somali mode.


## Reference screenshots (final Raad build)

Captured from the debug build on the API 36 emulator (1080×2400) and stored in `docs/design/screens/`:

| File | Screen / state |
|---|---|
| `home_light_en.png`, `home_light_en_mid.png`, `home_light_en_low.png` | Home, English, light theme, Geist |
| `home_dark_en.png` | Home, English, dark theme |
| `home_light_so.png`, `home_light_so_mid.png` | Home, Soomaali, light theme |
| `journal_light_en.png` | Journal tab |
| `spiritual_light_en.png` | Cibaado / Spiritual tab |
| `tasks_light_en.png` | Tasks tab |
| `progress_light_en.png` | Progress tab |
| `settings_light_en.png` | Settings hub |
| `security_light_en.png` | Privacy & Security settings |
| `appearance_light_en.png` | Appearance (language, font, theme, accent, preview) |
| `appearance_osma_en.png` | Appearance with OLSC Osma selected |

Onboarding and lock screens are protected by FLAG_SECURE by default, so they are intentionally not captured; their layout is described in the tables above and in `docs/design/DESIGN_SYSTEM.md`.
