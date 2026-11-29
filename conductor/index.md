# Project Context

> **Current decision (2026-11-29):** [Android 17-only native architecture](architecture-android17.md) · [approved product sequence](product-roadmap-android17.md) · [machine-readable active scope](active-scope.json) · [active/deferred tracks](tracks.md). Older milestone and platform roadmaps below are historical; do not use them as permission to resume deferred projects.


## Definition

- [Product Definition](product.md)
- [Product Guidelines](product-guidelines.md)
- [Tech Stack](tech-stack.md)
- [Requirements inventory](requirements.md)
- [Current Android product roadmap](product-roadmap-android17.md)
- [FOSS comparison and approved product refinements](product-review-20261129.md)
- [Current licensing scope and Apache 2.0 migration](../LICENSING.md)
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

Use the [Android 17 scope](active-scope.json) and [track registry](tracks.md) to select work.

| Track | Remaining work |
|---|---|
| 14 · Android Compose | Carry the qualified screen roots and durable writer into the production acceptance for Tracks 5 and 6. [Track 14 evidence](tracks/compose_app_20261021/implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery) |
| 5 · Release | Signed replacement `1e43a62d` passed Android 17 emulator installation, accessibility, process recovery and Google Calendar sync. The draft retains the earlier candidate. Physical acceptance on the chosen build, seven days of observation and publication remain open. [Replacement checkpoint and gates](tracks/release_20261020/verification.md#signed-replacement-checkpoint--2026-11-29) |
| 6 · Kotlin | Close K07 against the same supported upgrade, recovery and operational evidence as Track 5. [Track 6](tracks/kotlin_20261020/plan.md) |
| 23 · Call routing | Android native source discovery, app-call history imports and routing to selected writable calendars. Real automatic app-call delivery and Outlook remote readback remain open. [Track 23](tracks/android17_call_routing_20261125/index.md) |
| 25–27 · Journal, summaries and exports | First read-only implementation increment: bounded call-history search, actual-duration summaries and explicit CSV/JSON/ICS document export. [Shared scope and checkpoint](product-roadmap-android17.md) |
| 28–31 · Productivity successors | Approved planned sequence: authored notes/tags/outcomes, portability/privacy, callbacks and reviewed routing rules. [Track registry](tracks.md#approved-android-product-sequence) |

The dedicated Mac AVD, protected-main Mac dispatch and hosted Android 17 qualification passed. The local hook and runner evidence is recorded in [#117](https://github.com/edithatogo/CallTrack/issues/117). The [Renovate dashboard](https://github.com/edithatogo/CallTrack/issues/91) records current dependency updates. The [offline scanner](https://github.com/edithatogo/CallTrack/pull/89) uses the [qualified upstream Apple Container profile](https://github.com/edithatogo/repository-standards/pull/191) and a single-use Linux x64 GitHub runner for each verified run attempt.

See [deferred tracks](tracks.md#deferred-no-active-implementation-or-automatic-ci) and the [completed track archive](archive/index.md) for historical work.
