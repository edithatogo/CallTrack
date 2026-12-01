# Annotation bundle version 1

## Scope and ownership

Track 29 adds an explicit, readable UTF-8 JSON transfer format for saved authored
**notes, normalized tags and outcomes**. It is separate from the schema-1 journal
export and is not a full application backup.

The bundle preserves annotation UUIDs, authored revisions and creation/update
timestamps. It excludes every historical call reference, installation namespace,
provider row identity, cached caller field, calendar event, delivery receipt,
activation setting, callback queue, reminder and general setting. Restored records
start unlinked. Import has no calendar writer, provider permission request or
scheduler dependency.

Settings and callback portability are deferred. Their restoration needs a separate
reviewed contract for device/account changes and explicit reactivation; this
increment neither serializes them nor infers authority from an incoming file.

## Envelope

| Field | Contract |
| --- | --- |
| schema | Exactly io.github.edithatogo.calltrack.annotations. |
| version | Integer 1; unknown versions are rejected before persistence. |
| exported_at_ms | Nonnegative canonical integer, milliseconds since Unix epoch. |
| record_count | Exactly the number of entries in annotations. |
| annotations | At most 1,000 authored records. |

Each annotation has exactly these fields:

| Field | Contract |
| --- | --- |
| id | Canonical UUID. It is the authored identity, independent of provider history. |
| revision | Nonnegative canonical integer, preserved on transfer. |
| created_at_ms | Nonnegative integer epoch milliseconds. |
| updated_at_ms | Integer epoch milliseconds at or after creation. |
| note | At most 16,384 UTF-16 code units, with well-formed Unicode. |
| tags | At most 20 normalized, sorted tags, each at most 64 code units. Tag keys use the shared annotation contract; duplicate normalized keys are rejected. |
| outcome | NONE, FOLLOW_UP, COMPLETED or NO_ACTION. |

An annotation needs nonblank note text, at least one tag, or a non-NONE outcome.
The shared AnnotationContract validates records on both sides of the transfer.
The portable text contract rejects isolated surrogates and control characters
other than tab, carriage return and newline.

The reader rejects unknown fields, duplicate object keys, duplicate UUIDs,
missing fields, number-to-string coercion, fractional/exponential integers,
overflow, trailing content and malformed UTF-8. It uses the platform strict
JsonReader rather than relying on JSONObject coercion or duplicate-key
replacement. Encoding uses the existing platform org.json implementation.

## Bounds and review

The input and generated output each have a hard **5 MiB** limit. Resolver reads
stop at the first byte beyond that limit; decoding and validation finish before
any restore transaction begins. File generation finishes before a destination is
opened. Native document writes are chunked and report success only after close.

Export loads the existing bounded repository snapshot and offers its newest 1,000
records, disclosing the offered and available counts. The repository itself
rejects snapshots beyond its count/estimated-byte budget. That failure leaves
stored content intact; this first increment does not offer an unbounded archival
export. Each reviewed record freezes its authored revision, and nothing is
selected automatically. The review shows full note text, tags and outcomes,
with ten records per review page.

Import shows new, identical and conflicting records. It also shows the existing
content for conflicts. Only new records can be selected. Existing content is
always retained in this initial workflow; there is no overwrite option.
The final restore uses the current database state in one Room transaction, so a
record created or edited after preview is kept and reported as a conflict.

A repeated UUID with identical authored content is unchanged, regardless of a
local historical reference. New imported records have no reference. No partial
batch survives a database error. A retry is explicit and idempotent; no background
restore or automatic replay is scheduled.

## Documents and privacy

The launcher entry is independent of call-log and calendar access. Activity Result
OpenDocument and CreateDocument use one-shot content URIs. No persistable grant is
retained, and file URIs are rejected.

Before selection, the UI explains that authored notes and tags can themselves
contain names, numbers and sensitive information. Files are readable and are
**not encrypted**. A chosen document provider may upload or sync them independently
of CallTrack. No encryption dependency or key-management promise is introduced.

Clear/cancel removes temporary review content and selections. Backgrounding
clears reviews and cancels work; only an explicitly pending system picker retains
the required frozen payload/request. A process restart cannot authorize a restore
or save from an expired callback. Consumed byte buffers are cleared; this is not
a promise of forensic memory erasure.

Cancelling before confirming restore makes no annotation writes. Clearing the
preview does not undo an already confirmed and committed restore; reopening the
file identifies those authored UUIDs as already present.

Deleting saved annotations remains a separate Saved annotations operation. Neither
deletion nor clearing a preview removes provider call history, calendar events,
or previously exported/cloud-synced copies. A failed/cancelled write can leave an
empty or partial external document, which the UI explicitly discloses.

## Validation ownership

- AnnotationBundleCodecTest: authored round trip, scope exclusion, malformed
  syntax/UTF-8/Unicode, unknown versions/authority, duplicates, numeric coercion,
  field/count/file bounds and empty bundles.
- AnnotationPortabilityViewModelTest: no automatic selection/effects, frozen
  export revisions, cancelled/expired callbacks, explicit conflict handling,
  concurrent conflict protection, cleared input/output buffers, stale completion
  and explicit retry after restore failure.
- AnnotationPortabilityDocumentTest: actual debug-only resolver readback and
  truncation, permission-independent review/cancel/restore, an actual Room trigger
  failure proving parent/tag rollback, repeat/conflicting imports and native
  byte/count/scheme/access failures. Every file/database has a unique fixture
  owner and is removed explicitly.
- AnnotationPortabilityPickerTest: actual native import and export picker
  cancellation through the reachable production route, with provider permissions
  denied, selection initially off, no retained document grants and no settings
  change.

Source authoring, static checks and a bounded API compiler probe are not native
acceptance. The [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
owns exact source-bound execution and any remaining hosted gates.

## Encrypted annotation backup

**Create encrypted backup** protects the same frozen, selected version-1 JSON in
a `calltrack-annotations.jwe` document with MIME type `application/jose`. It
requires a matching confirmation before the Android destination picker opens.
**Open encrypted backup** chooses a document and asks for its passphrase.
Successful authentication enables the same preview, unselected restore and
keep-existing Room transaction. **Export readable JSON** and **Open readable JSON**
remain separate actions.

The compact JWE has five unpadded canonical base64url segments and exactly six
protected header fields: `typ=calltrack-annotations-v1+jwe`,
`cty=application/json`, `alg=PBES2-HS512+A256KW`, `enc=A256GCM`, `p2s` and
`p2c`. Each export uses a fresh 16-byte salt, 32-byte content key and 12-byte
nonce, with a 16-byte authentication tag. The writer uses 300,000 iterations.
The reader accepts 220,000 to 1,000,000 iterations and rejects extra fields,
noncanonical encoding and files over 6,991,115 bytes before starting the KDF.
The 1,000-annotation and 5 MiB plaintext limits still apply. Nimbus implements
the [compact JWE](https://www.rfc-editor.org/rfc/rfc7516) and
[cryptographic algorithms](https://www.rfc-editor.org/rfc/rfc7518).

New passphrases require at least 16 Unicode code points and some non-whitespace
text. Both paths allow up to 128 UTF-16 code units. The passphrase is UTF-8
encoded exactly as entered, including case and spaces. Keep it separately from
the file to restore on another installation. Input is held in a secure dialog
and temporary buffers. Leaving the screen discards the prompt and preview.
An in-flight picker request survives the picker transition, while process death
requires a fresh request. Please reselect the file after an authentication or
format failure. Provider copies and partial external files follow the same
document-provider rules as the readable export.
