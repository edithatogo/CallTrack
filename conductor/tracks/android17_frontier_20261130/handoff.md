# Track 32 integrator handoff

## Android 17 qualification repair — 12 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns the isolated worktree
`/Users/doughnut/.codex/worktrees/8158/calltrack` on
`codex/release-native-repair-244-20261212` from PR #244 at `1060c0cf`.
Scope covers Journal shortcut and Handoff dispatch, native regression tests,
the lifecycle CI guest and its host checks. For local verification, `5ad1f97d`
combines the native changes through `9dfdf359` (including PR #244 at `7584afc5`)
with the [CodeQL fixes](../kotlin_20261020/active-migration-handoff.md) at
`00c4fb2e` based on the merged PR #245.
The original checkout and its running emulator remain with their current owner.
No release APK or account settings are changed by the repair.
The owner assigned PRs #244 and #245 to this chat at the handoff.
PR #245 had already merged, so #244 carries the follow-up correction.

In the [lifecycle failure](https://github.com/edithatogo/CallTrack/actions/runs/48956957835/job/150582618309),
the 4,096 MB guest reported a low-memory exit during the first receipt check
after the provider returned one event. The aggregate correctly failed.
The protected job, manual lifecycle job and shared-build canary now request
the same 6,144 MB as hosted UI and record host and guest memory. All receipt,
reboot, offline, Doze, recovery and cleanup assertions remain required.
The workflow regression failed on all three former launches and passed after
the change. Actionlint 1.7.12 and 414 host tests passed with the worktree's
selected CPython 3.15.2. Hosted acceptance requires a fresh native run.

The [hosted shortcut failure](https://github.com/edithatogo/CallTrack/actions/runs/48956957837/job/150577176052)
also reproduced locally at `1060c0cf` during recreation. After incorporating
`5489c972`, `0f6eb517` keeps the original launch intent and passes only a
payload-free Journal destination to new-intent listeners. The native test
checks both identities and no longer repairs the launch intent during teardown.
The focused `shortcuts` suite on API 37.2 (16 KiB pages) passed all four
selectors before provider grants, with package removal and emulator restoration
verified. Its receipt is separate from the full settings suite. Cross-device
Handoff and release acceptance remain open.

The integrated build passed Android lint, packaging and assembly. It reused
the same 407 passing JVM tests and produced identical debug and instrumentation
APKs. Their SHA-256 digests are
`3505623f8d16f04b5156311b82887f5084aa0066381185dfa545cd2fb02ad53c` and
`ffe8326c19e75ac8f0e4ea70044b8c98410bdab3b09ecc92a4961024ac8fb43b`.
The four changed workflows passed actionlint, and all 417 host tests passed.
The workspace retains the receipts under `.local/acceptance-244/`.

On the two-core Play Store image, the first lifecycle run passed held-process
recovery and observed a new boot ID. Only three events appeared during the
180-second post-boot window. Three system apps stopped responding, and the
app process first started for cleanup. The failed receipt is retained as
`first-lifecycle.json`. Fixture removal and guest restoration passed.

With the CI Google APIs 37.2 image family (ARM64 locally, 16 KiB pages),
Pixel 6 default four cores and 6,144 MB, all 12 lifecycle instrumentation
invocations passed at `5ad1f97d`. The post-reboot event and receipt appeared
within the unchanged 180 seconds. Process termination, offline recovery,
Doze deferral, restoration and package removal all passed. The local
`integrated-lifecycle.json` matched the build's 425 inputs and both APKs.

Independently, [hosted lifecycle](https://github.com/edithatogo/CallTrack/actions/runs/48962654803/job/150599355889)
and its aggregate passed at `7584afc5` on a 4,096 MB guest. The earlier
low-memory failure was intermittent. The memory change adds headroom.
The [third diagnostic attempt](https://github.com/edithatogo/CallTrack/actions/runs/48962654861/attempts/3)
on that tree covered 162/162 production files with zero findings or analysis
warnings. These receipts predate the integrated change.

### After the follow-up overview merged

The other checkout integrated #238 and retained the repair in `d28ecfb1`.
The resulting tree matched the independent merge. The new Android build
passed lint, packaging, assembly and 410 JVM tests. All four shortcut tests
passed again on the dedicated Google APIs 37.2 emulator. Package removal and
guest restoration passed. The receipt matched 432 inputs and both debug APKs.

On that tree the [required recovery job](https://github.com/edithatogo/CallTrack/actions/runs/48966264310)
passed. The [separate canary](https://github.com/edithatogo/CallTrack/actions/runs/48966264285/job/150610348713)
reported another low-memory exit 1.1 seconds into the launcher recovery test
despite the 6,144 MB guest. Cleanup passed. A consumer-only rerun correctly
rejected a bundle from an earlier attempt. Rebuild and consume the bundle
in the same run attempt.

The API 37 lifecycle harness now precompiles both verified APKs in ART speed
mode, as in the UI harness, before granting permissions or creating fixtures.
The purpose is to reduce compilation during repeated process startup. No
test is retried. The two new host tests failed before this change and passed
afterward, including package removal on compilation failure. The host suite
passed all 419 tests. Both compilation steps then reported success on the
local Google APIs emulator, and all 12 lifecycle invocations passed with
the updated APKs. Reboot, held-process termination, offline and Doze recovery,
guest restoration and package removal were verified in `compile-lifecycle.json`.
Hosted verification remains tied to the new PR revision.

### Trigger recovery and security settings — 12 December 2026

The same chat and worktree own the trigger coordinator, its tests, this
handoff and the [security settings record](../kotlin_20261020/codeql-renovate-qualification-20261207.md#security-settings-and-privacy-follow-up).
After #240, the tree at `9f5e932d` matched the independent integration.
Its [UI run](https://github.com/edithatogo/CallTrack/actions/runs/48969217046)
passed four suites and the benchmark dry run. All 138 screenshot digests
matched. The protected and canary recovery receipts matched 436 inputs and
both APKs from their respective builds.

The [open review](https://github.com/edithatogo/CallTrack/pull/244#discussion_r4898183779)
identified checked failures from WorkManager futures. The fake scheduler
reproduced an uncaught timeout, execution failure and interruption. The
coordinator now returns the fallback outcome for failed waits, restores the
interrupt flag, and avoids resubmitting a timed-out catch-up. Cancellation
after permission loss remains best effort. All nine coordinator tests and
the Kotlin format and static checks passed. The final tree needs its own
hosted results before a protected merge. Keep the release unpublished.

## Recovery integration checkpoint — 12 December 2026

Owner: Codex chat `01a201ca-a0c5-71c1-b93d-0d412e8b4834`.
Reconciliation checkout: `/Users/doughnut/.codex/worktrees/calltrack-201-conductor-20261212/calltrack`.
Scope: Track 32 plan and recovery evidence, plus the live track registry.
Native scope: synthetic emulator and hosted evidence only; the physical retest
remains deferred. PR #201 merged. The next operation is to qualify this status
update and continue the separately recorded production-trigger gates.

Date: 1 December 2026 (Australia/Brisbane).
Inspected base: `4d964fe16eb4fd29a174169e27fb08bff374ae8f` (main, PR #179).
Branch: `track32/generic-launcher-shortcuts-20261201`.
Disposition: **draft implementation; do not merge before native qualification**.

This records the initial branch handoff. The
[receiving checkpoint](plan.md#2-adaptive-interaction-and-entry-points) records
the subsequent Android 17 pass and merge.

PR #186's exact-head hosted failures and the bounded follow-up correction are
recorded in the [1 December hosted repair receipt](hosted-repair-20261201.md).
The verification below describes the initial increment; the repair receipt and
PR's exact-head results govern its follow-up qualification.

## Delivered scope

One generic Journal launcher shortcut, with an exported no-display trampoline
and an internal Journal task. The trampoline admits one fixed action and
constructs a fresh explicit intent, discarding incoming data, extras, selector,
clip, categories and flags. Its empty task affinity isolates the static
launcher's task-clearing behavior; the Journal task has its own affinity and
receives only `NEW_TASK | SINGLE_TOP`. Repeated entry is intended to resume the
existing Journal and any transient inline draft instead of recreating the screen.
Actual Android task reuse and inline draft preservation remain to be qualified.

The existing Journal screen, models and Material 3 scaffold are reused without
edits. Its optional Notes navigation link is omitted: the full navigation graph
could lead to Callbacks and reconcile reminders on shortcut resume. The bounded
standalone screen waits for explicit permission/load and existing save/export
actions. English and German generic labels and a fixed vector icon are supplied.
Static intent package overlays match development, public community release and
benchmark identities; existing build/source-set/signing rules are untouched.

The [decision](shortcut-decision.md) records why callback and delivery-review
shortcuts need owner handoffs: callback resume reconciles reminders, and recovery
loading expires payloads. The [ten-opportunity ledger](opportunity-plan.md) and
[four experimental protocols](experiments.md) scope all remaining work and current
official API availability. No other opportunity is implemented.

## Owned paths and integration points

- New `LauncherShortcutActivity.kt` and `JournalShortcutActivity.kt` in
  `app/src/main/kotlin/com/markobl/calllogsync/slice/`.
- `app/src/main/AndroidManifest.xml`: only two new activity declarations and
  shortcut metadata on the existing launcher activity.
- New `launcher_shortcuts.xml` under main/community/benchmark `res/xml`,
  main `res/values` and `res/values-de`; new main `res/drawable/shortcut_journal.xml`.
- New `LauncherShortcutActivityTest.kt`, `LauncherShortcutNavigationTest.kt`
  and `tests/test_launcher_shortcuts.py`.
- Track 32's own plan/spec and decision, ledger, experiments and this receipt.

No existing home/onboarding, journal UI, analytics, portability, routing or
reminder source/test file changed. No shared Conductor registry/index, CI,
dependency, release candidate or signing setting changed. The single integrator
should reconcile those shared records only after accepting this increment.

## Verification receipt

- Repo-local CPython **3.15.2** passed `scripts/verify_python_runtime.py`.
- The full declared host regression command,
  `.venv/bin/python -m unittest discover -s tests -q`, passed **278 tests**.
  Its printed device success/failure messages are mocked harness fixtures, not
  evidence that a device or provider was accessed.
- `.venv/bin/python scripts/verify_conductor.py` passed **306 documents, 32 tracks
  and 25 synthetic scenarios**, with valid links, identities and prerequisites.
- Before implementation, the new three host metadata tests reported one failure
  and four subtest/file errors for missing metadata and resources. After the
  implementation all **3 passed**. They cover explicit generic targets, all
  package variants, localized labels and task/export boundaries; they do not
  compile Android resources or establish launcher rendering.
- The four added Kotlin files passed a direct check with repository-pinned
  **ktfmt 0.65.1**, whose JAR SHA-256 matches `gradle/verification-metadata.xml`:
  `97caf2a7f78fe4d129e96b53d6df238d00540c2fc35cb930a86548ebfeb36da1`.
- Independent source review found no automatic data load/write in Journal, then
  identified a resumable callback-descendant risk in the initially proposed full
  navigation graph. The implementation now uses the existing standalone Journal
  option to remove that path; the independent reviewer checked the correction
  and found no further concrete blocker. This is source review, not Android
  acceptance or a GitHub approving review.
- `./gradlew --offline ktlintCheck detekt lintDebug testDebugUnitTest` could not
  start Gradle: required **9.9.3** was uncached and wrapper download returned
  **Network is unreachable**. No Kotlin/Android compilation, ktlint, detekt,
  Android lint, Robolectric or native test pass is claimed.
- No Android SDK, ADB executable or dedicated emulator capability was established
  in this session. No device/account actions, provider data, keys or models were
  accessed. Physical/cloud/release qualification remains untouched.

The changed-file pre-commit and pre-push stages passed their private-key,
merge-conflict, end-of-file, whitespace and size checks; JSON/YAML hooks had no
matching files. The pre-push stage also passed the full host suite and Conductor
checks. These were explicit invocations of the unchanged hook configuration,
not claims of an installed Git-hook chain. Hosted check status belongs to the
published PR head.

An additional all-files hook audit reported pre-existing whitespace/EOF issues
in 15 unrelated retained licence, historical record and test files. Its host
and Conductor hooks passed. The audit's whitespace-only edits were verified and
restored; none is included in this branch. The ordinary changed-file gate then
passed. No skip flag, hook configuration or historical/licence byte was changed.

## Exact selectors and remaining acceptance

Already executable host metadata selector:

```sh
.venv/bin/python -m unittest discover -s tests -p test_launcher_shortcuts.py -v
```

Focused Android host selector, **not executed successfully here**:

```sh
./gradlew :app:testDebugUnitTest \
  --tests 'com.markobl.calllogsync.slice.LauncherShortcutActivityTest'
```

The three Robolectric cases exercise allowlisted forwarding with contaminated
synthetic input, null/unknown action rejection and no replay on recreation.
The native class selector is:

```text
com.markobl.calllogsync.slice.LauncherShortcutNavigationTest
```

Its two cases cover packaged metadata, permission-denied opening, explicit Load,
unchanged settings/delivery counts, no automatic/reminder recovery work,
recreation, repeat launch/task identity and absence of other workflow entry links.
The class is not wired into shared CI or the guarded device harness by this
lane. The integrator must select it through the existing dedicated-emulator
qualification mechanism, with source/APK binding and cleanup; do not use an
arbitrary attached device or interpret an emulator hardware check as authority.

Also retain the full Gradle gates and existing journal/annotation accessibility
and recovery suites. Qualify actual launcher selection/cold start, ordinary-task
preservation, inline annotation draft/review survival, Up/Back, true process death,
pinned shortcut/update behavior, compact
and expanded windows, keyboard/TalkBack, 48 dp targets, large text and RTL.
Inspect packaged debug, community-release, development-release and benchmark
resources for the correct target package. Builds alone do not satisfy that native
matrix, and the added tests do not yet cover every item. No checks are waived.

Do not merge this branch in this lane. Keep this first entry increment separate
from adaptive scenes, widgets, scheduling changes and all four experiments.

## WorkManager recovery ownership — 9 December 2026

Chat `01a201ca-a0c5-71c1-b93d-0d412e8b4834` owns the recovery investigation in
`/Users/doughnut/.codex/worktrees/calltrack-workmanager-recovery-20261209/calltrack`,
originally based on PR #201 head `9bf96479` and reconciled with `b52dbe05`.
Its isolated AndroidX test checkout is
`/Users/doughnut/.codex/worktrees/calltrack-androidx-retry-20261209/androidx`.
The isolated retry candidate and its released-ABI diagnostic have now been
exercised on the dedicated Android 17 emulator. See the
[source-bound checkpoint](workmanager-reconciliation-regression.md#retry-and-released-abi-diagnostic--9-december-2026)
for the passing local process-death probe, the bounded-retry limitation and the
remaining dependency and hosted qualification. Existing production scheduling,
accessibility, recovery and security gates remain unchanged; the physical call
retest stays deferred. Android 18-only implementation remains deferred until
Android 17 implementation is complete.

The same chat now owns durable-retry and dependency qualification in the
isolated AndroidX release checkout
`/Users/doughnut/.codex/worktrees/calltrack-androidx-release-20261209/androidx`,
based on Google's WorkManager 2.12.0 source commit `cbf5ea2a`. The next operation
is a source build and comparison with the published artifact, followed by retry
qualification. The previous experimental and application probe worktrees remain
preserved; no physical retest or Android 18-only work is in scope.

The same chat owns the separate experimental dependency-integration checkout
`/Users/doughnut/.codex/worktrees/calltrack-workmanager-fork-integration-20261209/calltrack`.
Its scope is the source-qualified WorkManager project dependency and its tests;
production promotion and shared Conductor integration remain with the recovery
checkout. The integration is experimental until source reproducibility and all
existing native and protected gates pass.

On 11 December, the integration checkout corrected the packaged initializer and
verified its presence alongside the patched scheduler and service in the APK.
The synthetic retry survived abrupt process death, but Android did not dispatch
it within the diagnostic's two-minute window, including with a scheduling
deadline. That failed receipt is retained; automatic retry remains unqualified
for that first setup. A later user-launched synthetic setup received the retry
without forcing it after 258.1 seconds and preserved the existing job. Its
separate reboot scenario was interrupted when PortableSSD disconnected; the
original reboot fixture's cleanup remains unverified because that emulator is
unresponsive. A separate reboot check passed on a fresh dedicated API 37
emulator, with verified package cleanup and an explicitly forced scheduler
run. Physical retesting remains deferred and Android 18-only work remains on
hold.

The hardened driver subsequently completed both scenarios on the fresh API 37
emulator: automatic retry after abrupt process death and persisted retry after
reboot with an explicitly forced run. Synthetic package cleanup passed. The
hosted source qualification passed, while the hosted CodeQL findings and JDK
selection fix require a fresh protected run. The original interrupted
emulator's cleanup and two upstream Wi-Fi assumption-skipped cases remain open;
production content triggers remain disabled.

## Dependency audit candidate — 2026-12-12

Chat `01a201ca-a0c5-71c1-b93d-0d412e8b4834` owns the dependency-audit
candidate in `/Users/doughnut/.codex/worktrees/calltrack-dependency-audit-20261212/calltrack`.
Its scope is the Gradle wrapper, version catalog, WorkManager's Room 2 runtime
and diagnostic dependency, verification metadata, and affected runtime licence
notices. Native qualification uses the separate `calltrack-track14-api37`
emulator in the task's isolated AVD home; it does not use the attached phone.
The source-bound recovery and accessibility suites passed on that emulator,
including automatic retry after process death and the existing forced-scheduler
reboot case. Package cleanup passed. Hosted Android 17 UI qualification passed
in [run 48892480660](https://github.com/edithatogo/CallTrack/actions/runs/48892480660),
and the strict hosted dependency audit passed on `ea6d1654bc0ddf2195ca0b37ab804f2b5a3d88bf`
in [run 48897955210](https://github.com/edithatogo/CallTrack/actions/runs/48897955210).

The offline scanner policy and exact workflow pin were refreshed after image,
backport, vulnerability and consumer qualification; the pin merged separately
in [PR #243](https://github.com/edithatogo/CallTrack/pull/243). On dependency
head `5af5222b5ac8c13e37f36abe223cd107056440c4`, both the source-bound
[push scan](https://github.com/edithatogo/CallTrack/actions/runs/48900498350)
and [pull-request scan](https://github.com/edithatogo/CallTrack/actions/runs/48900504922)
passed, as did the complete hosted check set, including
[Android 17 UI](https://github.com/edithatogo/CallTrack/actions/runs/48900504551).

After reconciling the branch with `main`, repeat the affected protected checks.
The candidate remains draft until the existing three-day dependency stability
window has elapsed; the newest selected Compose Rules release reaches that age
after 21:14 Brisbane time on 14 December. The frozen release candidate and
physical retest are unchanged. Android 18-only work remains on hold.

### Signed dependency integration — 12 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns the replacement draft on
`codex/signed-dependency-audit-20261212` in
`/Users/doughnut/.codex/worktrees/8158/calltrack`. Its scope covers the app
build, two licence inventories, Gradle catalogue, verification metadata and
wrapper properties, the diagnostic test and this handoff. The dependency
changes match the proposed merge of [#242](https://github.com/edithatogo/CallTrack/pull/242)
at `0b53cc29` onto `c0dd4cd8`. Only this handoff adds text to that result.
The original PR and its worktree stay with their existing owner.

Main now requires signed commits. Next steps are to qualify this candidate on
the isolated Android 17 emulator and verify the signed draft on GitHub.
The wrapper checksum and 27 dependency hashes matched their upstream records.
The latest upstream timestamp confirms the 14 December hold above.
Keep the draft unmerged pending a fresh age and check review. The release
remains unpublished.

## Track 33 routing and preservation — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`
on `codex/track33-routing-20261214` from `5d9d5013`. Scope covers the
Android routing editor, route persistence, delivery checks and their tests,
plus [Track 33 evidence](../telecom_accounts_20261213/qualification.md).
Local implementation `e6103c3f` is signed. The [14 December results](../telecom_accounts_20261213/qualification.md#routing-checkpoint-on-14-december-2026)
cover synthetic routes, recovery and cleanup on an isolated API 37.2 guest.
This checkout has no active device operation. The next work is the remaining
accessibility, physical-account and Track 36 qualification. No push, phone
installation, release, cloud change or trigger promotion took place.

## Track 33 and 36 qualification — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` continues in
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`
on `codex/track33-routing-20261214` from `58584fb8`. This lane owns
targeted routing and performance checks, benchmark fixtures, associated
tests and the two track records. First verify baseline and optimised packages
on the isolated emulator. No pilot deployment, release or shared settings
change. Dedicated hardware and hosted checks are separate.

The [routing follow-up](../telecom_accounts_20261213/qualification.md#routing-and-accessibility-follow-up-on-14-december-2026)
and [benchmark record](../release_performance_20261213/qualification.md)
cover signed checkpoint `43132f40`. The private emulator is stopped after
fixture and package cleanup. Neither a dedicated Android 17 phone nor a
registered benchmark runner was available. Retain both tracks in progress
for physical and spoken verification, paired hardware measurements and
protected checks on the reviewed commit. No branch was pushed.

## Single-phone qualification — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` continues in
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`
on `codex/track33-routing-20261214` from `af2dc0b0`. Scope is the benchmark
source set, local host runner and tests, and Tracks 33 and 36. Rehearse
a synthetic, app-only comparison on the private emulator. On the owner's
phone, limit changes to the temporary benchmark package. No change to
existing packages, grants, personal providers or device settings. No pilot.

At the checkpoint for signed source `e9300791`, both benchmark variants
passed the [four emulator cases](../release_performance_20261213/qualification.md#personal-phone-rehearsal-on-14-december-2026)
and [paused recovery](../telecom_accounts_20261213/qualification.md#single-phone-rehearsal-on-14-december-2026).
The guest is stopped and both test installations are gone. No physical
transport was available. There is no in-flight phone operation. Resume
with the same APK pair and the [owner USB procedure](../release_performance_20261213/spec.md#personal-phone-comparison).
Tracks 33 and 36 remain in progress. No pilot, push or publication.

## Owner USB check — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumed at `37067e94` in
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
The owner has connected one Android 17 phone. This chat owns the
temporary benchmark package for the app-only run and the qualification
records for Tracks 33 and 36. Verify the original package inventory and
the rehearsed APK pair before proceeding. Leave the pilot absent.

At 22:11 AEST, the APK digests, test signatures, manifests, packaged
profiles and attribution matched the successful rehearsal. The authorised
USB owner session stayed locked through 120 checks. The preflight stopped
before reading the two original installations or installing any package.
A final package check confirmed that the benchmark, runner and pilot were
absent. No phone settings, grants or user records changed. There is no
background installer or pending device operation. The owner needs to unlock
the phone for the [single-phone run](../release_performance_20261213/spec.md#personal-phone-comparison).
All 32 trials and the Track 33 hardware recovery check remain open.

## Owner USB qualification — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumed at `2328a936` in
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
The owner session is now unlocked. Both expected installations were present
and the benchmark, runner and pilot were absent. This chat owns only the
temporary benchmark app and the qualification records for Tracks 33 and 36.
Run the rehearsed APKs with fictional inputs, verify removal and compare
the original installations. Keep the pilot undeployed.

At 22:16 AEST both benchmark variants completed the [32 phone trials](../release_performance_20261213/qualification.md#owner-phone-comparison-on-14-december-2026)
and [paused route recovery](../telecom_accounts_20261213/qualification.md#owner-phone-qualification-on-14-december-2026).
The verified temporary APKs were removed. Both original installations
matched at each comparison. The pilot and benchmark runner remained absent.
The private emulator follow-up did not reproduce the phone memory increase.
Guest cleanup and shutdown are complete. This chat has released the phone.
No device operation is pending. Keep the separate hardware trace and memory
investigation open alongside the remaining Track 33 and signing checks.
No pilot deployment, push or publication.

## Memory profiling — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns the investigation from
`87a00192` in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
Scope is the isolated benchmark build, host profiler and tests, private
Android 17 guest and Tracks 33 and 36. Start with the exact rehearsed
APK pair in reverse order on the owner phone. Collect only test process
metrics and verify both original installations after removal. Keep personal
providers, settings, system traces and the pilot outside the phone tests.

The same chat also owns the focused `AccountPilotNativeTest` source
and its debug instrumentation only on the private guest. Check the
activation guard after a previously previewed exact source disappears.

At the checkpoint for signed `f9ecb436` the [memory investigation](../release_performance_20261213/qualification.md#managed-memory-investigation-on-14-december-2026)
and the [activation guard check](../telecom_accounts_20261213/qualification.md#source-change-before-activation-on-14-december-2026)
passed. Android collected the two builds at different times. Keep peak
and longer-term retention measurements separate. Both original packages
matched after each removal. The private guest is stopped. No phone
operation is pending. The owner phone is released. Keep both tracks
in progress for outstanding live coverage, spoken review, dedicated
trace and signing checks. No pilot deployment, push or publication.

## Sustained preview qualification — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns this run from
`e6a2c42b` in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
Scope is the host retention runner and tests, Track 33 emulator-only
qualification, the owner's temporary benchmark package and Tracks 33
and 36 records. Rehearse on the private guest, reuse the verified
profiler binaries, and check both original installations after each
removal. Leave personal providers, device settings and the pilot alone.

The emulator-only Track 33 scope includes `AccountMatrixNativeTest`,
two synthetic calendars plus excluded and replacement destinations, and
the existing interrupted-write and read-only recovery fixtures. No
debug or instrumentation APK goes on the owner's phone.

The same guest scope covers `CallRoutingProviderTest` with synthetic
shared history that disappears between preview and confirmation. Use
a separate control row and verify fixture removal without changing
system integration settings.

Signed source `de13bac0` passed the [sustained preview comparison](../release_performance_20261213/qualification.md#sustained-preview-memory-on-14-december-2026)
and [native route checks](../telecom_accounts_20261213/qualification.md#route-retries-and-disappearing-history-on-14-december-2026).
The personal phone is released. Both original packages matched and no
test package or pilot remained. The private guest is clean and stopped.
No device operation is pending. Both tracks remain in progress for
live coverage, spoken accessibility, protected CI, dedicated traces
and signing qualification. No pilot deployment, push or publication.

## Phone peak measurement and emulator history exclusion — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumes at `8ac7753f`
in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
Scope includes the isolated benchmark activity, host qualification
runner and tests, an emulator-only Telecom fixture and consumer tests,
and Tracks 33 and 36 evidence. Read the benchmark process's own total
resident high-water mark in each cold trial. Use the verified private
guest before the owner's phone and preserve both original installations.
Exercise local simulation of per-call exclusion and a positive control
on the guest only, with no network transport, dialling or changes to
system call integration preferences. No pilot, system tracing on the
owner phone, signing for release or publication.

Signed source `d2c81e1f` passed [Telecom exclusion](../telecom_accounts_20261213/qualification.md#per-call-history-exclusion-on-14-december-2026)
and [high-water mark rehearsal](../release_performance_20261213/qualification.md#process-high-water-measurement-on-14-december-2026).
The guest is empty of test apps and fixtures and stopped. The connected
phone locked before installation. No phone changes or outstanding device
operations. Resume only the app-only comparison after the owner unlocks
the phone. Keep both tracks open. No pilot, push or publication.

## Resumed single-phone comparison — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumes at `2ead1334`
in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
The owner has unlocked the phone. Use only the two rehearsed benchmark
APKs from `d2c81e1f` for the 32 synthetic trials, paused recovery and
original package checks. Own the Track 33 and 36 evidence and this
handoff. No personal provider access, settings changes or pilot install.

After a visible, resumed benchmark window received no focus, the same
chat owns the optional focus preflight in `scripts/qualify_single_phone.py`
and `tests/test_single_phone.py`. Rehearse it with unchanged APKs only on
the empty private guest. All temporary phone installs have been removed.

Signed host change `f6019925` passed [the focus rehearsal](../release_performance_20261213/qualification.md#unlocked-phone-and-window-focus-on-14-december-2026).
No physical trial completed. The unlocked phone's test window lacked
focus. All temporary packages are absent, both original installations
matched and the guest is stopped. No device operation remains active.
Resume the phone comparison with the owner present and the test app able
to receive focus. Track 33 evidence is unchanged. No deployment or push.

## Home screen retry — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumes from `8cb38567`
in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
Own the Track 36 phone comparison, related Track 33 recovery evidence
and this handoff. The owner reports the phone unlocked on the home screen.
Use the rehearsed focus check with the two verified benchmark APKs only.
Verify original packages before and after. No pilot, settings changes,
personal provider access, system trace or publication.

The [32 phone trials](../release_performance_20261213/qualification.md#phone-high-water-results-on-14-december-2026)
and [paused recovery](../telecom_accounts_20261213/qualification.md#phone-recovery-during-high-water-trials-on-14-december-2026)
passed. Both temporary installs were removed and both original
installations matched. The owner phone is released. No device operation
remains. Both tracks stay open. No pilot, push or publication.

## Installed versions and design review — 14 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumes from `5c1fe959`
in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
Own the requested retirement of the older CallTrack development app,
the qualification guard for the new baseline, a synthetic comparison
under `docs/mockups` and this handoff. Check the exact installed APKs
and preserve app data. Keep the signed candidate unchanged. No pilot,
personal records, settings changes, publication or push.

The owner confirmed both profiles. Extend the local UI review to
`HomeScreenshotTest.kt` and its two synthetic first-run references.
Use the current launcher without scrolling before capture. Leave
production code and all seven existing references unchanged.

Both profiles now list only [the signed December candidate](../release_20261020/verification.md#partial-physical-android-17-session--2026-12-12).
The development APK was checked and retained privately for recovery.
Android removed only development build 14 using the keep-data option
for each profile. The original owner data directory identifiers remain
unchanged. No personal data was opened or migrated. The signed APK,
version and grants matched the prior receipt. No benchmark, pilot or
fixture remains installed. Two independent readbacks agreed. The phone
is released. Private receipts are under `.local/single-phone/ux-2344/`.

The host guard recognises the retained development record only with
the matching signed release and no installed development copy. It
compares the retained directory marker across the run. All 23 focused
single-phone tests passed. No physical benchmark was rerun.

[Three layout proposals](../../../docs/mockups/2026-12-14-calltrack-routes.html)
were rendered at 375 and 820 pixels. All nine Roborazzi cases passed
with exact comparison, including the two new full launcher views.
The permission action must fit without scrolling and provide at least
a 48 dp square touch target. The initial host check for policy state
timed out because JDK 25 blocks Lite Proto access to Unsafe. The
restriction remains. The new tests cover the first permission controls.
`CallJournalNavigationTest` covers policy state on Android and was
not rerun. Detekt, ktlint and ktfmt passed. Both tracks remain open.
No production UI change, pilot deployment, push or publication.

The Conductor link check passed in the checkout. Its isolated test
fixture omitted `docs/mockups`, so this lane also includes the mockup
directory in `tests/test_verify_conductor.py` for the same link checks.

## Home, routing and recovery refinement — 15 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` resumes at `e61fd5b1`
in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`.
Own Track 33 Compose presentation, UI resources, related test fixtures,
screenshot references and Conductor evidence. Implement the approved
[layout review](../../../docs/mockups/2026-12-14-calltrack-routes.html).
Use the dedicated isolated Android 17 guest only. Leave the phone,
deployment, distribution and all provider and policy logic unchanged.

This lane also owns `scripts/review_screens.py` and its unit test.
Build a repeatable offline comparison from synthetic Roborazzi
references, including previously untested saved and held states.

The full JVM suite found the pre-existing Java 17 Telecom fixture
cannot be parsed by the architecture test's default parser. Own the
targeted parser correction in `ComposeArchitectureTest.kt`. Keep the
fixture in the Material and View checks, with no app language change.

Include the eight original dashboard vectors in `ASSET_PROVENANCE.md`.

Signed source `46db72a9` passed the [home and route checks](../telecom_accounts_20261213/qualification.md#home-and-route-layout-verification-on-15-december-2026).
The final Android 17 test pair was removed and both isolated guests
exited. The personal phone was untouched. No device operation is
active. Tracks 33 and 36 remain open. No deployment, push or release.

## 15 December 2026 — Gradle and redesigned pilot qualification

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`
on `codex/track33-routing-20261214` and the isolated wrapper repair at
`/Users/doughnut/.codex/worktrees/calltrack-gradle-994-20261215/calltrack`
on `codex/calltrack-gradle-994-20261215`. Scope covers the Gradle
pin and current setup notes, affected checks, Tracks 33 and 36,
isolated Android 17 guests and the temporary synthetic benchmark on
the personal phone. Verify the distribution before integration.
Leave both Renovate branches, the original app and retained data intact.
No phone settings, pilot deployment, publication or protected merge.

The same lane owns draft #252 at `e015c3ea`, draft #253 at
`a3031f29`, and the exact offline scan receipts for their push
and PR events. Keep the central scanner policy unchanged. Resolve
the nine Python CodeQL findings in the qualification helpers and
their tests before using the helpers on a phone.

On 15 December the scoped CodeQL repair `34cfe8e4` passed all
42 focused host tests and GitHub Python CodeQL reported zero findings.
Both offline checks passed on that revision. The isolated guest
verified the three-call exclusion, cleanup and the app-only rehearsal
with the pinned SDK. The signed pilot was removed and TalkBack
restored. The private speech capture awaits human review. No USB
device was present at the post-rehearsal checks.

This lane owns the final Java formatter correction in
`AutomaticSettingsTest.java` for draft #253. After the single line
wrap, the full Java format check and all four Android 17 settings
tests passed, and both packages were removed. The pilot APK before
signing was byte-identical. Verify CI on the updated draft without
changing protection or deploying to the phone.

The same lane owns the settings test correction in `PositiveUiTest.java`.
The extended emulator journey reached the system-bar check with calendar
access revoked. Verify the access action and absent picker there, retain
the granted picker check and repeat the affected device journey.

On the isolated Android 17 guest, the system-bar, permission, filter,
confirmation, pause, reopen and restoration journeys passed in sequence
with the same initial grants as the settings suite. Both test packages
were removed. Recheck the full suite and protected draft on this change.

## 15 December 2026 — Lagoon appearance

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns the approved Lagoon
change in `/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`
on `codex/track33-routing-20261214`. This lane covers the adaptive icon,
Compose theme, dashboard preference, local settings field, strings, tests,
screenshots and Track 33 evidence. Qualify with synthetic fixtures on
the isolated Android 17 guest. Leave the physical phone, pilot, release
and existing signed packages untouched.

[Local verification](../telecom_accounts_20261213/qualification.md#lagoon-appearance-on-15-december-2026)
passed on the isolated guest. Both palettes survived process restarts.
The packages were removed and the emulator shut down. The next
integration step is to qualify the signed change on the protected draft.
Phone measurements and signed pilot verification still refer to the
earlier design. No deployment was made.

## 15 December 2026 — Lagoon qualification

Chat `01a269ab-9d32-7281-b512-af43958ad61c` continues in
`/Users/doughnut/.codex/worktrees/calltrack-33-routes-20261214/calltrack`
on `codex/track33-routing-20261214`. Advance only the pilot version
and its regression test for a signed 15 to 16 update. Verify this source
on draft #253, test only the temporary synthetic benchmark package on the
owner's phone and check fresh and preserving pilot installs on the
disposable Android 17 emulator. Keep the existing installation and data
intact. No pilot deployment on the phone, merge or release publication.

GitHub job [152173210964](https://github.com/edithatogo/CallTrack/actions/runs/49436057841/job/152173210964)
on `021a2eeb` used managed Action 4.39.7 and CodeQL 2.27.7. The extractor
rejected Kotlin 2.5.0 at `:app:compileBenchmarkKotlin`. This lane also
owns the exact managed version check in `settings.gradle` and its workflow
probe. Keep the existing repository, event, expiry and release safeguards.
Verify that 4.39.7 selects analysis Kotlin 2.4.21 and unrecognised 4.39.8
keeps Kotlin 2.5.0. Require successful managed analysis on the new head.

## 15 December 2026 — Combined review

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns the integration in
`/Users/doughnut/.codex/worktrees/calltrack-lagoon-integration-20261215/calltrack`
on `codex/calltrack-lagoon-integration-20261215`. This draft starts with
#253 at `1086af8d`, including the verified Gradle wrapper from #252.
That wrapper includes the URL changes in #249 and #251 with the matching
distribution checksum. The signed archive and preview changes come from
#247 at `b28eb09b` and #239 at `2076ab2f`. The roadmap retains Tracks
34 to 36 and records the merged parent #238.

Use one draft for Actions. Compare #242 and its signed replacement #246
in a separate local commit only. Leave all original branches, draft and
release holds in place. The combined source includes extra preview code
and needs independent qualification before any pilot use.
