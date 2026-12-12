# WorkManager reconciliation: isolated upstream regression candidate

Related [issue #206](https://github.com/edithatogo/CallTrack/issues/206)
and [PR #201](https://github.com/edithatogo/CallTrack/pull/201).
This is a test-only proposal; it changes no CallTrack production code,
private database, dependency or scheduler. The application-level
process-death test remains authoritative and failing.

## Exact upstream target

AndroidX commit `f40868662ced629bbdf35a988e5a9d3a9606b76f`, WorkManager 2.12.0 source comparison.
The existing [JobSchedulerNamespaceTest](https://github.com/androidx/androidx/blob/f40868662ced629bbdf35a988e5a9d3a9606b76f/work/work-runtime/src/androidTest/java/androidx/work/impl/background/systemjob/JobSchedulerNamespaceTest.kt)
blob is `94c9d9e154487550ca69826acbe8391492c5ffc0`.
The [test-only patch](workmanager-reconciliation-regression.patch) extends
the upstream test class and reuses its isolated TestEnv, namespace,
configuration, setup and teardown. It neither modifies the runtime
implementation nor submits an upstream issue/PR.

Two desired-behaviour cases distinguish the conditions:

- A retained completed WorkSpec/mapping has no backing platform job; a
  valid content-trigger job remains. Reconciliation must not reset the
  active request or lose completed history.
- A missing unfinished job coexists with a valid content-trigger job.
  Reconciliation must reset only the missing request and leave the valid
  job and its schedule timestamp unchanged.

The fixtures establish the pending-job inventory and non-sentinel schedule
timestamps before invoking the actual upstream reconciliation method.
Both assertions are predicted RED from the inspected algorithm; that is
a hypothesis, not an observed library test result. Apply only in an isolated
AndroidX checkout at the pinned revision:

```sh
git apply --check /absolute/path/to/workmanager-reconciliation-regression.patch
git apply /absolute/path/to/workmanager-reconciliation-regression.patch
```

Use the pinned AndroidX work-runtime instrumentation task and existing
JobSchedulerNamespaceTest on a dedicated API 34+ emulator. Verify both new
cases compile and fail on the desired-state assertions, not an invalid fixture.
Keep the original upstream tests passing. Before proposing a runtime correction,
add generation-aware, persistence-mismatch, missing-job-enumeration and
concurrent-state controls. Evaluate excluding terminal mappings from the
expected backing-job set and resetting only missing unfinished work.
Re-run the original full CallTrack process-death/CallLog authority probe
with the actual qualified library change, not a simulated replacement.

The patch was constructed against exact upstream source readback; actual
application, native compilation, execution, generation controls and a runtime
fix have not been performed. This environment has no qualified AndroidX
checkout or accessible dedicated device. Periodic recovery and the
production trigger-off policy are unchanged.

## Direct published-library diagnostic — 7 December 2026

A new test-only hosted workflow exercises WorkManager 2.12.0's actual
`SystemJobScheduler.reconcileJobs` with the released library on a fresh
API 37 emulator. This avoids needing a complete AndroidX source checkout
for the initial RED. It uses `WorkDatabase.create(..., true)` for an
isolated in-memory database and requires an empty WorkManager namespace,
explicit instrumentation opt-in, a job-owned emulator and no call/calendar
permissions. One synthetic job has a content trigger on an untouched
fixture URI; no notification is generated. Missing mappings and states
exist only in the in-memory database. Only its single synthetic job is
cancelled; package absence is checked before installation and verified
after cleanup. The driver retains raw instrumentation output, per-case
outcomes and source-bound build receipt.

Three cases run separately: intact active job control, retained terminal
mapping, and missing unfinished work. The original desired timestamp
and state assertions are not relaxed. A failed assertion or incomplete
instrumentation makes the diagnostic job fail, but all three cases are
attempted and evidence retained. The separate original protected app-level
process-death test stays unchanged. No production DB, scheduler, permissions,
library pin or release code is changed. The original upstream patch remains
available for upstream qualification; this is not an upstream submission.
Compilation and actual library RED/GREEN evidence are pending, not assumed.

Receive Kotlin 2.5 main while preserving the original app-level assertion
and upstream patch. The overlapping Kotlin track plan retains the accepted
compiler audit checkpoint rather than the superseded pre-merge hold.

### Released-library API correction

The [initial isolated hosted compile](https://github.com/edithatogo/CallTrack/actions/runs/47660114375/job/146115578988)
failed before any instrumentation. The released WorkManager 2.12.0 binary
exposes `reconcileJobs(Context, WorkDatabase)` and does not expose the
newer `setJobSchedulerPersistenceEnabled` builder method visible in the
earlier upstream source comparison. Treat that source revision as a
comparison, not the released ABI. The diagnostic now uses the observed
two-argument method and default Configuration. Its compile classpath
explicitly includes WorkManager's already verified legacy Room 2.7.0
runtime as an androidTest-only dependency; the production Room 3.0.3
selection and verification XML are byte-preserved. The [Detekt failure](https://github.com/edithatogo/CallTrack/actions/runs/47660114348/job/146115482186)
also identified a 102-line diagnostic method; split fixture preparation,
measurement and assertions into focused helpers without relaxing the
desired-state or cleanup checks.

These are corrections to real build failures, not a reported library RED
or production fix. The original upstream patch and original process-death
acceptance remain unchanged. Require a successful compile and observed
intact control, then report the actual terminal/missing-work results.
Receive #224's independent Rust-only changes from main without altering
the diagnostic's dependency trust policy.

### Diagnostic catalog and formatter correction

The [revised diagnostic build](https://github.com/edithatogo/CallTrack/actions/runs/47661868764/job/146120987297)
compiled the corrected released-library test, then failed Android lint
`UseTomlInstead` for the literal Room 2.7.0 androidTest dependency.
The exact existing version is now exposed via a distinct test-only catalog
alias; the production Room 3.0.3 alias and dependency verification XML
are unchanged. The static catalog contract reproduced the missing-alias
failure before correction and passed afterward; the persistent Python
regression and actual Android lint still need the hosted suite.

The [strict formatting gate](https://github.com/edithatogo/CallTrack/actions/runs/47661868770/job/146120987344)
also rejected the diagnostic Kotlin layout. Local DNS prevents obtaining
the approved formatter. A temporary read-only PR-201 job uses the exact
publisher ktfmt 0.65.1 JAR SHA-256 already in verification metadata,
formats a copy and retains source revision, original/formatted blob
identities and the formatted source. It does not mutate the checkout,
waive ktfmtCheck or alter the native diagnostic. Apply only the verified
formatting change after reviewing the original and formatted contents.
Remove the receipt-only helper once it has served this purpose. Do not
promote the draft or claim library regression results until the actual
native diagnostic executes with the intact control.


### Observed released-library RED — 7 December 2026

The [isolated hosted test](https://github.com/edithatogo/CallTrack/actions/runs/47663191201/job/146125171695)
compiled and executed against the published WorkManager 2.12.0 library.
The run's PR head was `799c096bf3b21dfb1822f0e20ef42c2d0447236f`. The
[retained evidence archive 15993229852](https://github.com/edithatogo/CallTrack/actions/runs/47663191201/artifacts/15993229852)
was downloaded and its SHA-256 independently verified:
`7abcd1ee4c5ea2a015b0d2b23c575c39775f788f3b3b5cd46943bd69a2b201f5`.
Raw instrumentation logs and the build receipt remain in that archive.

| Synthetic case | Reconciled | Valid job timestamp after | Missing mapping timestamp after | Result |
|---|---|---:|---:|---|
| Intact job control | false | 2000 | not applicable | PASS |
| Missing terminal (SUCCEEDED) mapping | true | -1 | -1 | FAIL |
| Missing unfinished (ENQUEUED) work | true | -1 | -1 | FAIL |

Both failures occurred at the desired-state assertion: valid content
work must retain timestamp 2000, but the actual value was -1
(`SCHEDULE_NOT_REQUESTED_YET`). The original valid platform job 90731
remained registered at measurement; the desired-state tests fail before
any subsequent scheduling or delivery is asserted. Package cleanup was
verified. This demonstrates overbroad reset behaviour in the released
reconciliation method, not that every possible process-death case has
the same cause. The [matched native control](https://github.com/edithatogo/CallTrack/actions/runs/47599378877)
passed while the WorkManager arm failed. The [original protected app
test](https://github.com/edithatogo/CallTrack/actions/runs/47663191207/job/146125171969)
also still failed with a process-death timeout and verified cleanup.

The formatter-only [receipt 15994245432](https://github.com/edithatogo/CallTrack/actions/runs/47663191201/artifacts/15994245432)
was separately downloaded and SHA-256 verified
(`20ae66182adf54bb8cf1c986130ac5a3c1f996a19b5c1a171e4119a9c3c13d9b`).
The pinned ktfmt 0.65.1 job checked the original Kotlin blob
`665c18b1137af0f5e794b104b0f184ae5c3162bc` and produced
`3aeff516966aae8ed9dc5d71bc1c4002ff18ad69`. Receive exactly that
formatted blob and retire the temporary formatter job, leaving the
ordinary ktfmt gate and isolated regression job intact.

Next qualify the upstream source patch and the generation, persistence,
enumeration and concurrency controls described above. Do not change
production work databases, clear unrelated work, replace WorkManager,
or infer a fixed delivery path from these diagnostic REDs. A supported
library correction and original protected full native acceptance remain
required. Periodic recovery stays authoritative.

### Additional upstream controls and receiving checkpoint

The [latest protected native run](https://github.com/edithatogo/CallTrack/actions/runs/47704986430/job/146257466967) again failed on the original process-death timeout with verified fixture cleanup and package removal. The [isolated published-library run](https://github.com/edithatogo/CallTrack/actions/runs/47704986502/job/146257462425) again reports the valid job timestamp changing from 2000 to -1 in both affected cases. A separate workflow-lint run failed fetching actionlint with HTTP 403, not a demonstrated lint defect.

Extend the test-only upstream patch at the same pinned AndroidX revision with two explicit controls: (1) an old-generation registered job must not satisfy an absent current-generation mapping; (2) changing persistence policy cancels/reset only the incompatible regular job, not a valid non-persisted content trigger. Also assert that completed work retains its original timestamp. The upstream class, imports, configuration API, DAO signatures and all hunk contexts were checked against the exact source blob `94c9d9e154487550ca69826acbe8391492c5ffc0`. The published-library instrumentation and its three cases are unchanged; persistence controls use the upstream ABI, not the older released binary. These are **proposed additional regression controls**, not observed native RED/GREEN outcomes. Native compilation, missing-enumeration and concurrent-state controls remain required before proposing a supported runtime patch. No changes to WorkManager runtime code or production delivery authority.

Receive main `210e324121ad23006785dc1627c6264ca2e68ba9`, including #226 action pins and #230 release-age guard; align the diagnostic-only workflow with the already received Harden-Runner pin. Retain all previously qualified evidence and fail-closed native assertions. Do not merge this draft or relax the expiry or security holds.

### Receiving-head failure evidence — 8 December 2026

Independently downloaded and verified [lifecycle archive 16070020808](https://github.com/edithatogo/CallTrack/actions/runs/47838911202/artifacts/16070020808), SHA-256 `054cb06c8a9166a1901036af2f01c29c121960f1c68b9bd35c38e177028f4d2a`, and [published-library archive 16070265264](https://github.com/edithatogo/CallTrack/actions/runs/47838911279/artifacts/16070265264), SHA-256 `f8f2d9c8b3e8fe147c52deb92bc59b462b874b6dfe39dbdde263d20d94dbadca`. The latter again passed intact control, failed both missing-mapping cases and verified package cleanup. The separate lifecycle receipt failed before the planned held-insertion termination; Android's most recent exit-info records LOW_MEMORY, importance 400, and no process remained. Fixture cleanup and package removal passed, but no held instrumentation output was retained. This is distinct from the original WorkManager trigger failure and does not qualify recovery.

Correct the existing harness on the blocked #201 branch: recheck the held ADB process immediately before planned force-stop; always retain its completed output on the failed path, marking cleanup-only termination as not expected, and preserve the original failure if cleanup or output capture fails. Bounded capture fallback stops only the owned local ADB subprocess. Local isolated tests of the exact function produced four RED and one control PASS before the fix and five GREEN afterward (Python 3.13.5; function blob hashes `3d11763037b16cde3a814b04b77abd920fc46966` and `688bad2aebcad23c72f582effd54283523308063`). Add integrated fake-ADB early/pre-stop exit regression cases to the existing suite. Native acceptance and selected Python 3.15.2 suite remain unqualified; no change to app, WorkManager, recovery timing, fixture permission or acceptance policy. No repeat of the same failed lifecycle job merely to obtain green.

### Receiving checkpoint — 9 December 2026

The prior held-insertion evidence fix is present at `d997c80105198b19e3d12b61ae3216ebf8b0514f`; its [hosted lifecycle run](https://github.com/edithatogo/CallTrack/actions/runs/47990872396/job/147222540758) passed with verified fixture cleanup and package removal. This does not qualify the WorkManager content-trigger path. The [published-library diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/47990872479/job/147222540662) again failed the valid-job timestamp assertion (2000 to -1); the [full hosted gate](https://github.com/edithatogo/CallTrack/actions/runs/47990872348/job/147222539988) again reported the process-death timeout with verified cleanup. The separate Jazzer and callback jobs failed before compilation on HTTP 429, not an observed fuzz or callback regression. Both offline jobs were cancelled, not passed.

Receive main `b4e28164c965a412a2cfd6b5152a7c9c6ae3a224`, including merged #220/#223, #227/#222, #232–#236 and #219. The two overlapping host UI files preserve both the new adaptive/Handoff selectors and the original failing process-recovery probe; incoming and existing exact-context patches commute byte-for-byte. The other diagnostic/test source blobs are preserved. The newer main's callback fixture correction and release checkpoints are retained. No production trigger change, test waiver or modified dependency pin is introduced. A fresh receiving-head qualification is required. Official WorkManager release notes still identify 2.12.0 (23 September 2026); the previously recorded modified-library local diagnostic is not a publisher-qualified dependency. Do not promote a patched binary or change its verification metadata without independent source, build, trust and native qualification. Missing-enumeration and concurrency controls remain open.

### Enumeration and state-transition controls — 9 December 2026

The latest receiving-head [released-library test](https://github.com/edithatogo/CallTrack/actions/runs/48234638675/job/148066576725) and [original full hosted gate](https://github.com/edithatogo/CallTrack/actions/runs/48234638619/job/148066577024) still fail the known timestamp and process-death assertions. Lifecycle, callback and the aggregate slice passed. No unchanged functional rerun requested.

Extend the existing upstream test-only patch with two controls, using the upstream module's existing Mockito instrumentation dependency and actual isolated TestEnv database. A failed pending-job enumeration must not be confused with an empty inventory or reset valid and missing timestamps; an explicitly invoked second reliable read must reset only the genuinely missing unfinished work. A deterministic completion at the inventory boundary must retain completed history and the valid content trigger. The second case is an injected interleaving, not a real concurrent-thread qualification. The first explicitly exercises a second invocation, not actual automatic startup retry; ForceStopRunnable.cleanUp's caller contract still requires an independently tested bounded retry design. The patch's six regression selectors and all source hunk counts/contexts were checked by applying it to the pinned upstream blob `94c9d9e154487550ca69826acbe8391492c5ffc0`; all earlier proposed assertions are retained. Neither of the two additional tests has been compiled or run natively here.

Important compatibility finding: the existing upstream [SystemJobSchedulerTest.java](https://github.com/androidx/androidx/blob/f40868662ced629bbdf35a988e5a9d3a9606b76f/work/work-runtime/src/androidTest/java/androidx/work/impl/background/systemjob/SystemJobSchedulerTest.java) explicitly expects the broad reset of all mapped work in its persistence-enabled/disabled tests (blob `0e2a5c680450e403bc86f0e67aabd9961cbca019`). Those are legacy behavioral assertions, not independent acceptance of selective reconciliation. A supported correction must review and deliberately reconcile those assertions, with the full upstream suite and original CallTrack recovery gate. The [ForceStopRunnable](https://github.com/androidx/androidx/blob/f40868662ced629bbdf35a988e5a9d3a9606b76f/work/work-runtime/src/main/java/androidx/work/impl/utils/ForceStopRunnable.java) catches SQLite failures for its startup retry; do not assume it retries scheduler-enumeration failures. Do not simply return a successful empty inventory, remove history, suppress the existing tests, or adopt a local modified AAR. The previously documented local patched-library source/receipt could not be recovered in this environment; obtain it before proposing a duplicate runtime correction. Production WorkManager, verified dependencies and trigger-off policy remain unchanged.

### Retry and released-ABI diagnostic — 9 December 2026

The latest [hosted published-library diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/48238980606/job/148081211592) again failed the retained-terminal and missing-work assertions. The [original hosted Android 17 process-death check](https://github.com/edithatogo/CallTrack/actions/runs/48238980439/job/148081196671) also failed, with fixture cleanup and package removal verified. The separate [lifecycle recovery check](https://github.com/edithatogo/CallTrack/actions/runs/48238980277/job/148086122078) passed. These hosted results are for PR head `b52dbe059912cd97347e6fa4cbf6c8403257bba8` and do not qualify content-trigger recovery.

On an isolated AndroidX checkout at `f40868662ced629bbdf35a988e5a9d3a9606b76f`, the [retry candidate](workmanager-reconciliation-retry-candidate.patch) preserves existing jobs when enumeration fails, retries a transient failure at most three times, and compares missing unfinished generations while holding the scheduling database transaction. Before the retry change, the new transient-failure test failed on its desired-state assertion. After the change, 23 selected AndroidX scheduler tests passed on the dedicated Android 17 emulator, including terminal, missing, persistence, generation, concurrent scheduling, transient and repeated enumeration failures, interruption, and the newer PR's deterministic completion-at-snapshot scenario. Existing mocked transaction controls remain active. The AndroidX build emitted Kotlin-version and upstream build-tooling deprecation warnings; this is not a warning-free AndroidX build claim.

This retry is bounded, not durable: if all attempts fail, a later successful reconciliation is still required. The candidate has not established that such a retry will occur. The generation behaviour and the use of the database transaction also need upstream review against all WorkManager lifecycle and scheduling contracts. The patch is an experimental modification of Apache-2.0 AndroidX source, not an upstream submission or production dependency.

For the older released two-argument ABI, a separate [diagnostic port](workmanager-2.12-reconciliation-diagnostic.patch) was applied to the source in the verified 2.12.0 sources archive. It uses the supported Room callable transaction method and compiles with `javac --release 11 -Xlint:deprecation -Werror`; its public ABI matches the released class. Two builds on the same host produced identical class bytes. A local-only AAR replaced that one class in the verified publisher archive and retained all other archive entries. This is not a reproducible official source build, a publisher release, or an independently trusted artifact.

With that exact local-only artifact resolved in an isolated CallTrack checkout, the three existing direct reconciliation cases passed. The unchanged original app process-death scenario also passed after the two prior synthetic trigger requests, with CallLog authority verification, fixture cleanup and package removal. The app and instrumentation APKs were bound to their source-input receipt. This establishes a useful local diagnostic, not protected hosted acceptance or permission to enable production triggers.

Separately, the unchanged Android 17 accessibility and recovery UI suites passed against the published dependency, with their fixture and package cleanup verified. Their private receipt SHA-256 values are `457b69dac10ec37c79168da1b4fd68ddd7cc30300722ef2ff3e2587957775085` and `a6fc604f98d24ae0e206d38598ab4736beb874d4d351075b221acd3305f14838`, respectively. All 54 referenced synthetic UI evidence files were copied and hash-verified under the private `ui-evidence` directory. The Gradle style, lint, unit and debug APK build gates and 103 focused host safety tests also passed for the same application inputs. The published and diagnostic source-bound build receipts have SHA-256 values `bc91787308d51b56ed773ce3ab62c11b0e5808d842de3aecc9fa684a5327b026` and `0f2d8da3c94289a86055246cfe0c71daef4f397d4f3ddf6a6f505c071a24323a`.

The private evidence is retained under `/Volumes/PortableSSD/calltrack-workmanager-retry-evidence-20261209/`. The 23-test AndroidX control XML SHA-256 is `3160fcb40cd9ab0ecad0745e34c2786f692dd5d8ad2da21c562002ffdee84119`; the app diagnostic receipt SHA-256 is `2ca5815bca621291c27bf836ff80cb33df63a03156f5cfbe0234f0aca105cd4f`. The repository patch files normalize otherwise whitespace-only unified-diff context lines for the existing hook. Their SHA-256 values are `2423d8c302a4a029afbf38caacd2bd4a0a657c58586bb499ffb35beb3a10858b` for the AndroidX candidate and `cd4ab3565fd1309e5abe46b887591648f73b2804f3b309f0640e50b520684b05` for the released-ABI diagnostic. Each normalized patch was applied to its verified original sources and reproduced the exact tested source files.

While the local checks ran, PR #201 advanced to `b52dbe059912cd97347e6fa4cbf6c8403257bba8`, adding separate test-only enumeration and completion-interleaving proposals and their documentation. Its changes do not alter the application inputs used in these receipts. This local branch retains both the newer PR work and this diagnostic without overwriting that head.

Keep production content triggers disabled and periodic recovery authoritative. A supported, source- and dependency-qualified correction, a durable enumeration-failure disposition, and the unchanged native and protected hosted gates remain necessary. The physical call retest remains deferred.

### Source-fork qualification in progress — 11 December 2026

The isolated integration now builds its experimental correction from the exact
released AndroidX source revision `cbf5ea2a1e5a7e5999144c2cb7f170802046e1c9`.
It verifies the publisher AAR and metadata, compiles the two modified classes
with JDK 25, and checks that every other publisher AAR and class entry is
unchanged. The generated AAR is an experimental local modification, not an
adopted production dependency. Independent reproduction, the full applicable
upstream suite and unchanged hosted gates are still required.

The first integration packaged the manifest without the WorkManager classes.
The corrected debug APK explicitly defines `WorkManagerInitializer`, the
scheduler and service, and contains the retry methods. A packaging regression
checks actual DEX class definitions. The source-bound app and instrumentation
APK SHA-256 values are `7f8a3709ff665cc0fe12c389b559bb4d9d590c034657c210f4b11d51e7ac9be3`
and `b01af826893904a04a78bc11b70a0e74b50eda236da47d6c2cd36359f3bdd5a5`.

Against those exact APKs, the existing Android 17 accessibility and preserving
recovery suites passed, as did the original call-history process-death probe
and three released-ABI reconciliation controls. All fixtures and packages were
removed. Twenty-five AndroidX scheduler and service controls passed on the
dedicated emulator. The retry survived an emulator reboot and recovered the
synthetic work after a **forced** scheduler run; this is not evidence of
automatic delivery after reboot.

An automatic retry survived abrupt process death but was not dispatched within
the first two-minute diagnostic window, even with a scheduling deadline. That
failure remains retained. Android can defer ready background work; a longer
observation requiring actual unforced delivery is in progress. No delivery-time
guarantee is inferred. Production content triggers remain disabled, the
physical call retest is deferred, and Android 18-only work remains on hold.
Private synthetic receipts are retained under
`/Volumes/PortableSSD/calltrack-workmanager-release-evidence-20261209/`.

During the longer observation, the instrumentation-only fresh installation
entered Android's `NEVER` standby bucket with no background quota. That run was
stopped and its synthetic packages removed; its scheduler evidence is retained.
The fixture now opens the app once before preparation and verifies the active
standby bucket, reflecting the user action needed to enable the feature. It
received the retry without a forced run 258.1 seconds after abrupt process
death and verified both the preserved existing job and the rescheduled missing
job. Its reboot scenario was interrupted when PortableSSD disconnected, leaving
that scenario and its cleanup unverified. A fresh dedicated Android 17 emulator
was used for a separate reboot check. The interrupted run did not produce a
passing overall receipt.

Two first attempts on the fresh emulator timed out before the instrumentation
fixture was ready; both verified package cleanup. The driver now precompiles
only its two freshly installed packages, as the existing UI acceptance driver
does, while retaining the same readiness and recovery assertions. The failed
receipts are preserved. The subsequent separate reboot check passed: the retry
was present after reboot, the test explicitly forced its execution, the two
synthetic work records were recovered, and fixture/package cleanup passed. The
old disconnected emulator remains unresponsive, so cleanup of its interrupted
reboot fixture is not verified.

The released-source JVM suite passed 295 tests with no failures or skips. The
full Android 17 upstream instrumentation run reported 510 tests: 508 passed
and two Wi-Fi constraint tests were skipped by upstream assumptions after a
Wi-Fi toggle timeout. Its package was removed; Wi-Fi returned to its initial
state after Android completed the asynchronous toggle. Those two cases remain
an explicit upstream qualification gap, not passing tests.

The first hosted run rejected the fork's AAR fingerprint across Mac and Linux.
The exact ZIP epoch was treated as a JDK sentinel and introduced a
timezone-dependent extra field. A non-sentinel fixed timestamp produced the
same SHA-256 under UTC, Pacific/Kiritimati and America/Los_Angeles in an
independent repack, and the source qualification workflow now compares clean
Gradle builds in two timezones. Hosted qualification must still pass; the
failed hosted run remains part of the record.

The subsequent [hosted source qualification](https://github.com/edithatogo/CallTrack/actions/runs/48722442384)
passed, including its two-timezone comparison. The separate hosted CodeQL gate
found five command-line injection findings in the emulator driver, and its
Java analysis built the fork with JDK 21 instead of the qualified JDK 25. The
driver now resolves the SDK executable from the established local SDK path and
validates and reconstructs emulator serials; the source module selects a JDK 25
compiler even when analysis runs Gradle on JDK 21. The latter configuration
reproduced the expected AAR fingerprint locally. Hosted CodeQL must still
qualify these changes; no security finding or gate is suppressed. A local
CodeQL 2.27.6 run with the hosted local threat model and the same command-line
injection query reproduced all five findings before the driver change and
reported none after it. The paired SARIF files remain in the private evidence
directory.

The complete synthetic retry driver then passed on the fresh API 37 emulator
with the same source-bound app and test APK hashes above. After abrupt process
death, the retry ran without forcing after 53.7 seconds, preserved the existing
job and rescheduled missing work. After reboot, the persisted retry was
observed and explicitly forced; both work records and cleanup were verified.
The private overall receipt SHA-256 is
`199afdafc08f8972f879e7974867c7d40960cf915358cd66920071253f823fe6`.
The earlier interrupted emulator's cleanup and the two upstream Wi-Fi
assumption-skipped cases remain open. This result does not establish an
automatic delivery time after reboot or authorize production trigger enablement.

On receiving candidate `4e2dfe5b`, the [hosted WorkManager job](https://github.com/edithatogo/CallTrack/actions/runs/48728004979)
passed its direct reconciliation controls and complete durable-retry driver.
Its process-death retry ran automatically after 45.3 seconds; the reboot
scenario verified persistence and explicitly forced the retry. Both scenarios
verified fixture and package cleanup. The [hosted UI job](https://github.com/edithatogo/CallTrack/actions/runs/48728005055)
retained passing settings, imports, recovery and accessibility receipts, but
the overall required job was cancelled at its 40-minute limit during the
benchmark. It is not a passing required check. Allow 60 minutes for the same
job and bound the unchanged benchmark step to 20 minutes; retain its reports
on failure or cancellation. All four benchmark cases and UI assertions remain
required on a fresh hosted run.

A subsequent local rebuild passed its unit, lint and APK packaging checks;
the preserving-recovery suite passed against its exact APKs. On the same fresh
local emulator, the accessibility runner reported one test finished with zero
failures and retained captures for all four screens, but its command did not return
before the 300-second limit. The local receipt remains failed despite verified
fixture cleanup, package removal and emulator restoration. The earlier local
accessibility pass and the hosted passing accessibility receipt remain separate
evidence for their respective APKs.

The next [hosted diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/48734057148)
failed because its first instrumentation process crashed before reporting a
test start. The other two reconciliation controls passed and package cleanup
was verified. No crash buffer was retained, so the cause is not established.
The direct-control setup now precompiles only the two fresh fixture packages,
matching the existing UI and durable-retry drivers, and captures the emulator's
crash buffer if an instrumentation control fails. It does not retry or accept a
failed control. Require a fresh hosted run and preserve this failure.

On receiving candidate `26c39964`, the [hosted WorkManager diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/48736570693)
passed all three reconciliation controls and the durable-retry driver. The
process-death retry ran automatically after 35.3 seconds; after reboot, the
persisted retry was explicitly forced. Both scenarios verified cleanup. The
[hosted UI run](https://github.com/edithatogo/CallTrack/actions/runs/48736570468)
passed its settings, imports, recovery and accessibility receipts, including
fixture cleanup, but the required job failed when the benchmark step timed out.
No benchmark results were produced, and the cause is not established. The
benchmark app built and launched on a separate local API 37 emulator, with the
initializer present in its merged manifest; that startup check does not qualify
the four benchmark cases or explain the hosted timeout. Its synthetic app was
removed after the check. The workflow now builds the same benchmark APKs before
booting the hosted emulator and retains bounded device diagnostics if the
unchanged four-case benchmark fails. A fresh hosted pass is still required.

On candidate `cd8e28f8`, the [hosted retry diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/48768281418)
and strict Compose lifecycle recovery passed. Its [hosted UI run](https://github.com/edithatogo/CallTrack/actions/runs/48768281492)
again passed the four journey receipts, but its benchmark still timed out after
the APKs were built before emulator startup. ADB continued to report a device,
while the retained filtered test log showed no benchmark test starting; that
host-side state alone does not establish that all device services responded.
The job-owned emulator accepted its normal shutdown command. Capture bounded
Java thread dumps during a future long benchmark to identify the wait before
changing the benchmark or its four-case verification. This is not a passing
hosted UI gate.

The next [hosted run](https://github.com/edithatogo/CallTrack/actions/runs/48777158650)
again passed the journey suite, but the benchmark failed before starting tests
with a Gradle project-state error while evaluating `testData.testedApplicationId`.
It is not yet established whether that error also caused the earlier timeouts.
The benchmark invocation now limits Gradle to one worker as a focused mitigation;
the test cases, their verification and the timeout are unchanged. A passing
hosted run is required before accepting the mitigation.

A build-only local probe reproduced the same state error with one worker. Its
stack trace led to the string task path used to build the patched AAR; replacing
it with the actual task provider moved the probe past that error. The benchmark
APK lookup then tried to resolve unrelated desktop variants of the app's runtime
dependencies. Selecting only the already-packaged tested APK allowed the same
probe to resolve `org.calltrack.community.dev.benchmark` offline. The application
still resolves and packages its full runtime graph. The single-worker mitigation
has been removed; a fresh hosted benchmark and all existing checks remain
required before promoting this fix.

With those repository changes, the focused app-ID probe passed offline using
normal Gradle worker settings. The local Android 17 benchmark then ran all four
cases with zero failures or skips, and the existing verification task accepted
the result. Its JUnit XML SHA-256 is
`c62b4ae0ce102b35d89bda3c17eb1c686e95fa545595ca8e6e53d8dd13cd2470`;
the synthetic benchmark packages were absent after the run and the dedicated
emulator was stopped. Local `ktlintCheck`, `detekt`, debug lint, unit tests and
APK builds also passed. The debug APK matched the earlier local recovery-tested
APK byte for byte. The hosted accessibility and benchmark gate is still required.

### Hosted qualification and network fixture — 11 December 2026

On candidate `ff165ba2`, the [hosted WorkManager recovery job](https://github.com/edithatogo/CallTrack/actions/runs/48789029480)
passed the three reconciliation controls and durable-retry scenarios. After
abrupt process death, the retry ran automatically after 30.3 seconds. After
reboot, the persisted retry was observed and explicitly forced; automatic
delivery after reboot was not established. Both scenarios verified fixture and
package cleanup. The separate [lifecycle recovery job](https://github.com/edithatogo/CallTrack/actions/runs/48789029390)
also passed with cleanup verified.

The [hosted Android 17 UI job](https://github.com/edithatogo/CallTrack/actions/runs/48789029360)
passed the settings, imports, preserving recovery and accessibility journeys,
including their cleanup receipts, then verified all four existing benchmark
cases. Its source-bound evidence is retained in the workflow artifact. The
physical retest remains deferred.

The original full AndroidX instrumentation run remains recorded as 508 passes
and two assumption skips. For a separate focused qualification, the
[test-only Wi-Fi fixture patch](android17-network-test-fixture.patch)
waited for the actual radio and validated network state, preserved the four
original network-constraint assertions, and treated setup timeout as failure.
All four cases passed without skips on the synthetic Android 17 emulator,
including the two previously skipped cases. The private receipt SHA-256 is
`7c4c36a65934db9c508cba681ebac6d1d7cef99b0ef80531c603f5c7345d188c`.
The test package was removed and the emulator stopped; its synthetic AndroidWifi
connection was enabled for the test. This is split evidence, not a claim that
the original full suite completed without skips. The earlier interrupted
emulator's cleanup remains unverified, and production call-history triggers
remain disabled pending full qualification.

The corrected test fixture was then used for a complete Android 17 AndroidX
instrumentation run: all 510 cases passed, with no failures or skips. Its
private receipt SHA-256 is
`40fb71fe2569a926b4d7a83ef0cddf5c8ef2cac2ad2ebb8d30c186c30f943bd8`.
This later result does not alter the original run's two recorded skips.

A separate comparison on commit `824b3072` resolved the published WorkManager
dependency and the fork across debug compile, debug runtime, debug test runtime,
release runtime and benchmark runtime. After accounting for the intended
WorkManager substitution, all resolved component and dependency-edge
multisets and every other artifact's filename and SHA-256 matched. Both builds
used strict dependency verification. The private comparison receipt SHA-256 is
`7f296f30aafe039dd8a21a27f3869d00940461b5061a4504bd63072c9b59812b`.

The next [hosted UI run](https://github.com/edithatogo/CallTrack/actions/runs/48795450670)
failed its first large-text RTL manual-action test: the target was reported
visible, enabled and focused, but one injected touch produced no observed action.
The failure and its receipt are retained. The test had not captured a screenshot,
so its synthetic packages were retained and their removal was not verified
before the job-owned emulator stopped. The test now waits a bounded time for
the result of that single touch, records whether down and up reached the
viewport, and captures the failure when possible. It still requires exactly one
action and retains its accessibility and visibility assertions. A fresh hosted
pass is required; the failure's underlying cause has not been established.
The revised single-touch case passed on the isolated Android 17 emulator; its
private instrumentation log SHA-256 is
`b1f5db83d2e40080fa3ab19904b3ed1cd673a71445168cc2cc54baeb0dcfe968`.
Its synthetic packages were removed. This local pass does not replace the
required hosted UI gate.

## Merged receiving-head qualification — 12 December 2026

[PR #201](https://github.com/edithatogo/CallTrack/pull/201) merged at
`43b4774a33ae10e12cbe75634db5603f6d38b091` after its exact head passed the
[hosted Android 17 UI, accessibility and recovery gate](https://github.com/edithatogo/CallTrack/actions/runs/48800341801)
and the [isolated WorkManager reconciliation diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/48800341821)
on attempt 2. The earlier UI failure and the diagnostic's first attempt, which
encountered an HTTP 429 before native testing, remain part of the record.
Production content triggers remain disabled; the physical retest is deferred.
