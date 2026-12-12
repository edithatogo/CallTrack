# Android 17 trigger and adaptive observations

These checks use synthetic fixtures and a debug-only WorkManager probe. They do
not turn on automatic call delivery or close the production, physical-provider,
cloud, accessibility, recovery or release gates. [PR #201](https://github.com/edithatogo/CallTrack/pull/201)
subsequently merged the source-derived WorkManager correction after hosted
process-recovery and retry qualification. The [qualification record](workmanager-reconciliation-regression.md)
retains the earlier failures and later evidence. Production triggers remain off.

## Process death after earlier work

The standalone shell-driven process-death comparison passed once on each of a
local Android 17 emulator and a [fresh hosted emulator](https://github.com/edithatogo/CallTrack/actions/runs/47383160695).
The full [hosted settings suite](https://github.com/edithatogo/CallTrack/actions/runs/47387604204)
failed after earlier synthetic WorkManager requests. The app process was cached,
then killed and confirmed absent; its registered job survived, one tagged call
was inserted, and a new app process appeared. A replacement job remained pending
for another content change. Scoped fixture and package cleanup passed. An
independent local run with the same two earlier completed probe requests reproduced
that failure. A [focused hosted comparison](https://github.com/edithatogo/CallTrack/actions/runs/47391684366)
also reproduced it after those two requests and verified cleanup. A
fresh-work-database pass does not qualify this sequence.

A local debug-logging reproduction captured the test app's WorkManager database
before the kill: two completed requests still had system-job mappings, alongside
the enqueued trigger. After restart, the log showed `onStartJob`, job
reconciliation, rescheduling of the same request, `onStopJob`, and a replacement
job. The after snapshot still had the two completed mappings and the trigger was
`ENQUEUED` under a new system job ID. Inspection of the official
[WorkManager 2.12.0 source archive](https://dl.google.com/dl/android/maven2/androidx/work/work-runtime/2.12.0/work-runtime-2.12.0-sources.jar)
shows reconciliation compares stored work IDs to pending system jobs and marks
all mapped IDs for scheduling when one is missing. Together these observations
strongly suggest a reconciliation race involving retained completed-work mappings;
they do not establish every triggering condition or an upstream fix.

Do not depend on one notification surviving this sequence or prune other work
history to make the test pass. At this checkpoint, a tested recovery design and
the unchanged hosted process, accessibility and recovery checks were still
needed. The existing periodic scan and durable per-calendar protections stay in
place. Real calling-app provider notifications remain a separate qualification.

A separate local reboot exploration passed after allowing Android's package-state
write to settle and verifying an unlocked user and non-stopped app. It does not
close the production reboot gate. [PR #201](https://github.com/edithatogo/CallTrack/pull/201)
links the earlier failures, standalone comparison and cleanup details.

## Earlier diagnostic and reboot receipts

On the dedicated Android 17 ARM64 emulator, a synthetic call-history request
was registered before a reboot. The final exploratory run allowed Android's
package-state write to settle, then confirmed the app was not stopped and the
user was unlocked after reboot. A WorkManager job reappeared; a tagged synthetic
call-log insertion was followed by the exact request reporting `SUCCEEDED` and
the CallLog authority. Cleanup removed the fixture and packages. The earlier
immediate-reboot attempts did not establish a regression: one had not confirmed
user unlock, and another found the fresh app stopped after reboot.

The debug app and test APKs were built from Android source at `6a95475`; their
SHA-256 values were `a8fa50d279363ebf7c91c3af149b652d1be878feed1c76a45a4d1232c30d1339`
and `118debc41b4f9034cf66ff94f38743ce764586514df24604481654b5927133f6`.
The local exploratory runner and private receipt are retained in this
qualification workspace; their SHA-256 values are
`25991a81d1844f68a03c69907f7b35089aa972d5829732a0fb8cb331b52c7594`
and `bc21c74f98bf1405dc3bfc55a080be31bea535c39f95b7d7a946787b5d163a2d`.
This local result is not the protected hosted reboot gate.

The [initial hosted failure](https://github.com/edithatogo/CallTrack/actions/runs/47370603843), [separate hosted diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/47376841728) and [debug-logging diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/47381689344) remain part of the failure history. The earlier instrumentation-interference hypothesis is superseded by the later shell-driven reproduction after completed work. None of these results proves a production fix.

## Matched native comparison reviewed on 6 December 2026

The [diagnostic comparison](https://github.com/edithatogo/CallTrack/actions/runs/47599378877)
at `c6dcd3f2a411a82296a08ade1dbe243724976c64` completed both arms. Each used a
fresh API 37 emulator, ran the same two earlier completed WorkManager requests,
and then drove one tagged call-history change after killing the cached app.
Both arms used the same debug-only eager WorkManager initialization and disjoint
job-ID ranges. These configuration differences from the protected suite remain
explicit; the comparison does not replace that suite.

| Arm | Hosted result | Receipt outcome |
| --- | --- | --- |
| [WorkManager](https://github.com/edithatogo/CallTrack/actions/runs/47599378877/job/145923824999) | Failed | The original process was absent, the fixture was inserted exactly once, and a new process appeared. The system job changed from ID 2 to ID 3 and remained pending until `Triggered job did not settle after process death`. |
| [Native JobScheduler control](https://github.com/edithatogo/CallTrack/actions/runs/47599378877/job/145923824702) | Passed | The registered namespaced job survived the kill. One tagged fixture woke a new process; verification read the exact probe UUID with the CallLog authority observed, and confirmed no pending native job. |

Both receipts verified scoped fixture cleanup and package removal. Their build
receipts reported exit code 0 and unchanged inputs; all 394 input hashes in each
archive were independently checked against the diagnostic commit. Downloaded
archive SHA-256 values matched GitHub's artifact digests:

- [WorkManager artifact 15967350159](https://github.com/edithatogo/CallTrack/actions/runs/47599378877/artifacts/15967350159):
  `57bf0faeaa602c4c3701f47b43794d80da0a92bb2e8b39075a5a1935c46e9b21`.
- [Native artifact 15966334665](https://github.com/edithatogo/CallTrack/actions/runs/47599378877/artifacts/15966334665):
  `653a34c615c3cc58fb503fe7a8cc33ba4dc7c40047106a1cb2eccbb54dd90b66`.

This is differential evidence that the platform can deliver the synthetic
content change across process death while this WorkManager configuration fails.
It strengthens the startup-reconciliation hypothesis without proving its full
mechanism or qualifying a replacement scheduler. The official
[WorkManager release notes](https://developer.android.com/jetpack/androidx/releases/work),
checked on 6 December, still list 2.12.0 as the latest stable release.

The next bounded investigation is a minimal reproduction of retained completed
work mappings and startup reconciliation, preserving the same cold-start and
exact-request assertions. Any candidate correction must pass the original full
hosted suite. Do not prune unrelated work history, weaken the timeout or result
assertions, retry unchanged failing inputs, or promote the native control to
production. [Issue #206](https://github.com/edithatogo/CallTrack/issues/206) and
PR #201 remain open; periodic recovery remains authoritative.

The subsequent [full protected run](https://github.com/edithatogo/CallTrack/actions/runs/47637789173/job/146044886431)
at `6e109e6ef08cc82a51ec0789dc53c3dd935c2128` reproduced the same process-death
timeout. Build, Room-schema binding and emulator setup passed. The settings
receipt confirms fixture cleanup and package removal; subsequent suites and
benchmarks were not accepted. All 392 build-input hashes in
[artifact 15983726079](https://github.com/edithatogo/CallTrack/actions/runs/47637789173/artifacts/15983726079)
matched that source; the archive SHA-256 was
`4cceb85be24f8d889555dc07fb28bd1c6e20bedfd27a0655294c93fae6ec06c8`.

## Adaptive emulator checks

The component-level adaptive record test passed with accessibility checks at
320 × 480 dp and 1200 × 850 dp. At both sizes, the real Journal navigation and
synthetic saved-annotation create, edit, cancel, recreation and deletion journeys
also passed without call or calendar permission. Distinct screenshots matched the
selected display dimensions. The emulator display was restored and the disposable
app packages were removed.

An isolated Android 17.2 foldable emulator then reported closed, half-open and
open postures with hinge angles of 15°, 90° and 165°. The adaptive component,
Journal and annotation selectors passed in each posture; the component selector
enabled accessibility checks. The platform-reported screenshot surface remained
1768 × 2208 pixels in all three states. These tests therefore do not establish
outer-display resizing, hinge occlusion, transitions during editing, predictive
Back cancellation, desktop-window behavior or physical-foldable acceptance.

The local emulator runs used app and instrumentation APKs built from the source
at PR #201 head `382e730f00119ac93c4c07e5ffd08fc84ab8ad53`, with SHA-256 values
`1e884889612de73d70ff647b7e3596392f7bfbb8095793c2ddb197bf5daa16e4` and
`a7bcc3f9e79c1dd050c5ebacdcab8bca095eea05122acbdcd777b4115b5983c4` respectively.
Source-bound receipts and screenshots remain in the private qualification
workspace; the PR description records the publicly shareable outcomes.

## Upstream regression preparation

The full [receiving-head run 47643780326](https://github.com/edithatogo/CallTrack/actions/runs/47643780326/job/146063911263)
on `395141b4` reproduced the process-death timeout and verified fixture
cleanup and package removal. The [test-only upstream proposal](workmanager-reconciliation-regression.md)
contains two desired-behaviour regression cases for the pinned AndroidX
JobSchedulerNamespaceTest. They distinguish retained terminal mappings
from missing unfinished jobs and preserve the valid content-trigger job
and its schedule timestamp. No actual library test result or correction
is claimed. Receive accepted main `cd500eb9e2d768039d48bd218f68d9c026f17737` without changing the
existing app-level test assertions.

The [direct published-library diagnostic](workmanager-reconciliation-regression.md#direct-published-library-diagnostic--7-december-2026) adds an isolated API 37 reproduction of the actual reconcile method, with a control and both desired-state regressions. Execution is pending. Original app-level recovery and production trigger-off boundary remain unchanged.
