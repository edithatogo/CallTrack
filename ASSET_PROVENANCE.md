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

## Additional licence option — 29 November 2026

The owner requested Apache 2.0 for CallTrack. The five original launcher/adaptive
resources explicitly listed in [LICENSING.md](LICENSING.md) now offer
Apache-2.0 OR GPL-3.0-only. Their artwork and functional XML are unchanged; only
licence comments change. The full additional licence is in
[LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt).

The October inventory above retains its original date, hashes and GPL disposition.
The new option does not revoke that earlier grant, relicense third-party Material
symbols, or establish Apache-only clearance for the complete application. Current
source provenance and the remaining conversion work are recorded in the licensing
guide; dated theme/configuration observations must not be treated as a current
unchanged-file inventory.
