# Tracks registry — current Android 17 scope (2026-11-30)

**Authority:** [active-scope.json](active-scope.json) · [native architecture](architecture-android17.md). The [former nine-stage execution order](future-architecture.md) is a historical evidence ordering only. A deferred track is not active merely because an old plan has unchecked items.

The owner approved the [Android product sequence](product-roadmap-android17.md) on 29 November and added Android 17 opportunities on 30 November. Tracks 25–32 retain the existing platform and signed-candidate evidence boundaries.

- [~] **Track 6 — Kotlin native migration / retaining source contracts**: [Track](tracks/kotlin_20261020/index.md) — verify exact Android 17 source/release integration.
- [~] **Track 5 — Android 17 release qualification**: [Track](tracks/release_20261020/index.md) — retain signing, physical call/account, preservation and distribution gates.
- [~] **Track 14 — Native Jetpack Compose**. The four screen roots and single durable writer are qualified for Android 17 development. Production acceptance follows Tracks 5 and 6. [Track and evidence](tracks/compose_app_20261021/implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery) · [issue #116](https://github.com/edithatogo/CallTrack/issues/116).
- [x] **Track 22 — Room 3.0.3 preserving migration**. Suspend DAOs own both preserved databases. [Track and evidence](tracks/room3_android17_20261124/plan.md). [issue #115](https://github.com/edithatogo/CallTrack/issues/115).
- [~] **Track 23 — Android 17 call sources and calendar routing**. [Track](tracks/android17_call_routing_20261125/index.md) — opt-in automatic routing using Android's unified history and writable calendars.
- [x] **Track 24 — Android 17 engineering standards**. Native settings, screen state, adaptive Navigation 3 and compile-time injection are qualified for Android 17 development. [Track and evidence](tracks/android17_standards_20261125/plan.md).

## Approved Android product sequence

- [x] **Track 25 — Call journal and search**: [Track](tracks/journal_search_20261129/index.md) — initial journal and [date-shortcut follow-up](tracks/journal_search_20261129/plan.md#journal-usability-increment) natively qualified against the existing snapshot/filter and privacy contracts.
- [x] **Track 26 — Call summaries and analysis**: [Track](tracks/call_analytics_20261129/index.md) — summaries and localized duration presentation natively qualified; aggregate and exported seconds remain exact. The [journal checkpoint](tracks/journal_search_20261129/native-checkpoint.json) owns the shared follow-up evidence.
- [x] **Track 27 — Explicit CSV, JSON and ICS exports**: [Track](tracks/call_exports_20261129/index.md) — reviewed document creation with identifiers excluded by default; no restore or delivery authority.
- [x] **Track 28 — Notes, tags and call outcomes**: [Track](tracks/call_annotations_20261129/index.md) — independent Room store and explicit editing accepted and merged in PR #158, including fresh cancel-after-recreation qualification. Development complete; production adoption remains false.
- [~] **Track 29 — Portability, restore and privacy controls**: [Track](tracks/portable_privacy_20261129/index.md) — readable and encrypted annotation backups support selected atomic restore. [Saved-filter transfer](tracks/portable_privacy_20261129/supported-settings-increment.md) covers All sources slots. Source-specific mapping, callback transfer, retention and bulk erasure remain open.
- [~] **Track 30 — Callback queue and reminders**: [Track](tracks/callback_workflow_20261129/index.md) — durable queue, authored-note navigation, opt-in generic reminders and reviewed dialer handoff accepted and merged in PR #162. Preserving migration, all eight callback native methods and the normal Android 17 emulator restart check passed. Native crash-window recovery, physical notification delivery and release qualification remain open.
- [~] **Track 31 — Reviewed routing and privacy rules**: [Track](tracks/routing_rules_20261129/index.md) — typed exclusions, time profiles and caller-detail rules accepted and merged in PR #157. All five routing cases and the complete combined native suites passed on `044590cf`; affected physical/account routes and signed-release gates remain.
- [ ] **Track 32 — Android 17 usability, reliability and emerging APIs**. [Track](tracks/android17_frontier_20261130/index.md) — planned practical improvements and experimental on-device AI, AppFunctions, handoff and hybrid signing.

The approved bounded merge sequence is complete: Tracks 25–27 through PR #155, notes through PR #158, portability through PR #159, callbacks through PR #162 and routing through PR #157. Accepted routing source `044590cf` passed its own complete combined native qualification and merged with the identical tree. The [shared checkpoint](product-roadmap-android17.md#implementation-checkpoint) links each immutable source, artifact and actual merge. Tracks 29–31 retain their explicitly unfinished privacy, recovery, physical/account and release scope. The owner authorised parallel implementation and merging qualified PRs in dependency order; the completed sequence does not waive those remaining gates. Development acceptance is not public-release acceptance. The original productivity research remains historical; these successors own current scope.

## Deferred: no active implementation or automatic CI

- [ ] **Track 15 — Kotlin Multiplatform shared core**: [Deferral](tracks/shared_core_20261021/deferral.md)
- [ ] **Track 16 — macOS companion**: [Deferral](tracks/macos_companion_20261021/deferral.md)
- [ ] **Track 17 — Compose Multiplatform shared UI**: [Deferral](tracks/shared_ui_20261021/deferral.md)
- [x] **Track 18 — Rust component evaluation**: [Track](tracks/rust_component_20261021/index.md) — production Rust previously deferred.
- [ ] **Track 19 — Consolidated cross-platform qualification**: [Deferral](tracks/cross_platform_20261021/deferral.md)
- [ ] **Track 20 — iOS companion**: [Deferral](tracks/ios_companion_20261021/deferral.md)

Completed baseline/parity/python research and historical Android 26/33/36 evidence remain in [archive](archive/index.md). Older Android versions are *not supported targets* in active CI; their schema upgrade fixtures still protect existing user data. Python runtime selection comes from `.python-version`, not copied prose.

**Evidence discipline:** link exact immutable historical receipts or Actions run artifact, identify source SHA and test command, and keep one current checkpoint per accepted change. Do not replicate large JSON test logs as a second mutable evidence copy.
