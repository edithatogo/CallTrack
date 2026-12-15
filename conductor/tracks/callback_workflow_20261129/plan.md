# Plan: Callback queue and reminders

The callback candidate at `bb54c6c3` passed its recorded Android checks,
including the shared notes Cancel-after-pause correction from `bc227efa`, through
portability `6e608325`. The qualified source merged through PR #162 with its exact tree preserved,
as recorded below. The normal Android 17 emulator restart check passed, and physical notification
delivery and saved-queue tap-through passed on 2026-12-12 on the signed
`c2219dd1` candidate. Autonomous timing and release qualification remain open
with Track 5. The later crash-window candidates have separate hosted results
recorded below.

[Track 32](../android17_frontier_20261130/plan.md) plans selective contact
picker entry and additional reminder diagnostics using this queue and its gates.

- [x] Define callback identity, revision, due instant/timezone, reminder policy and permission-denied behavior.
- [x] Integrate durable queue and Navigation 3 UI using authored notes, Room and StateFlow.
- [x] Implement opt-in generic notifications, deferrable WorkManager work and reviewed dialer handoff.
- [x] Preserve durable success across cancellation failures; retain completed/off cleanup without reactivation and failed deletions until cancellation is confirmed.
- [x] Retain the actual schema-1 JSON with [Track 28 provenance](../../archive/call_annotations_20261129/plan.md#initial-schema-provenance).
- [x] Qualify schema-1-to-2 migration, retention, cancellation/post races, denied permissions, source-independent navigation and native accessibility at the accepted `bb54c6c3` source.
- [x] Retain the actual generated schema 2 with verified source/build provenance below.
- [x] Record the accepted `bb54c6c3` Android build, lint, 225 JVM tests and all eight callback native methods with immutable source and artifact binding.
- [x] Qualify the shared notes lifecycle correction at `bb54c6c3` through its fresh exact-head Android, privacy and full native gates.
- [x] Merge the qualified increment through PR #162 with the accepted source tree unchanged.
- [x] Add a native gate for saved-queue persistence and withdrawal of delete approval across actual app-process death, using the existing separate-process runner.
- [x] Verify reminder rescheduling and notification delivery after a normal Android 17 emulator restart, before reopening CallTrack.
- [x] Record native process-death recovery in the reminder scheduling and delivery crash windows, including the interval between notification submission and the durable marker, on the source-bound hosted candidate below.
- [x] Verify physical notification delivery and navigation to the saved queue using a synthetic callback with no number.

## Additional process-persistence gate

`CallbackProcessRecoveryTest` in
`app/src/androidTest/kotlin/com/markobl/calllogsync/slice/CallbackProcessRecoveryTest.kt`
adds one journey to the protected settings harness, `scripts/qualify_parity_ui.py`.
It saves a token-owned callback through the native UI with reminders off, no
number and no annotation link while call-log, calendar and notification permissions
are denied. The completed-save boundary requires both the enabled Add action and
successful-save feedback before a fresh, closed Room snapshot is taken.

With a delete review still unconfirmed, the existing `ProcessRecoveryRunner`
backgrounds the main app, waits for Android to retain its stopped state, kills its
PID and returns the original task in a different app process. The separate test
driver survives. The journey requires the saved row and complete durable record
to be unchanged, no restored delete approval or editor, and unchanged denied
permissions. Cleanup requires a new explicit delete review; the failure fallback
is limited to this token's reminder-disabled, number-free, unlinked record.
The driver opens and closes Room for each observation and never initializes the
production callback coordinator or WorkManager.

The accompanying host regression verifies the runner and permission ordering.
This gate is additional to the accepted `bb54c6c3` evidence below; its execution
results are retained with the immutable source and artifact of the introducing
PR. This check covers the saved queue and withdrawal of delete confirmation
after process death. The reboot test below covers reminder rescheduling and
notification delivery on the emulator.

## Evidence

Use the [accepted native checkpoint](native-checkpoint.json) and the
[shared callback checkpoint](../../product-roadmap-android17.md#callback-recovery-candidate--track-30).
Each result is bound to its immutable source and retained artifact. Prior local
results and earlier failed runs retain their recorded scope. Existing Android,
migration and release gates remain intact.

### Physical notification delivery — 12 December 2026

On 12 December 2026 the frozen signed `c2219dd1` (`v0.1.0`) APK
(`2ff002382429a1d83be8babfc3f1c46eaa5c62a4d094a1b7bda53ca0934d063c`, owner
signer `8afa1f6256d889f24e63233c8e982980c152cc690ba49fc873df63d46839c669`) was
updated in place on a physical Android 17 (SDK 37.2, `arm64-v8a`) handset. After
user-granted `POST_NOTIFICATIONS` through the Android permission dialog, a
synthetic callback with no phone number and no annotation link was saved and
CallTrack was backgrounded via Home. Normal Android scheduling delivered one
generic `PRIVATE` reminder notification on `calltrack.callbacks.v1` one second
after due time; tapping the notification opened the saved Callback queue and
dismissed the notification, and explicit delete confirmation returned the queue
to zero callbacks.

The private receipt is at
`.local/release-evidence/physical-session-20261212/track30-physical-receipt.json`.

### Crash-window candidate on Android 17

[Hosted run 46505850163](https://github.com/edithatogo/CallTrack/actions/runs/46505850163)
passed the saved, scheduled and submitted-before-marker process-death cases at
PR #188 head `4146bfa5e956558ed0c5d27c92917fa14a902329`.
The [retained synthetic artifact](https://github.com/edithatogo/CallTrack/actions/runs/46505850163/artifacts/15421850500)
contains the source/APK, checkpoint, process and cleanup receipts. Its archive
SHA-256 is `bf3aee9def8ee706f46a2c795db75935fe5882921a6e8b4c52b362fc968b2595`.
The separate workflow repeats the unchanged harness on the integrating source.
This controlled replay does not qualify autonomous worker timing or physical
notification delivery. The earlier [development checkpoint](crash-window-checkpoint.json)
records the preceding state before native execution.

The [integrating run 46514959843](https://github.com/edithatogo/CallTrack/actions/runs/46514959843)
passed all three cases at PR #188 head `1fb692f80cd98e528115b07bcedfbe57f65900c5`.
Its [synthetic artifact](https://github.com/edithatogo/CallTrack/actions/runs/46514959843/artifacts/15425767113)
has SHA-256 `ba87aad6da14c5f96b9ccb744142b545257b83aa656ceec88012cd25099c1e69`;
all 326 build inputs matched that source, both test packages were removed and
each original process was gone before recovery. It merged with the same tree as
`0c2cc14f37c1e04c5ccfac053117283496f09c23`. The [main run](https://github.com/edithatogo/CallTrack/actions/runs/46532083942)
passed on attempt 2; attempt 1 failed before test execution on a Maven HTTP 429.
The controlled replay does not qualify autonomous timing or physical delivery.

### Emulator reboot and reminder delivery

On 30 November 2026 the signed `a2c7a8a2` candidate on the Android 17 ARM64
emulator delivered one generic private reminder before CallTrack reopened after
a normal restart from Android's power menu. The test observed it four seconds
after the saved due time. Tapping the notification opened the saved callback
queue and dismissed the notification. Call-log and calendar permissions were
denied throughout. The test removed the synthetic callback.

The private source-bound receipt is at
`~/.codex/native-evidence/calltrack/callback-reboot-20261130.idri6y/qualification.json`.

An earlier ADB reboot after killing the background process also restored the
pending WorkManager job. Android placed this guest's fresh install in its Never
standby bucket and held delivery until CallTrack reopened. It then delivered one
reminder, and completing that callback removed the notification.

### Accepted callback candidate

[Hosted run 46286707119](https://github.com/edithatogo/CallTrack/actions/runs/46286707119)
qualified source `bb54c6c3b326a60bc59e4947cb8404398f7e0fb0` and tree
`eaf4d29a9378b72f557348a841e2be828b6fb039`.
[Artifact 15320782669](https://github.com/edithatogo/CallTrack/actions/runs/46286707119/artifacts/15320782669)
was verified against all 276 immutable source hashes and the complete input-key
set. It records unchanged inputs, both debug APK builds, clean lint and 225
passing JVM cases, including all 23 callback tests and 10 notes ViewModel cases,
with no failures, errors or skips.

All four native suites passed: 79 of 79 method invocations, including all eight
callback methods. These establish queue navigation/recreation without provider
permissions; annotation ownership and the explicit successful-save boundary;
2× text, RTL, native IME and accessibility; the actual preserving schema-1-to-2
Room migration, note deletion independence and database reopen; completed
cleanup across reopen without reactivation; notification denial; generic private
notifications with stable identity and exact cancellation; and due delivery
through WorkManager followed by completion cancellation. The corrected notes
recreation-with-editor → Cancel → retained-row sequence also passed; its three
application/test input blobs match reviewed notes source `bc227efa`.

All 199 retained UI files, including 99 PNGs, match their hashes and sizes.
Every suite verifies fixture cleanup, package removal, emulator restoration and
the app/test APK receipt bindings. All four generated Room schema outputs match
the earlier accepted outputs, and both tracked authored schemas remain
byte-identical after the build. The generated-output receipt binds to the build
receipt and all five generating input hashes match the retained provenance.
Strict Compose, CodeQL, privacy/secrets, security, fuzz, Scorecard and build
qualification also passed. The hosted benchmark smoke step passed without
establishing physical-device performance.

The [native checkpoint](native-checkpoint.json) retains the exact method names,
artifact/build hashes, schema identities, generating inputs and remaining gates.
This hosted run covered activity recreation, Room reopen and emulator
notifications. The later reboot test above used the signed candidate. Native
reminder crash-window, physical notification, private provider account/route
and signed-release qualification remain open.

The [earlier accepted checkpoint](https://github.com/edithatogo/CallTrack/blob/bb54c6c3b326a60bc59e4947cb8404398f7e0fb0/conductor/tracks/callback_workflow_20261129/native-checkpoint.json)
preserves the `7d70b63d` result: 224 JVM tests and all eight callback native
methods. The fresh result above additionally qualifies the reviewed notes
lifecycle correction; it does not relabel an earlier failure.

### Shared notes successor

A subsequent review of shared notes identified the Cancel-after-pause list-reload
path. The reviewed correction in
[`bc227efa`](https://github.com/edithatogo/CallTrack/commit/bc227efa6a30333b970d74583c9f320288559a7e)
arrives through the real merge of portability
[`6e608325`](https://github.com/edithatogo/CallTrack/commit/6e6083254e92db51638a90edffa0a1dafd47808c).
Its focused JVM/native regressions accompany the change. Callback runtime,
callback tests and authored schemas are unchanged. The successor `bb54c6c3`
passed the fresh qualification recorded above. The dependency sequence
**#158 notes → #159 portability → #162 callbacks** is complete.

### Confirmed merge

[PR #162](https://github.com/edithatogo/CallTrack/pull/162) merged at
`2026-11-29T17:41:33Z` through the normal protected merge commit
[`d69ad8c6`](https://github.com/edithatogo/CallTrack/commit/d69ad8c6e94430286fa228d8a12cfe58b2dfde78).
The actual tree `eaf4d29a9378b72f557348a841e2be828b6fb039` equals the qualified
`bb54c6c3` tree. Its parents retain the accepted portability history and callback
head; their exact identities are recorded in the native checkpoint. The callback
source tree matched the accepted candidate. At the merge, the physical,
reboot/process-death, account/route and release gates were open.

### Schema 2 provenance and remaining native acceptance

This subsection preserves the initial schema-retention record, when migration
acceptance was still pending. The later accepted run above supplies that proof.

[Hosted run 46273014512](https://github.com/edithatogo/CallTrack/actions/runs/46273014512)
generated the actual schema 2 for source
`0b24ccec3d715b4567e6950df0912cf74b1d96e7`.
[Artifact 15315814359](https://github.com/edithatogo/CallTrack/actions/runs/46273014512/artifacts/15315814359)
retains the generated schema, build/output receipts and native evidence. All 275
source inputs and the complete input-key set were verified, as were the schema
and build-receipt hashes, native APK receipt binding and all 40 retained UI files.
The [compact provenance record](schema2-provenance.json) holds exact source,
artifact, raw/normalized schema hashes and the unchanged generating inputs.

The checked-in schema differs from the compiler output only by the terminal LF
required by hooks. Parsed JSON and the generated Room identity
`a2f986b4cea38efdc780eff5afac6d5c` are unchanged. Existing schema 1 retains its
previous recorded digest. The identity was not authored or inferred manually.

That source passed 224 JVM tests, both debug APK builds and lint. Native callback
queue navigation/recreation passed, then the annotation-linked callback fixture
observed `RETRY` after waiting only for row appearance. That wait did not establish
completed save; the artifact does not show whether cleanup was still running or
had failed. The corrected fixture waits for the enabled queue action, asserts
the explicit successful-save status, then preserves every
existing ownership, no-number, opt-out, `OFF`, reopen and permission assertion.
It also captures the save boundary even on failure. The remaining callback
methods, including the actual preserving migration, were not reached; fixture
cleanup and package removal were verified. Those changed fixture/schema inputs
required fresh qualification, which the later `7d70b63d` run supplied. The shared
notes successor subsequently passed its own fresh qualification at `bb54c6c3`,
as recorded above. Final combined routing and the remaining release gates retain
their separate scope.
