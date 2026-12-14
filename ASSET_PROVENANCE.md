# Application asset provenance

This page records the 22 October 2026 artwork and asset audit. The [Android 17 architecture](conductor/architecture-android17.md) defines current platform support.

| Material | Origin and reuse basis | Current disposition |
|---|---|---|
| Launcher foreground/background | Original geometric calendar/list vector and solid colour, authored in this project on2026-10-22; GPLv3 | Preferred editable XML is in `app/src/main/res/drawable/`; no external icon, font, tracing, image model or bitmap input |
| Adaptive icon wrappers | Minimal platform XML authored here; GPLv3 | Both launcher resources remain; supported floor is API26 |
| Upstream bitmap/vector launcher and Play store icon | Unestablished independent artwork origin | Removed from the current source/application; historical files remain in Git history and old evidence only |
| Default and German strings | Project-authored active controls and translations,2026-10-20 onward; GPLv3 | The44 unused upstream endpoint keys are removed from each locale; `app_name` replaced in both. Existing active translations are retained |
| Themes/night theme/colours | Functional source configuration from the GPLv3 upstream tree at aaa5644 | Retained under the source licence; simple colour values/platform properties, no embedded artwork/font/trademark. Unused style declarations are not a rights exception |
| IDs and backup/extraction XML | Project-authored functional configuration; GPLv3 | Retained unchanged |
| Library resources | Exact63 runtime artifacts from Google Maven/Maven Central; Apache2 declarations/source headers | Covered by third-party inventory, licence text and retained notices; not relabelled as project artwork |
| Fonts, screenshots, audio, original CallTrack APK/resources | None included in current project app | No reuse assumed; the private APK remains outside source/archive inputs |

At the audit date the working package was `org.calltrack.community.dev`; the label was
“CallTrack Community (dev)”. This is a development label, not selection or clearance
of a permanent release name/logo/trademark. App namespace/schema/receipt ownership
are unaffected. A store screenshot/banner/icon package is deliberately absent
until a channel and production identity are selected.

The [dated asset inventory](qualification/release/assets-provenance.json)
records the SHA-256 and origin of each non-code file in the audited snapshot.
The [release verification](conductor/tracks/release_20261020/verification.md)
covers the exact candidate selected for release. Source bundles use a Git
snapshot of the selected revision and exclude repository history.

## Current-source Apache transition — 29 November 2026

The table above and its hashed JSON inventory describe the October audit.
They are preserved as historical evidence. The current original implementation
and project-authored resources use Apache-2.0 under the owner's instruction;
[LICENSING.md](LICENSING.md) and the
[source review](qualification/release/apache-transition-20261129.md) define the
current scope.

| Current resource | Disposition |
|---|---|
| Launcher foreground, background and monochrome vector | Original project work. Apache-2.0 is an additional option alongside GPL-3.0-only. Monochrome derives from the original project vector. |
| Both adaptive launcher wrappers | Original project configuration. Apache-2.0 OR GPL-3.0-only. |
| Active English/German strings, IDs and backup/extraction configuration | Project-authored active resources covered by the Apache project grant; the removed endpoint translations remain historical only. |
| Native day/night themes | Replaced during the native Compose screen work; the old October inherited-theme description does not describe the current source. |
| Google Material Symbols Back and chevron vectors | Third-party Apache-2.0 resources, with their existing notices retained. |
| Dependencies, earlier source/inventories and private APK evidence | Retain their existing provenance and terms; no third-party or historical work is relabelled by this change. |

The five launcher-resource edits change comments only. No image geometry,
colours, icon references, app identity or runtime behaviour changes in this
transition. A new candidate still needs source-bound packaging and acceptance.

## Dashboard controls — 15 December 2026

The eight `app/src/main/res/drawable/dashboard_*.xml` icons are original
project artwork under Apache-2.0. Their editable geometry uses Android
vector paths for calendar, routing, review, journal, callback, follow-up,
notes and transfer. Compose supplies the theme colours. The existing
Material chevron keeps its separate attribution.

## Lagoon appearance — 15 December 2026

The new launcher foreground, gradient background and monochrome silhouette
are original CallTrack artwork under Apache-2.0. The three editable vector
drawables in `app/src/main/res/drawable/ic_launcher_*.xml` contain the full
design. The adaptive wrappers retain their earlier licence notices. No
external bitmap, font, icon pack or tracing was used.

The home card now uses the two colour layers in a circular mask. They
replace the separate dashboard calendar glyph. The seven remaining
dashboard glyphs keep their original provenance. Material colour roles
for the light and dark palettes are in `CallTrackColours.kt`. Android
provides the optional system palette and controls themed launcher tints.
The earlier dated inventories identify their original revisions.
