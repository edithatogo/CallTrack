# Active Android Kotlin migration handoff — 2026-10-21

The emulator blocker is resolved for the selected acceptance path. All ten suites
now have matching-source/APK acceptance. Original full M4/M5 release and operational
gates remain open; Track6 stays in progress and is not archived.

## Implemented and reviewed

All33 active Java classes are converted, with36 production Kotlin files including
the original pilot models. One Java bridge preserves nullable Choice.toString ABI.
Fourteen unreachable inherited Java files,12 obsolete resources and seven unused
direct dependency declarations are removed. Three still-consumed transitives retain
qualified versions through constraints. All68 retained runtime artifacts match the
prior inventory; this is continuity evidence, not licence/trust clearance.

Schema6/import2, identities, signatures, namespaces, receipts, operation ownership,
SQLite transactions, Views, one-writer locking and scheduling remain. The retained
javac fallback is retired. No production Compose/KMP/macOS/Rust/iOS is introduced.
App source remains51c43f0; emulator preflight fix826ccaf changes tooling only.

## Qualified scope

- 115 JVM tests pass at unchanged app inputs;92 host tests pass after the repair.
- The consolidated ten-suite native matrix passes89 successful invocations plus
  one expected process termination. Lifecycle12 (11 successful plus the expected
  kill), telephony5, settings UI5 and recovery UI7 were executed after repair.
  Earlier exact-build store39/source-identity3/wake-budget1/provider8/worker5 and
  import UI5 receipts were reused explicitly:61 invocations. This is not a claim
  that every suite was freshly executed on the new guest.
- The native lifecycle suite verifies process death, actual guest reboot, offline
  and Doze recovery; telephony uses an emulator call and protected system wake.
  Rendered UI checks include permissions, cancellation, explicit approval, human
  edits/deletions and retention. Eighty screenshot/text artifacts are hashed;
  settings and recovery previews were visually reviewed.
- Two clean unsigned release builds at787ae35 pass115 JVM tests each,zero lint
  errors (69 warnings), and produce identical APKs on this host/cache. They are
  not independent-environment or production-signing evidence.
- Same-version debug-key replacement passes two separate private-state tests for
  paused activation, namespace and receipt states. This is not a production
  increasing-version/provider/cloud upgrade claim.

See [current evidence](active-migration-evidence.json), [repair/runbook](emulator-recovery-20261021.md)
and [current review](review-emulator-recovery-20261021.md). The [initial partial checkpoint](partial-migration-evidence-20261021.json)
and [initial review](review-active-migration-20261021.md) preserve failed-run history.

## Recovery and final readback

Resource pressure, duplicate idle chat-owned helpers, an orphaned simulator and
unhealthy guest services were observed. Scoped helper retirement and a fresh
API36 Google APIs ARM64 Pixel7 AVD on PortableSSD supplied a working path without
restarting the computer. Original AVD data is preserved, not claimed repaired.
The nondefault simulator experiment failed and is not the qualified launch recipe.
A single root cause or permanent desktop-helper lifecycle fix is not claimed.

The harness now rejects boot=1/phone-service-missing before fixture installation.
Three meaningful regressions fail before the fix and pass afterward; native time
windows/assertions remain unchanged. Exact emulator identity checks still precede
this read-only guard. No physical phone was used.

Final readback verifies no fixture packages, calendar/event/call rows, matching
recorded power/network state, non-root ADB and an available phone service. No
failed receipt is relabelled as passed. If resource pressure recurs, inspect current
ownership and readiness; never reuse recorded process IDs or blindly remove data.

## Next gates

1. Complete remaining Track5 release qualification: permanent identity/key custody
   (intentionally pending), trusted dependency/licence/assets, independent/hosted
   reproduction, supported production upgrade/recovery and seven actual observation
   days. Physical/cloud/OEM/manual accessibility outcomes remain separate.
2. Close original full M5 only after its M4/operational gates. Code migration and
   selected emulator acceptance are complete; this does not waive original gates.
3. Continue successor Tracks14–20 in the [approved sequence](../../future-architecture.md).
   No prerequisite deferrals were invented; iOS remains last.


## Minimum-platform follow-up — 2026-10-22

Track5's [extended emulator matrix](../release_20261020/emulator-matrix-qualification-20261022.md)
found and fixed an API26 Kotlin use/SQLiteOpenHelper interface mismatch at6f3381c.
Both helpers explicitly implement Closeable; schemas, identities, receipts and
existing Views remain. Selected API26/API33 native worker/UI/lifecycle/upgrade
cases pass alongside115 JVM fixtures. Historical API36 receipts retain their
original source binding. At that checkpoint the application fixes required release refreezing
and independent reproduction; original M4-linked/full-M5 gates remain open.


The [final local release candidate](../release_20261020/first-release-candidate-qualification-20261022.md)
now refreezes the runtime fixes at15998ba, matches two Mac builds against a separate
fresh Linux build, refreshes source/notices and passes60 selected native candidate
invocations across26/33/36. Production/build inputs still match the earlier
extended development matrix. Historical statements above retain their dated scope;
release refreezing is no longer the current blocker. Full M4/M5 production,
physical/cloud and operational gates remain open.

## CodeQL expiry repair — 12 December 2026

Chat `01a269ab-9d32-7281-b512-af43958ad61c` owns the isolated checkout
`/Users/doughnut/.codex/worktrees/33e2/calltrack` on
`codex/codeql-expiry-sync-245-20261212`. The scope is the Gradle and diagnostic
expiry, its tests and this handoff. The branch starts from merge `63a923b6`.
No device or signing work belongs to this branch.

[PR #245](https://github.com/edithatogo/CallTrack/pull/245) at `821ff574`
changed the workflow deadline but retained 13 December in Gradle.
The [diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/48956099795)
ran before either deadline and observed 155/155 production files. Its successful
result could not establish agreement after 13 December.
Both guards and their diagnostics now use the same [inclusive UTC date](../../../gradle/codeql-compatibility-expiry.txt).
The receipt includes its digest. The managed action allowlist, analysis Kotlin
2.4.21, production Kotlin 2.5.0 and extraction requirements are unchanged.

The regression failed on the split dates. With a substituted clock in isolated
copies of the two guards, both accepted 13, 14 and 27 December and rejected
28 December 2026 UTC. Gradle 9.9.3 read Kotlin 2.5.0 for an ordinary invocation
and unrecognised action 4.39.7, and 2.4.21 for the diagnostic and managed
action 4.39.6. The initial offline check lacked cached 2.4.21 plugins. Normal
dependency verification succeeded when resolving them online. The Conductor
test fixture now includes the linked date file. All 413 host tests passed at
`d903da73` using repo-local CPython 3.15.2.

### Maven Central catalog checks

The same checkout covers the catalog helper and its tests. On PR #244 at
`7584afc5`, the [first diagnostic attempt](https://github.com/edithatogo/CallTrack/actions/runs/48962654861/attempts/1)
received HTTP 403. The [second attempt](https://github.com/edithatogo/CallTrack/actions/runs/48962654861/attempts/2)
received HTTP 429 on two Maven Central HEAD requests. Both failed before
extraction. The earlier GET-only helper missed the second case.

The catalog helper now pairs the 429 with its preceding Maven Central HEAD
or GET. It retains the one 15-second retry for catalog configuration only.
Replaying the saved failure logs against a simulated Gradle process stopped
on the first 403 and tried the 429 once more. Both persistent failures kept
the original nonzero exit. A denial, mixed status, unrelated host or checksum
failure stops immediately. The HEAD regression failed before the change and
all 16 CodeQL host tests then passed. Extraction, coverage, SARIF and managed
analysis still require a successful hosted run on the integrated revision.
