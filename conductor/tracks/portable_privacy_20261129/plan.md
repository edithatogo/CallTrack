# Plan: Portability, restore and privacy controls

Implementation is in progress on the approved Track 28 annotation contract.
The first bundle transfers authored notes, tags and outcomes; supported settings
and callback queues remain explicitly excluded pending their own restore contract.

- [x] Define versioned portability fields and privacy controls independently of delivery receipts; see [format and ownership](formats.md).
- [x] Reuse the existing document/Room boundaries. Platform JSON, strict JsonReader, SAF, Compose, Hilt and the annotation repository suffice; no encryption dependency is added.
- [x] Implement bounded validation and read-only preview with duplicate, identity, version and conflict handling.
- [x] Implement explicit selected restoration through the real atomic keep-existing repository. No automatic calendar write or reminder activation is possible.
- [~] Qualify round trips, malformed/oversized inputs, partial failures, privacy defaults, cancellation and recovery. Source `fa7f0cf0` passed its JVM/native checks; the current notes lifecycle correction requires fresh Android acceptance.

## Implemented scope

The reachable workflow reviews frozen saved annotations, selects authored content,
opens a system document destination, or reads a chosen file into a full-content
preview. New, identical and conflicting records are distinguished. No record is
selected automatically; only selected new records are restored. Existing content
is retained after both preview-time and transaction-time conflicts.

The UI discloses readable sensitive content, provider/cloud copies, partial
external writes, independent annotation deletion and the limits of clearing
temporary data. Provider call-log and calendar permissions are not required.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
for accepted commands/results, source revision and outstanding checks. Do not
duplicate raw logs or count authored code as passing qualification.

The [native checkpoint](native-checkpoint.json) records passing source-bound
evidence for `fa7f0cf00a23857a9c8e8dcdec5240a3ff01eb29`: 201 JVM tests, including
eight codec and nine portability state contracts, clean lint, all four native
suites and 71 successful instrumented method executions, including fixture
operations. Both portability methods and all nine notes cases passed. All 246
input keys/hashes and 191 retained UI files, including 95 PNGs, were verified.
Native APK hashes match the build receipt; all three generated Room schemas
remain byte-identical to their tracked baselines. Every suite verified fixture
cleanup, package removal and emulator-state restoration. Strict CI and all five
CodeQL language analyses passed. The benchmark stage was a hosted dry run, not a
numerical performance result.

That source visibly rendered the changed draft before Cancel and the edited saved
row afterward; refreshed text trees agreed, and the durable save diagnostic
confirmed revision 0 to 1 with the expected note, tags and outcome. Subsequent
PR #158 review identified a separate case: Cancel after pause or recreation left
the saved list empty. The current candidate merges corrected notes `bc227efa`.
Cancel now reloads saved annotations, and the native regression requires the row
to return directly after editor recreation, without a search masking the reload.
The notes [correction checkpoint](../call_annotations_20261129/native-checkpoint.json)
records the focused red/green JVM proof. Production portability code is unchanged.

The passing `fa7f0cf0` evidence is historical and does not qualify this corrected
head. Fresh protected checks and complete native acceptance remain required before
merging. The broader Track 29 scope continues to exclude unimplemented encryption,
settings/callback transfer, age-based retention and bulk erasure from completed work.

The worktree's ignored portability-api-probe receipt records a fresh Kotlin
2.4.21/JVM 11 compile against the pinned Android 37.1 API jar, using available
OpenJDK 21 only for that bounded probe. It does not qualify Android runtime,
Room code generation, Hilt, Compose, document providers or release behavior.
