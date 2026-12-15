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
The [account-aware pilot](tracks/telecom_accounts_20261213/index.md) is in development. Completed baseline tracks remain in active scope.
The [9 December execution matrix](product-roadmap-android17.md#post-release-execution--9-december-2026)
separates release acceptance, frontier and engineering blockers from #208
post-release extensions; new draft features are not accepted baseline changes. The selected `c2219dd1` release
candidate predates later main features; review its actual scope before publication.

| Track | Remaining work |
|---|---|
| 5 · Release | The signed `c2219dd1` rehearsal passed and the unpublished draft now contains its matching assets. Complete the selected physical and account checks and seven-day observation before publishing. [Draft readback and gates](tracks/release_20261020/verification.md#draft-candidate-reconciliation--2026-12-08-utc) |
| 6 · Kotlin | The signed rehearsal preserved delivery records and recovered a partial import on Android 17. K07 still awaits operational and release acceptance. [Track 6](tracks/kotlin_20261020/plan.md) |
| 14 · Android Compose | The signed candidate passed the manual Android 17 emulator accessibility walkthrough. Complete production acceptance with Tracks 5 and 6. [Track 14 plan](tracks/compose_app_20261021/plan.md) |
| 23 and 31 · Call routing | Third-party call and affected rule qualification require physical or account readback. Outlook and DAVx5 each need a writable Android calendar and independent remote readback. [Call routes](tracks/android17_call_routing_20261125/plan.md) · [Routing rules](tracks/routing_rules_20261129/plan.md) |
| 25–28 · Journal, summaries, exports and annotations | Bounded increments are accepted on Android 17, including journal details, date selection, saved filters and local delivery review. The working-hours follow-up merged after the protected Android 17 checks in [PR #194](https://github.com/edithatogo/CallTrack/pull/194). [Journal plan](archive/journal_search_20261129/plan.md) · [Analytics plan](archive/call_analytics_20261129/plan.md) |
| 29 · Portability and privacy | Android 17 development qualification covers annotation backup, saved filters with local source mapping, callback transfer with explicit reminder reactivation, and reviewed retention and bulk erasure. [Track 29 plan](archive/portable_privacy_20261129/plan.md) |
| 30 · Callbacks | Emulator reboot, crash-window recovery, and physical notification delivery/tap-through (2026-12-12, signed `c2219dd1`) passed. Verify autonomous timing and release acceptance. [Track 30 plan](tracks/callback_workflow_20261129/plan.md) |
| 32 · Android 17 opportunities | Development evidence covers notification settings, pending work, the callback contact picker, screen-sharing protection, review shortcuts, the Journal widget and the synthetic WorkManager trigger probe. Finish adaptive qualification, production trigger recovery, wider form-factor checks and the four experiments. [Track 32 plan](tracks/android17_frontier_20261130/plan.md) |
| 33 · Account-aware call sources | In development under R36. Show SIMs and participating apps together, preview selections and isolate uncertain routes. Implementation is approved. Deploy only after the separate pilot passes qualification. [Track 33 plan](tracks/telecom_accounts_20261213/plan.md) |

The dedicated Mac AVD, protected-main Mac dispatch and hosted Android 17 qualification passed. The local hook and runner evidence is recorded in [#117](https://github.com/edithatogo/CallTrack/issues/117). The [Renovate dashboard](https://github.com/edithatogo/CallTrack/issues/91) records current dependency updates. The [offline scanner](https://github.com/edithatogo/CallTrack/pull/89) uses the [qualified upstream Apple Container profile](https://github.com/edithatogo/repository-standards/pull/191) and a single-use Linux x64 GitHub runner for each verified run attempt.

See [deferred tracks](tracks.md#deferred-no-active-implementation-or-automatic-ci) and the [completed track archive](archive/index.md) for historical work.

[Track 34](tracks/supplementary_voip_20261213/index.md) · Supplementary VoIP discovery (R37)

[Track 35](tracks/calendar_connectivity_20261213/index.md) · Extended calendar connectivity (R38)

[Track 36](tracks/release_performance_20261213/index.md) · Performance and release optimisation (R39)
