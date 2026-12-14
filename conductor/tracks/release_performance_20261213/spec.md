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

## Personal phone comparison

The owner authorised app-only qualification on a single phone on 14 December
2026. Use the test-signed benchmark package with fictional history. Leave
the system trace runner on a dedicated device. It changes the plugged-in
display setting and requires wider access than the personal phone exercise.

Build the two variants in the same checkout using the qualified local JDK,
Android SDK and Gradle cache. Keep the resulting files private.

```sh
set -e
umask 077
for mode in false true; do
  mkdir -p ".local/single-phone/$mode"
  sh gradlew --offline --dependency-verification=strict --max-workers=2 \
    :app:verifyRuntimeAttribution :app:assembleBenchmark -PoptimizedBenchmark="$mode"
  cp app/build/outputs/apk/benchmark/app-benchmark.apk ".local/single-phone/$mode/"
done
```

Run `.venv/bin/python -m scripts.qualify_single_phone --rehearse` on the
private Android 17 guest `calltrack-17-peer-a` at emulator port 5586.
Retain the receipt and close that guest before using
`.venv/bin/python -m scripts.qualify_single_phone --phone` with just
the owner's authorised USB transport. Keep the screen unlocked, power,
orientation and temperature stable and the phone otherwise idle. Stop
if the phone is unavailable or the package inventory differs. After a
disconnect, check the last private receipt and installed bytes before
any recovery. Never remove an installation of uncertain ownership.

The two builds each use a fresh install with replacement disabled. The
host checks the test signer, permitted capabilities, protected entry points,
packaged notices and profiles and the installed bytes. Each build runs
with ART verification only and again with the installed baseline profile.
The private receipt records eight trials per case on hardware and one on
the emulator. Every trial requires a cold start and a fresh in-process
result. Report medians of Android launch TotalTime, elapsed preview time
for 10,000 synthetic rows, the individual scroll P95 overruns and anonymous
RSS sampled after scrolling. Record frame counts and dropped callbacks.
Window overrun is total duration less the frame deadline. Negative values
are within budget. A dropped callback means a missing measurement.

The host verifies paused recovery across process exits, removes only its
own hash-matched installation, then compares the original versions, APK
hashes and grants. All raw receipts stay under `.local/single-phone/`.
The personal phone comparison measures the app window and process. The
trace and peak-memory requirements above remain separate. Keep pilot
installation and live call or calendar checks outside this command.
