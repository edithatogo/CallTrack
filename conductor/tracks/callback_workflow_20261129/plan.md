# Plan: Callback queue and reminders

Implementation is present in a reconciled recovery candidate; Android acceptance remains pending.

- [x] Define callback identity, revision, due instant/timezone, reminder policy and permission-denied behavior.
- [~] Integrate durable queue and Navigation 3 UI using authored notes, Room and StateFlow.
- [~] Implement opt-in generic notifications, deferrable WorkManager work and reviewed dialer handoff.
- [~] Preserve durable success across cancellation failures; retain completed/off cleanup without reactivation and failed deletions until cancellation is confirmed.
- [x] Retain the actual schema-1 JSON with [Track 28 provenance](../call_annotations_20261129/plan.md#initial-schema-provenance).
- [~] Qualify exact schema-1-to-2 migration, retention, cancellation/post races, denied permissions, source-independent navigation and native accessibility.
- [x] Retain the actual generated schema 2 with verified source/build provenance below.
- [~] Complete exact-head Android build, lint and native journeys; earlier source `0b24ccec` passed 224 JVM tests, both APK builds and lint, while native acceptance exposed the insufficient save-completion wait below.
- [ ] Record reboot/process-death and physical notification acceptance without making live calls or sending messages.

## Evidence

Use the [shared callback checkpoint](../../product-roadmap-android17.md#callback-recovery-candidate--track-30).
Source recovered after a workspace outage is qualified afresh; earlier local test
results do not establish acceptance of the corrected candidate. All existing
Android, migration and release gates remain intact.

### Schema 2 provenance and remaining native acceptance

[Hosted run 46273014512](https://github.com/edithatogo/CallTrack/actions/runs/46273014512)
generated the actual schema 2 for source
`0b24ccec3d715b4567e6950df0912cf74b1d96e7`.
[Artifact 15315814359](https://github.com/edithatogo/CallTrack/actions/runs/46273014512/artifacts/15315814359)
retains the generated schema, build/output receipts and native evidence. All 275
source inputs and the complete input-key set were verified, as were the schema
and build-receipt hashes, native APK receipt binding and all 40 retained UI files.
The [compact provenance record](schema2-provenance.json) holds exact source,
artifact, raw/normalized schema hashes and the unchanged generating inputs.

The checked-in schema differs from the compiler output only by the terminal LF
required by hooks. Parsed JSON and the generated Room identity
`a2f986b4cea38efdc780eff5afac6d5c` are unchanged. Existing schema 1 retains its
previous recorded digest. The identity was not authored or inferred manually.

That source passed 224 JVM tests, both debug APK builds and lint. Native callback
queue navigation/recreation passed, then the annotation-linked callback fixture
observed `RETRY` after waiting only for row appearance. That wait did not establish
completed save; the artifact does not show whether cleanup was still running or
had failed. The corrected fixture waits for the enabled queue action, asserts
the explicit successful-save status, then preserves every
existing ownership, no-number, opt-out, `OFF`, reopen and permission assertion.
It also captures the save boundary even on failure. The remaining callback
methods, including the actual preserving migration, were not reached; fixture
cleanup and package removal were verified. The new fixture and retained schema
require fresh exact-head Android/native acceptance.
