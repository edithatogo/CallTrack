# Tracks registry — current Android 17 scope (2026-11-30)

**Authority:** [active-scope.json](active-scope.json) · [native architecture](architecture-android17.md). The [former nine-stage execution order](future-architecture.md) is a historical evidence ordering only. A deferred track is not active merely because an old plan has unchecked items.

The owner approved the [Android product sequence](product-roadmap-android17.md) on 29 November and added Android 17 opportunities on 30 November. Tracks 25–32 retain the existing platform and signed-candidate evidence boundaries.

- [~] **Track 6 — Kotlin native migration / retaining source contracts**. Development lifecycle recovery and candidate-bound preserving recovery passed. Close K07 after release and operational acceptance. [Track plan](tracks/kotlin_20261020/plan.md)
- [~] **Track 5 — Android 17 release qualification**. The emulator rehearsal passed for signed `c2219dd1`. Physical Google acceptance, observation and distribution remain open. [Rehearsal evidence](tracks/release_20261020/verification.md#signed-android-17-rehearsal--2026-12-04)
- [~] **Track 14 — Native Jetpack Compose**. The four screen roots and durable writer passed Android 17 development qualification, and the signed candidate passed manual emulator accessibility. Production acceptance follows Tracks 5 and 6. [Track plan](tracks/compose_app_20261021/plan.md) · [issue #116](https://github.com/edithatogo/CallTrack/issues/116).
- [~] **Track 23 — Android 17 call sources and calendar routing**. Source discovery, historical import and opt-in routing using Android's unified history and writable calendars are implemented. Real third-party calls and Outlook/DAVx5 remote readback remain open. [Track](tracks/android17_call_routing_20261125/plan.md)

## Approved Android product sequence

Completed Android 17 tracks (Tracks 22 and 24–29) were reviewed and archived on 2026-12-12 in [archive](archive/index.md); production release acceptance remains with Track 5.

- [~] **Track 30 — Callback queue and reminders**: Queue, preserving migration, normal emulator reboot and process-death crash windows passed. Autonomous timing, physical notification delivery and release qualification remain open. [Track and evidence](tracks/callback_workflow_20261129/plan.md)
- [~] **Track 31 — Reviewed routing and privacy rules**: Typed exclusions, time profiles, caller-detail rules and their native follow-up passed. Affected physical/account routes and signed-release gates remain. [Track and evidence](tracks/routing_rules_20261129/plan.md)
- [~] **Track 32 — Android 17 usability, reliability and emerging APIs**. The Journal and review shortcuts, widget, work diagnostics, callback contact picker and screen-sharing protection have Android 17 development evidence. The synthetic provider trigger probe passed. Adaptive scenes are in qualification. Production trigger recovery, wider form-factor checks and four experiments remain open. [Track and evidence](tracks/android17_frontier_20261130/plan.md)

The [shared checkpoint](product-roadmap-android17.md#implementation-checkpoint) preserves the original bounded merge sequence and its exact source and test evidence. The [execution sequence](product-roadmap-android17.md#execution-sequence) links the follow-ups and their remaining gates. Use the [release verification](tracks/release_20261020/verification.md#active-release-gates) for production acceptance.

## Deferred: no active implementation or automatic CI

- [ ] **Track 15 — Kotlin Multiplatform shared core**: [Deferral](tracks/shared_core_20261021/deferral.md)
- [ ] **Track 16 — macOS companion**: [Deferral](tracks/macos_companion_20261021/deferral.md)
- [ ] **Track 17 — Compose Multiplatform shared UI**: [Deferral](tracks/shared_ui_20261021/deferral.md)
- [x] **Track 18 — Rust component evaluation**: [Track](tracks/rust_component_20261021/index.md) — production Rust previously deferred.
- [ ] **Track 19 — Consolidated cross-platform qualification**: [Deferral](tracks/cross_platform_20261021/deferral.md)
- [ ] **Track 20 — iOS companion**: [Deferral](tracks/ios_companion_20261021/deferral.md)

Completed baseline/parity/python research and historical Android 26/33/36 evidence remain in [archive](archive/index.md). Older Android versions are *not supported targets* in active CI; their schema upgrade fixtures still protect existing user data. Python runtime selection comes from `.python-version`, not copied prose.

**Evidence discipline:** link exact immutable historical receipts or Actions run artifact, identify source SHA and test command, and keep one current checkpoint per accepted change. Do not replicate large JSON test logs as a second mutable evidence copy.
