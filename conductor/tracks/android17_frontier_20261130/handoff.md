# Track 32 integrator handoff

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
