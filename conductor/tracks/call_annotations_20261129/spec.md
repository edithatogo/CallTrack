# Specification: Notes, tags and call outcomes

Requirement: [R31](../../requirements.md#approved-android-product-successors--2026-11-29). Add durable user-authored notes, tags and outcomes linked to call identity, with independent retention and preservation of calendar edits.

Keep authored notes, tags and outcomes separate from provider-derived call fields and the delivery ledger. A source row disappearing or being reused must not attach an annotation to another call. Calendar descriptions remain provider/user owned; annotation edits must not overwrite them or recreate a deleted event.

Prefer the existing Room 3 database tooling with an explicit preserving schema migration and suspend DAOs. Use native query/Compose controls first; introduce FTS or AppSearch only if measured scale requires it. Qualify create/edit/delete, concurrent edits, process recovery, source disappearance, migration rollback/newer-schema refusal and retention. Do not mark the old productivity research as implementation.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
