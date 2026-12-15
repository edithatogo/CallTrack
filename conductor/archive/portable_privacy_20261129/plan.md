# Plan: Portability, restore and privacy controls

The bounded authored-annotation JSON increment is accepted at source
`4d52e542c51e2013f965b03d9777610c1238de12` and merged through
[PR 159](https://github.com/edithatogo/CallTrack/pull/159). Encrypted annotation
recovery and All sources saved-filter transfer have their own qualification
below. The final [development increment](#source-mapping-callback-transfer-and-erasure)
covers source mapping, callback transfer, retention and bulk erasure.
Production adoption remains false.

- [x] Define versioned portability fields and privacy controls independently of delivery receipts; see [format and ownership](formats.md).
- [x] Reuse the existing document/Room boundaries. Platform JSON, strict JsonReader, SAF, Compose, Hilt and the annotation repository suffice; no encryption dependency is added.
- [x] Implement bounded validation and read-only preview with duplicate, identity, version and conflict handling.
- [x] Implement explicit selected restoration through the real atomic keep-existing repository. No automatic calendar write or reminder activation is possible.
- [x] Qualify round trips, malformed/oversized inputs, partial failures, privacy defaults, cancellation and recovery for this bounded increment. The accepted source passed fresh JVM/native checks, including the corrected notes editor recreation and Cancel sequence.

## Accepted bounded scope

The reachable workflow reviews frozen saved annotations, selects authored content,
opens a system document destination, or reads a chosen file into a full-content
preview. New, identical and conflicting records are distinguished. No record is
selected automatically; only selected new records are restored. Existing content
is retained after both preview-time and transaction-time conflicts. The distinct
versioned format accepts at most 1,000 annotations and 5 MiB of UTF-8 JSON.

The UI discloses readable sensitive content, provider/cloud copies, partial
external writes, independent annotation deletion and the limits of clearing
temporary data. Call-log and calendar permissions are not required. Files exclude
call history, source links, settings, callbacks, reminders, delivery receipts,
calendar events and activation authority. Restored records start unlinked.

## Accepted evidence

The [native checkpoint](native-checkpoint.json) binds accepted source `4d52e542`
to [hosted run 46288772320](https://github.com/edithatogo/CallTrack/actions/runs/46288772320)
and [artifact 15321029584](https://github.com/edithatogo/CallTrack/actions/runs/46288772320/artifacts/15321029584).
Independent verification matched the archive digest, all 246 expected input keys
and hashes, native APK receipt bindings, generated schema hashes and every
retained UI file. The build inputs remained unchanged. The archive contains APK
receipts rather than APK binaries; the receipt bindings were checked across all
four native suites.

Both debug APKs assembled. All 202 JVM tests passed with no failures, errors or
skips, including eight codec tests, nine portability state tests and all ten notes
ViewModel tests. Android lint found no issues. All 71 native instrumentation
executions passed across settings, imports, recovery and accessibility, including
both portability methods and all nine notes methods. The invocation count includes
fixture operations; it is not a count of distinct product journeys. All 191 UI
files, including 95 PNGs, passed hash and length verification. Every suite verified
fixture cleanup, package removal and emulator-state restoration.

The native document fixture exercises the actual content resolver and Room store:
byte readback, preview cancellation, selected restore, keep-existing conflicts,
idempotence and transaction rollback without provider permissions. The separate
system-picker journey exercises real import and export cancellation. This evidence
does not claim completed saves through every document provider or cloud service.

The notes journey recreates the editor with an explicitly checked draft, checks
that draft again after recreation, and requires the original saved row directly
after Cancel without a search masking a missing reload. Inspected before/after
PNGs and refreshed text trees show the draft, then the saved row, cancellation
status and empty search. Subsequent Save records revision 0 to 1 with the expected
note, tags and outcome. Screenshots and accessibility trees are sequential captures,
not one atomic frame. The separate notes
[checkpoint](../call_annotations_20261129/native-checkpoint.json) records its
focused red/green proof and accepted dependency.

Annotation schema 1, import schema 3 and ledger schema 7 remain byte-identical to
the tracked baselines and are bound to this build receipt. Strict CI and all five
CodeQL language analyses passed. The hosted benchmark stage passed in dry-run
mode, without a numerical performance claim. All 13 required context/app pairs
passed before the protected merge.

## Merge and ancestry

[Normal merge `3a4657a768fbde385dd029b1e108b221a6d8b749`](https://github.com/edithatogo/CallTrack/commit/3a4657a768fbde385dd029b1e108b221a6d8b749)
completed at 2026-11-29 17:40:43 UTC. Its parents are accepted notes main
`4be911ab002d79ab95ddccde2c3d810b5b2c859c` and qualified portability
`4d52e542c51e2013f965b03d9777610c1238de12`. Its entire tree is
`bc720706a8c0dc9dcbba24cbf64ce3228c968690`, identical to the qualified source.

Preceding source `6e6083254e92db51638a90edffa0a1dafd47808c` had already passed
202 JVM tests and all 71 native invocations on that same tree. The notes squash
merge then introduced ancestry conflicts although its complete tree matched the
notes source already included in portability. Reconciling main into portability
changed no files. Fresh required checks and a newly retained artifact nevertheless
qualified `4d52e542` before the normal merge; the earlier artifact was not relabelled.

## Historical evidence and remaining scope

The checkpoint retains the earlier passing `fa7f0cf0` artifact separately:
201 JVM tests, 71 native invocations and 191 UI files. It covered the earlier
native Save/Cancel interaction correction but did not cover the later missing
saved-list reload after pause or recreation. Corrected notes `bc227efa` supplied
the focused regression and native lifecycle sequence qualified by both `6e608325`
and the accepted source above. Production portability code was unchanged by those
notes corrections and the final ancestry reconciliation.

The original bounded Kotlin 2.4.21/JVM 11 API probe used available OpenJDK 21
against the pinned Android 37.1 API jar. That compile remains distinct from the
fresh hosted Android qualification; it did not establish Room generation, Hilt,
Compose, document-provider or release behavior.

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
for combined successor and release gates. This accepted development increment does
not implement encryption, supported settings or callback transfer, age-based
retention or bulk erasure. Physical/OEM/cloud acceptance, signing and controlled
production observation remain separate release gates.

## Encrypted recovery

- [x] Select compact JWE and qualify the exact Nimbus 10.11 dependency on Android 17.2 with independent Unicode and maximum-size tests. [Decision and evidence](encrypted-recovery-proposal.md#android-runtime-decision--30-november-2026)
- [x] Implement bounded authenticated transport of the existing authored bundle and reuse the explicit selection, conflict review and atomic restore. [Format](formats.md#encrypted-annotation-backup)
- [x] Qualify the app on the Android 17.2 emulator. The resolver test saved an encrypted file and restored into a separately created, empty Room store. The picker and passphrase journey passed with accessibility checks in the phone layout and a 1,067 dp layout at 1.6× text. All 270 debug and 264 release JVM tests, the six screenshot baselines and strict lint passed.

#### Saved journal-filter transfer

- [x] Qualify the separate JSON transfer for All sources filters on Android 17.
  The phone and tablet checks covered explicit selection, conflict preservation,
  picker cancellation, activity recreation and accessible review. [Results and PR checks](supported-settings-increment.md#android-17-integration--2-december-2026)
- [x] Specify and qualify a reviewed mapping for source-specific filters.
- [x] Support callback transfer with an explicit reactivation step. Restoring
  callbacks alone must not enable reminders or additional privileges.
- [x] Implement and qualify age-based retention and bulk erasure for the
  selected app-owned data, preserving existing release gates and the
  [data ownership boundaries](../../product-review-20261129.md#privacy-and-data-ownership).

[PR #192](https://github.com/edithatogo/CallTrack/pull/192) merged the transfer.
The [combined main run](https://github.com/edithatogo/CallTrack/actions/runs/46756793470)
passed Android 17 accessibility and recovery.
The annotation qualification also saved a synthetic note and tag through the system picker,
uninstalled and reinstalled the app, and verified the new store was empty.
The same document reopened, required explicit selection, and restored both
fields with call-log and calendar permissions denied. Signed-candidate and
external-provider gates apply at release.

### Passphrase cleanup before completion

The post-merge Android run saw a wrong-passphrase failure reach observers
before the temporary passphrase buffer was cleared. The local emulator
reproduced the same ordering as export entered the file picker. Both paths
now keep the operation busy until cleanup finishes. The regression checks
the buffer at the moment an unlock failure becomes idle, and the original
Android assertions still exercise both paths.
[Post-merge Android run](https://github.com/edithatogo/CallTrack/actions/runs/46399139880)

### Native picker cancellation follow-up

The encrypted export picker opened in [hosted run 46551604893](https://github.com/edithatogo/CallTrack/actions/runs/46551604893),
but the cancellation status was absent afterward. The synthetic fixture and
packages were cleaned up. A similar earlier failure occurred at the same
assertion; the retained evidence does not establish whether navigation or a
window/lifecycle transition caused it.

The receiving test fixture now observes the captured picker window and focus
after any keyboard Back before deciding whether to send a picker Back. An
ambiguous state fails with bounded window and lifecycle categories; it is not
retried. A selected coordinator regression covers both first-Back outcomes and
ambiguous focus, alongside the unchanged real picker, accessibility, privacy,
cancellation and cleanup assertions. Fresh hosted Android execution remains
required for the integrating source.

The first receiving run's strict build stopped on two Detekt style findings in
the new fixture ([run 46559006894](https://github.com/edithatogo/CallTrack/actions/runs/46559006894)).
The fixture's decision flow was simplified and its existing exception traces
retained. The configured Detekt core rules and pinned formatter pass on the two
changed files, and the coordinator regression passes locally. Full hosted
qualification is still required on the final integrating source.

The separate first-fixture hosted failure was traced to guest low-memory kills;
the bounded emulator-memory follow-up and its remaining qualification are
recorded in [CI evidence](../../ci-hosted-memory-20261201.md).

[Run 46560217764](https://github.com/edithatogo/CallTrack/actions/runs/46560217764)
then exposed ktlint formatting conflicts in that fixture. The affected files
were adjusted to pass both configured formatters and the Detekt core rules;
the coordinator regression still passes. These focused local checks do not
replace the full hosted acceptance run.

## Source mapping, callback transfer and erasure

The implementation at `81d41b3` uses native Android app discovery and the
existing DataStore restore transaction for local source mappings. Encrypted
callback transfer reuses the Android document picker and passphrase workflow.
Selected callbacks restore in one Room transaction with reminders off. A later
edit, reminder toggle and save use the existing callback coordinator.

Retention is a user-run preview for saved annotations and completed callbacks
last updated more than 30, 90 or 365 days ago. All ages also offers pending
callbacks. Confirm deletes only the reviewed revisions. Annotations and tags are removed in one
transaction. Callbacks whose notification or work cleanup fails remain available
for another cleanup attempt with reminders disabled. Android call history,
calendar events, delivery receipts and exported copies have separate controls.

The exact application and instrumentation APKs for `81d41b3` passed ten local
invocations on the dedicated 16 KiB Android 17 emulator, seven at phone width
and three at 720 dp. The three rendered reviews used double-size text, RTL,
and Android accessibility checks. The native database fixtures confirmed
callback rollback, keep-existing conflicts and reminders off after reopening,
plus exact age boundaries, changed-revision preservation and failed reminder
cleanup. The existing system picker cancel/recreate journey passed. Both test
packages were removed and the display returned to its original size.

The protected integration runs the existing settings, import, recovery and
accessibility suites. The track has its development scope complete. Existing
signed-candidate, physical and production-observation gates apply at release.

## Phase: Review Fixes

- [x] Task: Apply review suggestions 7cf5a4e
