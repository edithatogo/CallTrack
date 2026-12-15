# Track 36 — Performance and release optimisation

R39 · Measure and optimise the separate pilot.

## Acceptance

Bind attribution to resolved runtime artifacts. Compare eight paired cold starts and scrolls, memory and import with matching fixtures and hardware. Check minified installs, profiles, resource shrinking, Room, Hilt, serialization, WorkManager, preserving upgrades and recovery. Keep bounded reads unless Paging demonstrates a measurable advantage.

## Reproduction and decisions

Use the same dedicated phone, build inputs, orientation, power and thermal
conditions for both runs. Keep synthetic data and traces separate from personal
use. Run `:macrobenchmark:verifyBenchmark` with strict dependency verification
first with `-PoptimizedBenchmark=false`, then with `-PoptimizedBenchmark=true`.
Retain the raw traces privately after each run. Each build compares no AOT
and required packaged profiles over eight repetitions. Record the cold-start
median, scroll frame-overrun P95, maximum memory and the historical preview
trace. Each import trial builds 10,000 synthetic rows in pages of 500 using
the production preview and Room store. Clear only the benchmark package on
the dedicated test device between builds. Emulator dry runs check execution
only. The authored startup and baseline rules need hardware qualification.

The bounded journal already orders by date and row ID, refuses reordered
pages and caps reads at 10,000. A provider-backed [PagingSource](https://developer.android.com/topic/libraries/architecture/paging/v3-paged-data)
would still need identity validation and invalidation on provider edits. It
could reduce first-page latency but offers no frozen approval or recovery
guarantee. Keep the bounded reader until a paired provider experiment
demonstrates better latency or memory. Do not create a mirror database.

The reviewed licence map is [version-specific](../../../qualification/release/runtime-licences.tsv).
After inspecting a changed graph, run `:app:generateRuntimeAttribution`, then
`:app:verifyRuntimeAttribution`. Reconcile canonical sources and hashes with
the [audit delta](../release_20261020/pilot-runtime-audit-20261213.json).
The patched WorkManager remains separately identified in the notices.

## Comparing the retained runs

Use the existing dedicated-device preflight in the Android performance
workflow. Keep other devices off that runner. For local measurement with
`scripts/run_android_benchmarks.py`, set the Gradle project property through
`ORG_GRADLE_PROJECT_optimizedBenchmark=false` for the baseline and `true` for
the optimised build. Retain each run using the existing report command with
separate private directories before starting the next one. Record the APK
and fixture revisions, phone identity and test conditions privately.

```sh
.venv/bin/python scripts/report_android_benchmarks.py "$OPTIMISED_DIR" --baseline-output "$BASELINE_DIR"
```

The final column shows candidate minus baseline. The comparison requires
distinct complete reports and matching model and firmware. These fields
alone cannot identify a particular phone or verify fixture parity. Check
those against the private measurement record. No device identifier appears
in the comparison. A dry run cannot produce the required eight repetitions.
