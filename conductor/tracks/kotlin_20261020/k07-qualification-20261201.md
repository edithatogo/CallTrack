# K07 host recovery qualification — 2026-12-01

The later hosted lifecycle result below supersedes the original statement that
no new Android execution was available; the earlier host checkpoint is retained
as a record of its original scope.

**K07 and full M5 remain open.** The original host checkpoint repairs the
lifecycle harness's passive observation of migrated settings and records
reusable evidence. It did not claim new Android execution, a production update,
physical call, remote-calendar readback, signing or observation period.

## Hosted lifecycle candidate

[Hosted run 46506608195](https://github.com/edithatogo/CallTrack/actions/runs/46506608195)
passed the standalone Android 17 lifecycle journey at PR #187 head
`d930c6659c1399643f2bb15cd73fa46177e8c10b`: held-process termination,
reboot, offline recovery, Doze deferral and verified fixture/environment cleanup.
The [retained synthetic artifact](https://github.com/edithatogo/CallTrack/actions/runs/46506608195/artifacts/15421203761)
has archive SHA-256 `bd36f2871afdb60a102c3fe46bdc7b5a5ea2dc5d2dbb2b2a75582369da04a77b`.
The workflow repeats the journey on the integrating source. Interrupted initial
settings migration, supported signed update and physical/release acceptance
remain separate gates.

The integrating [hosted run 46532423367](https://github.com/edithatogo/CallTrack/actions/runs/46532423367)
passed the same lifecycle journey at PR #187 head
`4364919b53886455e5a98be82f1a5af9accd6471`. Its
[synthetic artifact](https://github.com/edithatogo/CallTrack/actions/runs/46532423367/artifacts/15432953903)
has SHA-256 `193a5466cf14fd854a29df3ca6e41cf0d84d4053072f42bde19f0693f7cb340c`;
all 326 recorded build inputs matched that source, with fixture cleanup and
environment restoration verified. PR #187 merged as
`bc8d3f1aa4efaf195baf765141539cc215e44a12` with the same tree. K07 and release
gates remain open for the separate cases above.

Audited main: 4d964fe16eb4fd29a174169e27fb08bff374ae8f.
The [machine-readable evidence](k07-evidence-20261201.json) records source hashes,
commands, outcomes and source comparisons. Production app sources, dependencies,
CI, release files and the shared Conductor registry/index are unchanged.

## Identified defect and decision

The lifecycle harness, scripts/qualify_parity_lifecycle.py, still polled
shared_prefs/slice.xml for automaticStatusCode and automaticStatusAt.
AndroidWorkStatusStore now publishes the execution message through
AndroidSettingsStore into Proto DataStore. The existing
SettingsMigrationTest#movesRoutesNamespaceAndWorkerStatusTogether verifies that
the consumed legacy preferences become empty. Consequently, the host observer
can time out despite a committed calendar effect and current status.

The new regression supplies current-schema synthetic settings, a matching calendar
effect and empty legacy status. Before repair, the observer timed out with
"Verified event/status did not appear within the observation window". After repair,
it reaches the deliberately failing native-verifier stub. This qualifies the host
observation path; the stub does not qualify Android recovery.

The repair reads files/datastore/calltrack_settings.pb as bytes through the
existing dedicated-emulator exec-out/run-as path. The bounded
status observer in scripts/lifecycle_status.py extracts only activation
generation/enabled state and execution generation/time/completion. It uses the
tracked proto3 contract and adds no dependency. Unknown fields are skipped,
repeated embedded messages merge, and the last selected scalar wins. Malformed,
overflowing, truncated, unsupported or oversized input cannot satisfy completion.

Completion requires the exact expected event count, enabled activation, a positive
matching generation, COMPLETE and publication at or after the fixture source time.
Duplicate events still fail. The unchanged native verifier subsequently checks
fixture generation 1, exact receipts, source identity and provider readback. This
observer does not validate every setting or replace DataStore.

No instrumentation or app launch is added to polling: reboot/Doze recovery must
be observed before verification can trigger app work. There is no stale-XML
fallback. Receipts contain selected numeric guards and fixed completion labels;
raw settings, namespaces, routes, tokens and read-error output are discarded.

Official references checked:

- [DataStore API and storage path](https://developer.android.com/reference/kotlin/androidx/datastore/package-summary).
  Application storage remains owned by DataStore; direct access here is restricted
  to passive observation of a disposable synthetic qualification fixture.
- [Protocol Buffers wire encoding and merge rules](https://protobuf.dev/programming-guides/encoding/).
- [Room migration testing](https://developer.android.com/training/data-storage/room/migrating-db-versions).
- [Process death and persistent state](https://developer.android.com/topic/libraries/architecture/saving-states).

## Host verification performed

Worktree-local CPython **3.15.2** matches .python-version; the runtime guard passed.
The relevant pre-change selection passed 25 tests. The added behavioral regression
then failed against the unchanged observer for the timeout above. After repair,
this focused selection passed **37 tests**, with no failures, errors or skips:

~~~sh
.venv/bin/python -m unittest -v \
  tests.test_lifecycle_status \
  tests.test_parity_lifecycle_safety \
  tests.test_kotlin_build_binding \
  tests.test_kotlin_update_safety \
  tests.test_slice_build_artifacts \
  tests.test_room3_production
~~~

The twelve added tests cover migrated status observation, passive ordering,
generation/time/paused-state rejection, repeated/unknown wire fields, signed values,
invalid payloads, receipt privacy on successful/failed reads, duplicate rejection,
and the observer's contract with the tracked production proto. Existing source/APK
binding, physical-target refusal, cleanup, environment restoration and preserving
Room contracts remain in the selection. Mocked failure receipts printed by tests
are intentional assertions, not native execution evidence.

The repository-required pre-push gates also passed: **287 host tests**, with no
failures/errors/skips, and Conductor integrity for 303 documents, 32 tracks and
25 synthetic scenarios. The first hook run found relative script links that were
unavailable in Conductor's copied-document fixture; those links were corrected
within this checkpoint. No verifier or gate was relaxed.

Independent source review found no blocking issue in the observer, its passive
ordering or privacy boundary. This is code review, not hosted PR approval.

## Existing evidence reused with its original binding

The [Android 17 hosted run 46408690079](https://github.com/edithatogo/CallTrack/actions/runs/46408690079)
ran at c1f0a155658b71d27fde7bc2223eca8ef4001392. Job 141813594784 logs confirm
a successful unchanged-input build and:

| Suite | Successful instrumentation invocations | Cleanup / package removal |
| --- | ---: | --- |
| Settings | 62 | Both verified |
| Imports | 15 | Both verified |
| Recovery | 10 | Both verified |
| Accessibility | 2 | Both verified |

All **313** paths selected by scripts/run_slice_build.inputs() are byte-identical
between that source and audited main. Inherited harness/workflow sources also
match. This change alters no app/build input. Preserve the original commit and
artifact identities; do not relabel that APK as a newly executed build.

The retrieved logs explicitly include:

- Room3MigrationTest#preservesLedgerSixAndImportTwoOnRoomUpgradeWithoutProviderEffects.
- ParityStoreTest preserving ledger versions 1–5 and
  kotlinMappingRecognisesPreservedJavaReceiptWithoutReinsert.
- HistoricalImportStoreTest#schemaOneMigrationPreservesAggregateProgressWithoutInventingOutcomes.
- SettingsMigrationTest#movesRoutesNamespaceAndWorkerStatusTogether.
- ImportUiTest#renderedDestinationAndFiltersSurviveProcessDeathWithoutPreview.
- RecoveryUiTest#renderedPendingRecoverySurvivesProcessDeathWithoutApproval.

Those UI cases use the process-recovery runner and are distinct from Activity
recreation. This run does **not** execute the full standalone lifecycle harness's
launcher, held calendar insertion, reboot, offline and Doze journey.

Artifact 15374364890, android17-hosted-acceptance-1, was unexpired at inspection.
Its archive digest is recorded in the JSON; artifact bytes were not downloaded
or independently hashed here. Scheduled expiry is 30 December 2026; retain the
artifact before expiry if needed for later acceptance.

The exact-main [host qualification run 46434869040](https://github.com/edithatogo/CallTrack/actions/runs/46434869040)
passed 275 host tests. That is prior evidence, not this patch's test count. Earlier
October API 36 and Room/Compose checkpoints retain their original dated scope.

## Remaining acceptance and integrator handoff

### Affected native lifecycle path

At the original host checkpoint, that host had no discovered Android SDK, ADB,
emulator or qualified JDK 25. The later hosted run above executed this path.
The available Java runtime was OpenJDK 21.0.13.1 without a discovered compiler.
That checkpoint attempted no Android build, new JVM test run or device command.

Use an owned, isolated, empty API 37 AVD named **calltrack-qualification-api37**,
which the existing lifecycle allowlist accepts. The local and Track 14 UI guests
remain UI-only; do not widen that allowlist or use an account-bearing guest.
Set CALLTRACK_K07_SERIAL to that guest's explicit serial. With the qualified SDK
at .local/android-sdk and matching successful source/APK receipts:

~~~sh
.venv/bin/python scripts/qualify_parity_lifecycle.py --serial "$CALLTRACK_K07_SERIAL"
~~~

If matching build evidence is absent, first create it using the qualified JDK and SDK:

~~~sh
.venv/bin/python scripts/run_slice_build.py --jdk "$JAVA_HOME" --sdk "$ANDROID_HOME"
~~~

Acceptance requires actual held-process termination, changed guest boot ID,
observed Doze deferral/recovery, exact events/receipts, environment restoration,
scoped cleanup and package removal. Do not substitute an unrelated full UI rerun
for this affected path.

### Supported update and release ownership

The signed draft in [release verification](../release_20261020/verification.md#current-signed-draft--2026-11-30)
binds a2c7a8a2650134c7bb45311efbdd477f22e69a8d. **54** current build-input paths
differ. Its signing/reproduction evidence cannot qualify later app changes.
Candidate-bound installation/update acceptance remains with Track 5. No release
artifact or key was accessed or modified; the development release-upgrade harness
uses signing fixtures and was not executed.

The historical scripts/qualify_kotlin_update.py helper is not a current supported
upgrade recipe. It needs the privately retained Java baseline
c7c3d919963d5225a09fa9c0ba81b2d3c1293f77, unavailable in this checkout.
Its current seed instrumentation references later DataStore/Room fixtures.
Baseline-compatible instrumentation and exact artifact binding need qualification
before reuse. Its host safety tests establish guard behavior only; the helper
tests same-version development replacement, not increasing-version deployment.

### Separate follow-ups

Initial SharedPreferences migration interrupted before/after serialization and
retried with a fresh DataStore owner is a useful remaining focused test; no
production defect was established there. The telephony harness also reads legacy
status XML and should be addressed by its route owner. Callback reminder crash
windows remain with Track 30.

The intentional production Java exception remains
app/src/main/java/com/markobl/calllogsync/slice/NullableCalendarLabel.java.
Physical/OEM, account-cloud, complete release accessibility, security, supported
upgrade and actual seven-day operational gates remain unchanged. K07 cannot close
from this host repair or the reused synthetic migration evidence.

### Receiving run: crash before fixture setup

[Run 46562241583](https://github.com/edithatogo/CallTrack/actions/runs/46562241583)
returned `Process crashed` before the first lifecycle instrumentation reported a
test result. It did not reach the held-process, reboot or Doze cases. No exit
record or stack established the cause; scoped cleanup, package removal and
environment restoration passed.

The receiving harness now reads recent runtime logs on this specific failure and
reuses the existing bounded runtime classifier. Only categories are retained;
raw log text is not added to the receipt. Focused host tests verify redaction,
diagnostic failure handling, rejection of a crash even with a success marker,
and cleanup without retrying the native action. Runtime categories may
refer to an unrelated entry; an empty classification does not rule out a crash.
Fresh native recovery qualification remains required, and the prior crash cause
remains unproven.

[Run 46564144018](https://github.com/edithatogo/CallTrack/actions/runs/46564144018)
verified held-process termination and a changed boot ID, then received a
provider-not-found response on its first post-boot calendar query. The receipt
does not establish that the provider subsequently became ready. The harness now
allows only that exact read-only response to wait within the existing 180-second
observation budget. It still requires the expected event count and completed
worker status, rejects duplicate effects and fails if recovery is not observed.
