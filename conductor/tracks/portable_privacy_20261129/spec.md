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
