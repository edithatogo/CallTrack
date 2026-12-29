# Plan: Kotlin migration and dependency reassessment

## Engineering maintenance, 29 December 2026

- [x] Receive the grouped Gradle policy and Activity 1.13.1 repair.
  [PR 266 evidence](../../ci-gradle-verification-20261226.md#receiving-evidence-for-pr-266)
  covers strict assembly, attribution, API 37 and compiler compatibility.
- [ ] Under [#207](https://github.com/edithatogo/CallTrack/issues/207), verify
  the saved managed language selection and require a successful
  `Analyze (java-kotlin)` on a fresh applicable head. Keep the required check.
- [ ] Reassess the [analysis-only compiler profile](codeql-renovate-qualification-20261207.md#compiler-compatibility-review-29-december-2026)
  when extractor support changes or by 10 January 2027 UTC, whichever comes
  first. Production uses Kotlin 2.5.0.
- [ ] Follow up the failed default-branch dependency audit under #207 and
  retain its next successful result separately from the build.

## Migration status

The [active conversion checkpoint](active-migration-handoff.md#implemented-and-reviewed)
records completion of K06 with the documented nullable-label bridge. K07 remains
open for supported upgrade, recovery and operational acceptance. The
[first signed 0.1.0 candidate](../release_20261020/verification.md#calltrack-community-010-candidate)
is the historical first-install baseline. Development upgrade and process
recovery have their own evidence. Close M5 against the selected candidate after
the remaining
[Track 5 release gates](../release_20261020/verification.md#active-release-gates)
pass.

The [K07 host qualification checkpoint](k07-qualification-20261201.md) repairs the
standalone lifecycle observer for Proto DataStore, verifies its host contracts
and reuses source-equivalent Android 17 migration/UI recovery evidence. The
affected native lifecycle journey passed on the integrated tree in
[PR #187](https://github.com/edithatogo/CallTrack/pull/187) and again in the
[merged-main lifecycle run](https://github.com/edithatogo/CallTrack/actions/runs/46756792958).
Source `e1ffb6b` adds the interrupted initial `SharedPreferences` → Proto
DataStore migration recovery case (`BEFORE_WRITE` and `AFTER_SERIALIZATION`
with retry under a fresh DataStore owner) in `SettingsMigrationTest.kt` and
`SettingsTestFixture.kt`; on merged tree `69f779d` (`calltrack-qualification-api37`,
API 37, 16 KiB pages), `SettingsMigrationTest` passed 2/2 native Android 17
cases (APK SHA-256 `f87bb113df65644a67047eabe0365215a792dbebf4ef721b5c1cf03a406b42ce` /
`d545aa0d3d72b810c0d8de24cced1e90d77a6dc0860d1d609af9fe9335c6f13c`) with
post-run package removal verified. Source `166b780` also migrates
`scripts/qualify_parity_telephony.py` from legacy `shared_prefs/slice.xml` to
redacted Proto DataStore observation (`files/datastore/calltrack_settings.pb`
via `scripts/lifecycle_status.py`), passing all 413 Python host regressions.
Candidate-bound release and the other K07 gates remain open.

The [December dependency audit](dependency-audit-20261204.md) records the
proposed compiler update, historical library qualification and bounded CodeQL
compatibility evidence separately from the signed release candidate. The
managed and independent scans passed on the earlier candidate; receiving-main
continuity and exact-head native acceptance remain open.

## Phase 1: Discovery and mapping

- [x] Task: Map Java modules, coupling and dependency/custom-code responsibility — findings.md,24 files/ownership groups
- [x] Task: Refresh Kotlin ecosystem options and test incremental migration; compare replace versus translate — K01/K02 decisions; Java golden baseline passed before conversion
- [x] Task: Specify migration order, persisted-data compatibility and remaining native responsibilities — requirements K01–K07
- [x] Task: Write findings and refine track requirements/acceptance with source provenance
- [x] Task: Phase Verification & Checkpoint (refer to ../../workflow.md) — bounded evidence in verification.md

## Phase 2: Options and dependency decision

- [x] Task: Compare retained/native/custom implementation with dependencies and deferral — Room/DataStore/coroutines/serialization/toolchain alternatives
- [x] Task: Run bounded prototype where it resolves uncertainty; identify temporary dependencies and expiry — mixed Kotlin2.3.21 pilot, retain Java snapshot/golden inputs privately; ktfmt0.59 build tool
- [x] Task: Record decision, update spec and implementation tasks; propagate prerequisites — no waiver of M3/M4 or stable-data contracts
- [x] Task: Phase Verification & Checkpoint (refer to ../../workflow.md) — bounded evidence in verification.md

## Phase 3: Conditional implementation and verification

- [x] Task: Establish Java golden contracts before conversion — five new cases pass with31 existing contracts on Java (36 total); no behaviour change requires an intentionally failing app contract
- [x] Task: Translate CallSelection/CallIdentity/CallEvent; preserve Java fields/static entry points/null, hash and exact arithmetic
- [x] Task: Add Kotlin-aware stale-receipt host regression; compiler targets/style tooling and CI
- [x] Task: Qualify mixed-language build, dependency graph, native SQLite regression and recovery at source-bound APK — 7cdd8d4, pilot-evidence.json
- [x] Task: Finish active Java conversion and document legacy removal and the nullable-label bridge. Preserve persisted data and run the same acceptance suite (see [migration evidence](active-migration-handoff.md)).
- [ ] Task: Verify supported upgrade, recovery, operational gates and remaining exceptions for full M5 (K07), using the [Track 5 release evidence](../release_20261020/verification.md#active-release-gates).
- [ ] Task: Phase Verification & Checkpoint (refer to ../../workflow.md)

## Phase 4: Handoff

- [x] Task: Update consolidated requirements, stack and dependency decisions with actual bounded outcomes — 7cdd8d4
- [x] Task: Document residual gaps, next-track inputs and checkpoint evidence. K07 remains open.
- [ ] Task: Final full-track checkpoint; review/fix/archive when original acceptance passes

## Phase: Review Fixes

- [x] Task: Review bounded migration, apply findings, record evidence/commit and remaining gates — 491f936
- [x] Task: Reconcile Kotlin 2.5.0 dependency-audit note on 2026-12-12 review; retain Track 6 active until K07 and Track 5 release gates pass

## Historical pilot checkpoint

Implementation7cdd8d4. Pilot qualification passes36 JVM/20 host/five native tests,
debug/test and unsigned release packaging. Both emulator packages are removed.
Continue K06/K07 after stabilized M3/M4 acceptance; do not repeat the completed
pure migration or equate schema fixtures with a production update. Next conversion
order: CallRecord after source-facts/presentation settles, then orchestration after
operation-owner/import/scheduler contracts, store/adapters with preserving tests,
current Activity, and reachability-based legacy removal/exceptions. Keep UI redesign
in Compose track. Archive remains conditional on full original M5 acceptance.

Review fixes/evidence: 491f936; original full-track acceptance remains open.

Compose handoff: [Track7 research](../../archive/compose_20261020/decisions.md) retains Views
and defers production integration. After stabilizing M3/M5, reopen its adoption
gates rather than assume the isolated prototype migrated the real Activity. This
is a handoff note, not a new Compose prerequisite for completing Kotlin work.

## M3 acceptance handoff — 2026-10-21

[Track4 handoff](../../archive/parity_20261020/handoff.md) now supplies selected API36 emulator
acceptance: schema6/import2,110 JVM/73 host tests and89 successful native invocations
plus one expected process kill. Resume the original remaining gates above; do not
repeat completed discovery or infer physical/cloud/release acceptance. This handoff
does not mark this track complete or waive its original prerequisites.

## Approved architecture execution — 2026-10-21

The user authorised all active-code Kotlin conversion as stage1 of the
[future sequence](../../future-architecture.md), before remaining release work.
Original M4/full-M5 operational acceptance remains gated.

- [x] Task: Refresh47 Java-file inventory (33 active/14 inherited) and preserve pre-conversion baseline/APKs — c7c3d91, migration-inventory-20261021.json.
- [x] Task: Convert stable models/policy, then orchestration, adapters/stores, scheduling and Views Activities in verified batches — e7126a2 through f467a4d;36 production Kotlin files, one Java nullable-label bridge.
- [x] Task: Audit manifest/resource/reflection reachability; remove only proven obsolete code/dependencies, record remaining exceptions — b30540d, legacy-removal-audit.json; three consumed transitive versions retained by review constraints.
- [x] Task: Verify source-bound mixed-language/Java interop, in-place update and final full native matrix; retire stale javac fallback —115 JVM/92 host tests;89 successful native invocations plus one expected termination; private replacement two tests;826ccaf and active-migration-evidence.json. Original production/operational gates remain open.
- [x] Task: Review/fix and hand off preserving remaining M4/operational gates —51c43f0/cae25f9, review-active-migration-20261021.md and active-migration-handoff.md; initial native blocker subsequently resolved by826ccaf and the recovery resumption below; original full gates still prevent archive.

Current continuation handoff: active-migration-handoff.md and active-migration-evidence.json.
Code conversion/removal is implemented; the original M4/full-M5 gates remain open. The final selected native matrix is now accepted. Do not restart the completed conversion or call the whole
roadmap complete.

## Emulator recovery and remaining acceptance — resumed2026-10-21

User authorised diagnosis/repair without restarting the computer, remaining native
acceptance, review and fixes. App source/APKs stay frozen unless an app defect is
established. Preserve failed evidence and guest/user-data boundaries.

- [x] Task: Diagnose guest startup ANRs, phone/provider availability and emulator infrastructure; preserve diagnostics before cleanup.
- [x] Task: Apply and verify the smallest emulator/tooling repair, retaining a reproducible qualified launch recipe.
- [x] Task: Run full lifecycle, telephony, settings and recovery acceptance with exact source/APK readback and cleanup.
- [x] Task: Review/fix recovery tooling and evidence; update handoff without waiving original M4/full-M5 gates.

Recovery fix826ccaf; emulator-recovery-20261021.md, review-emulator-recovery-20261021.md and current active-migration-evidence.json record acceptance and residual gates. No computer restart or app-source change.
