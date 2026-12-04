# Project Context

> **Current decision (2026-11-30):** [Android 17-only native architecture](architecture-android17.md) · [approved product sequence](product-roadmap-android17.md) · [machine-readable active scope](active-scope.json) · [active/deferred tracks](tracks.md). Older milestone and platform roadmaps below are historical; do not use them as permission to resume deferred projects.


## Definition

- [Product Definition](product.md)
- [Product Guidelines](product-guidelines.md)
- [Tech Stack](tech-stack.md)
- [Requirements inventory](requirements.md)
- [Current Android product roadmap](product-roadmap-android17.md)
- [FOSS comparison and approved product refinements](product-review-20261129.md)
- [Apache 2.0 licence and scope](../LICENSING.md)
- [Historical roadmap](roadmap.md)
- [Historical cross-platform implementation sequence](future-architecture.md)

## Workflow

- [Workflow](workflow.md)
- [Code Style Guides](code_styleguides)
- [Dependency decision template](templates/dependency-decision.md)

## Tracks

- [Tracks Registry](tracks.md)
- [Tracks Directory](tracks)
- [Completed Track Archive](archive/index.md)

## Research inputs

- [Baseline audit](research/baseline-audit.md)
- [Future architecture](research/future-architecture.md)

## Python infrastructure

- [Track21 — Python3.15 migration and qualification](tracks/python315_20261023/index.md) — completed and reviewed 2026-10-24; archived in the completed-track index.
- [Current Python runtime selection policy](python-runtime-policy.md) — newest qualified stable version preferred; compatibility-based alternatives are allowed and must be documented and qualified.

## Current checkpoint

Use the [remaining execution order](product-roadmap-android17.md#remaining-execution-order),
[Android 17 scope](active-scope.json) and [track registry](tracks.md) to select work.

| Track | Remaining work |
|---|---|
| 5 · Release | The unpublished signed 0.1.0 draft targets `a2c7a8a2`. A separate signed `c2219dd1` candidate has matching Mac and Linux builds and passed the emulator Google Calendar and reminder reboot journeys. Complete the remaining candidate checks and seven-day observation before publishing. [Current draft and gates](tracks/release_20261020/verification.md#current-signed-draft--2026-11-30) |
| 6 · Kotlin | Development lifecycle recovery passed. Close K07 on the supported upgrade, recovery and operational evidence for the selected release. [Track 6](tracks/kotlin_20261020/plan.md) |
| 14 · Android Compose | Home readiness and setup guidance merged. Carry the qualified screens and durable writer into candidate-specific production acceptance with Tracks 5 and 6. [Track 14 plan and evidence](tracks/compose_app_20261021/plan.md) |
| 23 and 31 · Call routing | Third-party call and affected rule qualification require physical or account readback. Outlook and DAVx5 each need a writable Android calendar and independent remote readback. [Call routes](tracks/android17_call_routing_20261125/plan.md) · [Routing rules](tracks/routing_rules_20261129/plan.md) |
| 25–28 · Journal, summaries, exports and annotations | Bounded increments are accepted on Android 17, including journal details, date selection, saved filters and local delivery review. The working-hours follow-up merged after the protected Android 17 checks in [PR #194](https://github.com/edithatogo/CallTrack/pull/194). [Journal plan](tracks/journal_search_20261129/plan.md) · [Analytics plan](tracks/call_analytics_20261129/plan.md) |
| 29 · Portability and privacy | Readable and encrypted annotation backup and All sources filter transfer are accepted. Source-specific mapping, callback transfer with explicit reactivation, retention and bulk erasure remain open. [Track 29 plan](tracks/portable_privacy_20261129/plan.md) |
| 30 · Callbacks | Emulator reboot and crash-window recovery passed. Verify physical notification delivery and navigation, autonomous timing and release acceptance. [Track 30 plan](tracks/callback_workflow_20261129/plan.md) |
| 32 · Android 17 opportunities | The Journal launcher shortcut and callback work status are merged. Broader job diagnostics, privacy, adaptive UI, other entry points and the four experiments remain open. [Track 32 plan](tracks/android17_frontier_20261130/plan.md) |

The dedicated Mac AVD, protected-main Mac dispatch and hosted Android 17 qualification passed. The local hook and runner evidence is recorded in [#117](https://github.com/edithatogo/CallTrack/issues/117). The [Renovate dashboard](https://github.com/edithatogo/CallTrack/issues/91) records current dependency updates. The [offline scanner](https://github.com/edithatogo/CallTrack/pull/89) uses the [qualified upstream Apple Container profile](https://github.com/edithatogo/repository-standards/pull/191) and a single-use Linux x64 GitHub runner for each verified run attempt.

See [deferred tracks](tracks.md#deferred-no-active-implementation-or-automatic-ci) and the [completed track archive](archive/index.md) for historical work.
