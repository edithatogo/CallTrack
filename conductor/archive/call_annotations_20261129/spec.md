# Specification: Notes, tags and call outcomes

Requirement: [R31](../../requirements.md#approved-android-product-successors--2026-11-29). Add durable user-authored notes, tags and outcomes linked to call identity, with independent retention and preservation of calendar edits.

Keep authored notes, tags and outcomes separate from provider-derived call fields and the delivery ledger. A source row disappearing or being reused must not attach an annotation to another call. Calendar descriptions remain provider/user owned; annotation edits must not overwrite them or recreate a deleted event.

Use the existing Room 3 tooling and suspend DAOs. Use native query/Compose controls first; introduce FTS or AppSearch only if measured scale requires it. Qualify create/edit/delete, concurrent edits, process recovery, source disappearance, preserving upgrades/newer-schema refusal and retention. Do not mark the old productivity research as implementation.

## Implementation decisions from the repository audit

The following decisions guided the current implementation candidate. They were
checked against candidate `3db3f2fce5c4a94976c22ecd0dcd4ab3529aa7d5` while the
first journal increment was in native qualification. Code and authored tests do
not establish native acceptance; see the plan and shared checkpoint.

### Authored storage and ownership

Create one dedicated Room annotation database at schema 1, using the existing
Room compiler, SQLite driver, Hilt and suspend transaction APIs. Keep the installed
ledger schema 7 and import schema 3 unchanged. Annotations have a different
lifetime from import sessions and delivery payloads; sharing either physical
database merely to introduce a migration would couple those ownership boundaries.
There is no existing annotation schema to migrate. Retain its generated initial
schema and require explicit preserving migrations for every subsequent upgrade;
never enable destructive fallback. Existing ledger/import preservation fixtures
remain regression gates, and future-schema refusal must preserve file contents.

Use stable random annotation UUIDs, revisions, timestamps, note text and a typed
authored outcome. Store normalized tags in a child table. A source reference is
optional linkage metadata, never the annotation's primary identity. Conditional
revision updates and one writer transaction must cover note, outcome and tags;
reuse the compare-and-update pattern in `RoomImportDao`, not replace-on-conflict.
The annotation repository owns its Room instance independently of
`SqliteImportStore.close()` and has no calendar writer or scheduler dependency.

### Source linkage and user control

`CallRecord.key()` contains the installation namespace and provider row ID.
`PagedCalls.binding()` adds facts but omits the phone-account discriminator.
Neither proves identity after row reuse. Do not change those established delivery
or import contracts. Use a separately versioned annotation reference, including
null-distinguishing account information and immutable source facts. Cached names
and display timezones are presentation, not identity.

The unified adapter currently reads the provider UUID but discards its value.
Establish its platform contract before using it as durable linkage. Until stable
identity is proven, a saved reference remains historical: matching facts may
suggest a candidate, but must not automatically reattach authored content after
a discontinuity. Reassociation is explicit and reviewed. A hash cannot resolve
an identical replacement. A fresh parameterized row lookup must verify the
selected snapshot before saving an initial link.

Keep missing/changed, inaccessible/unverified and outside-the-loaded-window
states distinct. Absence from the journal's newest 10,000 rows proves no deletion.
No source loss, permission loss, import cleanup or delivery-payload expiry may
delete authored content.

### Minimum complete user flow

Add an opaque source reference to `JournalRow`, not a list-position identity.
Provide a row action, a Save/Cancel editor and a bounded Saved annotations list
that remains usable without call-log permission. Saved notes survive process
death; unsaved-draft recovery is a separate contract. Navigation carries only an
annotation UUID. Conflicting edits retain the draft for review instead of silently
overwriting another revision. Reuse Compose, StateFlow and existing literal
Unicode search; use bounded batch lookups rather than one query per row or a
10,000-parameter SQL statement.

Authored export needs a separate opt-in because notes and tags can contain names
or numbers even when identifier options are off. Freeze the reviewed annotation
revision, version the added fields and keep schema-1 journal export distinct from
Track 29 restore. Imported references begin unverified; imported receipts never
grant calendar-write authority. Deletion affects authored data only, not provider
history, calendar events or previously exported copies.

Extend existing Room, race and native UI fixtures for persistence, conflicts,
permission loss, vanished/reused sources, independent deletion, export defaults,
large text and keyboard access. No new search, persistence, encryption or rules
dependency is required for this first annotation increment.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
