# Notices

Raad is developed by Adnan Ahmed Mohamud.

## Project license

The source code and documentation in this repository are released under the MIT License
(see `LICENSE`).

## Brand assets

The Raad name, the Raad Horizon logo artwork under `brand/raad_horizon/`, and the launcher,
notification and in-app mark files derived from it (`app/src/main/res/drawable/raad_mark.png`,
`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_stat_akos.xml`) are brand assets
of Adnan Ahmed Mohamud and are not covered by the MIT license for the purpose of creating a confusing or
competing product identity. You may fork and modify the app code; if you publish a modified
version, replace the brand name and logo with your own.

The custom interface icons (`app/src/main/res/drawable/ak_ic_*.xml`) were drawn
for this project and are covered by the project MIT License.

## Third-party software and assets

| Component | Use | License | Distribution |
|---|---|---|---|
| Kotlin, Jetpack Compose, Material 3, AndroidX (Activity, Lifecycle, Navigation, Biometric, SQLite, WorkManager, DataStore) | App framework and UI | Apache License 2.0 | Maven dependencies |
| Geist | Interface and reading typeface | SIL Open Font License 1.1 | `res/font/geist_*.ttf`, `assets/licenses/geist_OFL.txt` |
| IBM Plex Mono | Monospace typeface for times and numbers | SIL Open Font License 1.1 | `res/font/plex_mono_*.ttf`, `assets/licenses/plex_mono_OFL.txt` |
| Noto Naskh Arabic, Noto Sans Arabic | Arabic script coverage | SIL Open Font License 1.1 | `res/font/noto_*.ttf`, `assets/licenses/naskh_OFL.txt`, `sansarabic_OFL.txt` |
| OLSC Osma | Optional Somali display typeface by Open Library of Somali Community | SIL Open Font License 1.1 | `res/font/olsc_osma.ttf`, `assets/licenses/olsc_osma_OFL.txt` |
| Lucide (lucide-static v1.94.0) | Remaining utility icons, regenerated from official SVGs | ISC License | `res/drawable/ic_lucide_*.xml`, `assets/licenses/lucide_ISC.txt` |
| Adhan 1.2.1 (batoulapps) | Local prayer-time calculations | MIT | Maven dependency |
| SQLCipher for Android (Zetetic) | Encrypted SQLite database | BSD-3-Clause | Maven dependency |
| BouncyCastle | Argon2id, HKDF and cryptographic primitives | MIT-style Bouncy Castle License | Maven dependency |
| GeoNames | Attribution for the curated offline city list | Creative Commons Attribution 4.0 | Curated subset in `core/Content.kt` |
| Android Open Source Project | Platform APIs | Apache License 2.0 | Platform |

A CycloneDX software bill of materials for the release runtime classpath is generated for each
release (`dist/raad-1.0.0-sbom.cdx.json` in the published release assets). It lists all resolved
Maven components and their declared licenses.

## Content

The 60 writing prompts, 8 built-in templates, 120 daily reflections, 11 achievements, Help
articles and in-app copy were written for this project. The Somali interface dictionary was
prepared with reference to the public sources listed in `docs/SOMALI_GLOSSARY.md`.

## No warranty

Raad is a general personal productivity and journaling tool. It is not a religious authority,
clinical or therapeutic product, or an emergency service. Prayer-time calculations follow the
selected method and stored location, but users should confirm times with their local mosque or
trusted authority.
