# Plan: Notes, tags and call outcomes

Implementation in progress; native acceptance and source-bound schema export remain pending.

- [x] Specify annotation linkage, retention and editing semantics. References are explicitly historical and never automatically reattached; establish the provider UUID contract before any future automatic linkage.
- [x] Choose storage ownership and reuse. Use a separate Room schema-1 annotation database, preserve installed ledger/import schemas unchanged, and require preserving future annotation migrations. Reuse existing queries before considering a search dependency; see the specification's audit decisions.
- [~] Implement notes, tags and outcomes with tests for edits, source disappearance/reuse and lifecycle recovery. Separate schema-1 storage, conditional revision updates, atomic tags, conservative source verification, and Save/Cancel/delete screens are authored. Native Room and editor journeys are wired into the existing harnesses.
- [~] Extend journal search and explicit exports without overwriting user-owned calendar content. The journal opens the independently searchable Saved annotations list and an editor for a reviewed source selection. Track 29 supplies deliberate authored export/restore through the shared repository and navigation hook; no automatic join with current call rows is permitted.
- [ ] Qualify future-schema refusal, permission loss, accessibility and deletion boundaries; record source-bound evidence. Preserve the generated schema-1 artifact before the callback schema upgrade. Existing ledger/import migration gates remain unchanged.

## Implemented candidate boundaries

The store accepts at most 10,000 annotations, 16,384 note characters, 20 tags and
64 characters per tag. Tags are trimmed, Unicode compatibility-normalized for
case-insensitive uniqueness, and kept with their authored display spelling.
Empty note text is allowed when a tag or typed outcome is present. Outcomes are
unset, follow-up needed, completed and no further action; choosing an outcome
does not schedule work.

Saved annotations are read in keyset pages of 50 with literal note/tag search.
A whole-store snapshot is refused before materialization when its conservative
byte estimate exceeds 5 MiB; paged reading, editing and deletion remain available.
Selected restore batches contain at most 1,000 records, commit atomically, retain
existing UUIDs on conflict, and discard imported call references. Identical
authored content is unchanged even if the local item has a historical reference.

Editing keeps the expected revision and retains a conflicting draft. Source loss,
permission loss and leaving the source editor never delete stored content. A new
source-based draft needs a successful fresh check, or an explicit user choice to
continue unlinked. Saved historical references are not consulted when editing
without permission. Committed data is durable; unsaved text remains in memory.

The authored native suite covers reopen, competing editors, rollback after a
triggered tag failure, whole-batch restore rollback, literal paging, future-schema
refusal, permission-free navigation and editing, and large-text/RTL/native keyboard
access. Authored tests are not passing qualification evidence until executed.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
