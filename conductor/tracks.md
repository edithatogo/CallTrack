# Tracks registry — current Android 17 scope (2026-12-06)

**Authority:** [active-scope.json](active-scope.json) · [native architecture](architecture-android17.md). The [former nine-stage execution order](future-architecture.md) is a historical evidence ordering only. A deferred track is not active merely because an old plan has unchecked items.

The owner approved the [Android product sequence](product-roadmap-android17.md) on 29 November and added Android 17 opportunities on 30 November. Tracks 25–32 retain the existing platform and signed-candidate evidence boundaries.

- [~] **Track 6 — Kotlin native migration / retaining source contracts**. Development lifecycle recovery and candidate-bound preserving recovery passed. Close K07 after release and operational acceptance. [Track plan](tracks/kotlin_20261020/plan.md)
- [~] **Track 5 — Android 17 release qualification**. The emulator rehearsal passed for signed `c2219dd1`. Physical Google acceptance, observation and distribution remain open. [Rehearsal evidence](tracks/release_20261020/verification.md#signed-android-17-rehearsal--2026-12-04)
- [~] **Track 14 — Native Jetpack Compose**. The four screen roots and durable writer passed Android 17 development qualification, and the signed candidate passed manual emulator accessibility. Production acceptance follows Tracks 5 and 6. [Track plan](tracks/compose_app_20261021/plan.md) · [issue #116](https://github.com/edithatogo/CallTrack/issues/116).
- [x] **Track 22 — Room 3.0.3 preserving migration**. Suspend DAOs own both preserved databases. [Track and evidence](tracks/room3_android17_20261124/plan.md). [issue #115](https://github.com/edithatogo/CallTrack/issues/115).
- [~] **Track 23 — Android 17 call sources and calendar routing**. Source discovery, historical import and opt-in routing using Android's unified history and writable calendars are implemented. Real third-party calls and Outlook/DAVx5 remote readback remain open. [Track](tracks/android17_call_routing_20261125/plan.md)
- [x] **Track 24 — Android 17 engineering standards**. Native settings, screen state, adaptive Navigation 3 and compile-time injection are qualified for Android 17 development. [Track and evidence](tracks/android17_standards_20261125/plan.md).

## Approved Android product sequence

- [x] **Track 25 — Call journal and search**: The bounded journal, details, related history, date controls, saved filters and verified local delivery review are accepted. Android 17 date-picker qualification covers English, German, large text, RTL, system Back and independent date bounds. [Track and evidence](tracks/journal_search_20261129/plan.md)
- [x] **Track 26 — Call summaries and analysis**: Bounded summaries and localized durations are accepted. The working-hours calculation is merged. The session controls and accessibility regression merged in [PR #194](https://github.com/edithatogo/CallTrack/pull/194). [Track and follow-up](tracks/call_analytics_20261129/plan.md)
- [x] **Track 27 — Explicit CSV, JSON and ICS exports**: [Track](tracks/call_exports_20261129/index.md) — reviewed document creation with identifiers excluded by default; no restore or delivery authority.
- [x] **Track 28 — Notes, tags and call outcomes**: [Track](tracks/call_annotations_20261129/index.md) — independent Room store and explicit editing accepted and merged in PR #158, including fresh cancel-after-recreation qualification. Development complete; production adoption remains false.
- [x] **Track 29 — Portability, restore and privacy controls**: Readable and encrypted annotation backup, local source mapping for saved filters, encrypted callback transfer with reminders off, and reviewed retention and bulk erasure passed Android 17 development qualification. [Track and evidence](tracks/portable_privacy_20261129/plan.md)
- [~] **Track 30 — Callback queue and reminders**: Queue, preserving migration, normal emulator reboot and process-death crash windows passed. Autonomous timing, physical notification delivery and release qualification remain open. [Track and evidence](tracks/callback_workflow_20261129/plan.md)
- [~] **Track 31 — Reviewed routing and privacy rules**: Typed exclusions, time profiles, caller-detail rules and their native follow-up passed. Affected physical/account routes and signed-release gates remain. [Track and evidence](tracks/routing_rules_20261129/plan.md)
- [~] **Track 32 — Android 17 usability, reliability and emerging APIs**. The Journal and review shortcuts, widget, work diagnostics, callback contact picker and screen-sharing protection have Android 17 development evidence. The synthetic provider trigger probe passed. Adaptive scenes are in qualification. Production trigger recovery is blocked in PR #201; broader form-factor/gesture checks, three unstarted experiments and remaining hybrid-signing qualification (PR #203) are open. [Track and evidence](tracks/android17_frontier_20261130/plan.md)

The [shared checkpoint](product-roadmap-android17.md#implementation-checkpoint) preserves the original bounded merge sequence and its exact source and test evidence. The [execution sequence](product-roadmap-android17.md#execution-sequence) links the follow-ups and their remaining gates. Use the [release verification](tracks/release_20261020/verification.md#active-release-gates) for production acceptance.

## Execution issue reconciliation

Reviewed on 6 December against main `ba37bdb3fdae9f1b649f54998ee183d4068a2f30`.
The active acceptance and next-work queues are linked below; the individual track
plans and immutable receipts remain authoritative for completion. The five open
issues are the four execution owners below and the Renovate dashboard #91.

| Scope | Owner key | GitHub work | Exit boundary |
|---|---|---|---|
| Tracks 5, 6, 14, 23, 30, 31 | `release_acceptance` | [issue #205](https://github.com/edithatogo/CallTrack/issues/205) | Signed source, actual physical/account/reminder acceptance, seven accepted intervals and authorised distribution; close only evidence-supported scope. |
| Track 32 | `android17_frontier` | [issue #206](https://github.com/edithatogo/CallTrack/issues/206) · [PR #201](https://github.com/edithatogo/CallTrack/pull/201) · [PR #219](https://github.com/edithatogo/CallTrack/pull/219) | Production trigger recovery, adaptive qualification and bounded experiments; no experimental delivery authority. |
| Engineering maintenance | `engineering_maintenance` | [issue #207](https://github.com/edithatogo/CallTrack/issues/207) · [issue #91](https://github.com/edithatogo/CallTrack/issues/91) · [PR #202](https://github.com/edithatogo/CallTrack/pull/202) · [PR #220](https://github.com/edithatogo/CallTrack/pull/220) · [PR #221](https://github.com/edithatogo/CallTrack/pull/221) · [PR #223](https://github.com/edithatogo/CallTrack/pull/223) | Qualified compatible dependencies, shared standards, truthful runner and CI evidence. |
| Post-release improvements | `post_release_roadmap` | [issue #208](https://github.com/edithatogo/CallTrack/issues/208) | Small vertical slices within existing owner tracks; no release blocker or automatic scope expansion. |

The existing Conductor verifier checks each owner key and first (primary) issue link against `active-scope.json`; later links are supplementary context, not mapped owners. Its opt-in `--live-execution-issues` check reads the mapped issue numbers from GitHub. The independent weekly metadata job runs on schedule or manual dispatch from main, intentionally not on each Gradle push; ordinary protected qualification always checks the static mapping. Missing, closed or PR-valued references and unavailable readback fail rather than infer acceptance. It does not write issues or replace track evidence.

The earlier issues #115, #116 and #117 are closed development records, not outstanding release acceptance. A merged implementation, qualified development build, signed-candidate rehearsal, physical acceptance and publication are distinct states. Do not close an execution issue solely because a PR merges. Keep signed `c2219dd1`, draft `a2c7a8a2` and subsequent main separate; zero observation intervals have been accepted. See [release verification](tracks/release_20261020/verification.md) and [observation protocol](tracks/release_20261020/seven-day-observation.md).

### Engineering checkpoint — 6 December 2026

KSP 2.3.15 ([#210](https://github.com/edithatogo/CallTrack/pull/210)),
Roborazzi 1.81.0 ([#213](https://github.com/edithatogo/CallTrack/pull/213)) and
Hilt 2.61 ([#214](https://github.com/edithatogo/CallTrack/pull/214)) and Compose BOM
2026.12.00 ([#216](https://github.com/edithatogo/CallTrack/pull/216)) have merged
independently of Kotlin 2.5. The Compose candidate `55e9a9c8` passed all 13
required checks, including hosted Android 17, before integration at `b9af5513`.
[#211](https://github.com/edithatogo/CallTrack/pull/211) separates compiler
approval from those compatible updates. Kotlin 2.4.21 remains the qualified
selection: CodeQL 2.27.6 rejects Kotlin 2.5.0, as reproduced in
[run 47618369727](https://github.com/edithatogo/CallTrack/actions/runs/47618369727).
Reassess [#202](https://github.com/edithatogo/CallTrack/pull/202) at the next stable
CodeQL release and no later than 13 December 2026. The owner's bounded
compatibility candidate on `e5ac2f0f` passed [managed analysis](https://github.com/edithatogo/CallTrack/actions/runs/47647027766/job/146074199773)
and the [independent diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/47647030752).
Verified artifact 15986529279 showed Kotlin 2.5.0 ordinary builds, 2.4.21
analysis, 153/153 production files, no missing other tracked sources and
zero SARIF results or warning/error notifications. This is not direct
2.5 extractor support. The receiving candidate `7ad3f22e` extends the
diagnostic to subsequent PRs and main pushes, with expiry and strict
coverage/result checks. Both scans, both recovery suites and all 13
required contexts passed on that earlier head. A concurrent receiving
increment `27c495a6` adds #221 main; qualify the current head before
integration. Main still uses 2.4.21. Keep all existing
security and strict freshness gates; do not accept missing diagnostics.

The optional offline scanner's per-run runner path is restored by merged
[#215](https://github.com/edithatogo/CallTrack/pull/215), pinned to the qualified
shared workflow `854f67ea377097d3f79ce8f7b78f3d98802bf52c`. Its
[merge-candidate scan](https://github.com/edithatogo/CallTrack/actions/runs/47613796614)
passed; earlier queued or cancelled attempts remain non-passes. Merged
[#212](https://github.com/edithatogo/CallTrack/pull/212) supplies the static and
read-only live issue checks described above. Broader selective-CI and shared
maintenance review remain with #207.

The [matched native/WorkManager comparison](tracks/android17_frontier_20261130/trigger-recovery-observations.md#matched-native-comparison-reviewed-on-6-december-2026)
adds evidence for #201's startup-reconciliation investigation. It does not close
the original hosted recovery gate or enable production content-trigger delivery.
The blocked PRs #201 and #202 remain drafts; all four execution issues stay open.

### CI and shared maintenance increment — 6 December 2026

Under [#207](https://github.com/edithatogo/CallTrack/issues/207), merged
[#218](https://github.com/edithatogo/CallTrack/pull/218) at `cd500eb9` adds PR-only supersession for the four expensive
GitHub-hosted Android workflows, an exact-input dependency-artifact cache, full
weekly lint report retention and one canonical read-only conflict observer.
No required context, test selector, benchmark, Gradle verification or signing
gate is removed. The main push and manual runs keep independent concurrency
groups. PRs restore artifacts only; a successful main push seeds the exact
Gradle dependency key. No compiled output, Gradle metadata or credentials are
cached. The optional offline scan runs on PRs and main pushes rather than both
the PR and its feature-branch push; manual dispatch remains. Non-PR feature
branches initially lost the optional automatic scan before a PR was opened
under #218. [#221](https://github.com/edithatogo/CallTrack/pull/221) restored
all-branch push scans and added an event regression guard, merged at
`ba37bdb3fdae9f1b649f54998ee183d4068a2f30`. Both exact-event offline scans passed on its
candidate; do not remove another security event to optimise CI.

The conflict observer adopts the central renderer at
`3325f4911ecbcfaa1a8b3ee0fe7c457f2862e806`, calling the same pinned reusable workflow.
It uses PR lifecycle, main-push, completed-workflow, daily and manual wakeups;
a read-only token and bounded isolated Git objects; no PR-code execution,
secrets inheritance, branch mutation, automatic merge or model execution.
[Central contract](https://github.com/edithatogo/repository-standards/blob/3325f4911ecbcfaa1a8b3ee0fe7c457f2862e806/docs/merge-conflict-automation.md).
The central maintenance CI retry implementation is hard-bound to its own
repository and workflow IDs; it is not a reusable CallTrack retry service.
Do not enable unattended retries or broaden its credentials. Propose an
upstream parameterized observer only after explicit per-repository allowlist
and consumer qualification.

The [receiving-main observer run 47648007648](https://github.com/edithatogo/CallTrack/actions/runs/47648007648)
completed. Its [artifact 15986634152](https://github.com/edithatogo/CallTrack/actions/runs/47648007648/artifacts/15986634152)
matched SHA-256 `807d3b1683650350b9664cbdb685026f45446b17cfc1e3d2aac76419bbb984ea`.
One repository and four open PRs were completely enumerated; all were drafts,
held without preparation or write/merge/model authority. That qualifies
repository-local observation of the recorded state, not private-estate
coverage, conflict repair, or all event types. The initial [receiving-main Strict Compose run](https://github.com/edithatogo/CallTrack/actions/runs/47647912849/job/146077020019)
missed then saved the exact dependency cache key. The subsequent [main run](https://github.com/edithatogo/CallTrack/actions/runs/47651139555/job/146087226216)
restored the same key, 1,179,132,083 bytes; both passed. Job durations were
947 and 912 seconds respectively; the 35-second difference is descriptive,
not a paired causal speed estimate. Observe manual/daily wakeups and
measure matched runner costs after the shared recovery integration.

[PR #220](https://github.com/edithatogo/CallTrack/pull/220) is the shared-build
pilot. The [original run](https://github.com/edithatogo/CallTrack/actions/runs/47646560723)
passed its producer and both native consumers, but CodeQL flagged 17
uncontrolled path expressions. Its receiving head `3b0a6c6a` fixes the
checkout-relative transfer path and adds traversal/symlink regressions;
eight focused tests passed locally on Python 3.13.5. The corrected [canary](https://github.com/edithatogo/CallTrack/actions/runs/47648320731)
passed producer and both native consumers, with independently verified
identical build receipts and 392 input identities. All 13 protected
contexts also passed on `3b0a6c6a`. The new receiving head `df5ac428`
retains all four candidate blobs unchanged and receives #221. Require
new-head canary and protected acceptance before integrating.
[Stacked draft #223](https://github.com/edithatogo/CallTrack/pull/223)
reuses the existing Strict Compose debug build for selected lifecycle
and callback consumers, preserves both manual standalone workflows,
and makes the existing required slice context fail closed on missing
or failed selected qualification. It retains the independent hosted UI
and benchmark check. Six focused selector/aggregate tests passed on
local Python 3.13.5; exact blobs match, hosted lint and host qualification
passed, but integrated native and receiving-main security checks remain.
Do not merge #223 into the unprotected feature branch; first receive #220
into main, retarget and requalify. No existing workflow has been replaced. Documentation-only native test reuse requires a previously
accepted baseline and exact build/harness input equivalence; no path-only
skip or successful placeholder has been introduced.

The strict weekly audit retains full lint reports on failures. Include its
workflow definition in the main-push path filter so an audit-only maintenance
change triggers the audit without waiting for its weekly schedule. Two local
host regressions demonstrate the missing-trigger RED and corrected GREEN;
the full receiving host suite and actual main audit/report remain required.

## Deferred: no active implementation or automatic CI

- [ ] **Track 15 — Kotlin Multiplatform shared core**: [Deferral](tracks/shared_core_20261021/deferral.md)
- [ ] **Track 16 — macOS companion**: [Deferral](tracks/macos_companion_20261021/deferral.md)
- [ ] **Track 17 — Compose Multiplatform shared UI**: [Deferral](tracks/shared_ui_20261021/deferral.md)
- [x] **Track 18 — Rust component evaluation**: [Track](tracks/rust_component_20261021/index.md) — production Rust previously deferred.
- [ ] **Track 19 — Consolidated cross-platform qualification**: [Deferral](tracks/cross_platform_20261021/deferral.md)
- [ ] **Track 20 — iOS companion**: [Deferral](tracks/ios_companion_20261021/deferral.md)

Completed baseline/parity/python research and historical Android 26/33/36 evidence remain in [archive](archive/index.md). Older Android versions are *not supported targets* in active CI; their schema upgrade fixtures still protect existing user data. Python runtime selection comes from `.python-version`, not copied prose.

**Evidence discipline:** link exact immutable historical receipts or Actions run artifact, identify source SHA and test command, and keep one current checkpoint per accepted change. Do not replicate large JSON test logs as a second mutable evidence copy.
