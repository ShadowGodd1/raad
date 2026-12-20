# Design System 2.0 in Raad

This document records how the Design System 2.0 direction is implemented in Raad.
The visual language, component standards and interaction quality follow the Design System 2.0 direction.

## 1. Philosophy

Less decoration, more intention. Every element has a job; typography and spacing establish hierarchy
before colour or decoration; progress is legible without gauges; orange is a signature, not a fill colour.

## 2. Colour tokens

Tokens live in `core/Palette.kt` and are verified by `ContrastTest` (WCAG 2.2 AA, 4.5:1 for text,
3:1 for graphics) across light, dark, high-contrast and all five accents.

| Token | Design target | Implemented (normal light) | Notes |
|---|---|---|---|
| Brand Orange | `#F47A1F` | `accent = #F47A1F`, pressed/graphic `#D96312` | `onAccent = #1B1408` keeps 6.6:1 text contrast on orange |
| Primary text | `#171717` | `#171717` | 17:1 on background |
| Secondary text | `#737373` | `#66615B` | darkened slightly so it passes 4.5:1 on `surface2` |
| Background | `#FAF9F6` | `#FAF9F6` | warm paper neutral |
| Surface | `#FFFFFF` | `#FFFFFF` | cards, sheets |
| Secondary surface | `#F3F1EC` | `#F3F1EC` | nested panels, chips, progress tracks |
| Divider | `#EAE7E0` | `#E6E2DA` | subtle 1dp borders |
| Success | `#16845B` | `#12704D` | darkened for AA on all surfaces |
| Warning | `#D99A32` | `#8A5710` | amber text tone that passes AA |
| Error | `#D94B45` | `#B23A30` | passes AA on all surfaces |
| Info | — | `#3A6585` | additional semantic role used in the app |

Dark mode uses independently chosen deep neutrals (`bg #121211`, `surface #1D1C1A`, `surface2 #282624`,
divider `#373430`) with lighter semantic tones and the orange accent (`#F58B45`) for emphasis. It is not
an inversion of light mode. High-contrast variants strengthen text and dividers further.

Accents: orange (default, `#F47A1F`), graphite, slate, olive and clay. Each accent has light/dark
fill, text and graphic values checked in `docs/design/CONTRAST_MATRIX.md`.

## 3. Typography

- Default family: **Geist** (headings, titles, body, labels) with **IBM Plex Mono** for times, counters
  and technical metadata.
- Optional user-selectable display family: **OLSC Osma** (Open Library of Somali Community, SIL OFL 1.1),
  bundled as `res/font/olsc_osma.ttf`. When selected in Settings → Appearance, it styles display,
  headline, title and label roles; paragraphs and journal text stay in Geist for reading comfort.
  A live preview appears in the setting.
- Hierarchy (see `akTypography()` in `ui/Theme.kt`): display 32–40sp semibold, screen headings 26–30sp,
  section headings 22sp, card titles 19sp, body 15sp/13sp, labels 11–14sp.
- Numerical data (prayer progress, counts, times) uses `fontFeatureSettings = "tnum"` or Plex Mono for
  tabular alignment, and large type for key numbers.
- No uppercase letter-spaced eyebrow/kicker copy.

## 4. Spacing and geometry

Shared spacing follows 4 / 8 / 12 / 16 / 24 / 32dp; screen margins are 20dp. Corner radii:

| Component | Radius |
|---|---|
| Chips, small controls | 10dp (chips), 8–10dp icon wells |
| Buttons, inputs | 12dp |
| Standard cards (`AkCard`) | 20dp |
| Feature surfaces (Next prayer) | 24dp |
| Sheets and modals | 24dp top corners |

Pills are reserved for status chips and small segmented tracks; not every surface is a pill.

## 5. Progress visualisation

Circular progress rings and donut gauges have been removed (`AkProgressRing` deleted). Shared replacements
in `ui/Components.kt`:

- `AkSegmentedProgress(segments, active, color)` – five-segment horizontal bar for prayer completion on
  Home. Active segments animate in brand orange; inactive segments are neutral.
- `AkLinearProgress(progress, color)` – thin continuous bar for habits, journal and cumulative progress.
- `AkNumericProgress(value, label, caption)` – large numerical progress with supporting copy.
- Status labels and small icons (on time, late, missed, excused, not applicable, unrecorded) instead of
  gauges; timelines (prayer timetable/history) for chronological data.

The Home "Today at a glance" card uses large numerical prayer progress ("1 of 5") with the segmented bar,
then a divided row for Habits (numeric + thin bar) and Journal (status + thin bar). No circular widgets.

## 6. Cards and surfaces

`AkCard` (20dp radius, 1dp divider border, white/neutral surface) is used selectively for grouped
information. The Next prayer card is the single feature card: 24dp radius, warm `accentSoft → surface2`
gradient, original sunrise/dune illustration (`res/drawable/ak_hero_sunrise.xml`), orange label pill,
large prayer name and time, countdown and a clear "View prayer times" action. It is the most prominent
functional element on Home. Nested cards are avoided; secondary metrics use dividers and typography.

## 7. Buttons and controls

- `AkButton`: primary (brand orange, dark accessible label), secondary (neutral surface with 1dp outline),
  destructive (error), tertiary (text). 12dp corners, minimum 48dp height (40dp compact), clear disabled
  and loading states.
- `AkIconButton`: 48dp touch target, optional badge, accessible content descriptions (localized).
- `AkTextField`: outlined input with label, placeholder, leading icon, supporting/error text, rounded
  12dp corners; keyboard type and password transformation per field.
- `AkSwitchRow`: title + explanatory sentence + switch.
- `AkChip`: 10dp corners, selected state uses accent-soft fill, accent border and accent text.
- Press feedback comes from Compose ripples and state layers; reduced-motion preference is respected.

## 8. Iconography

`ui/Components.kt` maps icon names to an original Raad icon set (`res/drawable/ak_ic_*.xml`, 42 icons)
for product-specific and high-visibility concepts: Home, Journal, Cibaado, Tasks, Progress, Today at a
glance, Next prayer / five prayers, goals, habits, projects, routines, streaks, dashboard, archive,
trash, calendar, settings, notifications, security, lock, key, fingerprint, journaling nib, sparkles,
achievements, activity, ideas, palette, history, info and help. They share a 24dp grid, 1.9px round
stroke and the brand's four-point spark, horizon and arch motifs. Standard utility glyphs (chevrons,
plus, close, arrows, search, copy and similar) remain Lucide under ISC licence. All icons are tinted
from theme colour tokens so they work in light, dark and high contrast.

## 9. Motion

- Segmented and linear progress animate with 420–600ms tweens; values snap instantly when reduced motion
  is enabled.
- Home content fades in on first composition (320ms, disabled under reduced motion).
- Sheets and dialogs use Material 3 motion; no bouncing or delayed essential actions.
- Completion feedback: undo bars for task/habit/routine completion, snackbars for saved/exported/errors.

## 10. Home hierarchy (implemented)

1. Brand header with search, notifications, More and create.
2. Contextual date and greeting.
3. Personal reminder prompt (dismissible).
4. Today at a glance (prayer progress + habits/journal).
5. Next prayer feature card.
6. Prayer summary rows.
7. Priority tasks, Habits today, Journal, Current streaks, Recent activity.
8. Footer with "Built by Adnan Mohamud".
9. Persistent bottom navigation.

## 11. Navigation

Five destinations with custom icons, labels, selected indicator and gesture-inset-safe spacing. The
floating action button was removed; creation lives in the top bar of every primary tab. The bottom bar
never overlaps content because screens end above it and use their own scroll padding (32dp).

## 12. Product-specific treatment

- Prayer: clarity first; status labels, timeline rows, segmented completion, detail sheet with wrapping
  action row; Qada and Sunnah handled explicitly.
- Journal: writing comfort; Geist body sizes, Markdown toolbar, calm surfaces.
- Cibaado: reflective, warm accents with restrained decoration.
- Habits and goals: numerical progress, linear bars, streak cards without gauges.
- Reminders and settings: switches, chips, steppers and explanatory notes in the same component language.

## 13. Accessibility

- WCAG 2.2 AA colour contrast enforced by unit tests for every palette.
- Touch targets 48dp for icon buttons; 40–48dp for compact buttons.
- TalkBack: headings marked with `semantics { heading() }`, icon buttons and controls carry localized
  content descriptions, state descriptions for switches and selection.
- Text follows Android font scale; layouts scroll rather than clip.
- Reduced motion and high contrast settings.
- System back closes sheets; lock gate protects private content.

## 14. Localization

English and Somali are selectable in onboarding and Settings → Appearance. All interface copy is looked
up in a reviewed offline dictionary (`core/SomaliDictionary.kt`) with template matching for sentences
containing runtime values and Somali date names. See `docs/LOCALIZATION.md` and `docs/SOMALI_GLOSSARY.md`.
