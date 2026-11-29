# Plan: Portability, restore and privacy controls

Approved planned successor; implementation has not started.

- [ ] Define versioned portability fields and privacy controls independently of delivery receipts.
- [ ] Reuse the existing document/Room boundaries; evaluate encryption only for a demonstrated need.
- [ ] Implement bounded validation and read-only preview with duplicate/ambiguity/version handling.
- [ ] Implement explicit selected restoration with transactional rollback and no automatic calendar write.
- [ ] Qualify round trips, malformed/oversized inputs, partial failures, privacy defaults and recovery.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
