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

## App-only preview profiling

Use the benchmark-only activity with the two private test APKs. The
profiler records checkpoints alongside the synthetic Room workload and
uses a separate preview to sample the worker stack. The application and
pilot source sets contain no profiler. Keep timing trials separate because
both sampling and counters can affect runtime behaviour.

For a fresh build use the [same two Gradle invocations](#personal-phone-comparison)
and place their APKs in `.local/single-phone/profiles/build/false/` and
`.local/single-phone/profiles/build/true/`. With the optimised build last,
copy `app/build/outputs/mapping/benchmark/mapping.txt` into the true
directory. Retain the exact R8 mapping. A changed APK or mapping needs a
matching successful rehearsal. Use the qualified SDK at `.local/android-sdk`. The helpers select ADB,
Build Tools 37.0.0 and Retrace there. Only direct private run folders
without linked files are accepted for report generation.

```sh
.venv/bin/python -m scripts.profile_single_phone --rehearse
.venv/bin/python -m scripts.report_preview_profile "$GUEST_PROFILE_FOLDER"
```

Close the verified guest before connecting the one unlocked owner phone.
The same USB, identity, no-replacement and cleanup checks apply. Use the
folder printed by each capture under `.local/single-phone/profiles/`.
The optional `--build` argument selects an alternative private directory
containing the same false and true subdirectories.

```sh
.venv/bin/python -m scripts.profile_single_phone --phone
.venv/bin/python -m scripts.report_preview_profile "$PHONE_PROFILE_FOLDER"
```

Each build uses ART speed-profile compilation. Three phone runs record
counters. Each starts a fresh process and runs a preview, scroll, two
more previews in the same process and a 500 ms idle interval. Each preview
uses 10,000 fictional rows. The first preview records every fifth page.
No collection is forced. Read the GC count and reclaimed bytes before
interpreting changes in managed heap usage.

The private HTML and Markdown reports show wall and process CPU time,
managed allocations and reclamation, GC activity, managed and native heap
levels, and anonymous RSS. CPU includes all process threads. ART counters
are approximate. The separate stack run samples up to 64 stacks from the
preview thread at a nominal five millisecond interval. The report uses
Android retrace for the optimised build and shows callers and observed
waits. A source hit does not assign CPU or allocations to that line.
The counter timelines use relative microseconds and can be viewed locally
as Chrome trace JSON. They do not contain system trace data, account
records, package inventories or caller names. Keep all raw files private.

## Sustained preview retention

Reuse the two APKs from a completed [app-only profile](#app-only-preview-profiling).
Set `PROFILE` to the private folder containing `profile.json` and both
APKs. With the dedicated guest running, rehearse the exact pair first.

```sh
.venv/bin/python -m scripts.qualify_preview_retention --rehearse --source "$PROFILE"
```

Verify guest cleanup and stop the guest before an authorised personal
phone run. Use one unlocked Android 17 USB device and the same profile
folder. All [personal phone safeguards](#personal-phone-comparison) apply.

```sh
.venv/bin/python -m scripts.qualify_preview_retention --phone --source "$PROFILE"
```

The guest runs two rounds per build. The phone runs twelve. Each build
starts one cold process using its packaged profile. Each round runs a
10,000-row preview, scroll, two further previews and a 500 ms wait.
The next round replaces the activity and retains the process. The runner
checks the PID before and after each round and checks the monotonic clock
and cumulative process counters across all checkpoints. It rejects missing
rounds, fewer than two natural collections or any four-round phone block
with no observed collection. No collection is forced. The runner verifies
paused recovery and compares both original package snapshots after each
removal. It never installs the pilot.

Read the report in the printed private folder under
`.local/single-phone/profiles/retention/`. To regenerate it without a
device, set `RUN` to the folder containing `retention.json` and the two
retained APKs.

```sh
.venv/bin/python -m scripts.qualify_preview_retention --report --source "$RUN"
```

The HTML chart aligns checkpoint order across builds. The two local
trace JSON files preserve each process's relative clock. Compare readings
after natural collections across equal blocks and check when the collection
counter changed. A checkpoint can include allocations since the collection.
Sampled maxima cannot establish true peaks. Keep trace-based qualification
on dedicated hardware.

## App-only process high-water marks

Use the [personal phone comparison](#personal-phone-comparison) with the
benchmark activity from `d2c81e1f`. Record the resident high-water mark
from process start through the end of scrolling separately from the
point-in-time total and anonymous RSS. Report the median of eight process
high-water readings for each build and compilation mode. Retain all
individual results, including dropped frame callbacks. Do not substitute
these numbers for the dedicated phase-by-phase trace comparison.

The optional `--build` directory under `.local/single-phone/` contains
the two private `false/` and `true/` subdirectories. For the
[verified pair](qualification.md#process-high-water-measurement-on-14-december-2026),
the following commands are separate stages. Reuse an existing matching
rehearsal. Confirm guest cleanup and shutdown and the unchanged original
phone snapshots before the USB run. An owner-unlocked phone must remain
idle and connected for the full run.

```sh
pair=.local/single-phone/peak-2311/v3
.venv/bin/python -m scripts.qualify_single_phone --rehearse --build "$pair"
```

```sh
.venv/bin/python -m scripts.qualify_single_phone --phone --build "$pair"
```

### Window focus before sampling

If the unlocked phone reports a resumed window without focus, add
`--wait-for-focus` to both stages above. The runner opens only the
temporary benchmark launcher and waits up to 150 seconds for that
same activity to be resumed and focused. It checks the owner session
and notification denial again, then stops the untimed launch. Seeding,
compilation, cold starts and measurements follow as before. The test
uses no simulated taps, system settings changes or permission grants.
The in-app checks for scroll completion, focus and frames remain in force.
A timeout triggers the usual verified removal and original package checks.

For the [rehearsed pair and focus check](qualification.md#unlocked-phone-and-window-focus-on-14-december-2026)
confirm the original package snapshots still match and use one unlocked
USB phone with the home screen visible, no open shade or dialog and the
screen on. Do not approve new access. Keep the phone idle once measuring.

```sh
.venv/bin/python -m scripts.qualify_single_phone --phone --wait-for-focus --build .local/single-phone/peak-2311/v3
```
