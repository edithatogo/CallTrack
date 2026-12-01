# Track 14 implementation checkpoint — 2026-10-23

## Android 17 native screen roots and durable delivery

The manual launcher, automatic settings, historical imports, and recovery each
use one lifecycle-bound Compose root with shared safe drawing insets and
scrolling. Material 3 supplies buttons, checkboxes, and date fields. The
Activities own permission prompts, destination selection, confirmation, and
delivery effects. Enabled and disabled controls keep their accessible roles
and labels. The rendered harness checks each button's touch point against
the visible scroll viewport before tapping it.

The four rendered suites passed with the replacement roots before the legacy
View libraries and writer were removed. Their app APK SHA-256 was
`bf0d3ac234457c8a84e34d78cb3faa980f6a9ffc36320351ecf0be8b16bc5eac`.
After retirement, the same suites passed against
[source 76cc0c4](https://github.com/edithatogo/CallTrack/commit/76cc0c4d380bc5478187fe637eb839d7629cd816)
on Android 17 API 37 arm64, build CP41.260831.015, with 16 KiB pages. The
final debug APK SHA-256 is
`4e19b6d797f217cc6c09bb538261c56a8c9e8366c14b5cb35274f0f6faba9f67`.

- `qualify_parity_ui.py` passed settings (18), historical imports (11),
  recovery (9), and accessibility (2). The suites checked accessible roles
  and labels, keyboard focus, large text and RTL, permission revocation,
  destination removal, import cancellation, and process death back into the
  same task. The checks verified cleanup and package removal. A first
  final-build run timed out during Activity teardown while a second
  emulator was booting. The complete rerun used one emulator.
- On the same APK, TalkBack touch exploration and Switch Access hardware
  scanning each highlighted and opened Automatic logging settings, Historical
  imports, and Delivery review and recovery. The synthetic guest's service
  settings were restored and the app was removed.
- `qualify_slice_device.py` (5), the Room store suite (39),
  `qualify_parity_provider.py` (9), and
  `qualify_parity_lifecycle.py` (11) passed. These checks exercised the actual
  durable writer, existing receipts, uncertain writes, concurrent delivery,
  permission revocation, edits and deletions, offline and Doze operation,
  and guest reboot. The provider fixtures and test packages were removed.
- The development-key package upgrade passed 15 instrumentation checks with
  synthetic historical schemas, including rollback, retry, newer-schema
  preservation, recovery, and rejection of wrong-signer and downgrade
  attempts. The `qualify_release_upgrade.py --provider-schema` receipt
  SHA-256 is `a5ae725eb8dabadea97db10f3d01e30212d83c87b13449f92d49087fc9e8aec1`.
  Production signing, account-calendar readback, and observation follow
  [Track 5](../release_20261020/verification.md#active-release-gates),
  [Track 6](../kotlin_20261020/plan.md) and the [prerequisite deferral](prerequisite-deferral.md).

`DurableDelivery` is the sole production path to creating a calendar event.
Manual logging, automatic logging, and approved imports share its outbox.
The old `SliceEngine.run/save` algorithm and receipt writer were retired
after the replacement was qualified. The existing contract types and
legacy receipt reads remain in use. The moved regression verifies that
manual delivery rejects an unavailable calendar before reading the call log.
It failed before the destination guard was restored and passed afterward.

The Ponytail review reused Material 3 1.5.0 from the existing Compose BOM.
The resolved runtime graph shrank from 94 to 77 artifacts with the removal
of AppCompat, Fragments, Material Views, and their unused dependencies.
The diff removes a net 515 production Kotlin lines. Lifecycle and tracing
retain their qualified versions through constraints. All 15 added
verification checksums matched canonical Google Maven bytes, and the
runtime notices follow the resolved graph. Strict Gradle verification,
119 JVM tests, APK assembly, Android lint, and the 256 host regressions
passed.

[GitHub issue #116](https://github.com/edithatogo/CallTrack/issues/116) ·
[Hosted Android 17 acceptance](https://github.com/edithatogo/CallTrack/actions/workflows/track14-hosted-ui.yml)

### Hosted recovery follow-up

The first main run timed out waiting for the recovery receipt to become
confirmed after the fixture restored an edited event title. The tap helper
could start a new scroll after its final idle wait. It now settles after
revealing a control, then resolves its enabled, reachable node without
scrolling before sending one physical tap. The existing test still checks
the receipt state, event content, user deletion, and explicit suppression.
All nine recovery checks and fixture cleanup passed locally on the same
Android 17 arm64 app APK. [First main run](https://github.com/edithatogo/CallTrack/actions/runs/45354909299/attempts/1).

A separate hosted run reached the queued approval check before Android's
dialog callback published the Activity state. The test now waits for that
state on the UI thread while the executor remains held. The same journey
then backgrounds and resumes the Activity, releases the executor, and
checks that the receipt is still pending and no event was created.
[Queued approval failure](https://github.com/edithatogo/CallTrack/actions/runs/45360102878/attempts/2).

## Historical import date and call-type filters — 2026-10-24

Historical import's date range and incoming/outgoing/missed controls now render
in a lifecycle-disposed `ComposeView` hosted at the new stable
`import_filters` ID. Existing `import_from`, `import_to`, and call-type tags,
default values and `Activity` saved-state keys remain. The Activity remains the
owner of parsing, destination selection, permission checks, session creation,
preview/confirmation and delivery. Rendering and filter edits do not create
import sessions or write calendar events.

The new Activity Compose instrumentation test covers initial controls,
explicit date input and call-type toggle, Activity recreation, saved filter
state, and disabled import actions/no session creation. The component test
separately checks that only explicit input emits state changes. The former
accessibility-tree helper failed to synthesize the checkbox tap reliably on
this emulator; the final acceptance uses Compose's instrumented semantics and
pointer input at the Activity level, which passed. The legacy helper was
restored unchanged apart from retaining its existing keyboard-dismiss helper.

With the selected JDK17 and SDK36/API36 emulator, the focused command
`bash ./gradlew :app:testDebugUnitTest :app:lintDebug
:app:compileDebugAndroidTestKotlin :app:connectedDebugAndroidTest
-Pandroid.testInstrumentationRunnerArguments.class=com.markobl.calllogsync.slice.AutomaticSettingsTest,com.markobl.calllogsync.slice.HistoricalImportActivityComposeTest,com.markobl.calllogsync.slice.HistoricalImportFiltersPanelTest`
passed. All five selected instrumentation tests passed; unit tests, lint and
Android-test Kotlin compilation also completed successfully. Pinned ktfmt0.59
formatting, the 19-test Conductor suite, `scripts/verify_conductor.py` (218
documents, 21 tracks and 25 synthetic scenarios), and `git diff --check` passed. The exact
scope, review findings and remaining acceptance limits are recorded in
[the import filters review](review-20261024-import-filters.md).

## Historical import accessibility, large font and RTL — 2026-10-24

The Compose filter test now verifies the date fields' accessible content
descriptions, checkbox role and on state, and a minimum 48 dp row height under
2x font scale and RTL layout direction. It also asserts the date fields and
call-type control remain displayed. A first test attempt incorrectly called a
Compose synchronization assertion from inside `runOnIdle`; moving the semantics
read to the test thread fixed the test-harness misuse. The selected test then
passed both filter component cases on the API36 emulator. This is Compose
semantics and layout evidence, not a live TalkBack or Switch Access session.
See [the accessibility review](review-20261024-import-accessibility.md).

## Recovery empty-state Compose slice — 2026-10-24

The recovery empty-state `TextView` was replaced with a lifecycle-disposed
`ComposeView`, retaining the `recovery_empty` resource ID. The Activity still
sets the visible state only after its bounded ledger page returns; the Compose
panel only renders the supplied localized message. The Activity test verifies
the host type and waits for the localized message after the ledger query; the
panel test verifies hidden and visible states without callbacks. The selected
JDK17/SDK36 run of
`:app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin
:app:connectedDebugAndroidTest` passed all eight selected API36 instrumentation
tests. This completes the remaining native presentation inside the recovery
list; recovery intro and permission prompts stay Activity/native-owned. See
[the recovery empty-state review](review-20261024-recovery-empty.md).

## Historical import session history Compose slice — 2026-10-24

The history heading, at most ten session buttons and localized empty message
now render in a lifecycle-disposed `ComposeView` retaining `import_history`.
The Activity still queries `SqliteImportStore`, decides the page/cursor,
formats labels and maps random per-query UI tokens back to session IDs. Stale
tokens are ignored, and the existing `loadSession` path remains the only resume
action. Rendering a row does not read or write provider data, confirm an import
or resume delivery.

The API36 `calltrack-track14-api36` emulator run used the qualified JDK
17.0.21+9 and SDK36. The focused command
`:app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin
:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.markobl.calllogsync.slice.HistoricalImportHistoryPanelTest,com.markobl.calllogsync.slice.HistoricalImportHistoryActivityTest,com.markobl.calllogsync.slice.AutomaticSettingsTest`
passed. All six selected instrumentation tests passed, including empty and
populated panel behavior, an actual rendered history-row touch that loads one
synthetic SQLite session, and the Activity empty-host assertion. JVM tests,
lint, Android-test Kotlin/Java compilation, ktfmt0.59, google-java-format1.24.0
AOSP mode and `git diff --check` passed.

The fixture-backed `ImportUiTest` was also invoked without its required
`fixtureToken` and calendar permission setup; it failed before fixture setup
and is not counted as acceptance. The new standalone history Activity test
uses a synthetic database session and no CallLog/calendar permissions. Wider
font/RTL, TalkBack/Switch Access, permission/revocation, process restoration,
other Android versions, full provider journeys and release acceptance remain
open. See [the import history review](review-20261024-import-history.md).

## Change

The automatic settings screen now renders its four read-only state/counts/action
feedback/last-run labels through lifecycle-disposed ComposeViews. The original
Android view IDs are retained. The Activity remains the sole source of formatted
state and owns every provider, permission, scheduler, confirmation, navigation
and asynchronous action. Compose has no app effects. Manual logging, import and
recovery screens remain Views and are not claimed migrated.

## Local verification

Using the selected JDK17.0.21+9 and Android SDK36:

- `bash ./gradlew :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin`
  passed after fixing the first instrumentation-test assertion import.
- `bash ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`
  passed; existing app JVM tests and both app/test APK packaging completed.
- Final repeat of the five focused tasks passed after formatting the Kotlin
  files with the pinned ktfmt0.59.
- `.local/dependency-refresh-20261023/python/cpython-3.15.1-macos-aarch64-none/bin/python3.15
  -m unittest discover -s tests -p test_gradle_verification_policy.py` passed
  all3 tests, including rejection of renamed variant artifacts without their
  allowlisted module metadata.
- The same repo-local Python3.15.1 runtime ran
  `-m unittest discover -s tests -p test_verify_conductor.py` (12 tests, pass)
  and `scripts/verify_conductor.py` (180 documents,21 tracks,25 scenarios,
  pass). Review corrected the scoped-deferral sequence gate: Track14 may proceed
  locally with its linked record while Track15 remains blocked.
- The focused rendered test `AutomaticStatusPanelTest` passed on the API36
  `calltrack-parity-api36-recovery-20261021` emulator (1 test). It verifies the
  supplied text, status tag and polite live-region semantics.
- Exact selectors:
  `bash ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.markobl.calllogsync.slice.AutomaticStatusPanelTest`
  passed1 test, and the same command with
  `class=com.markobl.calllogsync.slice.AutomaticSettingsTest` passed3 tests.
- After the Activity lifecycle fix,
  `bash ./gradlew :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`
  passed. A focused Kotlin/Android-test Kotlin compile also passed after the
  final deprecated-callback annotation and formatting.
- `AutomaticSettingsTest` passed on the same emulator (3 tests), including
  opening settings without enabling logging, plus the existing import/recovery
  no-side-effect checks. Its first host run exposed a real crash: the platform
  `Activity` did not provide a `ViewTreeLifecycleOwner` to `ComposeView`. The
  Activity now extends AndroidX `ComponentActivity`, and content is set after
  the view hierarchy attaches. The rerun passed all three tests.
- The first isolated rendered-test invocation exposed a test-only manifest
  omission for `ComponentActivity`; adding that activity declaration allowed
  the focused component test to run and pass. Failure output remains in local
  Gradle test reports.
- The selected emulator was shut down cleanly after the focused runs. These
  results qualify API36 only and do not cover permission revocation, process
  restoration, font/RTL, TalkBack/Switch Access, manual logging, import or
  recovery migrations.
- No physical device is attached. Physical calls and selected calendar routes
  remain pending; this work does not alter the observation journal.

## Dependency trust and limits

The newest official BOM 2026.09.00 resolved Compose1.12.1 and was rejected after
AGP8.13.2 reported requirements for AGP9.1 and compile SDK37. The app remains on
its qualified AGP8.13.2 / compile SDK36 toolchain and selects BOM2026.03.00
(Compose UI/Foundation1.10.5). Gradle's candidate generation added no
unaudited trust exceptions: all193 new artifact/metadata entries were compared
with canonical HTTPS repository bytes; all67 new binary artifacts matched, and
their POMs declared Apache-2.0 or BSD-3-Clause. Forty-two embedded notice files
were recorded in the local audit receipt. POM metadata and byte agreement are
not independent signatures, legal clearance, or release approval. The original
739 verification entries were preserved exactly; the policy now has940 entries.
See [metadata audit](dependency-metadata-audit.json) and
[runtime/licence metadata audit](dependency-runtime-audit.json). The direct
ComponentActivity runtime dependency introduced8 additional module/POM entries;
all8 match canonical Google Maven repository bytes in the
[follow-up audit](dependency-componentactivity-audit.json).

The audit initially failed on direct Maven paths for Gradle-renamed Android
variant artifacts. The checker now resolves a variant only when the canonical
`.module` metadata hash is itself allowlisted and its variant binds the exact
artifact hash. The initial failed attempt remains in local `.local` evidence.

## Remaining Track 14 work

Migrate manual logging, historical import and recovery incrementally; execute
the rendered and existing settings tests on a healthy qualified emulator; test
permissions/revocation, lifecycle recreation, font scaling, RTL and accessibility;
verify no provider behavior changed; then complete review and handoff. Tracks5
and6 remain open under the scoped deferral. Track14 is not complete.

## Rendered accessibility selectors and import actions — 2026-10-24

Custom Compose action buttons now expose merged button semantics, their visible
or explicit accessibility label, and stable resource-ID-compatible test tags.
Historical-import call-type filters expose a merged checkbox role, label,
checked state and test tag. Tests cover disabled actions, absence of callback
effects during composition, explicit enabled taps, and filter semantics at
large font scale/RTL. The rendered accessibility test now inspects
`AccessibilityNodeInfo` from the active window, checking actual visibility,
clickability, focusability, label and 48 dp bounds instead of traversing the
underlying View tree.

The import instrumentation assertions now verify the selected destination and
that selected/stopped history rows resolve to the prepared session identity.
The UI harness refreshes accessibility nodes before querying them and avoids
waiting for global idle when tapping an ongoing stop action. The Track 14 UI
qualifier accepts only the exact `calltrack-track14-api36` guest, keeps that
allowlist separate from other harnesses, and compiles only the two freshly
installed app/test packages before instrumentation.

The local build command `:app:testDebugUnitTest :app:assembleDebug
:app:assembleDebugAndroidTest :app:lintDebug` completed successfully using the
isolated JDK17.0.20.1+1 and SDK36. The build receipt records
`inputs_unchanged=true`, app APK SHA-256
`53fd751266e25d08e168c6aff359eba25cd8b9ea3b4a8928d80a236d167aad4c`, and
instrumentation APK SHA-256
`47d4d55ca30cf6c6fe5347e3341c8c1f61a4f6e54ff94298f4bf30598ac3d161`.
The focused Python3.15.1 harness tests passed (3 target-selection and 16 UI
safety tests), as did `git diff --check`.

Rendered instrumentation did not run. ADB first reported the existing
`emulator-5554` guest as online, but guest property/console requests timed out;
after an ADB-server reset without restarting the computer, the guest was
offline. A read-only clone on port5556 exited with status139 and QEMU
unresponsive-thread diagnostics, then also went offline. The existing QEMU
process is blocked in uninterruptible I/O; it was left untouched. This is a
local host/emulator blocker, not an application test result. The exact native
acceptance and broader permission, process-recovery, accessibility and Android
version-matrix gates remain pending. See the
[rendered accessibility review](review-20261024-rendered-accessibility.md).

## Manual logging presentation slice — 2026-10-24

The manual “Log latest call” action and feedback moved into a small Compose
Foundation panel hosted by a lifecycle-disposed ComposeView. The picker and
permission request remain native. `CalendarSliceActivity` still owns the
explicit tap callback, call-log permission check, asynchronous delivery, result
mapping and state updates; composition performs no provider access or writes.
The original native action was removed and the new host has a stable resource
ID. The panel exposes a button role, disabled semantics, a 48 dp minimum touch
height and polite live feedback.

The regression test was added before implementation and initially failed to
compile because the panel and state type were absent. It now compiles and checks
that the action is disabled until a destination is available and only invokes
delivery after an explicit tap. The repo-local JDK 17.0.21+9/SDK 36 run of
`:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passed (50
actionable tasks; final rerun after formatting executed 6, with 44 up-to-date).
`:app:assembleDebug :app:assembleDebugAndroidTest` also passed (86 actionable
tasks; 9 executed, 77 up-to-date). The Kotlin sources were formatted with the
pinned ktfmt 0.59. The Conductor verifier fault suite passed 19 tests, and
`scripts/verify_conductor.py` validated 211 documents, 21 tracks and 25
synthetic scenarios. No AVD was initially present. A local API 36 profile
was created using the installed arm64 image, but it remained `offline` during
this checkpoint; the rendered regression has therefore not run. See
[slice review](review-20261024-manual-logging.md). This checkpoint does not
qualify lifecycle recreation, permission revocation, RTL/font scaling or
TalkBack/Switch Access.

## Historical import status slice — 2026-10-24

The import summary and feedback are now separate lifecycle-disposed ComposeViews
with their original `import_summary` and `import_feedback` resource IDs. Compose
Foundation `BasicText` renders Activity-owned strings with polite live-region
semantics. The selected destination, date fields, call-type filters, history
navigation, preview/confirmation dialogs, bounded delivery loop, stop/cancel
behavior and saved session remain in `HistoricalImportActivity`; this slice
does not change import authority or persistence.

`HistoricalImportStatusPanelTest` checks summary/feedback rendering and state
updates. The first focused compile failed because the panel types were missing;
after implementation, `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin`
passed. The final targeted run of `:app:testDebugUnitTest
:app:compileDebugAndroidTestKotlin :app:assembleDebug
:app:assembleDebugAndroidTest` passed: 91 actionable tasks, 15 executed and 76
up-to-date. After all slice records were added, the 19-test Conductor fault
suite passed and `scripts/verify_conductor.py` validated 213 documents, 21
tracks and 25 synthetic scenarios. The rendered panel test and existing
synthetic import effect tests remain unexecuted because the new API 36 emulator profile
does not reach `adb online`.

## Receipt recovery feedback slice — 2026-10-24

The read-only recovery feedback text moved into a lifecycle-disposed
ComposeView with the existing `recovery_feedback` ID and polite live-region
semantics. All record reads, calendar lookups, check/suppress/reapproval actions,
confirmation dialogs, retention operations and pagination remain in
`ReceiptRecoveryActivity`; composition performs no recovery or calendar work.

The regression test initially failed because `RecoveryStatusPanel` did not
exist. After implementation and ktfmt 0.59 formatting, the selected JDK17.0.21+9
/ SDK36 run of `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin
:app:assembleDebug :app:assembleDebugAndroidTest` passed (91 actionable tasks;
15 executed, 76 up-to-date). Rendered feedback and synthetic recovery workflows
remain unexecuted because the API36 emulator profile stays offline. See the
[slice review](review-20261024-recovery-status.md).

## Recovery cards and actions — 2026-10-24

Recovery cards/details and the check, suppress, reapproval, open-event, refresh,
retention and pagination controls now render in lifecycle-disposed ComposeViews.
`ReceiptRecoveryActivity` still owns formatted database/provider reads,
permission requests, native confirmation dialogs, all receipt/calendar effects
and operation sequencing. The existing `recovery_refresh`, `recovery_feedback`,
`recovery_rows` and `recovery_empty` view IDs remain; new card, retention and
navigation hosts are identified by stable IDs. Compose state contains only
formatted display details, action eligibility and opaque per-render tokens; the
Activity holds the receipt/calendar mapping and ignores stale tokens. No
dependency, persistence or receipt identity changed.

The new `RecoveryCardsPanelTest` verifies card state, busy/ineligible controls,
the read-only event-open availability during background work, and that card,
management and pagination callbacks only fire on explicit taps. All four panel
tests passed in the final focused API36 emulator run. The provider-backed
`RecoveryUiTest` methods passed with one bounded synthetic LOCAL calendar token:
fixture preparation, queued-approval withdrawal on leave/return, permission
cancel then explicit reapproval, read-only existing-effect check, edit/deletion
and suppression, retention, and exact fixture cleanup. No physical phone, phone
call, user calendar or remote account was used. The initial unscoped Gradle run
without `fixtureToken` failed as expected by the provider test guard; the
qualified methods were rerun individually with the required synthetic token.

JDK17.0.21+9 compiled production and instrumentation Kotlin against SDK36.
Formatting used the checksum-verified pinned ktfmt0.59 artifact. The wider
`AutomaticSettingsTest` run passed its automatic-settings and recovery-open
checks but exposed a separate existing `HistoricalImportActivity` selector
failure (`import_create` was not found by the rendered accessibility helper).
That import-control migration/test issue remains open and is not attributed to
the recovery-card changes. Font/RTL, TalkBack/Switch Access, recreation/process
restore, destination disappearance, minimum/intermediate OS matrix and full
Track14 acceptance remain pending. See the [recovery cards review](review-20261024-recovery-cards.md).

## Compose test-tag accessibility selector — 2026-10-24

The rendered `AutomaticSettingsTest` exposed that Compose maps
`testTagsAsResourceId` tags to raw accessibility resource names, while the
test helper recognized only package-qualified Android resource IDs. The import
create-action panel now has a parent semantics node enabling tag exposure, and
`RenderedUi` matches either the raw tag or the package-qualified resource ID.
The helper still checks the target package before injecting any touch.

The selected JDK17.0.21+9 / SDK36 run passed `:app:testDebugUnitTest
:app:lintDebug :app:compileDebugAndroidTestKotlin` and all three
`AutomaticSettingsTest` methods, including no-preview/no-confirm behavior on
opening the historical import screen. `HistoricalImportActionsPanelTest` also
passed on the API36 AVD. The fixture-backed delivery journey remains pending;
its setup and UI phases were attempted in separate Gradle invocations, which
did not preserve the emulator app's Calendar permission. See the [review](review-20261024-accessibility-selector.md).

## Historical import destination selector — 2026-10-24

The historical-import native Spinner is now a lifecycle-disposed ComposeView
retaining `import_calendar_picker`. The Activity continues querying writable
calendars, checking permissions, saving/restoring the selected calendar ID,
and handling all previews and imports. Compose sees labels and fresh opaque
tokens only; the Activity maps current tokens back to IDs and ignores stale
callbacks. The component uses the existing Compose UI/Foundation stack without
adding dependencies. Its selected value is exposed as the button's accessible
label; when no choices are available, the control is disabled and shows the
localized unavailable message.

On API36 `calltrack-track14-api36`, `HistoricalImportDestinationPanelTest`
passed both enabled selection and unavailable-state checks. Its explicit tap
returned only the current opaque token, and the selected label was exposed in
the accessibility tree. `HistoricalImportActivityComposeTest` verified the
stable Compose host and disabled no-permission state. The combined focused
`HistoricalImportDestinationPanelTest`, `HistoricalImportHistoryPanelTest`
and `HistoricalImportActivityComposeTest` run passed five instrumentation
tests; after the accessibility-label adjustment, the destination component's
two tests passed again. JVM tests, lint and Android-test Kotlin/Java compilation
passed. Pinned ktfmt0.59 and `git diff --check` passed.

Provider-backed calendar selection, saving/restoring an actual selected
calendar, permission revocation, destination disappearance, TalkBack/Switch
Access and broader lifecycle/OS acceptance remain pending. No import was
previewed or delivered in these selector tests. See the
[destination selector review](review-20261024-import-destination.md).

## Historical import permission-access action — 2026-10-24

The native permission-access button now renders in a lifecycle-disposed
ComposeView with stable `import_access_panel` host ID. Its only callback is an
explicit tap that enters the existing Activity `requestPermissions` flow for
Call Log and Calendar access. Compose does not request, inspect or grant
permissions. The Android system dialog remains the consent surface; no
dependency or persistence changes were made.

On API36 `calltrack-track14-api36`, the focused suite passed six tests across
the access component, destination selector, import history and Activity
Compose host. The access component test verified no request during composition
and exactly one callback on explicit tap. The Activity test verified the host
and action are rendered in the no-permission state. `:app:testDebugUnitTest`,
`:app:lintDebug`, Android-test Kotlin/Java compilation, pinned ktfmt0.59 and
`git diff --check` passed.

This does not qualify a system permission grant/denial/revocation journey or
provider behavior. Those remain pending with physical, live-accessibility and
OS-matrix gates. See the [access action review](review-20261024-import-access.md).

## Historical import explanatory text — 2026-10-24

The native intro TextView now renders through a lifecycle-disposed ComposeView
with a stable `import_intro_panel` host. The Activity still formats the
localized explanation with its selected time-zone ID and supplies the final
text to a read-only composable. The Compose panel starts no import or provider
work, and no dependency, session or persisted state changed.

On API36 `calltrack-track14-api36`, the focused suite passed seven
instrumentation tests across the intro, access action, destination selection,
history, and Activity host. The tests verified exact zone-formatted intro
visibility, enabled/disabled destination behavior, explicit opaque-token and
permission callback dispatch, and an empty session store when the Activity is
opened. `:app:testDebugUnitTest`, `:app:lintDebug`, Android-test Kotlin/Java
compilation, pinned ktfmt0.59 and `git diff --check` passed.

Provider-backed calendar selection, permission grant/denial/revocation,
TalkBack/Switch Access, wider font/RTL and OS matrix acceptance remain pending.
See the [intro review](review-20261024-import-intro.md).

## Recovery explanatory copy — 2026-10-24

The recovery introduction and retention-policy TextViews now render through
separate lifecycle-disposed ComposeViews with stable `recovery_intro_panel`
and `recovery_retention_copy` host IDs. The Activity still supplies the exact
localized resource text and owns permission prompts, recovery queries, expiry
work and calendar access. No dependency or persisted data changed.

On API36 `calltrack-track14-api36`, the focused pure-panel test verified both
strings and the focused Activity journey verified exact resource text and
both host IDs. `:app:testDebugUnitTest`, `:app:lintDebug`, Android-test
Kotlin/Java compilation, ktfmt0.59 and `git diff --check` passed. An initial
full `RecoveryUiTest` class run without its fixture failed seven fixture-backed
journeys; it is recorded as an invalid broad invocation rather than passing
acceptance. See the [recovery copy review](review-20261024-recovery-copy.md).

Screen-reader, large-font/RTL, permission and provider journeys, retention
execution, and wider OS acceptance remain pending.

## Automatic settings introduction and access — 2026-10-24

The automatic-settings introduction and permission-access Button now render
through lifecycle-disposed ComposeViews, preserving `auto_permissions` and
adding the `auto_intro_panel` host. The Activity supplies localized copy and
keeps the four-permission system request in its explicit callback. No request
occurs during composition. Calendar selection, filters, activation
confirmation and scheduling remain unchanged.

On API36 `calltrack-track14-api36`, the pure Compose test verified the
intro/access rendering and that only an explicit tap invokes the callback.
The focused existing Activity journey verified the exact intro copy and both
Compose hosts while confirming logging stayed disabled and no destination
was selected. The first rendered-tag assertion exposed that Compose tags were
not represented as resource IDs; `testTagsAsResourceId` was added and the
focused tests passed on rerun. `:app:testDebugUnitTest`, `:app:lintDebug`,
Android-test Kotlin/Java compilation, ktfmt0.59 and `git diff --check` passed.

System permission grant/denial/revocation, provider access, full settings
parity, accessibility and lifecycle acceptance remain pending. See the
[settings access review](review-20261024-settings-access.md).

## Current-main local verification refresh — 2026-10-24

Rechecked the merged Track14 source at `046624cf1a8b286f27eb08386e3da23071fac9c3`
in a clean managed worktree. The source-bound `scripts/run_slice_build.py`
receipt reports exit code 0, unchanged inputs and matching debug app and
instrumentation APK hashes. It used qualified JDK17.0.21.0.2 and Android SDK36;
the local receipt and Gradle log are retained under ignored `.local/` evidence.
The accompanying direct Gradle run passed `:app:testDebugUnitTest`,
`:app:compileDebugAndroidTestKotlin`, both debug APK assemblies and
`:app:lintDebug` (123 actionable tasks, all executed). The JVM report contains
119 tests, with zero failures, errors or skips. Lint reports 26 warnings and
3 hints, with no lint errors. Python3.15.1 `tests.test_parity_targets` and
`tests.test_parity_ui_safety` passed all 19 tests, and
`scripts/verify_conductor.py` accepted 246 documents, 21 tracks and 25
synthetic scenarios. `git diff --check` passed.

The current ADB readback lists only `emulator-5554` as offline; no healthy
authorized emulator is available for a new rendered run. The earlier
source-bound API36 rendered receipts remain evidence for their exact earlier
candidate and are not promoted to this candidate. Provider-backed destination
selection/restoration, permission revocation, process/lifecycle recovery,
TalkBack/Switch Access and the broader OS matrix therefore remain pending.
This refresh does not close Track14 or change any physical, remote-calendar or
release gate.

## SSD reattachment and isolated emulator retry — 2026-10-24

The PortableSSD reattached at `/Volumes/PortableSSD`. Its Android SDK responds
as ADB 1.0.41 / platform-tools 37.0.1; Android platform 36 and build-tools 35.0.0
are readable. Python 3.15.1 ran from the selected user runtime, and the selected
JDK reports 17.0.21.0.2. The existing build receipt still matches current-main
source inputs and both debug APK hashes.

The prior emulator process remains in macOS state `UEs` with 0.0% CPU, an offline
ADB guest and an open console port. Its launch record identifies a read-only
cloned test instance; it was left untouched. To avoid its AVD and locks, a
fresh Pixel 6 / API 36 AVD with a separate `/tmp` data directory was created. Its
hardware and image settings match the authorized AVD. Emulator 37.2.12 found the
system image and usable Hypervisor.Framework, but its QEMU main loop and CPU
threads became unresponsive and the process exited before Android boot. The
local macOS diagnostic records `EXC_BAD_ACCESS`/`SIGSEGV` in
`android::crashreport::CrashReporter::GenerateDumpAndDie` after the emulator
hang detector fired. No app or instrumentation package was installed and no UI
acceptance suite ran. This is a reproduced host/emulator failure, not an app
test failure; the diagnostic stays local and is not committed.

Added [a scoped hosted API36 UI workflow](../../../.github/workflows/track14-hosted-ui.yml)
to run the same synthetic settings, import, recovery and accessibility
journeys on a fresh Pixel6 emulator. It builds source-bound app/test APKs on
GitHub's Linux runner, requires the four suites to verify fixture cleanup and
package removal, and prints only suite outcomes, tested methods and screenshot
hashes. Hosted execution is pending. It cannot establish local ARM64 emulator
health, physical calls, remote calendar behavior or operational acceptance.
Local `actionlint`, Conductor integrity and the 19 Python 3.15.1 parity-target/UI
safety tests pass.

The first hosted attempt stopped in emulator-package setup before building the
app: `/dev/kvm` existed, but the ephemeral runner account lacked access. The
workflow now gives only the job account ownership of that runner-local device,
checks read/write access, and requires `emulator -accel-check` to pass before
continuing. The affected CI run is not emulator acceptance; the corrected run
must build, boot and pass all four suites before results are recorded.

On the next hosted attempt, KVM acceleration and the source-bound build passed,
and the API36 emulator booted successfully in about 52 seconds. The final AVD
identity comparison failed because the emulator console response included a
carriage-return line ending. The workflow now normalizes that response before
comparison and avoids printing raw emulator logs into public Actions output.
The following hosted attempt passed boot and identity verification. Rendered
settings, import and recovery journeys passed with cleanup and package-removal
readback, but accessibility failed in
`renderedAccessibilityLabelsTargetsAndKeyboardFocus`. Its full instrumentation
output remains in the ignored runner-local receipt and was not retained in the
public log, so the failing assertion is not yet known. Added a safe failure
summary that reports app test source frames and, for unlabeled controls, only
the resource ID and widget class. It suppresses rendered text and descriptions.
The failing control is the automatic incoming-call checkbox (`auto_incoming`,
`android.view.View`). Standard `toggleable` semantics alone did not resolve the
Android accessibility node, so the row now explicitly clears and sets its
checkbox role, checked state, content description and test identity while
retaining the toggle action. On the next run the settings screen advanced, then
the same unlabeled-node check found `import_incoming` on the historical import
screen. The import call-type filters had the same custom clickable pattern and
now receive the same explicit checkbox semantics; the Compose test asserts
their label too. JDK17/SDK36 unit tests and Android-test Kotlin compilation
passed before this import-panel change; its focused build/test and the hosted
native rerun are pending. A later hosted run advanced through the settings and
import call-type controls, then failed because a screen anchor did not expose
keyboard focus. The failing anchor was `import_calendar_picker`, which is
disabled until a calendar is available; the test had incorrectly demanded
keyboard focus from disabled controls. The assertion now requires focus only
for enabled anchors, while the traversal still requires visible keyboard focus
after Tab. Safe ID/state diagnostics remain in place. The hosted repository-slice
job also caught a ktfmt formatting issue in the new import-filter modifier; it
was formatted with the workflow's pinned ktfmt0.59 checksum, and the subsequent
full formatting check passed. The corrected hosted UI run is pending. No full
accessibility parity is claimed yet.

## Hosted API36 acceptance and wider OS-matrix follow-up — 2026-10-24

The public GitHub Actions run [40095495432](https://github.com/edithatogo/CallTrack/actions/runs/40095495432)
tested PR head `abecf4db8141f03bfd1b75b1b2d8119d645f204b`, later merged to
`main` as `7ef258896184f6f1a9b77bf4ce59181399fa4b4d`. A fresh Pixel 6 API36
x86_64 guest passed the settings, historical-import, recovery and accessibility
suites. The sanitized output identifies Android16 / SDK36, all four suite
outcomes, tested methods and 44 screenshot hashes. Every suite receipt reports
fixture cleanup and test-package removal; the qualifier also gates success on
restoring the emulator's original display/font configuration.

The first passing run followed two targeted accessibility repairs. The automatic
and import picker buttons had resource IDs colliding with their ComposeView
hosts; separate `*_calendar_picker_panel` host IDs let UI lookup target the
interactive tags. Hosted accessibility then passed those controls. The next
run passed the picker and showed the recovery accessibility anchor had named
the host `recovery_refresh` instead of the button `recovery_refresh_action`;
only the keyboard-focus anchor changed. The subsequent complete four-suite run
passed.

To extend the same source-bound journeys to minimum/intermediate Android, the
hosted workflow now has API26, API33 and API36 x86_64 entries. API26 uses the
Pixel2 profile; API33 and API36 preserve Pixel6. `sdkmanager --list` on the
qualified SDK confirmed the corresponding Google APIs x86_64 system images
exist. The matrix is pending hosted execution; no result is inferred from the
API36 run.

After refreshing to merged `origin/main`,
`scripts/run_slice_build.py` completed with exit code0, unchanged input hashes
and exact current-source binding across151 app/build inputs. It used the
qualified JDK17.0.21.0.2 and SDK36, passed all119 JVM tests with zero
failures/errors/skips, assembled the debug app and instrumentation APKs and
completed lint. The receipt records app APK SHA-256
`2f505e791555f95fb664feb680abba8908cb0eb7d87d0cd898c5f16a35ea583a` and
instrumentation APK SHA-256
`f6cf4f6872268e2808acdf648081b8f361b4beea39e375d8d82019c501e8403b`.
`actionlint`, the Conductor verifier (248 documents,21 tracks,25 scenarios),
formatting and `git diff --check` pass.

The phone remains absent from ADB and the only local guest is still offline.
This evidence does not qualify API26/API33 UI, local ARM64 emulator health,
manual TalkBack/Switch Access, physical calls, real account calendars or
operational observation.

The first API26/API33 matrix run ([#78](https://github.com/edithatogo/CallTrack/pull/78),
workflow run [40097121504](https://github.com/edithatogo/CallTrack/actions/runs/40097121504))
passed API36. API26 failed the rendered system-bars assertion and API33 failed
the permission/filter/pause/reopen journey. Both failures reported fixture
cleanup and package removal as verified. The public workflow summary retained
only source lines and hid the numeric inset and permission-dialog category, so
the runner now exposes allowlisted numeric geometry and fixed permission
assertion categories while keeping arbitrary labels and dialog text private.
The API26 measurement was corrected to use the fixed scroll viewport plus its
applied top padding, so auto-focused content scrolling cannot mimic system-bar
overlap. In run 40099074252 the API26 settings suite then passed, while import
fixture preparation failed; API33 still failed to find its denial control. The
attempted permission-control detail did not appear in the sanitized job output,
so the runner now also retains bounded source frames from the synthetic import
and recovery test classes, plus allowlisted fixture failure categories. The
Android source-bound build and all 20 focused Python safety tests pass;
another hosted run is pending. Run 40099973359 passed API33 and API36 and
passed the complete API26 settings suite. API26 import fixture preparation
then failed because `FixtureCallLog.asShell` requires explicit temporary ADB
root, which the new AVD setup had not enabled. The workflow now runs `adb root`
only on the disposable API26 guest and verifies `service.adb.root=1` before
tests. API26 import/recovery/accessibility rerun is still required.

Run 40100856513 then confirmed the temporary root setup worked: API26 passed
its settings journey and `prepareCalendarAndTaggedHistory`, with fixture and
package cleanup verified, but the rendered import-confirmation dialog action
was not found. API33/API36 passed their four synthetic UI suites. A fixed
failure category is now retained for the missing `button1` action; the
instrumentation rerun remains pending.

Run [40101679905](https://github.com/edithatogo/CallTrack/actions/runs/40101679905)
passed API36, but API26 again failed at the import confirmation action and API33
failed because its PermissionController exposed a different denial ID. The
follow-up review fixed the API26 test to locate the exact localized clickable
positive label and recognize the API33 combined denial selector. AOSP defines
that API33 control as permanent denial, so the rendered test asserts denial and
inactive logging, then uses isolated `UiAutomation` grants only to continue the
remaining settings journey. This does not claim user-driven API33 regrant; the
API36 source from this run passed its rendered re-request-and-grant journey.

Commit `ac42f2a` passed a fresh source-bound build with the qualified JDK17 and
SDK36, launched by the repository-local CPython3.15.1 virtual environment. The
build completed JVM tests, app and instrumentation APK assembly and lint with
unchanged input hashes. The instrumentation APK SHA-256 is
`f3a471049c8c935abe43ca59ac7ceea4393504908a1ab3203c12751ca6992dd8`. All21
focused Python safety tests, `actionlint`, the248-document/21-track/25-scenario
Conductor verifier, pinned Java formatting and `git diff --check` pass. The
hosted API26/API33/API36 rerun on this commit remains required; see the
[review](review-20261025-hosted-ui-matrix.md). The native phone is absent and
physical, manual assistive-technology, remote-calendar and operational gates
remain pending.

The follow-up hosted matrix run `40108385701` passed API33 and API36. API26
reached `ImportUiTest.renderedRangePreviewCancelConfirmAndRepeat` but remained
blocked by an active PermissionController dialog classified by the safe
harness summary as `contacts`, while the app's calendar and call-log
permissions were already granted and phone-state was denied. The application
manifest does not request `READ_CONTACTS`; no Contacts grant or system-dialog
input was performed. The failure does not distinguish an app issue from a
hosted platform/test-state issue, so API26 acceptance remains pending
diagnosis. See [hosted matrix review](review-20261025-hosted-ui-matrix.md).

The diagnostic rerun on PR #78 at commit `0abcd8787b0388f003f1a6d3b86e1a3e120d346a`
(workflow run [40116441898](https://github.com/edithatogo/CallTrack/actions/runs/40116441898))
completed with API36 passing, API33 failing in
`renderedPermissionsFiltersConfirmPauseAndReopen` because the expected
`permission_allow_button` was absent, and API26 failing again during the
historical-import journey with the active permission UI classified as
`contacts`. The API26 summary retained active-window, known-control,
app-permission and permission-purpose categories, but did not retain the newly
added declared-permission summary. The diagnostic therefore did not identify
which manifest, if any, owns the Contacts request. API26 and API33 remain open;
the added diagnostic did not justify changing app permission behavior.

The follow-up now derives the same bounded permission list from the validated
app and instrumentation APK manifests with `aapt`, then adds only the five
relevant Android permission names to sanitized failures. This avoids depending
on accessibility exception text to carry the instrumentation-side declaration
summary. Focused safety tests and direct readback of the current APKs pass; the
hosted matrix for this diagnostic revision is pending, so the API26 cause is
still unverified.

Diagnostic revision `5fdff4d` completed hosted run
[40117601783](https://github.com/edithatogo/CallTrack/actions/runs/40117601783):
API36 passed; API26 failed again during import with the dialog classified as
`contacts`, but the validated APKs reported only calendar, call-log and
phone-state permissions and the instrumentation APK declared none of the
allowlisted permissions. This rules out `READ_CONTACTS` in either installed
APK manifest, while leaving the dialog's originating request unresolved.
API33 failed to find the deny control. The test selector now searches the
current accessibility windows for controls owned by the known Android
PermissionController packages, rechecks the control before touch, and keeps
the same ID allowlist. The hosted rerun is recorded below; local Gradle validation is
unavailable because this host currently has JDK11 while the Android Gradle
Plugin requires JDK17. Direct `javac -source 8 -target 8` compilation of the
changed helper against the installed API36 `android.jar` and cached JUnit passes;
the pinned Java formatter and focused Python safety checks also pass.

## Track14 hosted matrix diagnostics `ec30be3` to `51170b6`

Hosted run [40129081350](https://github.com/edithatogo/CallTrack/actions/runs/40129081350)
and paired build qualification [40129081332](https://github.com/edithatogo/CallTrack/actions/runs/40129081332)
completed on `ec30be3`. The build qualification passed. API36 passed all four
rendered journeys. API33 failed while searching for the rendered deny control:
the app's four requested runtime permissions remained denied, the app window was
active, and the permission-controller root/control were unavailable at failure
readback. API26 failed during the rendered import journey without an
instrumentation result marker and reported `IllegalStateException`; its
permission-activity launcher was the input method. The initial diagnostic
forwarding defect that discarded these categories was fixed in `ec30be3`.

The next run [40130012910](https://github.com/edithatogo/CallTrack/actions/runs/40130012910)
on `7f10dae` again passed API36. API33 failed earlier in the system-bar content
inset assertion, while API26 repeated the incomplete import instrumentation
result and `IllegalStateException`. A new sanitizer was added to classify the
fatal process and top stack-frame owner without exposing exception messages or
stack text. Its first run showed that logcat prefixes fatal lines with priority
and tag text; the parser was corrected and its tests now use this actual format.
Run [40130610357](https://github.com/edithatogo/CallTrack/actions/runs/40130610357)
on `51170b6` passed API36 but repeated failures on API26/API33. The API26
summary still could not classify the fatal process/frame; API33 again lost the
deny control with the app window active and permission root unavailable.

The next diagnostic added a category-only readback of the resumed activity
owner. Build qualification [40131471215](https://github.com/edithatogo/CallTrack/actions/runs/40131471215)
passed all five jobs. UI run [40131471355](https://github.com/edithatogo/CallTrack/actions/runs/40131471355)
passed API36. API26 again exited the rendered import journey without an
instrumentation result marker; this time the bounded summary identified the
resumed owner as `permission-controller`, the permission activity launcher as
`com.google.android.inputmethod.latin`, and the exception class as
`java.net.SocketException`, but no process or stack owner. API33 again failed
to find the deny control while only the app window was active and all four app
permissions remained denied. This does not prove which external permission
prompt was requested or why the runner connection closed.

Focused review on the latest source passed 34 `tests.test_parity_ui_safety`
tests, the Conductor verifier (249 documents, 21 tracks, 25 synthetic
scenarios), and `git diff --check`. The host emulator is offline and its SDK
resolves under PortableSSD, so local rendered reruns are unavailable. No app
permission behavior was changed. The OS matrix is still not accepted; API26 and
API33 are open, and API36 success does not replace their evidence.

## Track14 hosted matrix diagnostic `b5c2a90`

The exact-source build qualification passed in runs [40121249281](https://github.com/edithatogo/CallTrack/actions/runs/40121249281)
and [40121253294](https://github.com/edithatogo/CallTrack/actions/runs/40121253294).
The hosted rendered-UI matrix [40121253324](https://github.com/edithatogo/CallTrack/actions/runs/40121253324)
completed with API33 and API36 passing and API26 failing during
`ImportUiTest.renderedRangePreviewCancelConfirmAndRepeat`. The safe failure
summary reports a PermissionController prompt classified as `contacts`,
app-label visibility `not-visible`, calendar/call-log grants, phone-state
denied, and no `READ_CONTACTS` declaration in either validated APK. The
requesting component remains unknown; no permission behavior was changed.
Focused host verification after the run passed: 26 `tests.test_parity_ui_safety`
tests and `scripts/verify_conductor.py` (249 documents, 21 tracks, 25 synthetic
scenarios); `git diff --check` passed. The rendered matrix is not accepted
because API26 remains unresolved. The PR remains open and unmerged.

## Local API26 rendered matrix and Gboard prompt fix — 2026-10-25

The isolated PortableSSD API26 emulator `calltrack-release-api26-20261022`
(Android 8.0.0 / SDK26, emulator serial `emulator-5560`) passed the
source-bound four-suite matrix once on test APK SHA-256
`1b0e6e45…61d5ef`. A subsequent accessibility-only rerun against the same APK
failed the keyboard-focus assertion, so the result is not repeatable yet. The
exact build receipt
under ignored `.local/slice-evidence/build-receipt.json` reports JDK
17.0.21.0.2, SDK under `/Volumes/PortableSSD/cache/calltrack-sdk-20261020`,
`exit_code: 0`, `inputs_unchanged: true`; all first-pass receipts match the
test APK hash and report fixture cleanup, package removal and emulator-state
restoration. Gboard readback confirms `READ_CONTACTS` remains denied. Local
receipt directories are under
`.local/slice-evidence/track14-local-api26-20261025/` and are not committed.

The rendered import flow exposed an Android 8/Gboard contacts prompt when a
date field was edited. Both validated APK manifests request calendar,
call-log and phone-state permissions only; the harness now dismisses this
prompt only when its launcher is exactly Gboard, and only by denying the
contacts request. It does not grant contacts access or alter app permission
behavior. The accessibility journey applies input focus to the visible Compose
host and enabled anchor, injects Tab through Android's input dispatcher, and
requires a visible app-owned input-focus node. Hosted run
[40140921320](https://github.com/edithatogo/CallTrack/actions/runs/40140921320)
on `81779f9` still failed API26 at that focus assertion; API36 passed. API33
failed when permission controls were absent, with the permission root
unavailable and app permissions not fully granted. Build qualification runs
40140916374 and 40140921324 passed. API26 accessibility and API33 permission
dialog acceptance remain unresolved, as do physical/manual assistive
technology and operational gates.

Focused review passed 35 `tests.test_parity_ui_safety` tests,
`scripts/verify_conductor.py` (250 documents, 21 tracks, 25 synthetic
scenarios), pinned `google-java-format 1.24.0`, and `git diff --check`. The
track remains active pending repeatable API26 focus, API33 permission-dialog
acceptance, broader parity, and separate device/provider/operational gates.

## Hosted matrix rerun `c4c8be9` — 2026-10-25

Hosted UI run [40142395588](https://github.com/edithatogo/CallTrack/actions/runs/40142395588)
passed API33 and API36, including all four rendered suites, cleanup and package
removal. API26 passed settings, imports and recovery but failed the final
keyboard-focus assertion; fixture cleanup and package removal still passed.
Build qualification runs 40142392059 and 40142395580 passed. This supersedes
the API33 failure from run 40140921320; API26 remains the only hosted UI matrix
failure. The local accessibility result remains non-repeatable, so the
track/PR stay open until the minimum-API focus behavior is resolved and the
updated matrix passes.

## Hosted matrix rerun `4d512bf` — 2026-10-25

Hosted UI rerun [40143215905](https://github.com/edithatogo/CallTrack/actions/runs/40143215905)
passed API36. API26 again passed settings/imports/recovery and failed
`renderedAccessibilityLabelsTargetsAndKeyboardFocus` at the final
visible app-owned keyboard-focus assertion; cleanup and package removal passed.
API33 failed `renderedPermissionsFiltersConfirmPauseAndReopen` because the
next `permission_allow_button` was unavailable and diagnostics reported
`permission-root=unavailable` while calendar permissions remained denied.
Build qualification runs 40143215932 and 40143212903 passed. This confirms
the API33 permission-controller issue is intermittent (run 40142395588 passed
API33), while API26 focus remains non-repeatable locally and consistently red
in hosted runs. No product permission behavior or acceptance assertion was
changed; both UI findings remain open.

## Hosted matrix rerun `195d9ff` — 2026-10-25

Hosted UI rerun [40144075982](https://github.com/edithatogo/CallTrack/actions/runs/40144075982)
passed API33 and API36. API26 again passed settings/imports/recovery and failed
`renderedAccessibilityLabelsTargetsAndKeyboardFocus`; cleanup and package
removal passed. Build qualification runs [40144075971](https://github.com/edithatogo/CallTrack/actions/runs/40144075971)
and [40144073285](https://github.com/edithatogo/CallTrack/actions/runs/40144073285)
passed. This confirms the API33 permission-control failure is intermittent;
API26 focus remains the blocking hosted check.

## Hosted API26/API33/API36 matrix pass — 2026-10-25

The merged Track14 matrix source `4d4ef0e19b7363e916c5ebf8e36d31ad15a9a632`
passed hosted run [40144778252 attempt 2](https://github.com/edithatogo/CallTrack/actions/runs/40144778252/attempts/2).
The API26, API33 and API36 jobs each passed all four rendered journeys:
`settings`, `imports`, `recovery` and `accessibility`. Every suite record reports
`result=passed`, `fixture_cleanup_verified=true`, `packages_removed=true` and
rendered screenshot hashes. The API26 accessibility suite includes the
previously failing app-owned keyboard-focus assertion; API33 completed the
permission/settings journey. Both build-qualification runs for the PR passed
(`40144778270` and `40144775444`).

This closes the hosted OS-matrix task for that merged source revision. Earlier
intermittent failures remain in the diagnostic history; this result is the
latest complete matrix evidence. Physical-device behavior, manual TalkBack/
Switch Access, full Activity/process restoration, provider-backed destination
restoration, remote calendar synchronization and operational observation remain
separate gates. Track14 remains active.

## Documentation-PR hosted matrix rerun — 2026-10-25

Hosted run [40149896511 attempt 3](https://github.com/edithatogo/CallTrack/actions/runs/40149896511/attempts/3)
passed all four rendered suites on API26, API33 and API36. Each job verified
fixture cleanup, test-package removal and rendered screenshot hashes. The
documentation PR ran on the same app/test source revision as the already
qualified matrix. Its API33 attempt 1 failed while locating the deny control;
attempt 2 failed while locating the allow control with the PermissionController
root unavailable; attempt 3 passed. These failures remain visible in Actions
and are not counted as passing attempts. No product or test-harness code changed
to obtain the pass. The separate physical-device, provider, manual accessibility
and operational gates remain open.

## Manual destination/access Compose slice — 2026-10-25

`CalendarSliceActivity` now renders its calendar-access action and destination
picker through a lifecycle-disposed `ComposeView`. Permission requests, calendar
provider enumeration, opaque per-read token-to-calendar-ID mapping, preference
persistence and call delivery remain Activity-owned. Tokens are regenerated on
each provider read and stale or unavailable tokens cannot select a destination.
The `slice_calendar_picker` accessibility resource ID and stored `calendar`
preference contract remain stable. A null/blank provider label receives a
localized-safe fallback. The settings emulator journey now explicitly opens the
picker, selects the fixture calendar by its visible label and confirms only
that user tap persists the expected provider ID; the test does not invoke
logging.

Local verification on JDK17.0.21.0.2 / SDK36 passed `:app:testDebugUnitTest`,
`:app:lintDebug`, Android instrumentation Java/Kotlin compilation and
`:app:assembleDebugAndroidTest`. The Android tests include stale-token/explicit-
action coverage and provider-backed saved-selection, missing-destination and
explicit-choice checks. Pinned google-java-format1.24.0 and ktfmt0.59 passed.
Python3.15.1 host tests passed (54 targeted safety and Conductor tests);
`scripts/verify_conductor.py` passed with 254 documents, 21 tracks and 25
synthetic scenarios. `git diff --check` passed.

Local rendered execution remains unavailable: the attached emulator enumerates
as offline. Hosted API26/API33/API36 rendered selection and screen checks are
required on the PR's exact source revision. Physical-device, cloud-calendar,
remote synchronization and operational acceptance remain separate gates.

The first hosted run on this slice, [40156597838](https://github.com/edithatogo/CallTrack/actions/runs/40156597838),
failed API26/API33/API36 at the test's initial comparison of a picker button's
`contentDescription` with its visible label. Fixture cleanup and package
removal were verified on all three. The test now asserts that provider loading
leaves the stored preference unchanged and separately checks visible option
text after explicit selection. The final hosted result and later keyboard-focus finding are recorded below.

Later hosted attempts exposed an API26 keyboard-focus assertion on the existing
historical-import picker. API33/API36 passed on runs
[40160333619](https://github.com/edithatogo/CallTrack/actions/runs/40160333619)
and [40165028540](https://github.com/edithatogo/CallTrack/actions/runs/40165028540),
while API26 reported `import_calendar_picker`. An attempted explicit
`Modifier.focusable` caused the focus journey to fail on all three APIs and was
reverted. The rendered acceptance test now focuses an enabled, clickable
application control when its screen anchor is disabled, then still requires
visible application focus after Tab. This test-only correction compiled; hosted acceptance was pending at this
checkpoint. The final result is recorded below. Failed attempts are not counted
as passes.

The exact-source hosted workflow [40165971174 attempt 2](https://github.com/edithatogo/CallTrack/actions/runs/40165971174/attempts/2)
then passed all four suites (settings, imports, recovery and accessibility) on
API26, API33 and API36. All 12 suite receipts record successful fixture cleanup,
test-package removal and nonempty screenshot hashes; every settings receipt
includes the explicit manual-calendar-choice journey. Attempt 1's API26
keyboard-focus failure remains visible as a failed run and is not counted as a
pass. The formatter, build qualification, slice, Compose prototype,
multiplatform and source-bound Android UI checks pass on this source revision.

## Manual launcher Compose root — initial hosted attempt (2026-10-25)

PR #86 adds one lifecycle-disposed Compose root for the manual launcher while
retaining Activity-owned provider, permission, saved-destination and delivery
effects. The new pure Compose callback test passed on all three hosted APIs.
Hosted run [40169350891](https://github.com/edithatogo/CallTrack/actions/runs/40169350891)
then failed API26/API33/API36 at the rendered manual-screen wait for the
stable intro/panel/navigation identifiers; the preceding picker wait passed.
All three jobs verified fixture cleanup and test-package removal. The compound
wait obscured which identifier was absent; commit `ffab440` assigns
`testTagsAsResourceId` to each tagged semantics node and splits the rendered
assertions by identifier.

Hosted run [40169911417](https://github.com/edithatogo/CallTrack/actions/runs/40169911417)
then isolated the API26/API33/API36 failure to `slice_intro`. The rendered
helper's `find(value, false)` branch compares visible text, but the stable
Compose identifier must be queried as a resource ID. Commit `733ffc2` changes
the intro and panel checks to ID mode. The pure Compose callback test and
fixture cleanup/package-removal checks passed on all three jobs in that run.
Neither failed run counts as acceptance; a fresh source-bound matrix is
required.

The fresh exact-source PR #86 matrix
[40170407847](https://github.com/edithatogo/CallTrack/actions/runs/40170407847)
passed the settings, imports, recovery and accessibility suites on API26,
API33 and API36. Each of the twelve receipts reports passed, verified fixture
cleanup, test-package removal and screenshot hashes. The settings receipts
include both the pure manual-screen callback test and the rendered explicit
calendar-selection journey. All PR checks passed at `b334a8e`; the result closes
the manual-screen hosted acceptance task only. Broader Track14 and device/
operational gates remain open.

## Standalone Compose retirement — 2026-11-22

At the pre-rebase checkpoint `bae2cad`, the source-bound app and
instrumentation APKs passed 119 JVM tests,
debug lint and the local API 36 ARM64 settings suite. The nine instrumentation
invocations verified fixture cleanup and package removal. The same APKs passed
the API 36 import and accessibility suites with five and two invocations
respectively, including cleanup and package removal. An unsigned release build
passed on the same app sources.

- The manual launcher checks verify a missing saved destination, explicit
  selection, revoked calendar access, and exactly one synthetic calendar event
  after an explicit logging tap and Activity recreation.
- The app component check verifies an actual foreground tap at 2× text size and
  RTL, with the app suite's automated label, focus and touch-target assertions.
- The active runner verifies source and APK identity, dedicated guest ownership,
  manifest scope and cleanup after uncertain installation. The first local suite
  run found a manual fixture event in the automatic-settings calendar. The
  successful run recreated the empty calendar before that journey.

The [research archive](../../archive/compose_20261020/index.md) retains the
standalone sources and results. The app's hosted API 26/33/36 settings suite now
owns the replacement checks. That hosted matrix and the broader Track 14 device,
accessibility and operational gates remain open on this branch.


## API 26 keyboard focus investigation — 2026-11-22

The post-merge [run 44995748589](https://github.com/edithatogo/CallTrack/actions/runs/44995748589)
passed API 33 and 36. API 26 passed settings, import and recovery, then failed
the visible keyboard-focus assertion at `auto_access_action`. Its fixture,
packages and emulator were cleaned up. The local API 26 ARM64 baseline passed,
so the hosted failure was not reproduced in that run.

A local diagnostic showed that the probe first forced focus onto the
`auto_intro_panel` Compose host while its chosen focus target was the
`auto_access_action` in the separate `auto_permissions` host. The target's
focus action returned success locally. The prior test also closed the shell
command descriptor without waiting for the Tab command's output to reach EOF.
Android 8 runs that command directly in a separate process. [Android 8
UiAutomation source](https://android.googlesource.com/platform/frameworks/base/+/android-8.0.0_r36/core/java/android/app/UiAutomationConnection.java)

The probe now requests the selected control's focus, verifies it became focused,
waits for the device Tab command to finish, and requires focus to move to a
different visible, focusable app-owned node. Existing screen, label, touch-target,
permission and cleanup checks remain. Accessibility evidence records each
node's focused state, and the host summary reports initial-focus failures using
only the permitted anchor identifier.

On a dedicated API 26 ARM64 emulator, a source-bound local acceptance run passed
all four screens with verified fixture cleanup, package removal and emulator
restoration. A deliberate no-op key in the same check failed the
`auto_access_action` focus-movement assertion, with cleanup verified. A first
candidate using shell operators failed on Android 8's direct command execution;
the final probe invokes `input` directly. The precise cause of the historical
hosted failure remains unconfirmed. API 26, 33 and 36 hosted acceptance must
still run on the final source.


## Import and recovery screen completion — 2026-11-22

The reviewed import and recovery slices already place their visible text and
controls in lifecycle-disposed Compose hosts. The current Activity audit found
only native scrolling/layout containers and system confirmation dialogs around
those hosts. They preserve existing Android host IDs and inset handling; the
Activities retain destination, permission, import, ledger and calendar effects.
The feedback hosts and recovery row container are local construction variables
rather than unused Activity fields. No provider or recovery behavior changed.

The accessibility journey now verifies the existing named Compose hosts and
rejects legacy content widgets in the two screen trees while retaining the label,
touch-target and keyboard-focus checks. The import suite additionally checks
destination and filter restoration across Activity recreation, no implicit
preview or calendar event, and a subsequent explicit preview bound to the
selected calendar. The recovery suite checks that recreating a pending record
does not approve it or create an event. Existing explicit-approval, withdrawal,
read-only, edit/deletion, suppression and retention journeys remain in place.

The source-bound local API36 ARM64 build, JVM tests and lint passed. The import,
recovery and accessibility suites passed with respectively 12, 11 and 12
screenshots; each verified fixture cleanup, package removal and emulator
restoration. The 38 focused host safety tests and Conductor verification also
passed. A prior local build failed after the filesystem filled; its log was
retained and the successful build followed after free space returned.

At this local checkpoint the hosted API26/API33/API36 matrix had not yet run on
this source. Manual TalkBack/Switch Access, physical-device, cloud-calendar,
full process recovery and operational acceptance remain open; this checkpoint
does not complete Track14 or promote a release.

The first hosted matrix for this checkpoint, run `45019695465`, passed all
four suites on API33 and API36. API26 passed settings, import and recovery,
then failed the keyboard-focus movement assertion at `recovery_refresh_action`;
fixture cleanup and package removal passed. The failed job did not publish its
private UI captures, so the exact cause remains unconfirmed.

The focus probe now waits for the Activity window and selected node to hold input
focus, then injects the same keyboard-source Tab down/up events synchronously
through `UiAutomation` and checks Android's return values before requiring
focus to move. The [Android 8 `input` command](https://android.googlesource.com/platform/frameworks/base/+/android-8.0.0_r36/cmds/input/src/com/android/commands/input/Input.java)
does not report the injection result through its stdout. The failure summary retains only an allowlisted focus-state
category, not rendered text. These changes remove an unobserved injection path
and improve diagnostics; they do not establish why the earlier hosted focus
transition failed. The existing movement, visibility and ownership gates remain.

On the dedicated API26 ARM64 emulator, the updated accessibility suite passed
with 12 screenshots and verified fixture cleanup, package removal and emulator
restoration. A deliberate no-op key failed at the initial focused control, as
expected, with the same cleanup verified. The restored Tab candidate was rebuilt;
its source-input and APK hashes exactly matched the locally passing candidate.
The hosted API26/API33/API36 matrix remains required for this updated probe.

After PR #97 merged, main run `45023149403` passed all four suites on API33
and API36. API26 passed settings, import and recovery, then failed the keyboard
movement assertion at `auto_access_action`: Android accepted both key events,
but `findFocus` returned a node reported as not focusable. Fixture cleanup,
package removal and emulator shutdown passed. The job did not publish its
private UI tree, so this observation does not establish whether another valid
focused control existed elsewhere in the tree.

The follow-up checks the refreshed accessibility tree for a different node
that is actually focused, focusable, visible and app-owned. This retains the
focus-movement gate without relying solely on a potentially non-focusable
`findFocus` result. Failure diagnostics expose only fixed node categories and
booleans, not labels or content. The updated source still requires its own
API26/API33/API36 acceptance; a no-op key must continue to fail.

The refreshed-tree candidate passed the local API26 ARM64 accessibility suite.
A deliberate no-op key failed with `focus-tree-moved=false`, and fixture cleanup,
package removal and emulator restoration passed for both outcomes. Rebuilding
the restored Tab candidate produced the same source-input and APK hashes as the
passing run. This does not retrospectively establish the cause of the main run.

The final tree check also excludes the starting control's entire subtree, so a
focused descendant of that control cannot count as a transition. On the dedicated
API26 ARM64 emulator the no-op control again failed with `focus-tree-moved=false`
and the restored Tab candidate passed with 12 screenshots. Both outcomes
verified fixture cleanup, package removal and emulator restoration. Hosted
qualification remains separate from this local evidence.

## Latest-call and process-recovery continuation — 2026-11-23

On a user-selected Android 17 phone and dedicated Google test calendar, the
manual latest-call action saved an older call rather than the controlled call.
The exact unintended event was removed from the phone; bounded Google Calendar
readbacks found no matching remote event. This does not prove the event was never
transiently uploaded. Call-log permission was revoked while the defect is fixed,
and automatic logging was not enabled. The original ignored local journal was
lost during worktree cleanup; a private replacement identifies itself as
reconstructed from retained conversation tool results.

The Android framework's synthesized multi-column sort can append the descending
direction only after the final column. The observed old event matched the first
row under that ordering on the phone. A synthetic real-provider regression failed
against the earlier query; the candidate specifies descending date and ID
explicitly. The phone test, current-source hosted matrix and process-recovery
qualification remain pending. The process test returns to the retained task
after killing the stopped app process, rather than starting a new activity.

The first hosted matrix on this candidate, run `45080074184`, failed the
new import process-restoration check on API26, API33 and API36; fixture cleanup
and package removal passed. The initial driver could kill the cached process
before Android had saved its activity state. The revised driver waits for the
target activity to be stopped with saved state before killing it. The import
journey also dismisses the keyboard after verifying cancellation so its next
explicit preview control can be reached; the cancellation assertion remains.
The separate first build run `45080052659` encountered HTTP 429 while fetching
the pinned formatter. These failures remain part of the qualification history.

On the dedicated API36 emulator, the revised source-bound build, unit tests and
lint passed, as did the import, recovery and accessibility suites. Each suite
verified fixture cleanup, package removal and emulator restoration. The 38
focused host safety tests passed. The corrected candidate still needs its own
hosted API26/API33/API36 matrix and controlled phone/Google Calendar retest.

The next hosted matrix, run `45081560752` on `c7d66de`, passed all four
suites on API36. API26 failed while waiting for the saved-state diagnostic;
[Android 8's activity dump](https://android.googlesource.com/platform/frameworks/base/+/android-8.0.0_r1/services/core/java/com/android/server/am/ActivityRecord.java)
uses `haveState` where the probe expected `mHaveState`. The probe now accepts
either spelling while still requiring saved state and a stopped activity.
API33 passed settings and imports, then failed waiting for the restored
recovery action; the available hosted summary did not establish why. The
recovery test now checks the pending ledger and event count immediately after
restart and records an allowlisted window/control diagnostic if the action
does not return. Cleanup and package removal passed for both failed jobs.

The local API36 lifecycle qualification passed on `c7d66de`, including a
process killed after provider insertion, reboot, offline delivery and Doze
deferral, with fixture cleanup and environment restoration. Two clean
same-host release builds on that revision produced identical unsigned APKs;
they used a shared dependency cache and are not independent-host reproduction.
The current test-only refinements and the controlled Google retest still need
their own applicable qualification.

Hosted run `45092254258` passed API36 and failed API26 and API33. API26
progressed beyond the saved-state wait but the instrumentation terminated with
an `IllegalStateException`; its cause was not available in the sanitized log.
The same source passed both the import and recovery suites on a dedicated
API26 ARM emulator, with cleanup and environment restoration verified. API33
passed the immediate pending-record and zero-event checks, but its active
window was not the app when the recovery action was sought.

Android 13's [task-return implementation](https://android.googlesource.com/platform/frameworks/base/+/android-13.0.0_r1/services/core/java/com/android/server/wm/AppTaskImpl.java)
can reject a background caller's `moveToFront`. The test driver now briefly
adopts only the system permission for that task-return operation on API29+
to emulate selecting the retained task from Recents, drops it immediately,
and checks the original task ID. It does not grant an app permission or change
the recovery assertions. The hosted API26 crash's cause and the effect of this
task-return change still require verification; the physical user journey
remains a separate gate. Sanitized failure diagnostics now also classify the
driver and known project frames without emitting rendered or call data.

On a later local API26 run the instrumentation again terminated without a
result. Its retained emulator log showed Android 8's `UiAutomation` shell
writer failing with `EPIPE`: the saved-state probe had closed the pipe as soon
as it found the record. The probe now reads the complete dump before returning,
while still requiring both stopped and saved state for the target activity.
This establishes the local failure mechanism; the hosted run did not retain
enough detail to prove its termination had the same cause. The candidate needs
fresh local and hosted qualification.

In hosted run `45094878459`, API33 subsequently failed before the first
recovery screen appeared, with another application active; fixture cleanup
passed but no screenshot was available, so the harness did not verify package
removal before the disposable emulator was stopped. The process-death driver's
initial screen launch is also a background task start. The same narrowly
scoped system permission now surrounds that launch as well as returning the
retained task. This is a test-driver change; it does not establish that the
background-start restriction caused the hosted failure. Diagnostics classify
that specific platform denial without retaining its account or call details.

Hosted run `45096297934` on `b96018b` passed API26 and API36, but API33
again failed before the initial recovery action appeared. Fixture cleanup
passed; package removal was not verified because no screenshot had been
captured. The cause remains unconfirmed. The test now captures the initial
failure as well as a failed return, and the harness reports only fixed
launcher/activity-record categories and bounded runtime diagnostics. It no
longer labels unrelated nonfatal log entries as the failure's exception.
These diagnostics retain the existing screen, cleanup and recovery gates.

Hosted run `45098167798` on `a4a5a87` passed API26 and API36, but API33
failed after process death: the pending record and zero-event checks passed,
while the launcher remained active. The failure screenshot, fixture cleanup
and package removal were verified. The same recovery suite passed on a local
API33 ARM emulator. On that isolated emulator a physical touch on the centered
Recents card returned the test app to the foreground. The API33 driver now
waits for a focused app window and, when needed, uses that explicit system UI
interaction with a unique centered, launcher-owned card. It still checks the
original task ID and restored content. After correcting focus and transition
races, the local API33 ARM import and recovery suites passed with fixture
cleanup, package removal and emulator restoration verified. The hosted API33
failure's underlying platform cause remains unconfirmed, and the candidate
still requires the full hosted matrix.

Hosted run `45101787725` passed settings, imports, recovery and accessibility
on API26, API33 and API36 at `6a01121`. The recorded methods include latest-call
ordering, both process-death journeys, the recovery approval check and keyboard
focus. Every suite reported fixture cleanup, package removal and screenshot
hashes. The two build qualifications and privacy check passed on that head.
The local API33 ARM settings and accessibility suites also passed after the
import and recovery runs. The Google Calendar phone retest, manual assistive
technology checks and broader operational acceptance remain open.

## Google sync precision and recovery follow-up — 2026-11-23

A user-confirmed outgoing test call produced one event in the dedicated Google
calendar. The phone provider and Google readback agreed on the event title,
description, duration, private visibility and free availability. The synchronized
provider record retained the app marker and the device timezone, but both event
times were rounded down by 644 ms. The original fingerprint retained the precise
call time, so the unchanged synced event would otherwise require review on retry.

A focused regression reproduced that outcome. The candidate recovery change
accepts only the exact whole-second representation derived from the stored source
facts, then verifies the complete original fingerprint. Changed titles or times
and older receipts without source facts still require review; no insertion path is
added. The existing exact call-time tests remain in place. Physical recovery
readback, identified-event cleanup and the affected hosted gates remain open until
verified on the revised candidate. Private identifiers and call content remain in
the local test journal, not this repository.

The subsequent API 37 phone retest logged one user-confirmed outgoing call to
that dedicated calendar. The latest-call candidate was source-equivalent to
`b402aa8a92e3781ef312ad7a7a58c012c7043aa7` and had SHA-256
`acfb084a0536dc2dfd7732b44a4560c4ef065336f2bd26d75e22e103ee54597e`.
After sync, local and Google title, description, start/end and duration matched
at the provider's whole-second resolution. Private visibility and free
availability matched; the local app marker and device timezone remained present.

A non-debuggable release test candidate built from
`3129fd6fce0cfefbcfd0f5db02b3f8b461b13829` had SHA-256
`4203d868e701c738107fa86364806100881e594e991eae391bc642517bcbddcf`.
It used the same development signer and was installed as a preserving update.
Its recovery screen identified the existing receipt and verified the existing
effect without creating another event; both providers still showed exactly one
matching event. The identified unedited test event was deleted once, and its
absence was verified locally and on Google. The previous call-log permission
state was restored. Private identifiers and call content remain in the local
journal, not this repository.

The local release build, lint and 119 release JVM tests passed without errors
or skips, and the shared-core JVM suite passed. Hosted API 26/33/36 acceptance
is recorded separately. This one controlled outgoing case does not close the
broader physical-release, operational, accessibility or observation gates.

## Android 17 emulator qualification — 2026-11-24

The app targets API 37, compiles against SDK 37.1 and retains API 26 as
its minimum. The isolated Android 17.2 ARM64 Google APIs emulator used
image revision 7, build `CP41.260831.015`, 16 KB pages and the default
Android app memory limits. SDK Build Tools 37.0 verified 16 KB ZIP alignment.
Every packaged native library had 16 KB load-segment alignment across the
four ABIs. [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-all),
[16 KB compatibility guidance](https://developer.android.com/guide/practices/page-sizes).

At source `8bcfec1c0195a1ad98130902122153cbd99253f8`, the settings,
historical import, recovery and accessibility suites passed on Android
17.2 with verified fixture cleanup and package removal. These runs
included user-facing permission revocation, keyboard focus, font scale,
RTL and process death returning to the same task. The new import test
removed only its selected LOCAL calendar after preview. The confirmation
reported the unavailable destination, delivery stopped, and the second
calendar kept its event count. Provider, worker, simulated incoming
telephony, offline, Doze and actual guest reboot acceptance passed.

The same revision passed hosted API 26/33/36. Two macOS release builds
and a fresh Linux build produced unsigned APK SHA-256
`120052433e9765da1e39efcc1cc5f24fb394f2150beec38a3944606e64cfbf3c`.
Using an existing development key, the exact release payload launched
fresh and upgraded from version code 10 to 11 with synthetic historical
schemas. Recovery preserved existing events and import progress, and
downgrade and wrong-signer checks rejected the replacements. The
qualification removed its fixtures and packages. [Hosted UI matrix](https://github.com/edithatogo/CallTrack/actions/runs/45226419047),
[cold Linux reproduction](https://github.com/edithatogo/CallTrack/actions/runs/45227544562).

On the separate assistive guest, TalkBack 17.0 read the action label three
times. The shared Compose button now exposes one text value. With native
emulator touch input, TalkBack displayed one label for both the disabled
calendar picker and the disabled latest-call button. Native gestures
opened Automatic logging settings, Historical imports and Delivery review
and recovery. The hosted import suite now asserts
the exact single label and explicit action behavior.

Switch Access 1.17 used a disposable USB HID through the emulator's
native `hid` command. Next moved the visible scan highlight through
enabled controls. Select opened Automatic logging settings, Historical
imports, and Delivery review and recovery. The fixture input device
was removed and the app and inspection packages were uninstalled.

A landscape run reported a 960 dp smallest width and passed rendered
accessibility. The first import run located the Cancel action under
the keyboard and failed to open the dialog. The test now scrolls the
real content until the enabled action is outside the visible keyboard
bounds. Cancellation still requires the visible keyboard, the app's
confirmation and zero calendar effects. The full landscape import suite
then passed, including process recovery and destination disappearance.

One hosted API 26 run failed at the retention test's preference lookup.
The fixture now binds its selected calendar before the SQLite update.
The report records the platform exception class from instrumentation so
a repeated failure can be diagnosed without displaying fixture contents.
[API 26 failure in the retention journey](https://github.com/edithatogo/CallTrack/actions/runs/45229927663/job/137886385960).

The native Contacts Picker and device handoff APIs are outside the
current call-log and calendar flow. The app does not request contacts and
binds durable receipts to provider and device state. AGP's experimental
backup tests cover a different restoration path from the project's
preserving upgrade and its app-data backup opt-out. Android 17's
large-screen behavior and the observed runtime checks fit the current
Compose, platform-provider and durable scheduling stack.
[Android 17 APIs](https://developer.android.com/about/versions/17/features),
[large-screen behavior](https://developer.android.com/about/versions/17/behavior-changes-17),
[AGP backup testing](https://developer.android.com/build/releases/agp-9-5-0-release-notes).

## Compose enforcement, 26 November 2026

Chat `01a217de-544b-7ff3-b45a-8894796b1f11` owns the Gradle catalogue,
Compose checks, screenshot fixtures and CI changes in the managed worktree
`~/.codex/worktrees/calltrack-compose-enforcement/calltrack` on
`codex/strict-compose-enforcement`. Qualification uses local Gradle and JVM
tests. Existing device sessions retain their current owners.

[Pull request 146](https://github.com/edithatogo/CallTrack/pull/146) records the
candidate revision and its local and hosted checks. Main already requires the
GitHub Actions `slice` job. That job now compares reviewed images on Android 17
and blocks the ecosystem update if the comparison, static analysis or tests fail.
GitHub repository readback confirmed platform automerge enabled and all 13
existing required checks retained.

The Compose BOM selects Android Material 3. Detekt Compose Rules 0.6.8 runs with
the repository's Detekt 2 CLI, matching its published engine dependency.
Detekt 1.23.8 runs the formatting rules. The app and screenshot tests use JDK 25.
Ktlint and the Detekt 2 CLI use a JDK 21 toolchain for their IntelliJ parsers.

Temporary fixtures caused distinct failures for Material 2, a qualified XML
layout, Kotlin ViewGroup and Java Fragment inheritance, public composable naming
and default modifiers, whitespace, deprecated Kotlin calls and changed pixels.
An AndroidX Activity 1.7.0 test pin produced a fatal `GradleDependency` finding.
JUnit 4.12 produced a fatal `NewerVersionAvailable` finding in the same audit.
All 230 new app-build and 67 prototype SHA-256 entries were compared with fresh
canonical repository bytes. The selected ktfmt 0.65 stays in place during the
three-day release hold for the 0.65.1 patch published on 25 November.

## Compose upgrade qualification, 29 November 2026

Chat `01a217de-544b-7ff3-b45a-8894796b1f11` owns the resolved dependency
report, Roborazzi baselines, benchmark variant and workflow in
`~/.codex/worktrees/calltrack-compose-enforcement/calltrack` on
`codex/compose-upgrade-qualification`. Device smoke testing uses the chat's
isolated API 37 emulator, `calltrack_capabilities_api37`. The dedicated
physical-device workflow records source-bound JSON and traces in Actions.

Renovate opened [the ktfmt 0.65.1 update](https://github.com/edithatogo/CallTrack/pull/148)
after its release hold. The initial PR run caught Android lint reporting
Gradle 9.9.3 under `AndroidGradlePluginVersion` while the wrapper was still on
hold. This chat owns [the audit repair](https://github.com/edithatogo/CallTrack/pull/149)
in the CLI worktree `~/.codex/worktrees/calltrack-version-audit-repair/calltrack`.
Local ordinary lint passed there. Strict lint reported both the wrapper and
ktfmt. Integration uses the existing protected checks followed by a fresh
version audit on `main`.

Gradle resolved the ktfmt PR and its base to inventories differing only in
ktfmt 0.65 → 0.65.1. All six Roborazzi references passed locally. The isolated
Android 17 emulator completed all four benchmark tests, including a scroll
from the first fictional session to the initially off-screen tenth. Both APKs
assembled and the benchmark target contains `assets/dexopt/baseline.prof`.
All 131 added SHA-256 entries were matched to canonical repository bytes.

The same chat owns the first physical benchmark on the attached Android 17
phone and the result check on `codex/benchmark-result-validation` in the
Compose worktree. A USB disconnect during APK installation produced a native
JUnit report with zero tests while Gradle returned success. The full benchmark
entry point and both CI jobs now require the four named cases to pass on one
device. Focused instrumentation remains available for development.

### Compose Rules 0.6.9 and Roborazzi 1.80.0 — 30 November 2026

The post-merge freshness audit reported the newly published rules. The
0.6.9 POM and Gradle module metadata retain Detekt 2.0.0-alpha.6 as the
published engine dependency. The JARs, POMs and Gradle metadata match the
canonical Maven Central publications under strict verification.
[Release](https://github.com/mrmans0n/compose-rules/releases/tag/v0.6.9) ·
[Freshness audit](https://github.com/edithatogo/CallTrack/actions/runs/46399139775)

Local Detekt, Kotlin formatting, strict lint, debug and release tests and
the six screenshot baselines passed. The Material 2 rejection fixture
still failed with the expected rule.

The follow-up audit identified Roborazzi 1.80.0. The Gradle plugin and
its test libraries share the updated pin. The existing screenshot error
severity and all six baseline images qualified at the new version. The
release runtime inventory matched all 105 binary coordinates and hashes
from the encrypted recovery candidate.
[Roborazzi release](https://github.com/takahirom/roborazzi/releases/tag/1.80.0)
