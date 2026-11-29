# Plan: Portability, restore and privacy controls

Implementation is in progress on the approved Track 28 annotation contract.
The first bundle transfers authored notes, tags and outcomes; supported settings
and callback queues remain explicitly excluded pending their own restore contract.

- [x] Define versioned portability fields and privacy controls independently of delivery receipts; see [format and ownership](formats.md).
- [x] Reuse the existing document/Room boundaries. Platform JSON, strict JsonReader, SAF, Compose, Hilt and the annotation repository suffice; no encryption dependency is added.
- [x] Implement bounded validation and read-only preview with duplicate, identity, version and conflict handling.
- [x] Implement explicit selected restoration through the real atomic keep-existing repository. No automatic calendar write or reminder activation is possible.
- [~] Qualify round trips, malformed/oversized inputs, partial failures, privacy defaults, cancellation and recovery. JVM and native tests are authored; hosted Android execution must pass before this item is complete.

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
evidence for `08eeb141`: 201 JVM tests, lint, all four native suites, 71 successful
instrumented method executions and 178 verified screenshot/tree files. Both APKs,
all 246 immutable build inputs, fixture cleanup and package removal were verified.
The benchmark stage was a hosted dry run, not a numerical performance result.
Later dependency integration failed the shared notes Cancel journey. Notes source
`3089e4e9` passed Cancel and the unchanged-note assertion, then timed out after
edit Save. The candidate now merges `d6313744`: exact editable-value readback for
create, Cancel and Save; settled native Save/Cancel actions; durable save diagnostics;
and refreshed accessibility evidence. Production portability code is unchanged.
Fresh checks for the current source and final combined app remain required before
merging. The broader Track 29 scope
continues to exclude unimplemented encryption, settings/callback transfer,
age-based retention and bulk erasure from completed work.

The worktree's ignored portability-api-probe receipt records a fresh Kotlin
2.4.21/JVM 11 compile against the pinned Android 37.1 API jar, using available
OpenJDK 21 only for that bounded probe. It does not qualify Android runtime,
Room code generation, Hilt, Compose, document providers or release behavior.
