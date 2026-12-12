# Completed tracks

- [CallTrack and FOSS capability mapping](baseline_20261020/index.md) — completed, reviewed with fixes and archived 2026-10-20. Static mapping only; downstream runtime uncertainties remain assigned.

- [Fork feasibility and build qualification](build_20261020/index.md) — completed, reviewed with fixes and archived 2026-10-20. Original and modern builds repeatable on this host; bounded Android17 launch/permission checks passed.

- [Call-to-calendar vertical slice](calendar_slice_20261020/index.md) — completed, reviewed with five fixes and archived 2026-10-20. Manual slice, exact synthetic LOCAL event/provider/SQLite readback and final fixture/package cleanup verified.

- [Android Compose discovery](compose_20261020/index.md) — research completed, reviewed with fixes and archived2026-10-21 with justified production deferral. Prototype builds/3 policy/25 host tests pass; final guarded native UI5/5 fails on Android system dialogs. Working app remains Views; M6 production and manual/native acceptance are not complete.

- [KMP shared core and second-platform requirements](kmp_20261020/index.md) — research completed, reviewed with fixes and archived2026-10-21. Retain current implementation; extraction deferred. No common module or equivalent second-target tests; M7 production gate remains open.

- [Compose Multiplatform product and UI discovery](multiplatform_ui_20261020/index.md) — research completed, reviewed with fixes and archived2026-10-21. Isolated desktop JVM prototype builds;4 offscreen UI tests pass. Production shared UI remains deferred; no iOS/native packaging/manual accessibility acceptance.

- [Calendar and service integration discovery](destinations_20261020/index.md) — research completed, reviewed with endpoint-contract fix and archived2026-10-21. Retain native-provider-first; direct connectors/optional endpoint deferred. No cloud/provider live acceptance or network dependency added.

- [Call journal and productivity requirements](productivity_20261020/index.md) — research completed, reviewed with restore-trust fix and archived2026-10-21. Candidate feature order remains provisional; production implementation/dependencies deferred pending validated workflow, retention/recovery and Track4/5 gates.

- [iOS and desktop acquisition feasibility](platform_feasibility_20261020/index.md) — research completed, reviewed and archived2026-10-21. Conditional iOS default-dialer history corrects earlier assumptions; limited ordinary companion recommended. macOS SDK method signatures typecheck only; no native/iOS/calendar/dialer runtime acceptance.

- [Rust and reusable component evaluation](rust_20261020/index.md) — research completed, reviewed with provenance fix and archived2026-10-21. Signature subset passes4 golden cases/3 Rust tests; host measurement favors trial, but full Java/FFI/native packaging/product benefit unproved. Retain Kotlin/native; production Rust deferred.

- [Parity and durable synchronisation](parity_20261020/index.md) — implemented, reviewed with fixes and archived2026-10-21 for the selected API36 emulator scope.110 JVM/73 host tests,89 successful native invocations plus1 expected process termination across10 suites;40 screenshot/tree pairs and final cleanup/restoration readback. Physical/cloud/release/wider-platform gates remain in the handoff.

- [Python3.15 migration and qualification](../tracks/python315_20261023/index.md) — completed and reviewed 2026-10-24. Python3.15.1 is enforced for active Python paths; 152 tests pass on macOS and isolated Linux, and merged PR #31 passes hosted qualification. The repository goal and independent release tracks remain active.

- [Track 22 — Room 3.0.3 preserving migration](room3_android17_20261124/index.md) — completed, reviewed and archived 2026-12-12. Room 3.0.3 with `AndroidSQLiteDriver` and suspend DAOs owns both preserved databases (`calltrack-ledger.db` schema 7 and `calltrack-imports.db` schema 3) without destructive fallback. Release gates remain in Track 5.

- [Track 24 — Android 17 engineering standards](android17_standards_20261125/index.md) — completed, reviewed and archived 2026-12-12. Strict Kotlin/Java/Gradle checks, Proto DataStore one-time migration, Hilt ViewModels with 5-second `StateFlow` sharing and adaptive Navigation 3 scenes qualified for Android 17 development; production release gates remain in Track 5.

- [Track 25 — Call journal and search](journal_search_20261129/index.md) — completed, reviewed with fix (`67b214e`, sensitive-content protection on the journal search field) and archived 2026-12-12. Bounded 10,000-row read-only journal, details, related history, date pickers, saved filters and local delivery review qualified for Android 17 development; release gates remain in Track 5.

- [Track 26 — Call summaries and analysis](call_analytics_20261129/index.md) — completed, reviewed and archived 2026-12-12. Exact `BigInteger` duration totals, localized duration labels and session working-hours summaries qualified for Android 17 development; release gates remain in Track 5.

- [Track 27 — Explicit CSV, JSON and ICS exports](call_exports_20261129/index.md) — completed, reviewed and archived 2026-12-12. Previewed SAF document exports with identifiers excluded by default, CSV formula neutralization, deterministic JSON and RFC 5545 UTF-8 folded ICS qualified for Android 17 development; release gates remain in Track 5.

- [Track 28 — Notes, tags and call outcomes](call_annotations_20261129/index.md) — completed, reviewed and archived 2026-12-12. Independent Room annotation store, conditional revision updates, atomic normalized tags, permission-free editing and cancel-after-recreation qualified for Android 17 development; production adoption remains gated on Track 5.

- [Track 29 — Portability, restore and privacy controls](portable_privacy_20261129/index.md) — completed, reviewed with fixes (`7cf5a4e`, cancellation wait before buffer zeroing/writer close, sensitive-content hints on archive previews and per-archive preview record limits) and archived 2026-12-12. Readable/encrypted annotation backup, saved-filter source mapping, encrypted callback transfer with reminders off, and previewed retention/bulk erasure qualified for Android 17 development; production release gates remain in Track 5.

## Retired multiplatform and companion tracks (2026-12-12)

Superseded by the Android 17-only native architecture (`conductor/active-scope.json`); moved out of active tracking while retaining historical deferral records:

- [Track 15 — Kotlin Multiplatform shared core](shared_core_20261021/deferral.md) — retired; Android 17-only native Kotlin app with Room 3.0.3, Hilt, and Proto DataStore has no second platform consumer.
- [Track 16 — macOS companion](macos_companion_20261021/deferral.md) — retired; cloud sync is out of scope and macOS Calendar already views synced Google/Outlook/DAVx5 calendars.
- [Track 17 — Compose Multiplatform shared UI](shared_ui_20261021/deferral.md) — retired; UI uses Android-only Navigation 3, Material 3 Expressive, Glance, Sensitive Content Protection, and Android 17 Contact Picker.
- [Track 18 — Rust component evaluation](rust_component_20261021/index.md) — completed evaluation and retired; production Rust rejected in favor of native Kotlin.
- [Track 19 — Consolidated cross-platform qualification](cross_platform_20261021/deferral.md) — retired; only existed to qualify Tracks 15–17 and 20 together.
- [Track 20 — iOS companion](ios_companion_20261021/deferral.md) — retired; iOS does not expose call history to third-party apps.
