# Tracks registry — current Android 17 scope (2026-12-08 UTC)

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
- [~] **Track 32 — Android 17 usability, reliability and emerging APIs**. The Journal and review shortcuts, widget, work diagnostics, callback contact picker and screen-sharing protection have Android 17 development evidence. [PR #201](https://github.com/edithatogo/CallTrack/pull/201) merged the qualified WorkManager process-recovery and retry correction; production call-history triggers remain disabled pending their separate activation and provider qualification. Adaptive qualification and four bounded experiments remain open; their partial probes and hybrid-signing follow-up are recorded in the [track plan](tracks/android17_frontier_20261130/plan.md) and PR #219.

The [shared checkpoint](product-roadmap-android17.md#implementation-checkpoint) preserves the original bounded merge sequence and its exact source and test evidence. The [execution sequence](product-roadmap-android17.md#execution-sequence) links the follow-ups and their remaining gates. Use the [release verification](tracks/release_20261020/verification.md#active-release-gates) for production acceptance.

## Execution issue reconciliation

Reviewed against main `720aaf902a32169ee63a15e3f292a0c97ba770b5` after #235 merged.
The active acceptance and next-work queues are linked below; the individual track
plans and immutable receipts remain authoritative for completion. The five open
issues are the four execution owners below and the Renovate dashboard #91. At
this checkpoint the open implementation PRs were drafts #201 and #219, both
behind main.

| Scope | Owner key | GitHub work | Exit boundary |
|---|---|---|---|
| Tracks 5, 6, 14, 23, 30, 31 | `release_acceptance` | [issue #205](https://github.com/edithatogo/CallTrack/issues/205) | Signed source, actual physical/account/reminder acceptance, seven accepted intervals and authorised distribution; close only evidence-supported scope. |
| Track 32 | `android17_frontier` | [issue #206](https://github.com/edithatogo/CallTrack/issues/206) · [PR #201](https://github.com/edithatogo/CallTrack/pull/201) · [PR #219](https://github.com/edithatogo/CallTrack/pull/219) | Production trigger recovery, adaptive qualification and bounded experiments; no experimental delivery authority. |
| Engineering maintenance | `engineering_maintenance` | [issue #207](https://github.com/edithatogo/CallTrack/issues/207) · [issue #91](https://github.com/edithatogo/CallTrack/issues/91) | Qualified compatible dependencies, shared standards, truthful runner and CI evidence. |
| Post-release improvements | `post_release_roadmap` | [issue #208](https://github.com/edithatogo/CallTrack/issues/208) | Small vertical slices within existing owner tracks; no release blocker or automatic scope expansion. |

The existing Conductor verifier checks each owner key and first (primary) issue link against `active-scope.json`; later links are supplementary context, not mapped owners. Its opt-in `--live-execution-issues` check reads the mapped issue numbers from GitHub. The independent weekly metadata job runs on schedule or manual dispatch from main, intentionally not on each Gradle push; ordinary protected qualification always checks the static mapping. Missing, closed or PR-valued references and unavailable readback fail rather than infer acceptance. It does not write issues or replace track evidence.

The earlier issues #115, #116 and #117 are closed development records, not outstanding release acceptance. A merged implementation, qualified development build, signed-candidate rehearsal, physical acceptance and publication are distinct states. Do not close an execution issue solely because a PR merges. The unpublished draft now contains the selected signed `c2219dd1` assets; the earlier `a2c7a8a2` draft and subsequent main are separate. Zero observation intervals have been accepted. See [release verification](tracks/release_20261020/verification.md) and [observation protocol](tracks/release_20261020/seven-day-observation.md).

### Engineering checkpoint — 6 December 2026

KSP 2.3.15 ([#210](https://github.com/edithatogo/CallTrack/pull/210)),
Roborazzi 1.81.0 ([#213](https://github.com/edithatogo/CallTrack/pull/213)) and
Hilt 2.61 ([#214](https://github.com/edithatogo/CallTrack/pull/214)) and Compose BOM
2026.12.00 ([#216](https://github.com/edithatogo/CallTrack/pull/216)) have merged
independently of Kotlin 2.5. The Compose candidate `55e9a9c8` passed all 13
required checks, including hosted Android 17, before integration at `b9af5513`.
[#211](https://github.com/edithatogo/CallTrack/pull/211) separated compiler
approval from those compatible updates. [#202](https://github.com/edithatogo/CallTrack/pull/202)
merged at `e68aa56fda1ee990929ff0d49c957412856624f1`. Candidate `d66ed559` passed
all 13 required checks, both exact-event offline scans, both native recovery
suites and the independent CodeQL diagnostic. Its qualified merge checkout
`0614e0352d2fbd6f44fe3c359c6e78b7ff46b98f` and receiving-main tree
`6d77ffc71b4f3b288bfbafbf70c134922e9e85f2` match exactly.
Main now compiles the application with Kotlin 2.5.0. CodeQL 2.27.6 rejects that
compiler directly, so the bounded analysis-only profile uses 2.4.21.
The independent [diagnostic artifact 15989764100](https://github.com/edithatogo/CallTrack/actions/runs/47654337596/artifacts/15989764100)
matches SHA-256 `6145cf1566fd691783f37af4898f4011475172590fa21618aa2a6d657ffc51cc`:
verified repo-local Python 3.15.2, 153/153 production files, no missing
other tracked sources, zero SARIF findings and warning/error notifications.
The native [hosted UI run](https://github.com/edithatogo/CallTrack/actions/runs/47654337628/job/146097329102)
passed settings, import, recovery, accessibility and benchmarks. Require
the independent diagnostic and all existing checks on every receiving
candidate while the profile exists, even though it is not yet a protected
context. Inspect receiving-main evidence and reassess on the next extractor
release, no later than the 13 December 2026 UTC expiry. Keep strict freshness
and security gates. This is not direct Kotlin 2.5 extractor support.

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
At that checkpoint, the blocked PRs #201 and #219 were drafts; all four
execution issues remained open.

### CI and shared maintenance increment — 6 December 2026

Under [#207](https://github.com/edithatogo/CallTrack/issues/207), merged
[#218](https://github.com/edithatogo/CallTrack/pull/218) at `cd500eb9` adds PR-only supersession for the four expensive
GitHub-hosted Android workflows, an exact-input dependency-artifact cache, full
weekly lint report retention and one canonical read-only conflict observer.
No required context, test selector, benchmark, Gradle verification or signing
gate is removed. The main push and manual runs keep independent concurrency
groups. PRs restore artifacts only; a successful main push seeds the exact
Gradle dependency key. No compiled output, Gradle metadata or credentials are
cached. Under #218 the optional offline scan temporarily ran on PRs and main
pushes rather than every branch push; manual dispatch remained. Non-PR
feature branches initially lost their automatic scan. [#221](https://github.com/edithatogo/CallTrack/pull/221) restored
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
contexts also passed on `3b0a6c6a`. Receiving head `df5ac428` retained all four candidate blobs and received
#221; all 13 protected contexts and the [new canary](https://github.com/edithatogo/CallTrack/actions/runs/47652215355)
passed, with three identical source-bound build receipts. Both offline
scans remained queued at that checkpoint. Current receiving head `372a6539`
receives #202 and preserves all four canary and 11 incoming compiler/trust
blobs. Require new-head protected acceptance, diagnostic, offline scans
and exact producer/consumers before integration.
[Stacked draft #223](https://github.com/edithatogo/CallTrack/pull/223)
reuses the existing Strict Compose debug build for selected lifecycle
and callback consumers, preserves both manual standalone workflows,
and makes the existing required slice context fail closed on missing
or failed selected qualification. It retains the independent hosted UI
and benchmark check. Six focused selector/aggregate tests passed on
local Python 3.13.5; exact blobs match, hosted lint and host qualification
passed. [Stacked run 47652462654](https://github.com/edithatogo/CallTrack/actions/runs/47652462654)
passed producer, both native consumers, aggregate slice and the hosted UI
on `b9597489`; all three build receipts matched SHA-256
`476053da9f8fdd52593e043103e28d8377958674261a229945f7aac406bec724`.
The aggregate now creates and verifies the repo-local Python environment,
with a focused static RED/GREEN regression. Receiving head `e8a80ee6`
preserves all seven child blobs and receives Kotlin 2.5 through #220.
Managed CodeQL and the independent compatibility diagnostic need the
main-target candidate; do not equate stacked green checks with promotion.
Do not merge #223 into the unprotected feature branch; first receive #220
into main, retarget and requalify. No existing workflow has been replaced. Documentation-only native test reuse requires a previously
accepted baseline and exact build/harness input equivalence; no path-only
skip or successful placeholder has been introduced.

The strict weekly audit retains full lint reports on failures. Include its
workflow definition in the main-push path filter so an audit-only maintenance
change triggers the audit without waiting for its weekly schedule. Two local
host regressions demonstrate the missing-trigger RED and corrected GREEN;
the full receiving host suite and actual main audit/report remain required.

### Receiving-main and infrastructure checkpoint — 7 December 2026

[#224](https://github.com/edithatogo/CallTrack/pull/224) updated sha2 to
0.11.3 in the retained Rust prototype and merged at `b31738006dc86b7671dc338a71710672044a9810`.
The Kotlin 2.5 receiving-main independent diagnostic on `e68aa56f`
([run 47657859236](https://github.com/edithatogo/CallTrack/actions/runs/47657859236),
artifact 15991357773) passed, with verified SHA-256
`dbf53bef404183c253968f412447b310f5cc1a995cc1588fe2a364ec52ca6230`,
153/153 production sources, no missing tracked sources, zero findings
and warning/error notifications, verified repository-local Python 3.15.2.
Managed analysis, Strict Compose, lifecycle, callback, offline security,
strict freshness and the [complete hosted UI/benchmark run](https://github.com/edithatogo/CallTrack/actions/runs/47657859356)
passed on that revision. New receiving-main checks on #224 remain distinct.

The [strict audit](https://github.com/edithatogo/CallTrack/actions/runs/47657859266)
passed and retained all five reports in artifact 15991078883 (verified
SHA-256 `3e7579752e9ce85e8bfe310f48dcfd7d349ec995fa104275441877c6ddf145dc`):
zero errors/warnings and two ComposeReadOnlyComposable hints. This is
current Android lint freshness evidence, not universal dependency currency.
Keep this PR's workflow-change trigger correction and exact tested guard.

[#227](https://github.com/edithatogo/CallTrack/pull/227) at `6e484777e3243500be5e8542c3734ef59b106eb9`
reuses the verified dependency-artifact cache in the independent diagnostic
and permits a bounded retry only of catalog configuration on matching Maven
Central HTTP 429. Prior head `252ff870` restored the main key and passed
both catalog checks and full independent analysis; artifact 15993095083
matches SHA-256
`9dfdb55a9e0123dcec94d221170811369d8e1e6799977d1f896c1c07bbac18dc`.
Actual hosted rate-limit retry branch remains unobserved; focused fault
injection passed. The old Scorecard HTTP 502 is infrastructure evidence,
not an accepted check or vulnerability. Current head needs receiving checks.
[#226](https://github.com/edithatogo/CallTrack/pull/226) has merged at `d279baf3`.
[#227](https://github.com/edithatogo/CallTrack/pull/227) now receives main
`210e3241` at `f89725783a7479811254e3a425ee4ae8d34e3ed0`, preserving its three non-workflow
blobs exactly and applying the received Harden-Runner pin to the compatibility
workflow. #222 is stacked on #227; its weekly trigger change, existing tests
and Track 32 plan are retained. The stack must receive main serially and
requalify exact heads, including the independent compatibility diagnostic and
offline events; no merge into the unprotected parent branch.

[#220](https://github.com/edithatogo/CallTrack/pull/220) on `372a6539`
passed independent diagnostic retry; native LOW_MEMORY failures remain
recorded. The full producer/dependent retry then failed during the
pinned Robolectric SDK download (HTTP 429). Its new head `de4d4e358040739c50835ae1c106e38cf2114c80`
receives #224 and restores the same exact-key dependency cache before the
unchanged producer build. The static cache contract reproduced missing-cache
RED and passed after insertion; the hosted regression and actual handoff
remain necessary. [#223](https://github.com/edithatogo/CallTrack/pull/223)
on earlier `e8a80ee6` passed the consolidated producer, both consumers,
aggregate and hosted UI with Kotlin 2.5; current stack `432636c14480034efb36f29417c9de3224b65fd1`
receives the revised canary prerequisite. Keep the independent required
hosted UI/CodeQL checks, both offline scan events and the main-target
diagnostic. No premature promotion or causal CI speed estimate.

[#201](https://github.com/edithatogo/CallTrack/pull/201) at `1da142951228ff7d43275d85bfedf5066b504a8b`
receives #224 and corrects the isolated published-library test's actual
released WorkManager 2.12.0 API and test-only Room 2.7.0 compile dependency.
The observed build failures are not an experimental RED. Preserve production
Room 3.0.3 and trust metadata, the intact control and both desired-state
regressions, and the original failing app-level test. #219 retains the
separate macOS ARM64 signing receipt gate. #228 restores the retained
Compose prototype under separate qualification; no production adoption.
All four execution issues stay open.

### Governance and integration checkpoint — 7 December 2026

[#230](https://github.com/edithatogo/CallTrack/pull/230) merged at
`210e324121ad23006785dc1627c6264ca2e68ba9` after #226 exposed a pending
Renovate release-age status that was not enforced by the merge queue. Its
[qualification record](tracks/kotlin_20261020/codeql-renovate-qualification-20261207.md)
remains authoritative for activation: verify the trusted default-branch
workflow's narrow event policy and real exact-head status enforcement
before requiring its check or resuming Merget. No queue/protection setting
is changed by this reconciliation. #228 is merged at `99d42282` and retains
the separate prototype boundary. Upstream stable CodeQL remains 2.27.6;
the Kotlin 2.5 nightly experiment failed extraction (54 errors, including
28 production) despite observing 309 tracked sources. Preserve the bounded
analysis-only 2.4.21 profile and 13 December UTC expiry; a newer official
bundle must qualify exact compilation, extraction and existing gates. No
extension or scanner exemption is implied. #201's published-library control
passed while the retained valid content-job schedule timestamp regressed
from 2000 to -1 in the minimal reproduction; the full recovery gate also
failed. Keep #201 and #219 independent of the engineering stacks. Release
acceptance and all four execution owners remain open.

The #222 follow-up strengthens the independent diagnostic's SARIF acceptance
without modifying the compiler selection, expiry, query coverage or managed gate.
The previous zero-findings predicate accepted five synthetic incomplete or
failed reports (missing/failed invocation, configuration error, absent
compiler telemetry and absent results). Require successful invocations,
explicit results, both notification classes and actual extractor-reported
CodeQL/Kotlin versions. Seven focused local Python 3.13.5 tests pass. The
independently rehashed prior artifact 15993095083 also passes the stricter
validator: actual CodeQL 2.27.6, Kotlin 2.4.21, zero findings and zero warning/error
notifications. This validates report-format compatibility, not equivalence to
Kotlin 2.5 or new hosted qualification. Preserve raw extraction telemetry; do
not infer that all internal diagnostic severities denote extraction errors.
Use current #222 receiving qualification after #227 merges.

### Receiving checkpoint — 8 December 2026

[#220](https://github.com/edithatogo/CallTrack/pull/220) merged at
`5c230da3e833f66d657ef49817b44f95385dd70a`; [#223](https://github.com/edithatogo/CallTrack/pull/223)
followed at `2fb3d72b870124aedbfc8c07a98662f8ca010e63`. The latter's
[receiving candidate](https://github.com/edithatogo/CallTrack/actions/runs/48042436061)
passed the build, both native recovery consumers and the fail-closed `slice`
aggregate; its independent [hosted UI and benchmark](https://github.com/edithatogo/CallTrack/actions/runs/48042436116)
also passed. The candidate and merged trees matched, and both candidate offline
events and the actual [main offline event](https://github.com/edithatogo/CallTrack/actions/runs/48048723467)
passed. Its separate post-merge [recovery](https://github.com/edithatogo/CallTrack/actions/runs/48048722812)
and [hosted UI](https://github.com/edithatogo/CallTrack/actions/runs/48048722818)
checks passed on the actual main commit.

[#227](https://github.com/edithatogo/CallTrack/pull/227) merged next at
`321c20838b5280e886fd68d8180b2cd34649ad47`; its receiving tree matched
the merged tree. Both exact-event offline scans, native recovery, hosted UI,
CodeQL and independent diagnostic passed on the receiving candidate. The
diagnostic's SARIF from [run 48049037468](https://github.com/edithatogo/CallTrack/actions/runs/48049037468)
also passed #222's stricter validator with CodeQL 2.27.6 and analysis Kotlin
2.4.21. Actual #227 post-merge main checks remain separate evidence.

The repository now requires 14 app-pinned contexts, including the trusted
`renovate/stability-days` guard; strict up-to-date and administrator enforcement
remain enabled. Ordinary PR checks passed, while a real Renovate pending-to-success
transition still needs observation. The owner chose normal protected GitHub
merges and requested Merget removal. Its queue is paused, but removing its app
installation remains outstanding because the current CLI token cannot manage it.
Do not infer app removal from a successful GitHub merge.

The read-only conflict observer's PR-target wakeup is blocked by the existing
Actions event policy; its push and workflow-completion wakeups still run. An
unprivileged `pull_request` trial reached the pinned central renderer, but
[failed](https://github.com/edithatogo/CallTrack/actions/runs/48054991501)
because that renderer does not accept this event. Restore the immediate PR
wakeup only after the shared renderer supports and qualifies the unprivileged
event, or after a separately reviewed policy decision. The event policy and
acceptance gates remain unchanged.

At that checkpoint, [#219](https://github.com/edithatogo/CallTrack/pull/219)
was a separate draft.
Its synthetic same-hybrid-signer downgrade check passed; the v4 incremental
installation check failed. [Google documents](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)
that quantum-ready hybrid signatures are incompatible with APK v4 signing.
Do not mark the v4, managed rollout or release-signing qualifications complete.

### Current execution checkpoint — 9 December 2026

Receiving main `b4e28164c965a412a2cfd6b5152a7c9c6ae3a224` contains both former engineering stacks,
#232–#236 and the partial #219 signing result. Keep the seven accepted
development baseline tracks distinct from their post-release extensions.
The [execution matrix](product-roadmap-android17.md#post-release-execution--9-december-2026)
links all four current owner issues. #201 retains six upstream regression
controls; the last published library and app-level failures remain open.
#237's aligned compiler candidate passed the managed and independent
CodeQL checks, source-bound build and both recovery consumers, but
failed strict freshness (three findings) and both hosted UI download
attempts (HTTP 429). Its two offline scans remain outstanding. Preserve
the current main profile expiry and all required gates. The post-release
overview, selected-call receipt counts and recorded-interval calculation
are a separate candidate increment; no accepted release evidence yet.
Do not stack either unresolved experiment under the product increment.
The existing frozen signed release remains selected, with zero accepted
operational intervals. See #205–#208 for their current owner records.

## Deferred: no active implementation or automatic CI

- [ ] **Track 15 — Kotlin Multiplatform shared core**: [Deferral](tracks/shared_core_20261021/deferral.md)
- [ ] **Track 16 — macOS companion**: [Deferral](tracks/macos_companion_20261021/deferral.md)
- [ ] **Track 17 — Compose Multiplatform shared UI**: [Deferral](tracks/shared_ui_20261021/deferral.md)
- [x] **Track 18 — Rust component evaluation**: [Track](tracks/rust_component_20261021/index.md) — production Rust previously deferred.
- [ ] **Track 19 — Consolidated cross-platform qualification**: [Deferral](tracks/cross_platform_20261021/deferral.md)
- [ ] **Track 20 — iOS companion**: [Deferral](tracks/ios_companion_20261021/deferral.md)

Completed baseline/parity/python research and historical Android 26/33/36 evidence remain in [archive](archive/index.md). Older Android versions are *not supported targets* in active CI; their schema upgrade fixtures still protect existing user data. Python runtime selection comes from `.python-version`, not copied prose.

**Evidence discipline:** link exact immutable historical receipts or Actions run artifact, identify source SHA and test command, and keep one current checkpoint per accepted change. Do not replicate large JSON test logs as a second mutable evidence copy.
