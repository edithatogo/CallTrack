# Specification: Portability, restore and privacy controls

Requirement: [R32](../../requirements.md#approved-android-product-successors--2026-11-29). Extend deliberate export into a versioned, previewed restore and privacy workflow that preserves ownership and never authorizes automatic delivery from an imported file.

Define a portable bundle for authored content and supported settings after journal/export/annotation contracts exist. A restored receipt is historical evidence, not proof that an event exists or authority to write. Preview unknown versions, invalid records, duplicate/ambiguous identities and destination changes; allow a safe cancel before persistence.

Reuse Room preserving transactions, native document access and current backup exclusions. Prefer Android facilities for any required key protection; an encryption library needs a concrete interoperability need and a recorded decision. Distinguish deleting app annotations, clearing temporary exported data, provider call history and externally synced calendar events. Do not promise forensic erasure or anonymisation from simple hashing. Test partial writes/imports, corrupted files, size bounds, migration and rollback without changing user calendars.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.

## First implemented scope

The [version-1 annotation bundle](formats.md) transfers authored UUIDs, revisions,
timestamps, notes, tags and outcomes. All source linkage and delivery state are
excluded. Settings and callbacks are deliberately outside this initial file
contract; the UI explicitly says so. No encryption dependency is required for
this readable, user-selected document workflow.

The reachable Compose workflow supplies bounded validation, full-content preview,
initially empty selection, explicit restore and keep-existing conflict handling.
The real annotation repository owns atomic restoration and checks current stored
content again at commit. JVM and native resolver/Room/picker tests are authored;
the shared checkpoint must record actual hosted acceptance before the track is
reported as qualified.

## Authored encrypted recovery

Use the same selected authored records and preserving restore transaction for
the explicit [encrypted backup](formats.md#encrypted-annotation-backup) path.
Authenticate the bounded document before exposing a preview. Require a
passphrase confirmation before opening the export picker and an explicit
selection before every restore. The approved [Nimbus decision](encrypted-recovery-proposal.md#android-runtime-decision--30-november-2026)
uses Android document access and crypto providers with a portable passphrase.
The signed release and external-provider acceptance retain their own gates.

## Supported settings candidate

The [saved-filter increment](supported-settings-increment.md) defines a separate,
bounded settings file. Only the existing All sources journal-filter choices are
portable. Restore fills explicitly selected empty slots in one DataStore
transaction and keeps existing or concurrently edited slots. No calendar binding,
automatic activation, execution state, notification authority or callback enters
that file. Authored annotation JSON/JWE recovery retains its existing contracts.
Track 30 coordination and native acceptance remain explicit pending gates.

## Source-specific saved-filter transfer

Keep reading version 1 and continue writing it for All sources selections. A
version 2 file can also include a `source` token on a filter record. The token
is the built-in Phone or Unattributed category or an Android package identifier.
The JSON file discloses these identifiers before export. It carries no account
identity, call rows, calendar bindings or permissions.

A source-specific row starts unmapped during restore. Review the incoming token
and explicitly choose a local source of the same kind before selecting the slot.
Phone and Unattributed map to their matching categories. App sources can map to
an app visible to Android package discovery, including the exact incoming app
when present. Show the package with its label so similarly named apps can be
distinguished. The restore reads no call history. A missing app leaves the row
unavailable until a valid mapping is reviewed. Recheck selected app targets
before the existing atomic keep-existing DataStore write.

## Callback transfer

Use a separate encrypted callback document and the existing reviewed Android
document and Nimbus encryption flow. Transfer explicitly selected authored
identity, revision, timestamps, label, optional number, due instant, time zone
and completion. Restore these as standalone callbacks. Local annotation linkage,
notification state, permissions and scheduling generations belong to the
destination installation. Insert selected new callbacks in one Room transaction.
Existing UUIDs win, including when a slot changes after review. Restored rows
are off. A later explicit reminder edit and save uses the existing callback
coordinator and permission handling.

## Retention and erasure

Offer an explicit age cutoff and an all-records preview for saved annotations and
callbacks. The age cutoff uses the last saved update and covers completed
callbacks. The all-records scope can also include pending callbacks. Freeze the
reviewed identities and revisions. Clear an unconfirmed review when leaving the
screen. At confirmation, remove only the reviewed revisions and report rows
preserved after an edit or failed cleanup. Annotation deletion uses one Room
transaction. Callback deletion uses the existing durable notification and work
cancellation path and keeps rows whose cleanup is pending. Name Android call
history, delivery evidence, calendar events and exported copies separately so the
review describes the exact records affected.
