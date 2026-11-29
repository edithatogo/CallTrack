# Specification: Portability, restore and privacy controls

Requirement: [R32](../../requirements.md#approved-android-product-successors--2026-11-29). Extend deliberate export into a versioned, previewed restore and privacy workflow that preserves ownership and never authorizes automatic delivery from an imported file.

Define a portable bundle for authored content and supported settings after journal/export/annotation contracts exist. A restored receipt is historical evidence, not proof that an event exists or authority to write. Preview unknown versions, invalid records, duplicate/ambiguous identities and destination changes; allow a safe cancel before persistence.

Reuse Room preserving transactions, native document access and current backup exclusions. Prefer Android facilities for any required key protection; an encryption library needs a concrete interoperability need and a recorded decision. Distinguish deleting app annotations, clearing temporary exported data, provider call history and externally synced calendar events. Do not promise forensic erasure or anonymisation from simple hashing. Test partial writes/imports, corrupted files, size bounds, migration and rollback without changing user calendars.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
