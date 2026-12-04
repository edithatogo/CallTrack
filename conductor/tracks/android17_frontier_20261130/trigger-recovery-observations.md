# Android 17 trigger and adaptive observations

These checks use synthetic fixtures and a debug-only WorkManager probe. They do
not turn on automatic call delivery or close the production, physical-provider,
cloud, accessibility, recovery or release gates. [PR #201](https://github.com/edithatogo/CallTrack/pull/201)
retains the proposed process-recovery test as a draft while its hosted gate fails.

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
history to make the test pass. The next increment needs a supported, tested
recovery design and the unchanged hosted process, accessibility and recovery
checks. The existing periodic scan and durable per-calendar protections stay in
place. Real calling-app provider notifications remain a separate qualification.

A separate local reboot exploration passed after allowing Android's package-state
write to settle and verifying an unlocked user and non-stopped app. It does not
close the production reboot gate. The [draft PR](https://github.com/edithatogo/CallTrack/pull/201)
links the earlier failures, standalone comparison and cleanup details.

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
