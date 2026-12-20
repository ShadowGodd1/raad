# Raad colour contrast matrix

This document enumerates the colour-token pairs used by the interface and records their WCAG 2.2 contrast ratios. The same pairs are verified automatically by `ContrastTest` in `app/src/test/java/com/adnan/akos/core/ContrastTest.kt`, which runs as part of `testDebugUnitTest` and fails the build if any pair drops below its required ratio. The palette values themselves live in `app/src/main/java/com/adnan/akos/core/Palette.kt` and are mapped to Compose `Color`s in `ui/Theme.kt`.

Thresholds: **4.5:1** for normal text, labels and status text; **3:1** for non-text graphics and indicators (progress bars, accent icons, selection marks). Disabled controls, decorative dividers and translucent overlays are excluded. High-contrast mode strengthens text, surfaces and boundaries while keeping the same accent hues.

## Palette tokens

| Token | Light | Light HC | Dark | Dark HC |
|---|---|---|---|---|
| `bg` | `#FAF9F6` | `#FCFAF6` | `#121211` | `#000000` |
| `surface` | `#FFFFFF` | `#FFFFFF` | `#1D1C1A` | `#111111` |
| `surface2` | `#F3F1EC` | `#EDE7DC` | `#282624` | `#1E1E1C` |
| `text` | `#171717` | `#000000` | `#F5F2EC` | `#FFFFFF` |
| `text2` | `#66615B` | `#2E2B27` | `#B8B2A8` | `#DAD5CC` |
| `muted` | `#66615B` | `#4A4640` | `#A39C91` | `#A8A299` |
| `divider` | `#E6E2DA` | `#6B655D` | `#373430` | `#77716A` |
| `success` | `#12704D` | `#12704D` | `#65B78B` | `#65B78B` |
| `warning` | `#8A5710` | `#8A5710` | `#E1AA56` | `#E1AA56` |
| `error` | `#B23A30` | `#B23A30` | `#E17A70` | `#E17A70` |
| `info` | `#3A6585` | `#3A6585` | `#83AFCB` | `#83AFCB` |

The four light accents share the light surfaces and the dark accents share the dark surfaces; accents only change the accent tokens.

## Accent tokens

| Accent | Light fill (`accent`) | Dark fill (`accent`) | Light text/graphic | `onAccent` (light / dark) | `accentSoft` (light / dark) | `accentOnInverse` light / light HC / dark / dark HC |
|---|---|---|---|---|---|---|
| Brand Orange | `#F47A1F` | `#F58B45` | `#A8490F` / `#D25C10` | `#1B1408` / `#17120C` | `#FDEFE6` / `#402E21` | `#F47A1F` / `#F47A1F` / `#9D592C` / `#AC6130` |
| Graphite | `#4A4742` | `#D8D2C7` | `#4A4742` / `#4A4742` | `#FAF7F1` / `#17120C` | `#FDEFE6` / `#3B3936` | `#84827E` / `#797773` / `#706D67` / `#75716B` |
| Slate | `#3F5A6E` | `#8FB0C8` | `#2F4859` / `#3F5A6E` | `#FAF7F1` / `#17120C` | `#FDEFE6` / `#2F3436` | `#718594` / `#657B8B` / `#596D7C` / `#617888` |
| Olive | `#55663B` | `#A9BC86` | `#44532E` / `#55663B` | `#FAF7F1` / `#17120C` | `#FDEFE6` / `#33362B` | `#7A8866` / `#6D7B56` / `#657150` / `#6C7856` |
| Clay | `#9C4A2C` | `#D99A7F` | `#843A1F` / `#9C4A2C` | `#FAF7F1` / `#17120C` | `#FDEFE6` / `#3B302A` | `#B2725A` / `#AC674E` / `#8B6351` / `#946956` |

`accentOnInverse` is derived at palette build time by moving the accent fill toward white (light themes) or black (dark themes) until it reaches 4.5:1 or better on the inverse (text-coloured) card or Undo bar. It is used for the "Current period" and "Next prayer" labels on the Spiritual hero card, the routine session state label and the Undo action.

## Pair matrix

Each cell is the **lowest ratio across the five accents** for that theme mode. All cells meet the listed requirement.

| Pair | Required | Light | Light HC | Dark | Dark HC |
|---|---:|---:|---:|---:|---:|
| text on bg | 4.5:1 | 17.03 | 20.14 | 16.78 | 21.00 |
| text on surface | 4.5:1 | 17.93 | 21.00 | 15.24 | 18.88 |
| text on surface2 | 4.5:1 | 15.88 | 17.06 | 13.49 | 16.70 |
| text2 on bg | 4.5:1 | 5.82 | 13.51 | 8.90 | 14.37 |
| text2 on surface | 4.5:1 | 6.13 | 14.08 | 8.09 | 12.92 |
| text2 on surface2 | 4.5:1 | 5.43 | 11.45 | 7.16 | 11.43 |
| muted on bg | 4.5:1 | 5.82 | 8.99 | 6.89 | 8.29 |
| muted on surface | 4.5:1 | 6.13 | 9.37 | 6.26 | 7.46 |
| muted on surface2 | 4.5:1 | 5.43 | 7.61 | 5.54 | 6.59 |
| success on bg | 4.5:1 | 5.78 | 5.84 | 7.77 | 8.70 |
| success on surface | 4.5:1 | 6.09 | 6.09 | 7.05 | 7.82 |
| success on surface2 | 4.5:1 | 5.39 | 4.95 | 6.25 | 6.92 |
| warning on bg | 4.5:1 | 5.78 | 5.84 | 9.00 | 10.09 |
| warning on surface | 4.5:1 | 6.08 | 6.08 | 8.18 | 9.07 |
| warning on surface2 | 4.5:1 | 5.39 | 4.94 | 7.24 | 8.02 |
| error on bg | 4.5:1 | 5.63 | 5.69 | 6.44 | 7.22 |
| error on surface | 4.5:1 | 5.93 | 5.93 | 5.85 | 6.49 |
| error on surface2 | 4.5:1 | 5.25 | 4.82 | 5.18 | 5.74 |
| info on bg | 4.5:1 | 5.90 | 5.96 | 8.00 | 8.96 |
| info on surface | 4.5:1 | 6.21 | 6.21 | 7.26 | 8.06 |
| info on surface2 | 4.5:1 | 5.50 | 5.05 | 6.43 | 7.12 |
| text on accentSoft | 4.5:1 | 15.94 | 18.67 | 10.30 | 11.51 |
| accentText on bg | 4.5:1 | 5.50 | 5.56 | 7.73 | 8.66 |
| accentText on surface | 4.5:1 | 5.79 | 5.79 | 7.02 | 7.79 |
| accentText on surface2 | 4.5:1 | 5.13 | 4.71 | 6.22 | 6.89 |
| accentText on accentSoft | 4.5:1 | 5.15 | 5.15 | 5.31 | 5.31 |
| onAccent on accent | 4.5:1 | 5.73 | 5.73 | 7.68 | 7.68 |
| destructive label | 4.5:1 | 5.93 | 5.93 | 6.62 | 6.62 |
| bg on text (inverse text) | 4.5:1 | 17.03 | 20.14 | 16.78 | 21.00 |
| accentOnInverse on text | 4.5:1 | 4.65 | 4.62 | 4.62 | 4.61 |
| accentGraphic on bg | 3.0:1 | 3.78 | 3.82 | 7.73 | 8.66 |
| accentGraphic on surface | 3.0:1 | 3.98 | 3.98 | 7.02 | 7.79 |
| accentGraphic on surface2 | 3.0:1 | 3.52 | 3.23 | 6.22 | 6.89 |
| error graphic on bg | 3.0:1 | 5.63 | 5.69 | 6.44 | 7.22 |
| success graphic on bg | 3.0:1 | 5.78 | 5.84 | 7.77 | 8.70 |

## Accent-dependent pairs for every accent

### Light theme (normal contrast)

| Accent | accentText / bg | accentText / surface2 | accentText / accentSoft | onAccent / accent | accentOnInverse / text | accentGraphic / bg |
|---|---:|---:|---:|---:|---:|---:|
| Brand Orange | 5.50 | 5.13 | 5.15 | 6.65 | 6.53 | 3.78 |
| Graphite | 8.78 | 8.19 | 8.22 | 8.65 | 4.67 | 8.78 |
| Slate | 9.10 | 8.49 | 8.52 | 6.77 | 4.68 | 6.88 |
| Olive | 7.91 | 7.38 | 7.40 | 5.86 | 4.73 | 5.95 |
| Clay | 7.65 | 7.14 | 7.16 | 5.73 | 4.65 | 5.82 |

### Dark theme (normal contrast)

| Accent | accentText / bg | accentText / surface2 | accentText / accentSoft | onAccent / accent | accentOnInverse / text | accentGraphic / bg |
|---|---:|---:|---:|---:|---:|---:|
| Brand Orange | 7.73 | 6.22 | 5.31 | 7.68 | 4.82 | 7.73 |
| Graphite | 12.46 | 10.02 | 7.65 | 12.38 | 4.62 | 12.46 |
| Slate | 8.22 | 6.61 | 5.53 | 8.16 | 4.82 | 8.22 |
| Olive | 9.13 | 7.34 | 6.00 | 9.06 | 4.66 | 9.13 |
| Clay | 7.93 | 6.37 | 5.41 | 7.87 | 4.70 | 7.93 |

High-contrast mode uses the same accent fills and pairs them with the stronger high-contrast surfaces and text tokens; its worst cases are included in the pair matrix above and in `ContrastTest`.

## Notes on tokens changed for this matrix

- Light `muted` was darkened from `#8D857A` to `#6B655D` so placeholder and hint text reaches 4.5:1 on `surface2` as well as on `bg` and `surface`.
- Dark `muted` was lightened from `#8A847A` to `#9C958A` for the same reason.
- Light `warning` was darkened from `#9A6216` to `#8A5710` so warning text passes on every light surface.
- Inverse accent labels no longer reuse the fill token; the derived `accentOnInverse` token replaces it in the Spiritual hero card, routine runner header and Undo bar.
