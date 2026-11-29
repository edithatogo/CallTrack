# Plan: Callback queue and reminders

The callback candidate passed its recorded Android checks at `7d70b63d`.
This integration includes the shared notes Cancel-after-pause correction from
`bc227efa`, through portability `6e608325`, and requires fresh exact-head
qualification. The accepted historical results below do not certify that
successor. Track status remains in progress, with separate reboot/process-death
and physical notification evidence still open.

- [x] Define callback identity, revision, due instant/timezone, reminder policy and permission-denied behavior.
- [x] Integrate durable queue and Navigation 3 UI using authored notes, Room and StateFlow.
- [x] Implement opt-in generic notifications, deferrable WorkManager work and reviewed dialer handoff.
- [x] Preserve durable success across cancellation failures; retain completed/off cleanup without reactivation and failed deletions until cancellation is confirmed.
- [x] Retain the actual schema-1 JSON with [Track 28 provenance](../call_annotations_20261129/plan.md#initial-schema-provenance).
- [x] Qualify schema-1-to-2 migration, retention, cancellation/post races, denied permissions, source-independent navigation and native accessibility at the accepted `7d70b63d` source.
- [x] Retain the actual generated schema 2 with verified source/build provenance below.
- [x] Record the accepted `7d70b63d` Android build, lint, 224 JVM tests and all eight callback native methods with immutable source and artifact binding.
- [~] Qualify the successor containing the shared notes lifecycle correction; fresh exact-head Android, privacy and full native gates remain required.
- [ ] Record reboot/process-death and physical notification acceptance without making live calls or sending messages.

## Evidence

Use the [accepted historical native checkpoint](native-checkpoint.json) and the
[shared callback checkpoint](../../product-roadmap-android17.md#callback-recovery-candidate--track-30).
Source recovered after a workspace outage is qualified afresh; earlier local test
results do not establish acceptance of the corrected candidate. All existing
Android, migration and release gates remain intact.

### Accepted historical callback candidate

[Hosted run 46280733258](https://github.com/edithatogo/CallTrack/actions/runs/46280733258)
qualified source `7d70b63d8cfea1f56974bab08e6ef3c2e7411483` and tree
`dce06cb1cf1d651f63a8ac2494dee1a7ce5b5580`.
[Artifact 15318329863](https://github.com/edithatogo/CallTrack/actions/runs/46280733258/artifacts/15318329863)
was verified against all 276 immutable source hashes and the complete input-key
set. It records unchanged inputs, both debug APK builds, clean lint and 224
passing JVM cases, including all 23 callback tests, with no failures or skips.

All four native suites passed: 79 of 79 method invocations, including all eight
callback methods. These establish queue navigation/recreation without provider
permissions; annotation ownership and the explicit successful-save boundary;
2× text, RTL, native IME and accessibility; the actual preserving schema-1-to-2
Room migration, note deletion independence and database reopen; completed
cleanup across reopen without reactivation; notification denial; generic private
notifications with stable identity and exact cancellation; and due delivery
through WorkManager followed by completion cancellation.

All 199 retained UI files, including 99 PNGs, match their hashes and sizes.
Every suite verifies fixture cleanup, package removal, emulator restoration and
the app/test APK receipt bindings. Both tracked authored schemas remain
byte-identical after the build; the generated-output receipt binds to the build
receipt and all five generating input hashes match the retained provenance.
Strict Compose, CodeQL, privacy/secrets, security, fuzz, Scorecard and build
qualification also passed. The hosted benchmark smoke step passed without
establishing physical-device performance.

The [native checkpoint](native-checkpoint.json) retains the exact method names,
artifact/build hashes, schema identities, generating inputs and remaining gates.
Activity recreation, Room reopen and emulator notifications do not establish
real reboot, process-death or physical notification delivery; keep that separate
plan item open. The prior failed runs below remain historical failures.

### Shared notes successor

A subsequent review of shared notes identified the Cancel-after-pause list-reload
path. The reviewed correction in
[`bc227efa`](https://github.com/edithatogo/CallTrack/commit/bc227efa6a30333b970d74583c9f320288559a7e)
arrives through the real merge of portability
[`6e608325`](https://github.com/edithatogo/CallTrack/commit/6e6083254e92db51638a90edffa0a1dafd47808c).
Its focused JVM/native regressions accompany the change. Callback runtime,
callback tests and authored schemas are unchanged; the successor still requires
fresh exact-head CI and native acceptance. Preserve merge order
**#158 notes → #159 portability → #162 callbacks** and keep the callback PR a
draft without auto-merge until its dependencies are accepted.

### Schema 2 provenance and remaining native acceptance

This subsection preserves the initial schema-retention record, when migration
acceptance was still pending. The later accepted run above supplies that proof.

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
cleanup and package removal were verified. Those changed fixture/schema inputs
required fresh qualification, which the later `7d70b63d` run supplied. The shared
notes successor described above now requires its own fresh exact-head acceptance.
