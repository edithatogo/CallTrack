# Plan: Jetpack Compose Android implementation

## Current Android 17 work

The [Activity 1.13.1 receiving record](../../ci-gradle-verification-20261226.md#receiving-evidence-for-pr-266)
covers the strict Compose build and API 37 run after the dependency update.
Track 6 owns the outstanding CI checks.

PR #118 removed the pre-API-30 insets fallback. The API 37 settings, imports, process recovery, accessibility and cleanup gates passed. [PR #118](https://github.com/edithatogo/CallTrack/pull/118) · [hosted evidence](https://github.com/edithatogo/CallTrack/actions/runs/45302537925)

The four native Compose roots, Material 3 controls, and sole durable writer are qualified for Android 17 development. Rendered accessibility, process recovery, permission revocation, cleanup, and the verified runtime graph are recorded in the [current evidence](implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery). [GitHub issue #116](https://github.com/edithatogo/CallTrack/issues/116).

Production acceptance follows Tracks 5 and 6 under the [existing prerequisite deferral](prerequisite-deferral.md).

## Home and operational-status follow-up — 30 November 2026

The owner approved the remaining execution sequence and retention of the full
roadmap. The first bounded increment belongs to Track 14, not a new writer or
track. The manual launcher already offers the journal, notes, portability and
callback routes. Reuse that navigation and the existing status card rather than
introducing another activity, database, dependency or scheduler.

- [x] Qualify the initial read-only home card: saved automatic policy and latest
  local worker attempt for its exact generation, time and review count. Read one
  DataStore snapshot; expose no token, source identifiers or calendar labels.
  Loading, unavailable and absent attempts must not be rendered as successful
  delivery. A local result is not a cloud-sync claim or a current queue total.
- [x] Qualify root navigation, fresh/no-permission state, lifecycle and status
  accessibility against the existing API 37 settings/navigation journeys.
  Preserve existing manual logging, settings, permissions and the sole writer.
- [x] Show permission and destination readiness from the existing owners,
  current attention counts, direct recovery entry and a coherent first-use
  setup journey. Do not obtain provider access or activate work by rendering.
The home status card and readiness dashboard merged in
[PR #174](https://github.com/edithatogo/CallTrack/pull/174). The API 37
[qualification](https://github.com/edithatogo/CallTrack/actions/runs/46356529041)
covered fresh state with permissions denied, recovery navigation, recreation
and existing accessibility checks. [PR #181](https://github.com/edithatogo/CallTrack/pull/181)
added the next setup action from the existing snapshot. Its
[Android 17 run](https://github.com/edithatogo/CallTrack/actions/runs/46592897903)
passed the setup panel's Compose tests and the existing native journeys. [Track 25](../../archive/journal_search_20261129/plan.md)
owns journal follow-ups, [Track 26](../../archive/call_analytics_20261129/plan.md) owns the
analytics follow-up, and [Track 32](../android17_frontier_20261130/plan.md)
owns generic shortcuts. Production acceptance remains in Phase 4 below.

### Earlier home qualification attempt

Native run [46343540243](https://github.com/edithatogo/CallTrack/actions/runs/46343540243)
on source `e9e357cf` passed settings, imports and recovery but stopped at the
existing rendered accessibility 48 dp assertion (PositiveUiTest.java:523).
The retained artifact metadata is available; the failing node's exact ID is
not established in this execution environment. The status card at the top
shifted the previous launcher's interactive controls relative to the viewport.
The proposed correction preserved the previous action order and put the
read-only status after the manual form. The existing 48 dp, label and keyboard
assertions were retained. The later receiving qualification above records the
outcome for the integrated dashboard and navigation.

### Readiness dashboard successor

- [x] Integrate the foreground-only readiness snapshot: current
  permissions, selected manual calendar writability, automatic destination
  binding counts, and pending/review local receipt counts. Unavailable
  provider/storage is unknown, not a successful result or zero. Reuse
  existing calendar choices and ledger counts; never call reconcile, expire
  payloads, grant permissions or activate logging from this reader.
- [x] Preserve existing launcher controls and add the setup explanation,
  explicit refresh and direct recovery/settings routes after the status card.
  Keep labels and 48 dp targets, read-only navigation, fresh/no-permission
  and denied-access acceptance. The source-bound emulator run verifies local
  status, recovery navigation and synthetic receipt preservation. Check
  provider and calendar readback for the selected signed release.

## Phase 1: Refresh mapping and requirements

- [x] Task: Read prerequisite evidence and archived research; map behaviour, native APIs, dependencies and code ownership.
- [x] Task: Record findings, refined requirements and explicit acceptance/unsupported cases.
- [x] Task: Phase Verification & Checkpoint (refer to ../../workflow.md).

## Phase 2: Dependency and prototype decision

- [x] Task: Compare retained/native/owned/library replacement and deferral, including prototype-only versus long-term responsibilities.
- [x] Task: Run only uncertainty-resolving bounded experiments; record versions/licences/transitives/toolchain/cleanup and expiry criteria.
- [x] Task: Record adoption/deferral decision and refine implementation/rollback tasks before production change.
- [x] Task: Phase Verification & Checkpoint (refer to ../../workflow.md).

## Phase 3: Conditional implementation

- [x] Task: Establish golden/contract baseline and a meaningful failing regression before the manual logging presentation change; the regression remained red until the Compose panel was added.
- [x] Task: Refresh controller/lifecycle/permission mapping and Compose/toolchain/transitive compatibility; choose stable pinned versions from actual evidence.
- [x] Task: Implement the read-only automatic status presentation with ComposeView coexistence and explicit disposal; no provider effects in composition. Other settings controls remain Views. (19bb361)
- [x] Task: Migrate the manual “Log latest call” action and status presentation to a lifecycle-disposed ComposeView using the already-qualified Compose UI/Foundation stack. Preserve the native destination picker and permission prompts; keep all delivery and provider work in the Activity callback. The focused instrumentation test compiles; rendered execution remains pending an available emulator.
- [x] Task: Migrate historical import summary and feedback to separate lifecycle-disposed ComposeViews with Compose Foundation text and polite announcements. Keep date/type inputs, destination selection, history navigation, confirmations and bounded delivery under the Activity; preserve `import_summary` and `import_feedback` IDs.
- [x] Task: Migrate receipt recovery feedback to a lifecycle-disposed ComposeView using the existing Compose Foundation stack. Keep calendar reads, existing-effect reconciliation, suppression, reapproval confirmation and retention work under the Activity; preserve `recovery_feedback`.
- [x] Task: Migrate bounded recovery cards, explicit check/suppress/reapprove/open-event controls, refresh/retention actions and previous/more pagination to lifecycle-disposed ComposeViews; preserve Activity-owned effects and compatibility view IDs (see [recovery cards review](review-20261024-recovery-cards.md)).
- [x] Task: Migrate historical import history title, bounded session rows and empty state into a lifecycle-disposed ComposeView; keep query, cursors and session identity in the Activity, preserve `import_history`, and verify explicit opening on API36 (66a73b1).
- [x] Task: Migrate the historical-import destination picker to a lifecycle-disposed ComposeView with Activity-owned provider choices, opaque per-load tokens and saved calendar-ID semantics; keep `import_calendar_picker` stable and do not add Material dependencies.
- [x] Task: Migrate the historical-import permission-access button to a lifecycle-disposed ComposeView; keep the Android permission prompt and request callback in the Activity.
- [x] Task: Migrate the zone-formatted historical-import explanatory text to a read-only Compose panel with a stable host; keep time-zone, session and provider state in the Activity.
- [x] Task: Migrate the launcher manual screen's calendar-access and destination controls to Compose; retain provider/permission operations in the Activity, preserve the `slice_calendar_picker` accessibility identity and stored calendar ID, and require an explicit option tap (see [review](review-20261025-manual-destination.md)).
- [x] Task: Run hosted rendered acceptance for the manual provider selection/reopen flow on API26/API33/API36, including API-specific accessibility and permission coverage. Run 40165971174 attempt 2 passed settings/imports/recovery/accessibility on all three APIs; every suite verified fixture cleanup, package removal and screenshot hashes, and each settings suite exercised explicit manual calendar selection. Attempt 1's API26 focus failure remains recorded; retry passed on exact app/test source.
- [x] Task: Move the manual launcher's remaining intro, panel layout and automatic-settings navigation into a lifecycle-disposed Compose screen; retain Activity-owned permissions, provider reads, destination IDs and delivery (D14-13; `97a7739`, see [review](review-20261025-manual-screen.md)).
- [x] Task: Run the new pure Compose manual-screen callback test and the rendered manual-provider journey on API26/API33/API36; verify Compose identifiers, scroll/insets and fixture cleanup (PR #86 hosted matrix run 40170407847; see [review](review-20261025-manual-screen.md)).
- [x] Task: Complete the Compose presentation for historical import and recovery, preserving host IDs, destination binding, Activity-owned operations and saved-state semantics. Existing reviewed panels cover all visible content; the current API36 host, recreation, import, recovery and accessibility checks pass (see [evidence](implementation-evidence.md#import-and-recovery-screen-completion--2026-11-22)). Native layout containers and system dialogs remain as compatibility boundaries. Hosted API26/33/36 and broader acceptance remain separate.
- [x] Verify native permission revocation, destination disappearance, cancellation, recreation, process recovery, font scale, RTL, TalkBack, and Switch Access. Retire the replaced Views and verify local Calendar provider parity on the resulting build. [Source-bound evidence](implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery).
- [x] Task: Verify import and recovery after actual background process death, returning to the retained task; keep explicit approval and no-implicit-write checks. Hosted run 45101787725 passed on API26/33/36 at `6a01121`, with the original task, restored state, no implicit approval or event, fixture cleanup and package removal verified. Physical-device and cloud-calendar acceptance remain separate.
- [x] Task: Qualify latest-call ordering and the selected Google calendar route on the controlled phone, including exact local and remote readback and cleanup of the identified test event. The controlled outgoing case passed with the provider's whole-second normalization; the broader physical-release matrix remains open (see [evidence](implementation-evidence.md#google-sync-precision-and-recovery-follow-up--2026-11-23)).
- [x] Task: Qualify Target SDK 37 on the 16 KB Android 17.2 emulator, including process recovery and a destination removed after preview. Verify that TalkBack announces the shared action label once while retaining the button role and disabled state. See [Android 17 emulator evidence](implementation-evidence.md#android-17-emulator-qualification--2026-11-24).
- [x] Task: Qualify the standalone Compose experiment's launcher cases in the app suite and retire the standalone job. See [API 36 retirement evidence](implementation-evidence.md#standalone-compose-retirement--2026-11-22).
- [x] Record the Android 17 implementation and runtime qualification. [Source-bound evidence](implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery).

## Phase: Hosted API36 UI acceptance fallback (2026-10-24)
- [x] Task: Reconcile the reattached SSD, verify the current source-bound build receipt and diagnose a fresh isolated ARM64 emulator boot failure without touching the retained process.
- [x] Task: Add a scoped Linux/KVM workflow for the existing API36 synthetic settings, import, recovery and accessibility journeys; require cleanup and package removal evidence.
- [x] Task: Run hosted API36 UI acceptance, inspect sanitized suite/method/screenshot-hash evidence, fix the host/tag and recovery-anchor findings, and repeat affected checks (PR #77; run 40095495432; see `review-20261024-hosted-ui.md`).
- [x] Task: Review the hosted API36 x86_64 acceptance slice and update only the gates supported by its evidence; physical, local ARM64, remote-calendar and operational acceptance remain separate (see `review-20261024-hosted-ui.md`).
- [x] Task: Extend the hosted source-bound UI journeys to API26/API33 and rerun API36 on current source; inspect every suite result, accessibility receipt and cleanup proof. Hosted run 40149896511 attempt 3 passed settings, imports, recovery and accessibility on API26/API33/API36, with cleanup, package removal and screenshot hashes verified for every suite. API33 attempts 1 and 2 failed in the rendered permission-dialog path before attempt 3 passed; all attempts remain in the evidence history (see [evidence](implementation-evidence.md) and [matrix result review](review-20261025-hosted-matrix-pass.md)).

## Phase 4: Review, acceptance and handoff

- [ ] Complete the applicable cloud, package, and operational acceptance for the production candidate with exact source and artifact evidence. The Android 17 development checkpoint covers rendering, native provider parity, cleanup, and preserving upgrade and recovery with a development key. [Current evidence](implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery) · [Release gates](../release_20261020/verification.md#active-release-gates).
- [x] Task: Review and fix the automatic-settings status slice and scoped-deferral gate; rerun rendered/host API36 checks and Conductor fault tests (see [review](review-20261023.md)). (19bb361)
- [x] Task: Review the manual logging presentation slice; remove the initially tried Material 3 dependency to comply with D14-1, retain Activity-owned delivery, and document the unavailable rendered-test runtime in [review](review-20261024-manual-logging.md).
- [x] Task: Review the historical import status slice; keep the existing dependency set, preserve the status host IDs and transaction callbacks, and document the pending emulator result in [review](review-20261024-import-status.md).
- [x] Task: Review the recovery feedback slice; retain all recovery effects and resource IDs, and document the pending runtime result in [review](review-20261024-recovery-status.md).
- [x] Task: Review and fix the recovery card/action/pagination slice; run the Compose component and fixture-backed API36 recovery journeys, and record the separate historical-import accessibility test failure (see [review](review-20261024-recovery-cards.md)).
- [x] Task: Fix the Compose test-tag accessibility selector mismatch, review the change, and rerun settings and historical-import panel checks (see [review](review-20261024-accessibility-selector.md)).
- [x] Task: Migrate historical import date and call-type filters to a lifecycle-disposed ComposeView; preserve filter IDs and Activity-saved filter values, and qualify explicit edits/toggles plus Activity recreation on API36 (see [review](review-20261024-import-filters.md)).
- [x] Task: Qualify filter date labels, checkbox role/state, large-font visibility, RTL rendering and 48 dp touch target semantics in the Compose test harness (see [review](review-20261024-import-accessibility.md)).
- [x] Task: Migrate the recovery empty-state message into a lifecycle-disposed ComposeView, preserving `recovery_empty` and Activity-owned query state; qualify its visibility transition and no-side-effect behavior (see [review](review-20261024-recovery-empty.md)).
- [x] Task: Review and fix the historical import history Compose slice; qualify empty and populated panels plus explicit rendered session opening on the API36 emulator (66a73b1; see [review](review-20261024-import-history.md)).
- [x] Task: Perform Conductor review, apply the bounded PermissionController diagnostics, and rerun affected host checks. Record hosted API33/API36 passes and the unresolved API26 import permission prompt; retain the rendered matrix as an open acceptance gate (see [review](review-20261025-hosted-ui-matrix.md), commits `ac42f2a` and `b5c2a90`).
- [x] Task: Review the historical-import destination selector slice; verify host/permission-denied rendering, explicit opaque-token selection, and no import side effects; record provider-backed selection and restored-calendar acceptance as pending in [review](review-20261024-import-destination.md).
- [x] Task: Review the historical-import access-action slice; verify explicit callback dispatch, stable host and no permission request during composition; keep runtime grant/deny/revocation checks pending in [review](review-20261024-import-access.md).
- [x] Task: Review the historical-import introductory-text slice; verify exact zone-formatted copy, stable host and no import side effects in [review](review-20261024-import-intro.md).
- [x] Task: Move the recovery introduction and retention-policy copy into lifecycle-disposed Compose hosts, preserving Activity-owned permissions, retention execution and query state; verify component rendering and exact API36 resource text in [review](review-20261024-recovery-copy.md).
- [x] Task: Review the recovery copy slice; distinguish the passing focused panel/Activity evidence from the unqualified fixture-backed full-class attempt in [review](review-20261024-recovery-copy.md).
- [x] Task: Move the automatic-settings introduction and permission-access action into lifecycle-disposed Compose hosts; keep permission prompts and activation policy in the Activity and verify explicit callback plus no-activation behavior in [review](review-20261024-settings-access.md).
- [x] Task: Review the automatic-settings introduction/access slice, fix missing accessibility test-tag exposure, and rerun the focused component and API36 Activity checks (see [review](review-20261024-settings-access.md)).
- [x] Task: Replace the automatic logging call-type CheckBoxes with an Activity-owned Compose panel; preserve accessible resource IDs, Activity-owned activation decisions and selected call types through recreation (see [review](review-20261024-auto-call-types.md)).
- [x] Task: Review the automatic call-type panel, verify state callbacks and RTL/large-text semantics, and run the focused Android checks (see [review](review-20261024-auto-call-types.md)).
- [x] Task: Replace the automatic destination Spinner with a lifecycle-disposed Compose selector; keep provider discovery and destination IDs in the Activity and bind selections through per-load opaque tokens (see [review](review-20261024-auto-destination.md)).
- [x] Task: Review explicit destination choice, stable accessibility selector, and unchanged permission/provider ownership; keep rendered/provider runtime acceptance pending if no emulator is available (see [review](review-20261024-auto-destination.md)).
- [x] Task: Replace automatic-settings enable, pause and refresh Views with a lifecycle-disposed Compose action panel; keep confirmation, scheduler and refresh effects in the Activity and preserve stable accessibility tags (see [review](review-20261024-auto-actions.md)).
- [x] Task: Review automatic-settings actions for state parity, explicit callback dispatch and no composition effects; record hosted build and emulator-runtime boundaries in [review](review-20261024-auto-actions.md).
- [x] Task: Replace the recovery calendar-access View button with a lifecycle-disposed Compose action panel; keep the permission request in the Activity and preserve explicit user activation (see [review](review-20261024-recovery-access.md)).
- [x] Task: Review recovery access action rendering and callback ownership; verify composition does not request permission and record hosted/emulator acceptance boundaries (see [review](review-20261024-recovery-access.md)).
- [x] Task: Replace the automatic-settings import and recovery navigation Views with a lifecycle-disposed Compose action panel; preserve navigation IDs and keep `startActivity` in Activity callbacks (see [review](review-20261024-settings-navigation.md)).
- [x] Task: Review explicit navigation callbacks and rendered IDs; record hosted build and emulator runtime boundaries in [review](review-20261024-settings-navigation.md).
- [x] Task: Refresh current-main source-bound Android build, JVM, lint, Conductor and host safety-test evidence; leave new rendered acceptance pending while the authorized emulator is offline (see [implementation evidence](implementation-evidence.md)).
- [x] Task: Review the current-main evidence refresh, verify its source/artifact and test references, and preserve explicit emulator acceptance limits (see [review](review-20261024-current-main-refresh.md)).
- [x] Task: Review and refine sanitized hosted diagnostics for fatal logcat and resumed activity ownership; rerun the hosted matrix and keep API26/API33 acceptance open (see [review](review-20261025-diagnostics.md); commit `0a140e7`).
- [x] Task: Review the latest merged hosted API26/API33/API36 UI matrix result, reconcile the previously open hosted focus and permission-control findings, and retain separate device/operational gates (see [matrix result review](review-20261025-hosted-matrix-pass.md)).
- [x] Task: Review manual destination token ownership, explicit selection persistence, permission/provider boundary and test harness; compile Android test sources, run app unit tests/lint, and record hosted API26/API33/API36 acceptance as passed in run 40165971174 attempt 2 (see [review](review-20261025-manual-destination.md)).
- [x] Task: Reconcile the Compose requirements and decisions after rendered parity. The app suite covers the standalone prototype cases, the obsolete Views and duplicate writer are retired, and production acceptance follows the [Track 5 release gates](../release_20261020/verification.md#active-release-gates). [Implementation evidence](implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery).
- [ ] Task: Final checkpoint and archive only after original acceptance, or explicit justified deferral with documented consequences and reconsideration trigger.

## Phase: Review Fixes — manual destination runtime acceptance
- [x] Task: Diagnose the API26 keyboard-focus probe when its screen anchor is disabled; select an enabled clickable app control for the keyboard journey while preserving the visible-focus assertion. Android-test compilation passed. (fb034f3)
- [x] Task: Rerun the hosted API26/API33/API36 matrix on this exact source, preserve the first API26 failure, and verify the successful retry with fixture cleanup and artifact receipts (run 40165971174 attempt 2).

## Phase: Review Fixes — manual launcher Compose screen

- [x] Task: Review the complete manual launcher diff, correct the instrumentation assertion to inspect the Activity held in its array, and rerun Android test compilation, unit tests, lint, APK assembly, Conductor tests and format checks (commit `97a7739`; see [review](review-20261025-manual-screen.md)).
- [x] Task: Diagnose the first hosted failure and expose each stable manual-screen tag on its own Compose semantics node; split the rendered assertions to isolate any missing identifier (commit `ffab440`).
- [x] Task: Correct the rendered harness to query the stable Compose resource IDs in ID mode rather than searching for them as visible text (commit `733ffc2`).
- [x] Task: Rerun the pure Compose callback test and manual provider journey on API26/API33/API36, then record exact-source receipts and cleanup results (PR #86 hosted matrix run 40170407847; see [review](review-20261025-manual-screen.md)).

## Shared build handoff pilot — 6 December 2026

Related [issue #207](https://github.com/edithatogo/CallTrack/issues/207). The
new `.github/workflows/shared-android-build-canary.yml` builds the exact debug
and instrumentation APKs once using the unchanged `run_slice_build.py` command,
then exercises the existing independent lifecycle and callback crash-window
harnesses on two fresh emulators. The producer and both consumers share the
same Git checkout commit/tree and Actions run/attempt. No cross-run cache,
release artifact, signer secret, or alternate test selector is permitted.
The download action enforces transport digest verification; the receiver
requires exactly the two debug APKs, the original successful build receipt,
and the manifest, checks every original input and SHA-256, refuses symlinks,
extra files, pre-existing destinations, and stale identities. The native
harnesses independently recheck source and APK identities before installation.
On a failed-job-only retry, the old attempt's bundle is refused; rerun the
whole canary to produce a fresh bundle. Retain the producer and both consumer
receipts before considering replacement of the duplicate builds.

Six focused synthetic host tests passed on available Python 3.13.5 after
missing-module RED. The selected repo-local Python 3.15.2 and full host suite
must pass in CI; Android execution and wall-clock/runner-minute savings have
not yet been qualified. The existing protected hosted UI, lifecycle, callback,
release, benchmark and security jobs remain unchanged. This is a canary,
not promotion of shared artifacts or a reduction in test coverage.

### Shared-build security follow-up — 6 December 2026

The original [hosted canary](https://github.com/edithatogo/CallTrack/actions/runs/47646560723)
on `7a10f343` passed its producer and both fresh-emulator consumers, including
the existing lifecycle and callback crash-window tests. It is not accepted:
managed CodeQL flagged 17 uncontrolled path-expression results in
`scripts/shared_slice_bundle.py`, rooted in the environment-derived staging path.

The corrected candidate uses one fixed checkout-relative
`.local/shared-slice-transfer` path, treats the advertised workspace as a
string equality check only, checks all path components for symlinks, rejects
absolute/parent components and pre-existing consumer transfer locations.
Upload includes the fixed hidden staging directory only. No rule is suppressed.
The two added path-boundary regressions failed against the earlier module,
then all eight focused tests passed on local Python 3.13.5. The selected
Python 3.15.2 full host qualification, managed CodeQL and a new full native
canary are required. The earlier successful artifact is not re-used as
qualification of the corrected source. The required independent native UI
workflow remains unchanged.

### Canary producer dependency-cache correction — 7 December 2026

On `372a6539`, the initial shared-build producer and callback passed;
the lifecycle job reported an Android LOW_MEMORY exit and the independent
UI job reported app/test-process low-memory kills. One complete producer
and dependents retry was requested to maintain same-attempt binding. The
[retry producer](https://github.com/edithatogo/CallTrack/actions/runs/47658007322/job/146115026166)
failed before either consumer ran: Maven Central returned HTTP 429 for the
pinned Robolectric SDK JAR during prepareRobolectricSdk. This is a new
infrastructure failure, not a qualified native pass.

The receiving-main [Strict Compose job](https://github.com/edithatogo/CallTrack/actions/runs/47657859292/job/146108344775)
saved exact dependency cache key
`calltrack-gradle-artifacts-v1-Linux-X64-d51deeb1776c98996508811a3281705bc99d300fc7ef503ccab2f441cbceebe9`.
Reuse the same immutable restore-only step in the independent canary
producer before its existing complete build. No fallback key, PR save,
compiled output, metadata, credential, consumer cache or trust-policy
change. The independent consumer/receipt contract remains intact.
A static contract check against the exact prior and revised workflow
failed before insertion and passed afterward; a persistent Python
regression is added for hosted qualification. Actual restore, build,
both native consumers, protected UI, CodeQL and offline scans remain
required on the new head. Receive independent #224 Rust-only main
without altering accepted compiler or verification metadata.

### Shared recovery integration candidate — 6 December 2026

Follow-on to [#220](https://github.com/edithatogo/CallTrack/pull/220) and
[#207](https://github.com/edithatogo/CallTrack/issues/207). The corrected
[handoff run 47648320731](https://github.com/edithatogo/CallTrack/actions/runs/47648320731)
and all 13 protected checks passed on `3b0a6c6a`. The canary subsequently
received restored all-branch offline security coverage from #221 without
changing any canary/test blobs; exact receiving-head requalification is
required before its own integration.

The stacked promotion reuses the existing Strict Compose build, not a
second debug build. It preserves its lint, unit, screenshot, Java format,
dependency-audit, debug/instrumentation and release tasks. Selected
lifecycle and callback jobs consume only the exact same-run/attempt
handoff using the already tested fixed-path verifier. Each native job
retains its original dedicated emulator, assertions, evidence and cleanup.
The independent hosted UI and benchmark job is unchanged. The original
lifecycle and callback workflow entry points remain available for explicit
manual qualification, and the canary remains independent.

The recovery selector compares the checkout to its verified first parent
for a single push or PR receiving diff, with no rename hiding and no
event-derived Git arguments. The original affected path sets are covered;
common build/harness files or unknown changes run both suites. Only
known editorial README/Conductor Markdown paths omit both additional
recovery jobs. Missing or mismatched ancestry, multiple-commit pushes,
empty/unavailable diff and explicit dispatch run both. Required UI and
all original Strict Compose checks continue on documentation changes.
Selection is recorded in the job outputs. The protected `slice` check
becomes an always-evaluated aggregate: the complete build must succeed
and every selected suite must succeed; only an explicitly unselected
suite may be skipped. This strengthens the existing required check
without changing its name or branch protection. The old automated
standalone native builds are disabled only by the proposed promotion.

Six focused host regressions passed on local Python 3.13.5 after a
missing-module RED. Exact selected-runtime, workflow/security, full native
and receiving-main qualification remain open. This is a stacked draft,
not a replacement of the accepted CI. Measure matched runner-minutes
and critical path before claiming savings; consumers now wait for the
producer and independent hosted UI remains parallel. An interrupted
same-attempt handoff requires a complete rerun rather than a consumer
using stale producer output.

### Consolidated recovery qualification and runtime follow-up

The [stacked run 47652462654](https://github.com/edithatogo/CallTrack/actions/runs/47652462654)
on head `b9597489` passed the complete Strict Compose producer, both selected
native recovery consumers and the protected-name `slice` aggregate.
The three [producer](https://github.com/edithatogo/CallTrack/actions/runs/47652462654/artifacts/15989276660),
[lifecycle](https://github.com/edithatogo/CallTrack/actions/runs/47652462654/artifacts/15988834445)
and [callback](https://github.com/edithatogo/CallTrack/actions/runs/47652462654/artifacts/15989247663)
archives were independently downloaded; their SHA-256 digests match GitHub's
published digests. All three original build receipts are byte-identical,
SHA-256 `476053da9f8fdd52593e043103e28d8377958674261a229945f7aac406bec724`,
exit 0, 392 input identities, unchanged inputs and identical APK hashes.
Both consumer manifests bind checkout `10a1b4219310d8afe1da1047ce155075ede5f32e`,
tree `a5b8fe40777b8d552a96d4d453354f0b3469d45d`, run 47652462654/attempt 1,
and receipt/APK digests. Lifecycle recovery, reboot, Doze, held process,
restoration and cleanup passed; callback saved/scheduled/submitted cases and
cleanup passed. The independent hosted UI check also passed. Managed CodeQL
was not triggered on the feature-branch target; this is not main acceptance.

The original producer used 696 seconds, lifecycle 370, callback 204 and
aggregate 11 (1,281 runner-seconds, 21.35 minutes total). End-to-end
producer/consumer/aggregate interval was 1,095 seconds (18.25 minutes).
Compare against equivalent accepted-main runs after promotion; no matched
causal cost or critical-path estimate yet. The original slice-build phase
took 151.6 seconds in the retained producer receipt.

The aggregate previously selected the manifest Python but invoked a global
interpreter. The follow-up creates a repo-local .venv, verifies it with the
existing runtime guard and runs the same acceptance predicate through
.venv/bin/python. A focused static regression failed on the exact prior
aggregate job fixture and passed after correction on available Python 3.13.5;
the selected runtime and complete workflow must pass in hosted CI.
No acceptance predicate, required check name, branch protection or
application code changed. Keep this PR stacked and draft until #220 is
received, then retarget to main and qualify every required context.

## Private pilot acceptance

- [~] Verify the Expressive source and calendar list, keyboard traversal, TalkBack, dark theme, large text, resizing, predictive back and Roborazzi snapshots with fictional identities.

See [pilot qualification](../telecom_accounts_20261213/qualification.md) for tested scope and remaining checks.
