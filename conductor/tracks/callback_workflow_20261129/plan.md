# Plan: Callback queue and reminders

Implementation is present in a reconciled recovery candidate; Android acceptance remains pending.

- [x] Define callback identity, revision, due instant/timezone, reminder policy and permission-denied behavior.
- [~] Integrate durable queue and Navigation 3 UI using authored notes, Room and StateFlow.
- [~] Implement opt-in generic notifications, deferrable WorkManager work and reviewed dialer handoff.
- [~] Preserve durable success across cancellation failures; retain completed/off cleanup without reactivation and failed deletions until cancellation is confirmed.
- [x] Retain the actual schema-1 JSON with [Track 28 provenance](../call_annotations_20261129/plan.md#initial-schema-provenance).
- [~] Qualify exact schema-1-to-2 migration, retention, cancellation/post races, denied permissions, source-independent navigation and native accessibility.
- [ ] Complete source-bound Android build, lint, ViewModel and native journeys; retain generated schema 2 and independently review the final candidate.
- [ ] Record reboot/process-death and physical notification acceptance without making live calls or sending messages.

## Evidence

Use the [shared callback checkpoint](../../product-roadmap-android17.md#callback-recovery-candidate--track-30).
Source recovered after a workspace outage is qualified afresh; earlier local test
results do not establish acceptance of the corrected candidate. All existing
Android, migration and release gates remain intact.
