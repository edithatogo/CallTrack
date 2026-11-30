# Track 31 synthetic routing qualification — 1 December 2026

## Outcome and scope

The current routing implementation passed **57 focused synthetic JVM tests**,
with zero failures, ignored tests or failed assumptions. This includes six new
composed routing/recovery cases. The same seven existing classes passed their
51 tests before the additions. Counts describe separate runs, not 108 distinct
tests. No production defect was demonstrated, so production code is unchanged.

The independent lane starts from main
`4d964fe16eb4fd29a174169e27fb08bff374ae8f`, tree
`c3e69c5d9ca3123213476ecdd525f59b1643f79e`, on
`track31/routing-qualification-20261201`. The
[machine-readable receipt](synthetic-qualification-20261201.json) binds all
25 compiled source inputs, the exact commands, actual JUnit method execution,
logs, compiler/runtime artifacts and final test bytes. All 15 production source
hashes equal the base revision. The candidate is that base plus the listed new
test; the final Git commit also contains this evidence and the plan pointer.

This is a handoff to the single integrator. Track 31 remains in progress with
`production_adopted: false`. Its affected-route and release task stays unchecked.
The [accepted native checkpoint](native-checkpoint.json) remains evidence for its
original source and is not relabelled as a run of this candidate.

## New composed checks

The new file is
`app/src/test/java/com/markobl/calllogsync/slice/RoutingRulesQualificationTest.java`.
Its sink stores real fixture calendar associations and distinct event IDs.
Every row and caller value is synthetic; the tests use no account or device.

| Test method | Expected outcome, observed passing |
| --- | --- |
| `independentPoliciesKeepCursorsAndCommittedPayloadsBoundToEachCalendar` | NONE, NAME_ONLY and FULL routes apply independent number, duration and source filters. The IN_FLIGHT payload is already appropriately redacted before insertion. Separate cursors advance independently; five events are inserted across three calendars, excluded routes get no receipts, confirmed payloads are purged, and retry adds no event. |
| `postInsertAndKnownIdRecoveryKeepOriginalRedactionWhileAnotherRouteProgresses` | A crash after insertion or after the ATTEMPTED record does not block the other destination. Reconstructing the delivery controller and requesting broader details or another timezone preserves the original redacted event. Known event IDs use direct readback. Exactly two inserts remain across the two destinations. |
| `everyPendingBoundaryRejectsNewGenerationAndOtherDestinationOwnership` | READY, IN_FLIGHT and ATTEMPTED work rejects both a newer generation and another destination's owner through deliver and resume. Each attempt returns PAUSED without changing the pending intent or adding an event. |
| `ambiguousMarkersAndWrongCalendarReadbackNeverConfirmOrDuplicate` | Multiple marker matches or an exact payload attributed to the wrong calendar produces REVIEW_REQUIRED, purges retained payload and does not duplicate the event. The other calendar's confirmed receipt remains intact. |
| `laterPolicyPreservesEachDestinationsHumanEditDeletionAndUnchangedEvent` | Later privacy choices retain a human edit, leave a deleted event deleted, and preserve an unchanged event's fingerprint. Edited/deleted destinations require review and no destination is inserted again. |
| `pausedAndStaleWorkersCannotWidenPendingRulesOrReplayPriorHistory` | Pause and stale generations stop before progress. A new activation begins after the new boundary, preserves the earlier redacted pending intent, and only delivers a subsequent call. A later pause prevents further cursor advancement or insertion. |

The existing native provider fixture already covered FULL/NONE routing to two
emulator calendars, exclusions, duplicate prevention and human edits. These new
checks add composed interruption, ownership and NAME_ONLY coverage; they do not
represent a new routing feature or a replacement for the native fixture.

## Actual execution

| Executed class | Tests |
| --- | ---: |
| `RouteRulesTest` | 8 |
| `RouteRulesDeliveryTest` | 3 |
| `DurableDeliveryTest` | 19 |
| `ScanDeliveryTest` | 6 |
| `AutomaticDeliveryTest` | 6 |
| `ActivationControlTest` | 4 |
| `ReceiptRecoveryTest` | 5 |
| `RoutingRulesQualificationTest` | 6 |
| **Total** | **57** |

Fresh output directories were used for the baseline and final candidate.
Kotlin 2.4.21 compiled the current production sources and `RouteRulesTest` together
at JVM target 11. Temurin JDK 25.0.5.1+2 compiled the Java tests with `--release 11`
and ran JUnit 4.13.2. The actual repository-local Python 3.15.2 passed the runtime
guard. All ten compiler/test jars matched the existing Gradle verification
metadata; dependency selections and verification metadata were not changed.

`PagedCallsTest` and `SliceTest` were compiled for their shared fixtures but were
not selected for execution. The receipt distinguishes compiled inputs from
executed methods. The small JUnit listener records started/finished methods,
failures, ignored tests and failed assumptions; its exact source is retained in
the receipt. Local path placeholders in recorded commands are explained there.
The Kotlin version probe and compilation emitted JDK 25 Jansi/native-access
notices; compilation also emitted an Unsafe deprecation notice. All compilation
and execution commands exited zero.

An independent source review found no blocking test or fixture issue. Its
additional NAME_ONLY title assertion was incorporated before the final fresh
57-test run.

### Evidence formatting correction

The initial [hosted privacy check](https://github.com/edithatogo/CallTrack/actions/runs/46442088098/job/141929556713)
flagged the Kotlin build-tools API jar's public checksum as a generic API key.
The same finding was reproduced locally with the unchanged pinned shared
scanner. The value matches both the actual jar bytes and the base revision's
Gradle verification metadata; it has no credential role. The receipt now stores
all ten artifact names and digests in explicit `artifact`/`sha256` records rather
than using artifact names as hash-map keys. Every name and checksum is preserved.
No scanner rule, ignore entry, dependency or gate was changed. This evidence-only
correction leaves all 25 compiled source hashes and the 57-test result unchanged.

### Integration command

On the qualified Android build environment, the equivalent focused Gradle
selection is below. **This Gradle command was not executed in this lane.**

```sh
./gradlew --no-daemon --console=plain :app:testDebugUnitTest \
  --tests 'com.markobl.calllogsync.slice.RouteRulesTest' \
  --tests 'com.markobl.calllogsync.slice.RouteRulesDeliveryTest' \
  --tests 'com.markobl.calllogsync.slice.DurableDeliveryTest' \
  --tests 'com.markobl.calllogsync.slice.ScanDeliveryTest' \
  --tests 'com.markobl.calllogsync.slice.AutomaticDeliveryTest' \
  --tests 'com.markobl.calllogsync.slice.ActivationControlTest' \
  --tests 'com.markobl.calllogsync.slice.ReceiptRecoveryTest' \
  --tests 'com.markobl.calllogsync.slice.RoutingRulesQualificationTest'
```

## Native handoff and current blockers

No `adb`, emulator, configured `ANDROID_HOME`/`ANDROID_SDK_ROOT` or
repository-local Android SDK was found in this execution environment. The remote
test-device inventory returned no connected devices. No native test or account
operation was attempted.

The integrator can use the existing source/APK-bound native harness on a verified,
dedicated Android 17 emulator. The harness has suite selectors, not an individual
method CLI, and preserves fixture cleanup and emulator restoration:

```sh
.venv/bin/python scripts/qualify_parity_ui.py \
  --serial VERIFIED_DEDICATED_SERIAL \
  --suite settings \
  --receipt-dir .local/track31-qualification/settings
```

This settings suite also exercises other tracks; schedule it through the
integrator. Do not substitute direct instrumentation that omits harness guards.
The exact Track 31 methods inside it, all in `com.markobl.calllogsync.slice`, are:

| Native selector | Required outcome |
| --- | --- |
| `RoutingRulesStateTest#dataStorePreservesRulesAndRejectsUnknownVersionsWithoutChangingLegacyDefaults` | Complete committed policy round-trip, unchanged legacy defaults, unknown policy versions and schedules refused. |
| `RoutingRulesStateTest#changedRulesRequireAReadOnlyPreviewAndPauseOrRevocationDiscardsIt` | Changed rules require a fresh count-only preview; pause, backgrounding and revoked access invalidate authority; no preview writes. |
| `RoutingRulesPanelTest#largeTextRtlRulesRemainExplicitAndInvalidDraftBlocksPreview` | Large text, RTL and native keyboard remain usable; invalid draft blocks preview. |
| `RoutingRulesUiTest#renderedRulesPreviewAndCancelWriteNothingAndConfirmationStartsANewPeriod` | Preview/Cancel create no events or activation; explicit Confirm creates one new generation after historical rows, with no replay. |
| `CallRoutingProviderTest#nativeRulesFilterEachCalendarAndPreserveRedactedEventsOnRetry` | Two synthetic provider calendars retain independent filters/privacy, duplicate prevention and human-edit preservation. |

The existing recovery suite remains a separate requirement where integration
needs it. Its process-death case uses `ProcessRecoveryRunner`; recreating an
object or activity does not substitute for that execution.

## Practical limits and acceptance still open

The crash fixtures retain in-memory store/provider objects while reconstructing
controllers. This qualifies simulated durable boundaries, not disk persistence
or Android process death. Separate single-checkpoint progress fixtures demonstrate
runner behavior with independent stores; they do not qualify the real ledger's
operation-keyed checkpoint or pending queries. Existing automatic-pending and
native recovery gates remain intact.

The results do not establish DataStore round-trip, Android provider delivery,
rendered accessibility, physical routes, named-app automatic capture, or cloud
readback on this source. A confirmed local receipt is not remote-cloud delivery.
Physical/account route qualification, independently observed cloud readback where
claimed, exact-source hosted/native acceptance, signed-candidate reproduction and
controlled observation remain open.

Only this Track 31 test and evidence are proposed for integration. There are no
production, Track 23 discovery, Track 32 trigger, shared Conductor index/registry,
dependency, CI, release-signing or native-account changes. No merge or public
release is performed by this lane.
