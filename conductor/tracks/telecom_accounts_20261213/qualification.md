# Account-aware Android 17 pilot qualification

## Routing and accessibility follow-up on 14 December 2026

The [Track 36 package results](../release_performance_20261213/qualification.md)
and the following checks share the same local branch. The only production
change after `e6103c3f` in this follow-up distinguishes an account from a
group with the same display name. The ordinal depends on the available
accounts. It never identifies a SIM slot or participates in matching.

### Telecom, review and recovery

An isolated API 37.2 guest named `calltrack-17-peer-a` used the debug
and instrumentation APKs from [the first checkpoint](#build-and-identity).
`PeerCallAcceptanceTest` prepared two synthetic local calendars and one
enabled Telecom account. The emulator modem simulated an incoming call.
The guest answered and disconnected it, and Android recorded an eight-second
incoming call. No provider row was inserted by the fixture. The exact account
matched. This exercises one emulated SIM and provides no physical or VoIP evidence.

The checks used the [instrumentation command](#emulator-results) with the
same private token, `-e expected 1 -e direction 1` and the following methods.

| Step | Observation |
|---|---|
| `prepare`, `pendingAndNotification` | One verified automatic event, zero review events. The review alert was secret, had generic text and an immutable in-app action. |
| `lockedReviewCannotWrite` | The initial screen-off probe found an unsecured guest. The test stopped at its precondition. With a temporary secure lock on this guest, Android reported the device locked. Approval failed closed and the candidate remained pending. |
| Force-stop, unlock, `approveAfterRestart`, `verifyCounts` | A new process retained the pending call. Approval verified one event on each calendar. Duplicate approval had no effect. |
| `widgetOptInRoundTrip` | A bound widget showed the opted-in summary, hid it when opted out and restored it on opt-in. The guest binding grant was revoked. |
| Quick Settings | The tile changed from enabled to paused, then enabled in a new generation. The original tile list was restored. Counts remained one and one. |

With the activation dialog open after a rules preview, revoking phone-state
access closed the app. The previous generation remained active. The exact
account's two routes were held while the general Phone routes remained
configured. Restoring access and reopening retained both holds and both
events. This tests access loss during approval. A physical account swap and
a calling app withholding its history remain unverified.

### Account names and accessibility

Both section controls initially read “Choose calendars for Phone calls”.
After a preserving debug update to `43132f40`, they read “Choose calendars
for Phone calls” and “Choose calendars for Phone calls · Account 1”.
With both sections open, each radio control exposed its own source, calendar
and action. English and German resources contain the new account label.
The installed debug APK matched SHA-256
`b15f399c05ae2acfba7fa8aee2877e270b1b78a80ac392f2966544e286c9b14b`.
The instrumentation APK was byte-identical to the earlier one.
All 11 `AccountPilotTest` tests passed, including group and account label
collisions and reordering. Native counts remained one and one.

The Android CLI layout service initially conflicted with the test runner's
accessibility connection. Stopping that service allowed the read-only
count check to pass. TalkBack then bound with touch exploration active.
Visual inspection confirmed keyboard focus on the launcher, logging screen
and delivery review. This headless guest had no audio. Spoken accuracy
and a complete human screen-reader walkthrough remain open.

The guest's temporary lock was removed, accessibility settings restored
and the CLI layout helper removed. The test's `cleanup` method cleared both
calendars. After deleting the single matching simulated call, the call,
calendar and event providers were empty. Both debug packages were removed.
No phone or cloud account participated.

## Routing checkpoint on 14 December 2026

Local signed commit `e6103c3fba1e3b2241d5b94ceab8837c9710192e` on
`5d9d5013` implements the [R36 routing decisions](spec.md#user-decisions-and-acceptance-criteria).
The initial native regression failed because Phone had no independent
section. Multiple sections now stay open. Collapsed sections retain coverage,
selected modes, hold reasons and local verification status. First use has
no selected calendar, including after a manual destination was saved.

### Build and identity

Run from the checkout root with the selected Python 3.15.2 environment,
JDK 25.0.5.1 and JDK 21.0.13.1 for analysis.

```sh
.venv/bin/python scripts/verify_python_runtime.py
.venv/bin/python -m unittest discover -s tests -q
sh gradlew --console=plain --dependency-verification=strict --max-workers=4 --offline detekt lintDebug testDebugUnitTest verifyRoborazziDebug assembleDebug :app:assemblePilot --continue
.venv/bin/python -m scripts.verify_pilot_apk app/build/outputs/apk/pilot/app-pilot-unsigned.apk --inspect-only
```

All 429 host tests and 429 JVM tests in 75 suites passed. No JVM test was
skipped. Formatting, detekt, Roborazzi and both application builds passed.
Lint reported zero errors, zero warnings and two hints. Gitleaks scanned
the staged patch and TruffleHog scanned the 33 staged app files locally
with verification disabled. Neither found a secret. No change to the
manifest, dependency set or Room schema was needed.

| APK | SHA-256 | Verification |
|---|---|---|
| Debug | `baddd1e9e5ca83b8a88d5464954a39dfc25ec8467e9d501da7308800789d1e53` | Installed bytes matched before and after tests |
| Debug instrumentation | `f9fffeb78a93eb19b95c3339e3a50c7784c0005abc2ef4b8f568f88a0e8be51d` | Installed bytes matched before and after tests |
| Pilot | `5eb44f4ff61dd55b8cb1677dbe4ffcdae25c7f5760ba77a38048a2518bc2e225` | Inspection only, unsigned and uninstalled |

### Emulator results

The isolated `calltrack-android17-local` guest ran API 37.2. The test harness
injected accounts and shared-history rows. Android provided the local calendar
and receipt readback. These results establish no real app's call coverage.

Use the debug instrumentation package built with `:app:assembleDebugAndroidTest`.
Run each fixture with a fresh token, retaining it across steps of that fixture.
Select the classes or methods below with the following command on an empty
dedicated guest. The selected permission and lifecycle sequences also require
the host steps described below.

```sh
adb -s "$serial" shell am instrument -w -e fixtureToken "$token" -e class "$selector" org.calltrack.community.dev.test/androidx.test.runner.AndroidJUnitRunner
```

- **AC1 and AC4** — `AccountPilotTest` covered distinct profiles and components,
  repeated labels, reordered SIM identities, multiple accounts in one app,
  absent metadata, subscription changes and lost access. Slot and label are
  never matching keys. `SettingsMigrationTest`, `Room3MigrationTest` and
  `AccountPilotNativeTest` preserved settings, paused review, ledger and
  import state, including recovery from interrupted migration. Stored routes
  with holds use version 2. Versions 0 and 1 remain readable. Unknown versions
  and downgraded hold records failed closed.
- **AC2 and AC4** — Eleven checks passed across the three migration and
  settings classes above, `AccountMatrixNativeTest`, `AutomaticDestinationPanelTest`,
  `RouteEditorNativeTest` and `RoutingRulesUiTest`. Two synthetic SIMs and two
  apps exercised missing attribution and a replacement SIM. Two delivery passes
  left one event on the shared calendar, two on the separate calendar and zero
  on the unapproved calendar. A held account stayed out of preview on return.
  Reusing a calendar ID retained the old binding across recreation. Cancellation
  preserved the active policy and confirmation started a new period.
- **AC3 and AC4** — All six `CallRoutingProviderTest` cases passed. Preview
  and stale confirmation wrote zero events. Combined confirmation created
  four and approving the overlapping latest call left four. After loss or
  replacement of other calendars, retries left two events on the combined
  calendar, one on the app-only calendar and zero on the replacement. The
  single-source import retained its selection and wrote one reviewed event.
  Model checks covered a match after 500 unselected rows and timestamp ties.
  The search limit remains 10,000 rows with at most 50 reviewed together.
- **Durable delivery** — With call-log access initially revoked, four
  `ParityProviderTest` methods passed. `overlappingDeliveryPathsCommitOneCalendarEvent`
  reconciled the automatic, manual and import paths to one event.
  `historicalImportPreviewResumeRepeatAndCancelMatchRealEffects` retained 12
  after resume and repeat. `durableDeliveryPreservesRealEditsDeletionAndUnavailableDestination`
  and `durableCommitFailuresRecoverRealEffectsWithoutReinsertion` preserved
  provider edits and prevented duplicate inserts.
- **Access and first use** — The three `AutomaticSettingsTest` methods
  beginning with `opening` passed on a fresh installation without access.
  `PositiveUiTest` passed the keyboard, labels and touch targets check, calendar
  setup without call access, rendered permission and pause flow, calendar
  revocation and visible restore, and fixture cleanup. Review included the
  dark, large-text image at `app/src/test/screenshots/account-routes-dark-large-text.png`.
  TalkBack speech still needs human verification.

### Recovery and cleanup

Focused `LifecycleProviderTest` runs followed the corresponding steps in
the lifecycle harness at `scripts/qualify_parity_lifecycle.py`.
Start each sequence with an empty debug package and only calendar access.
After `prepareReopenFixtureWithoutScheduledWork`, grant call-log access,
force-stop and reopen. Check `verifyExpectedDeliveryAndReceipt` after delivery.

1. Reopen, launcher recovery without the system receiver, and a subsequent
   wake without an active network yielded one, two and three verified events.
   The guest network matched its original snapshot after restoration.
2. In a fresh fixture, force-stop during `insertAndWaitBeforeReturningProviderId`
   after the second event appeared but before the provider ID was returned.
   Reopening reconciled two events and two receipts. A third delayed request
   stayed deferred for 40 seconds of deep idle. Power restoration matched the
   snapshot and delivery then reached three verified events.

Both sequences passed `cleanupFixture`. Final call, calendar and event queries
returned no rows. Both debug packages were removed and the guest was stopped.

### Remaining acceptance

The local checkpoint leaves live account replacement during review, withheld
history, spoken accessibility, physical calls, independent remote readback,
protected CI and [Track 36 performance](../release_performance_20261213/plan.md)
open. The [deployment decision](#deployment-decision) remains in force.
No installation, update or release action occurred on a physical phone.

## Earlier evidence from 13 December 2026

Evidence collected on 13 December 2026 in Brisbane. R36 and R39 remain in
progress. The [source matching table](spec.md#matching-table) sets the
attribution boundary. [Track 5](../release_20261020/verification.md#active-release-gates)
retains the existing publication and dependency holds.

## Reproduction

Commit references below identify local checkpoints before the integration squash.
The planning base is `ffb22d01` on top of `0321ae8d`. The signed scope
checkpoint is `e04838a2`. Use the selected repo-local Python 3.15.2, JDK
25.0.5.1 and JDK 21.0.13.1 for static analysis. Gradle ran with strict
dependency verification. All emulator work used an isolated Android 17 API
37.2 emulator, `calltrack-android17-pilot`, with synthetic calls and calendars.

A synthetic registration does not demonstrate a physical SIM or app call.

The ordinary provider reads an opaque phone account ID. The unified query
also reads component and UUID. Older settings decode as route version zero.
Version one retains source groups, adds exact account tokens and marks
review separately for each destination. Namespace and row ID still bind
the durable receipt. Room schema and legacy import sessions are unchanged.
Pending review stores an opaque fingerprint and row reference. The manual
preview is disposable on leaving the screen. Resuming it requires a new
read and approval. Search covers at most 10,000 rows and lists at most 50
eligible rows per combined preview. Registration and remote sync remain
independent of local readback.

## Runtime and performance

The strict release inventory contained 117 artifacts for 115 coordinates.
The [audit delta](../release_20261020/pilot-runtime-audit-20261213.json)
reconciles the 22 superseded coordinates and 32 additions. Gradle generates
the runtime table from the resolved modules and the reviewed licence file.
Packaging compares source, notices, reviewed licences and APK bytes. The
initial regressions accepted missing, duplicate, extra, wrong-version and
wrong-licence rows. The corrected release suite passed all 79 tests.
The two optional Nimbus references are non-transitive compile-only inputs
for the optimised variants. The backup format still restricts encryption
to A256GCM. No Tink library was added to the installed runtime.

The pre-change cold-start and scrolling dry run passed four cases with and
without profiles. The baseline APK SHA-256 was
`6dd44ee2e317330ef5b94e0f0a9a698f5ce88818b87a07b0dbc64bb5abb4aaed`.
The runner was `f83a5829d7f49f947791dd977b075dbad4c0216d435407a145d2c061c3e482b7`.
This rehearsal predates the new memory and 10,000-row measurements.
Use the [paired protocol](../release_performance_20261213/spec.md#reproduction-and-decisions)
on a dedicated phone. A dry run supplies no speedup estimate.

## Emulator checks by build

The first debug checkpoint used application SHA-256
`4e5985235c838bad196496202718745f66f776459ab89bb72e8b2eb16f35d6bb`
and test APK `42c631b97db080cee0a3ae4f9ad5c47936b248c7a5f097a8d90faa7fffa84f91`.
The provider fixture confirmed a single writable local calendar across two
creation requests with no change in selection. It verified exact event
counts across automatic and review destinations, persisted review,
dismissal, pause, retry, redaction and edited entries. The account settings,
routing rules and manual calendar screen checks passed. A WorkManager
probe woke and rearmed for conventional and unified history. The production
content-trigger switch remains unchanged.

The second debug checkpoint used application SHA-256
`9960f0a1077eae3ee9c9fd80f9f7fbbdca67e103fb62944fc28d77f19a526699`
and test APK `db5f1ca64aeb350598fb2adb0ea8f8702caa47d384685a27e291dfd3e792ddf5`.
The new combined-history test rejected a changed preview with zero writes.
Four rows across two synthetic app sources produced four events. Confirming
the latest again left the count at four. Both settings migration tests and
the Room ledger 6 and import 2 upgrade passed. The process-death probe
registered a job, terminated only the fixture process, inserted a synthetic
call while it was absent, verified a different process and successful work,
then confirmed cleanup. This does not exercise reboot or radio hardware.

## Source and packaging checks

The first implementation commits are `cbce027a` and `ed1fbe4d`. Git verified their
signatures, with local key trust shown as unknown. The ordinary pre-commit
hooks ran. No remote branch, draft, dependency hold or publication changed.
The following commands use the checkout's selected interpreter and Gradle
wrapper. Static analysis uses the configured JDK 21 toolchain.

```sh
.venv/bin/python -m unittest discover -s tests -q
.venv/bin/python scripts/verify_conductor.py
./gradlew --dependency-verification strict :app:verifyRuntimeAttribution
./gradlew --dependency-verification strict :app:verifyRoborazziDebug :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug detekt
./gradlew --dependency-verification strict :app:assemblePilot :app:assembleBenchmark -PoptimizedBenchmark=true
.venv/bin/python -m scripts.verify_pilot_apk app/build/outputs/apk/pilot/app-pilot-unsigned.apk --inspect-only
```

At this checkpoint 427 Python tests and 425 Android JVM tests passed. The latter include
the screenshot checks with no skips. Initial discovery assertions conflated
a retained package with an installed one. The fixtures now assert the
additional installed flag, retaining their identity, order, cursor cleanup
and observation checks. The settings screen now reports a failed DataStore
read and withholds optional controls until preferences load. The existing
JVM restriction on Unsafe remains in force. Native tests cover Proto reads.

The separate APK at `ed1fbe4d`, `org.calltrack.community.dev.pilot`, version 14 is labelled
CallTrack Pilot. The unsigned APK has SHA-256
`f8c03adbbc2a440b5ceca684b68faa3c40cb96c70774e6a0346e48d233e36c47`.
AAPT2 confirmed minimum and target SDK 37. The APK is non-debuggable and
omits internet, notification-listener, call-log write and audio recording
permissions. ZIP readback verified the exact notice and licence tree, the
9,780-byte profile and 1,227-byte metadata. R8 9.5.33 produced mapping and
resource removal reports. APK signature verification correctly rejected this
unsigned output. It must not be installed or represented as a signed pilot.

The earlier optimised benchmark rehearsal used the separate synthetic
`org.calltrack.community.dev.benchmark` APK with SHA-256
`022a8358151b74871405af7c93f1b2c773e66fe549f3770b709764b5d6048c06`.
The existing benchmark signing certificate matched before and after upgrade.
Reading the installed base APK confirmed identical bytes. Cold launch, the
Room fixture and the 10,000-row preview succeeded. Macrobenchmark dry run
`historicalPreview[withBaselineProfile=false]` recorded both
`CallTrack.importHistorySumMs` and `memoryRssAnonMaxKb`. The private Perfetto
trace matched its device hash
`0e53173017b16de5df53217a90fa620df7b76bb524e74554e21934f6e76c7a40`.
No performance improvement or production signing result follows from this run.

## Routing and reliability checks at ed1fbe4d

The debug build at `ed1fbe4d` passed ktfmt, ktlint, detekt and the full
Roborazzi run. Lint reported zero errors, zero warnings and two hints. The
JVM test results cover 75 suites. The installed debug APK SHA-256 was
`6eec3ed44d84434751c3067b02e798dfb58ad47c16e38c0ceb556ab2567955ec`.
The instrumentation APK SHA-256 was
`d8a4962a100661ac9168bb5efef6567b11becb353b027c99468a0f2a51f1ddda`.
Both installed packages matched the build outputs.

The previous adaptive run passed the primary action at compact, medium and
expanded widths, plus compact keyboard, mouse and predictive back. The
expanded keyboard check exposed an empty accessibility status element.
Removing it when empty resolved the finding. This pair passed the
expanded keyboard and mouse check, cancelled and completed predictive back,
and accessible list-detail navigation. The original display size was restored.
The screenshot suite includes the account list in dark mode with large text.

Focused `LifecycleProviderTest` checks used one new synthetic call per step.
After force-stop and relaunch, after a verified change in boot ID, and with
no active network, the event count was one, two and three respectively.
The worker reported completion for each call. Readback found one matching
marker, a confirmed receipt and the expected event fingerprint. The boot
case used no forced job. Network restoration and scoped cleanup passed.
This sequence excludes the full Doze and interrupted-insertion scenarios.

Five `CallRoutingProviderTest` cases passed together on this pair.
They covered changed previews and overlapping approvals, confirmed local
creation without preselection, review recreation and pause, per-calendar
redaction and edited events, and delivery to unaffected destinations when
a calendar disappeared or was replaced.

The optimised benchmark APK at this checkpoint had SHA-256
`8d45b91881e100110a431d811cf7b8cf7abd583452b76b5d6b245a88a652568e`.
Its signing certificate matched the baseline. After an in-place upgrade,
the installed base matched every byte. Cold launch, Room fixture setup
and the 10,000-row preview completed successfully. The benchmark package
uses a separate application ID and test certificate.

On the same debug package, the Quick Settings service bound to System UI.
After removal of the synthetic calendars, a click request left logging
paused. The tile displayed “Unavailable • review needed”. The original
tile list was restored. This tests an invalid destination only.

## Widget recovery and first use at 84be1433

The original widget passed the minimum-size RTL check at double font scale.
The added native regression failed because a failed run produced no recovery
indicator. The signed fix changes only the widget and its tests. Device
SHA-256 readbacks matched the debug APK
`c23ecf7178841084f8a3b8db9452c85db3db82ed6cdc7eb7160af678fba44346`
and instrumentation APK
`1ce78844d3511b1610cab2632b9f13e1f43cf0b9119821ff54f33849ca12203b`.
Both widget checks passed. The optional summary flags a held review or failed
run, ignores obsolete execution status and omits the synthetic source and
worker token. The default label remains unchanged.

After clearing only this emulator's synthetic debug package data, all six
focused checks passed. The app had no selected calendar or activation.
Android denied call history, phone state, calendar read and write and
notifications. Widget discovery showed no periodic refresh. Calendar access
was blocked. Both absent activation and a stale generation returned paused
from native WorkManager. The permission panel requested access only on tap.
Call and calendar providers remained empty. This exercise covers debug
defaults. The signed pilot needs its own fresh installation checks.

## Private build on 13 December 2026

The Android build uses `84be1433`. The reporting change
`2543b894` adds a [comparison of retained benchmark runs](../release_performance_20261213/spec.md#comparing-the-retained-runs).
It rejects an incomplete run, two copies of the same data and a mismatch in
reported phone model or firmware. The complete host suite passed 428 tests.
All 425 Android JVM tests passed again, including Roborazzi, with no skips.

The rebuilt unsigned pilot has SHA-256
`255615fea97efdfa620e687b53faba9970ca4bbf91490feeab9f7bc3e3e8658b`.
The package, SDK, capabilities, notices and licences passed the inspection
command above. The profile and metadata measured 9,793 and 1,227 bytes.
R8 identified itself as 9.5.33. Android signature verification rejected the
unsigned APK as expected. Do not use this APK for installation.

The final optimised benchmark package has SHA-256
`5b268cf4c9cbbdf2d90945603d4c38a42dab79e9cefa9e8241be5958625c3e43`.
Its test signing certificate matched the baseline. The upgrade preserved the
package ID. Installed bytes were identical. Both Room setup and the 10,000-row
preview returned success. The first start reused an existing activity.
A separate launch after verified process exit returned cold start and
a live process. The dedicated emulator was shut down after fixture cleanup.

The combined build passed both APK assembly tasks, runtime attribution,
Roborazzi and Android lint (zero errors, zero warnings, two hints). The
command exited unsuccessfully on a single ktlint blank-line finding.
Commit `b6cd4f32` inserts that line. The focused strict Gradle `detekt`
rerun passed ktfmt, ktlint and both detekt checks. A Git comparison
ignoring blank lines confirmed no other Android source difference from
`84be1433`. The APK hashes above describe the pre-formatting build.

## Deployment decision

Deployment awaits the dedicated-device comparison and the checks below.

| Scope | Remaining evidence |
|---|---|
| Account identity and availability | The model tests use two SIMs, two apps, multiple accounts, identical labels, replacements, missing attribution and revoked access. Verify actual Telecom registration, permission changes and shared history per physical account. A reused opaque handle with unchanged metadata remains indistinguishable. |
| Accessibility and ambient actions | Exercise TalkBack, a locked device, a configured tile pause and resume, live widget updates and the opt-in review notification action. Verify an interrupted pending review across process death independently of provider-trigger recovery. |
| Scheduling | Check subscription timing, delayed provider updates, Doze and periodic recovery. Keep the experimental content trigger out of production. |
| Optimisation | Use the dedicated Android 17 phone for both builds, both compilation modes and eight iterations per measurement. Verify the same hardware, conditions and fixture. No performance claim is supported yet. Exercise optimised scheduler and serialization recovery and a preserving update under the intended signing identity. |
| Build and installation | Retain the existing protected CI and security checks. After qualification, sign only the separate non-debuggable pilot. Pin the trusted certificate with the pilot verifier’s `--certificate-sha256` argument and add `--serial` for installed byte comparison. Confirm original package integrity, no granted runtime permissions, no selected destination and no active logging on first use. |
| Physical coverage | On one phone, record each available source, observed row, selected policy, local event and any independent server verification. Keep controlled two-phone cases, enterprise calendar checks and seven-day observation separate. |

[Supplementary evidence](../supplementary_voip_20261213/spec.md) used fictional
notifications only. The [connectivity comparison](../calendar_connectivity_20261213/spec.md)
requires no new runtime integration. Neither experiment grants write authority.

## Separate app-only check

The optimised benchmark app launched and previewed 10,000 synthetic rows on Android 17 hardware. The test copy was removed. No sensitive permissions were granted. This single exercise does not establish paired performance or live delivery.

## Single-phone rehearsal on 14 December 2026

The [Track 36 rehearsal](../release_performance_20261213/qualification.md#personal-phone-rehearsal-on-14-december-2026)
used the benchmark package only. The two builds exercised an initially
empty route draft, independent review and automatic choices, one held
app, changed calendar binding rejection and explicit recovery of the held
route. The benchmark simulated the accounts without querying personal
providers.

Each build stored a fictional pending review and an existing route receipt
with paused settings and a Room import. After the first verified process
exit, the worker reported paused with zero deliveries and zero new reviews.
After a second process exit the result reopened. At both checks an approval
attempt while paused returned unresolved. The saved review, receipt,
bindings and import checkpoint survived. This covers an injected review in
private storage. The live provider, interactive approval and actual account
coverage checks remain open.

There was no authorised USB phone at the final readback. Neither existing
installation could be compared on hardware. No phone settings, grants,
app data or calendars were touched. Keep the pilot undeployed.

## Owner phone qualification on 14 December 2026

On one authorised Android 17 USB phone, the two benchmark APKs from
`e9300791` passed [the app-only comparison](../release_performance_20261213/qualification.md#owner-phone-comparison-on-14-december-2026).
That record identifies the exact builds, trial counts and private evidence.
Both APKs used the test signer and the same fictional inputs as the rehearsal.
The phone had neither the pilot nor a test package at entry.

Each of the 32 trials started with no route selected. It exercised separate
review and automatic choices, held only the unavailable app route, rejected
a changed calendar binding and cleared the hold on explicit reselection.
After each build's trials, the test wrote a fictional pending review,
receipt, paused settings and import checkpoint to its own storage.
Across two verified process exits per build the saved values survived.
Approval while paused returned unresolved. WorkManager reported paused
with zero deliveries and zero new reviews. The status persisted on reopening.

The temporary package had no phone, call history, contacts, calendar or
internet permissions. Notification permission remained denied at setup.
The runner compared both original installations before testing and after
each removal. Every base and split APK digest, version code, version name
and recorded permission grant matched. Both removals were verified and
the runner and pilot packages remained absent. No device settings changed.
The checks did not inspect either original app's private database.

This closes the isolated routing and recovery task. Physical SIM and app
coverage, live call and calendar delivery, spoken accessibility and pilot
verification remain open. The owner requested no pilot deployment.

## Source change before activation on 14 December 2026

Signed source `f9ecb436` adds an instrumentation check for a source
changing between preview and confirmation. The synthetic account matched
one eligible call. Changing only the subscription made both preview
counts zero. The exact account was absent in the guest's live directory.
Submitting the earlier selection through `AutomaticScheduling.activate`
raised `Account changed`. The saved settings snapshot was identical
before and after that attempt.

The exact selector `com.markobl.calllogsync.slice.AccountPilotNativeTest`
passed all three methods on the private Android 17 guest. The first
preflight waited for the guest lock screen to clear before any installation.
The debug APK matched the earlier `43132f40` digest. The new instrumentation
APK had SHA-256
`6bc04cb4c21a4dbaf556f1ce69f1ec0b5299c6e6cefc36e03531d2b866fe88f3`.
Both packages were removed and absence confirmed before guest shutdown.
This covers a synthetic subscription change and the actual activation
guard. A physical SIM swap and live provider coverage remain open.

The [profiled phone checks](../release_performance_20261213/qualification.md#managed-memory-investigation-on-14-december-2026)
also repeated the isolated draft, pause, restart and receipt assertions
on both variants. No debug APK or instrumentation runner was installed
on the phone. Both original installations matched after each test.
The pilot remains undeployed.

The final host run passed 451 tests with
`.venv/bin/python -m unittest discover -s tests -q`. Strict offline
Gradle builds passed runtime attribution for both benchmark variants,
debug assembly, instrumentation assembly, detekt, ktfmt and ktlint.
Both debug and benchmark lint reported zero errors, zero warnings and
two hints. The scoped secret scans were clean.

## Route retries and disappearing history on 14 December 2026

Signed source `de13bac0` changes instrumentation and host checks only.
The [debug APK](#account-names-and-accessibility) was byte-identical to
`43132f40`. Both instrumentation builds used its test signer. Each matrix
below used the [instrumentation command](#emulator-results) on the private
Android 17 guest `calltrack-17-peer-a`. The runner checked that the packages
were absent before installation, verified each installed APK by digest and
removed only matching test packages. Use an empty guest, a fresh fixture
token per sequence and the same token across interruption and recovery.

### Replacement, retries and interrupted writes

The instrumentation APK for these cases had SHA-256
`2514cad9dcc3d68e0e56aadb25549228a83ebc9b45fedbc8b56e45f8e853b064`.
Grant only calendar read and write access on the guest.

- `AccountMatrixNativeTest` passed. Changing a synthetic subscription kept
  the display label and changed the account token. The old route stayed
  held. With duplicate input rows in both passes, delivery left one app
  event on the shared calendar, two events on the separate calendar and
  none on the excluded calendar. After removing the separate calendar and
  creating one with the same name, its old routes stayed held. Retrying
  preserved the shared event ID and count. Both the replacement and
  excluded calendars remained empty.
- `ParityProviderTest#prepareInterruptedEffectForReadOnlyRecovery`
  interrupted receipt persistence after the event was inserted. The stored
  intent remained in flight with one event. After a force-stop, confirmed
  process exit and revocation of calendar write access,
  `readOnlyRecoveryVerifiesExistingEffectWithoutWritePermission` reconciled
  that event to a confirmed receipt with an event ID and cleared payload.
  The count stayed at one. Restoring guest write access allowed
  `cleanupFixture` to verify removal of the calendar and its events.

### Previously visible app history

The subsequent instrumentation APK had SHA-256
`46840de83423453e432022385d67e5230adb8caf874443cd1faedfe32bbc0b66`.
With calendar and call-log read access and calendar write access, run
`CallRoutingProviderTest#installedSourceWithoutHistoryCannotReuseStaleReviewOrAnotherAppsCall`.
The installed test target acted as a configured candidate. The fixture
inserted attributed synthetic history and then removed its own first batch.
The installed candidate changed from observed to “no shared calls seen”.
The app-specific reader returned no latest row, stale confirmation failed
and the calendar remained empty. A fresh combined preview contained only
the other app's control row. Approval created exactly one event.

The fixture verified removal of both batches from unified history.
The final call, calendar and event checks were empty. The test packages
were absent and the guest stopped. This exercises the consumer when
history disappears. A third-party app choosing to withhold a call,
live account replacement, spoken review, physical call coverage, remote
readback and protected CI remain unverified.

Both builds passed strict offline Gradle `detekt :app:assembleDebug
:app:assembleDebugAndroidTest :app:lintDebug -PoptimizedBenchmark=true`,
including ktfmt and ktlint. The first draft of the matrix exceeded
the method length rule. Extracting the replacement checks resolved it.
Debug lint reported zero errors, zero warnings and two hints. All 458
host tests passed with repo-local Python 3.15.2. The [sustained phone run](../release_performance_20261213/qualification.md#sustained-preview-memory-on-14-december-2026)
repeated the route checks using only the isolated benchmark app. The
pilot remains undeployed.

## Per-call history exclusion on 14 December 2026

Signed source `d2c81e1f` tests the Android 17 [per-call exclusion contract](https://developer.android.com/develop/connectivity/telecom/call-log-integration)
using a separate, test-only APK. No production code, permissions or
pilot packages changed. The peer requests only `MANAGE_OWN_CALLS` and
advertises an inert callback activity. It has no network, microphone,
call-log or calendar access. It runs only on the emulator. No call
was placed to another endpoint and no integration preference changed.

On the isolated `calltrack-17-peer-a` emulator the installed callback
candidate initially had no observed calls. A temporary transactional
account then simulated three incoming calls to a fictional SIP address.
The fixture answered and disconnected each locally. Only the middle
call set [setLogExcluded(true)](https://developer.android.com/reference/android/telecom/CallAttributes.Builder#setLogExcluded(boolean)).
The peer unregistered its account and verified its removal. The fixture
did not insert any history rows.

CallTrack's unified history reader returned exactly two rows attributed
to the peer. Per-run digests of their Telecom UUIDs matched the first
and third calls in order. The excluded UUID was absent. Neither row
appeared in the conventional reader. Discovery now showed observed
history and the app-specific reader selected the third call as latest.
The combined review showed both rows newest first. The local calendar
contained zero events before approval, two afterwards and two after
a repeat confirmation. Cleanup removed only the identified fixture
rows and calendar. Unified and conventional history, calendars and
events were empty. All three test APKs were absent after cleanup.

This verifies controlled exclusion by a participating Android app on
this guest. It does not establish coverage for a particular third-party
app, physical SIM replacement, spoken accessibility or remote sync.

### Reproducing the controlled peer

Use the qualified JDK, Android SDK and test keystore. Assemble the debug
app and test package with `:app:assembleDebug :app:assembleDebugAndroidTest`.
Use a private directory for the peer and the ordinary local debug identity.
The runner checks the known test certificate and restricts installation
to the empty `calltrack-17-peer-a` guest at port 5586. Run from the
repository root. The signing command prompts for the test key password.

```sh
set -e
umask 077
BT="$ANDROID_HOME/build-tools/37.0.0"
SDKJ="$ANDROID_HOME/platforms/android-37.1/android.jar"
V=qualification/telecom-fixture
mkdir -p .local
dest=$(mktemp -d "$PWD/.local/peer.XXXXXXXX")
mkdir "$dest/classes"
javac --release 17 -cp "$SDKJ" -d "$dest/classes" "$V/Fixture.java"
"$BT/d8" --lib "$SDKJ" --min-api 37 --output "$dest"   "$dest"/classes/org/calltrack/qualification/voip/*.class
"$BT/aapt2" link -I "$SDKJ" --manifest "$V/AndroidManifest.xml" -o "$dest/unsigned.apk"
(cd "$dest" && zip -q unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$dest/unsigned.apk" "$dest/peer.apk"
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey "$dest/peer.apk"
.venv/bin/python -m scripts.qualify_telecom_exclusion "$dest/peer.apk"
```

The first installation returned unexpected output although the test peer
had installed. Its exact digest was verified before removal and the empty
guest was confirmed. The runner now forces streaming and registers verified
ownership before checking the response. A regression test covers cleanup
in that situation. The first simulated answer used the wrong constant.
Using [CallAttributes.AUDIO_CALL](https://developer.android.com/reference/android/telecom/CallControl#answer(int,java.util.concurrent.Executor,android.os.OutcomeReceiver))
resolved the error. The complete sequence above passed on the corrected
build. No raw UUID or account token is in the receipt.

| Item | SHA-256 |
|---|---|
| Debug APK | `b15f399c05ae2acfba7fa8aee2877e270b1b78a80ac392f2966544e286c9b14b` |
| Instrumentation | `c9f29183191760a7c1a6d0b60c00e47a0dcff49ecd63451005fb79968fd73ecc` |
| Emulator peer | `d94de080420a648e039842f3e1b5c94026d72b4318e09ec09147f21165663332` |
| Private `.local/exclusion-tibu80ks/receipt.json` | `3d1caa1c97384cf70c1043972d0aa4a1ec68199f2a56b5c7c7691a314a95416d` |

## Phone recovery during high-water trials on 14 December 2026

The [32 phone trials](../release_performance_20261213/qualification.md#phone-high-water-results-on-14-december-2026)
used the same two test-signed APKs as the focus rehearsal. Each trial
checked the initial off state, independent automatic and review choices,
an isolated hold and rejection of a changed calendar binding. Both builds
also passed the seed, verify and reopen sequence across process exits.
The fictional import checkpoint, paused settings, pending review and
receipt survived. Attempted approval while paused stayed unresolved.
WorkManager returned paused with zero deliveries and zero new reviews.

The original versions, base and split APK hashes and recorded permission
grants matched the previous retention snapshot before testing and after
each verified removal. The runner confirmed that no benchmark, test
runner or pilot remained. The test used no personal provider data, original
app databases, settings changes or sensitive permission grants. Physical
account coverage, spoken verification and remote delivery remain separate.

## Home and route layout verification on 15 December 2026

Signed source `46db72a9` implements the [approved layouts](../../../docs/mockups/2026-12-14-calltrack-routes.html)
on the Track 33 branch. The first action precedes the tools and is fully
inside both tested phone viewports with a minimum 48 dp touch target.
A saved policy provides the automatic switch label. No label is inferred
while its state is unknown. Held rows show the saved mode and reason
separately from local verification. Checking a calendar and stopping
retries have separate actions. Suppression still requires confirmation.

Four initial presentation assertions failed against the earlier screens.
A fifth case showed that a held automatic route could look active. The
first emulator run exposed a missing Android accessibility label on the
settings link in large-text RTL mode. The shared dashboard link now
exposes its action label directly. A 20-case rerun passed. The architecture
test now parses the separate Java 17 Telecom fixture at its compile level.
It stays in both architecture checks. The app language level and host
Unsafe restriction are unchanged.

The final offline Gradle run passed detekt, ktlint, ktfmt, Android lint
(zero errors, zero warnings, two existing read-only composable hints),
and all 434 JVM tests with no skips, including 11 exact Roborazzi cases.
Compare the five changed renders, four unchanged references and two new
states with the earlier source using the repository interpreter.

```sh
.venv/bin/python -m scripts.review_screens e61fd5b1
```

The self-contained gallery at `.local/screen-review-e61fd5b1.html`
uses synthetic inputs. All eleven selectors worked at 375 and 1150 pixels
without horizontal overflow. The three gallery tests passed. Host renders
do not qualify persisted settings, provider access or delivery.

A fresh read-only Android 17 guest ran 21 instrumentation cases on
the final debug pair. They covered manual access and selection, large
text and RTL touch, independent source sections, recovery callbacks,
settings, back navigation, journal, callbacks, account persistence and
annotation editing. All passed. Both package digests matched before
cleanup and both apps were confirmed absent afterwards. The guest exited.
Local logs and exact APK fingerprints are in
`.local/ux-20261215/native-final/` and `.local/ux-20261215/final-checks.log`.

No personal phone, pilot installation or release operation was involved.
The previous physical measurements predate these screens. Track 36
performance and Track 33 physical acceptance remain separate.

## R36 review on 15 December 2026

The [signed pilot update](../release_performance_20261213/qualification.md#signed-pilot-update-on-15-december-2026)
covers upgrade and first launch at `a3031f29`. The updated Android 17
suite exercised two simultaneous expanded routes to the same calendar,
the large-text and RTL manual action, denial, account loss and recovery.
Both independent route modes survived the synthetic round trip.

- AC1 and AC2 have synthetic identity, route and replacement evidence.
  Account discovery does not establish real call coverage.
- AC3 and AC4 retain the recorded preview, cancellation, retry and
  provider-count checks. No live calendar was used in this review.
- AC5 remains open for human spoken review, current protected CI,
  physical route and calendar coverage, and separate performance gates.
  TalkBack bound to the signed pilot on the guest with touch exploration.
  A labelled widget checkbox was heard in the captured Android speech.
  This observation does not complete the human walkthrough.

## Lagoon appearance on 15 December 2026

This change builds on `fe2b8389`. Lagoon is the default in light and
dark modes. The home screen switch changes only field 10 of the local
settings message. The optional system palette follows Android. Neither
choice requires call log or calendar access.

The three icon layers, both adaptive wrappers and the palette source
matched the approved Lagoon files byte for byte. The first-run light,
saved-calendar light and dark, and large held-route renders also matched
the preview exactly. Four earlier screenshot tests now use the app theme
instead of the generic Material default. Recreate the offline comparison
of all 13 synthetic screens, including the enlarged German switch, with
`.venv/bin/python scripts/review_screens.py fe2b8389`.

A calculation on 25 opaque role pairs per palette gave minimum contrast
ratios of 5.96 to 1 in light mode and 5.51 to 1 in dark mode. It covered
the named Material foreground pairs, primary, secondary and text on the surface,
low container and primary container, error on the low container and both
inverse foregrounds. This check excludes arbitrary Android palettes,
translucent states and spoken accessibility.

Offline Gradle with strict dependency verification passed static analysis,
formatting, debug lint, both debug builds and all 440 JVM tests without
skips. Lint reported zero errors, zero warnings and two existing hints
in HomeReadinessPanel and HomeSetupGuidance. All 13 reference images
verified exactly. The repository interpreter passed 475 host tests.

The isolated API 37 emulator passed 13 instrumentation cases, including
activity recreation, settings migration and a simulated interrupted save.
The failed write left the previous preference, calendar, routes, pending
review and receipt intact. In a separate cold-start check, the initial
screen used Lagoon. Android colours survived one forced restart, then
Lagoon survived the next. The first UI dump returned only the filename.
Reading the temporary guest XML directly verified the switch after each
launch on the same APK. The test packages and temporary XML were removed.

| Local debug build | SHA-256 |
| --- | --- |
| App | `59654b0cd0785616b53d6ba96179b359992535e6edede101b108e0bf2337de86` |
| Instrumentation | `ba495e1e319f154b57717130f7f2a7e5bf33e67a6b561fb3b5b52815c1330720` |

The previous phone measurements and signed pilot version 15 predate
Lagoon. This local verification leaves hosted checks, phone performance
and signed upgrade evidence for the changed build outstanding.
