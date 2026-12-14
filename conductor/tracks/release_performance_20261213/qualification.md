# Track 36 qualification on 14 December 2026

## Tested source

Signed checkpoint `43132f4097c2a44170e9cb0d88ec2bc587d66f2a` follows `58584fb8`. All builds used the same
checkout, Android SDK 37.1 compilation target and fixture source. The runtime
was an isolated Android 17 API 37.2 emulator. No physical phone, remote
provider or release signing identity was used. See the
[Track 33 device checks](../telecom_accounts_20261213/qualification.md#routing-and-accessibility-follow-up-on-14-december-2026)
for the separately exercised debug app.

| APK | Bytes | SHA-256 |
|---|---:|---|
| Baseline | 36,619,288 | `64464fd2daebd03cc19cb2c6c52f0733aae37234fa32ce9daf7a99e328601c9c` |
| Optimised | 5,523,927 | `ad3b7a1e73f44ba46378f150f5d8eda87aa54cbcb998f1a40474d86ceb063688` |
| Common runner | 51,042,049 | `81022d705d217ad5c91e08ba6233b6c15cde281b2a57897b527adf5637540392` |
| Unsigned pilot | 5,495,267 | `96d776b722ab577ae40211e78584362202fd594b03642c45dcaeaea893e2d333` |

The two benchmark APKs use `org.calltrack.community.dev.benchmark`.
Both signatures verified against the same test certificate. Neither APK
is debuggable or requests call-log, phone-state or calendar permissions.
Both passed the runtime attribution, licence inventory, ZIP and profile
checks. The baseline contained three DEX files and profile and metadata
of 11,883 and 684 bytes. The optimised package contained one DEX file and
9,803 and 1,235 bytes respectively. R8 and resource shrinking reduced
the benchmark APK size by 84.9%. Timing and memory remain unmeasured on
the required hardware.

## Reproduction

Use the [project environment](../telecom_accounts_20261213/qualification.md#build-and-identity).
For each build use `mode=false` then `mode=true`, retaining each APK and
the runner privately before switching modes. Confirm the dedicated emulator
is the only connected device before running connected tests.

```sh
./gradlew --dependency-verification=strict --offline -PoptimizedBenchmark="$mode" :app:verifyRuntimeAttribution :app:assembleBenchmark :macrobenchmark:assembleBenchmark
./gradlew --dependency-verification=strict --offline -PoptimizedBenchmark="$mode" :macrobenchmark:verifyBenchmark -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.dryRunMode.enable=true
```

Both final APKs passed all six dry-run cases with zero errors, failures or
skips. After an earlier baseline rehearsal, the final optimised build ran
first, then the final baseline. Each run used a fresh installation and
the same byte-identical runner. Both pairs matched the retained APKs.
The checks covered cold launch, scrolling and the 10,000-row Room preview
with both compilation settings. Each case yielded one trace and its expected
timing and memory fields. The guest had no test packages or synthetic
provider rows remaining at shutdown.

The private SHA-256 manifests cover each JUnit report, six trace files and
six metric messages. The baseline manifest digest is
`68a9fa1039a2e946b7f2676aa2dcd36f47268ff06ed7c76e21ee0543f6cede79`.
The optimised manifest digest is
`3256544f49429bcfef8cdea261b32a3b5265b1df416c6764ba82953c487c3075`.
The dry runs only exercise the harness. No performance comparison or
speedup follows from these single-iteration emulator results.

## Preserving update

The original benchmark fixture accepted an unknown operation as ordinary
history setup. A generic success result could therefore conceal a missing
check. The benchmark-only receiver now acknowledges the requested checkpoint
explicitly. It remains protected by `android.permission.DUMP`. No fixture
was added to the pilot.

On a fresh dedicated guest, confirm that the benchmark package is absent.
Install the baseline and use the following command with `step=seed`.
Force-stop the benchmark app, install the optimised APK over it with
`adb install -r`, then use `step=verify` and `step=reopen`, each after
a force-stop. Verify the installed base APK digest after each installation.
Require result code -1 and the requested step name as result data.

```sh
adb -s "$serial" shell am broadcast --include-stopped-packages --es checkpoint "$step" -n org.calltrack.community.dev.benchmark/com.markobl.calllogsync.slice.BenchmarkHistoryFixture
```

The baseline acknowledged `seed` and stored a fictional Room import
checkpoint and a paused version 2 route with review and held sources.
The optimised installation acknowledged `verify`. It recovered the import
period and phase, the same activation generation, sources, modes and binding.
WorkManager created and ran the production worker. It returned PAUSED with
zero deliveries and zero reviews. After another process restart, `reopen`
verified the stored status and route and import state again. Both installed
digests matched the table. The test package was removed.

## Checks on the final tree

```sh
./gradlew --dependency-verification=strict --offline --max-workers=1 -PoptimizedBenchmark=true detekt :app:lintDebug :app:lintBenchmark :app:testDebugUnitTest :app:verifyRoborazziDebug :app:assemblePilot :app:verifyRuntimeAttribution --continue
.venv/bin/python -m scripts.verify_pilot_apk app/build/outputs/apk/pilot/app-pilot-unsigned.apk --inspect-only
```

The parallel build failed in benchmark unit-test lint when the pilot KSP
output `AnnotationDao_Impl.kt` was absent during regeneration. After checking
the generated source, the serial run passed with the same tasks and strict
dependency verification. Lint reported zero errors, zero warnings and two
hints per variant. All 430 JVM tests in 75 suites passed without skips.
Formatting, detekt, screenshots and attribution passed. Gitleaks and
TruffleHog reported no secrets in this source change. The pilot passed
inspection only. Its signature and installed bytes have not been verified.

## Open hardware gate

Use the [paired protocol](spec.md#comparing-the-retained-runs) on one
dedicated Android 17 phone, with a private record of device identity, build
digests, fixture, orientation, charging and thermal conditions. Retain both
raw trace sets. Require eight repetitions per case and compilation mode
for each build before comparing cold-start medians, scroll frame overrun
P95, peak anonymous RSS and the 10,000-row preview. Keep the bounded reader
pending that evidence. A test-key update cannot establish a preserving update
under the intended pilot signing identity. The pilot remains uninstalled.

## Personal phone rehearsal on 14 December 2026

Signed source `e930079197145843dfdcdeca9e972356bb029d73` adds an app-only
path for the owner's single phone. The production and pilot source sets
are unchanged. See the [protocol](spec.md#personal-phone-comparison) and
[route recovery checks](../telecom_accounts_20261213/qualification.md#single-phone-rehearsal-on-14-december-2026).

| Benchmark build | SHA-256 | Frames in verify mode | Frames in profile mode |
|---|---|---:|---:|
| Baseline | `3017759fd2a5b45545de574f4a858b359341c603189aa3c6c60c6d6d21003a93` | 54 | 58 |
| Optimised | `3ea1436387281c87edc287966c1921ae5e98b1e4a37271dc0934dee30a2577d7` | 56 | 78 |

Both APKs passed signature, attribution, packaged profile, manifest and
installed digest checks. The first rehearsal yielded no usable frame
sample because the rows fitted on screen. A second exercise scrolled but
produced no valid sample under load. The final build limits the
viewport to 400 dp, scrolls for 2.5 seconds and requires ten or more
frames per trial. A one-use trial token identifies the in-memory sample.
An incomplete result cannot count as a successful run.

On Android 17 (API 37.2) the emulator completed one cold start, one 10,000-row
preview and one measured scroll per cell. ART reported the requested
compilation modes. The four samples reported zero dropped callbacks.
Both temporary installations were removed and their absence verified
before shutting down the guest. The retained private receipt in
`.local/single-phone/rehearsal-yfg748l_/receipt.json` has SHA-256
`82a57e628a362e3faa0829ff94c8783a6aec620b758a329a92810c3f86ce7bf8`.

The host suite passed 442 tests, including 13 single-phone guard tests.
The final strict offline builds, attribution, detekt, formatting and
benchmark lint passed. Lint reported zero errors, zero warnings and two
hints. Both staged source scans were clean.

ADB reported no physical device. Zero of 32 personal phone trials have
run. Emulator frame counts establish measurement coverage only. No
performance comparison or deployment decision follows from these samples.
The dedicated hardware and signing checks above remain open.

## Owner phone comparison on 14 December 2026

The [app-only procedure](spec.md#personal-phone-comparison) completed all
32 trials on one Android 17 USB phone between 22:13 and 22:16 AEST. The
command was `.venv/bin/python -m scripts.qualify_single_phone --phone`.
Both APKs matched the [rehearsal digests](#personal-phone-rehearsal-on-14-december-2026)
for signed source `e9300791`. The private receipt at
`.local/single-phone/usb-4647ik_z/receipt.json` has SHA-256
`98be25ec7a2ca2f10661acf6d6dd7e561da1d176766655f21ffeaf894e6a9cfd`.
[Track 33](../telecom_accounts_20261213/qualification.md#owner-phone-qualification-on-14-december-2026)
records the successful process recovery and existing installation checks.

Each row shows the median of eight trials. Start time is cold launch
TotalTime. Preview uses 10,000 fictional rows. Scroll is the median of the
individual window frame-overrun P95 values. Negative values are within the
frame budget. Memory is anonymous resident memory sampled after the scroll.

| Build | ART mode | Cold start (ms) | Preview (ms) | Scroll (ms) | Memory (MiB) |
|---|---|---:|---:|---:|---:|
| Baseline | Verify | 171 | 344.6 | −10.73 | 54.2 |
| Optimised | Verify | 137 | 289.3 | −11.32 | 93.4 |
| Baseline | Packaged profile | 140 | 349.0 | −11.88 | 58.3 |
| Optimised | Packaged profile | 109 | 283.6 | −12.14 | 93.7 |

Every trial's scroll P95 was within budget. The four cases each recorded
2,392 frames, with zero dropped callbacks across 9,568 frames. With the
packaged profile, median cold start improved by 31 ms (22.1%) and median
preview time improved by 65.3 ms (18.7%). Median anonymous memory increased
by 35.4 MiB (60.8%). Verify mode showed a 39.2 MiB increase. All 16
optimised readings were above all 16 baseline readings, ranging from
93.18 to 94.48 MiB versus 54.10 to 58.42 MiB.

### Memory finding and next check

The phone ran baseline first and optimised second. The test did not
control or independently log thermal state. Each trial started a new
process. A single sample per process cannot establish peak memory,
retained growth or cause. Keep this finding open for a matched trace
comparison before recommending the optimised build for deployment.

The earlier emulator profile rehearsal measured 74.86 MiB baseline and
67.61 MiB optimised. A separate diagnostic on the same private API 37.2
guest reversed the order with the exact APKs and speed-profile compilation.
It measured 67.91 MiB optimised and 74.73 MiB baseline. One sample per
build in each order provides a diagnostic only. The guest did not reproduce
the phone's increase. The reverse check also used package-scoped
`dumpsys meminfo --local -d` at launch, after scrolling and after five
seconds idle. Its private summary and six file digests are in
`.local/single-phone/diagnostic-2216/summary.json` with SHA-256
`9ea7da1c011403e5900f36b70d8a9f273f4c8bda3cea32908c7280985e892568`.
The temporary app was removed after each case and the guest shut down.

The personal phone run completes the app-only task. Keep the dedicated
trace comparison, peak-memory investigation and preserving update under
the intended signing identity open. No pilot was installed.

## Managed memory investigation on 14 December 2026

The 61% difference came from measuring the two builds on opposite
sides of the first garbage collection. We saw this timing in all three
counter trials and the independent stack trial per build on the owner
phone. The evidence explains this particular snapshot. It does not
establish why ART chose different collection times or rule out longer-term
retention.

### Reversing the build order

Before changing the fixture, we ran the exact [phone comparison](#owner-phone-comparison-on-14-december-2026)
APKs once each with their packaged profiles, optimised first. Anonymous
RSS after scrolling was 94.60 MiB optimised and 59.40 MiB baseline.
Package-scoped `dumpsys meminfo --local -d` recorded these private dirty
pages in KiB. These categories have different accounting from anonymous RSS.

| Build and heap | After launch | After scroll | Five seconds idle |
|---|---:|---:|---:|
| Baseline managed | 3,928 | 4,580 | 4,604 |
| Optimised managed | 2,848 | 41,192 | 41,224 |
| Baseline native | 8,304 | 10,712 | 10,504 |
| Optimised native | 8,312 | 15,356 | 15,372 |

The six app-scoped readbacks and both original installation comparisons
are covered by `.local/single-phone/profile-2220/summary.json`, SHA-256
`9333fe4d9ed1c084f98b8eb411d3fe067f4e5fbe553d5211a71f00a788cc324f`.
The difference persisted with the order reversed. The guest comparison
above cannot substitute for this phone measurement.

### Profiling the same workload

Signed source `f9ecb436` adds [opt-in profiling](spec.md#app-only-preview-profiling)
to the benchmark source set. The production and pilot sources are unchanged.
The profiler uses Android [runtime counters](https://developer.android.com/reference/android/os/Debug#getRuntimeStat(java.lang.String))
and [process CPU time](https://developer.android.com/reference/android/os/Process#getElapsedCpuTime()).
The first local static check rejected a forced collection. We removed that
call and measured two more previews in the same process. A guest preflight
also stopped on an unconfirmed notification denial and removed its test
copy. The final rehearsal verified denial on both builds. Normal unsampled
trials and both profiling modes passed on the private guest.

The median values below come from three counter-only processes per build.
They exclude the separate stack sampling run. Heap usage is measured in
MiB. Allocated and reclaimed bytes are approximate, cumulative ART counter
differences across each stated interval.

| Phone measurement | Baseline | Optimised |
|---|---:|---:|
| Managed allocation during the first 10,000-row preview | 35.89 | 35.86 |
| Anonymous RSS at the end of preview cancellation | 99.83 | 93.82 |
| Reclaimed from cancellation through scrolling | 42.43 | 0.00 |
| Managed heap used after scrolling | 6.27 | 47.49 |
| Anonymous RSS after scrolling | 58.40 | 93.88 |
| Reclaimed on the second preview | 0.00 | 44.07 |
| Anonymous RSS after the second preview | 101.03 | 93.21 |
| Anonymous RSS after the third preview and 500 ms idle | 140.91 | 132.79 |

The optimised build was already below baseline before scrolling and was
below baseline again after one more preview. The first preview allocated
almost the same amount in both builds. A late collection changes the
apparent winner. Both were above their initial levels after three previews.
A longer test across multiple collections is needed for a retention claim.
Keep the dedicated peak-memory comparison open. Leave the bounded reader,
production collection policy and release optimisation unchanged on this evidence.

The separate preview worker stack sample found 29 of 60 optimised samples
nearest `SqliteImportStore.kt:105`. All 29 showed a wait. Of 54 baseline
samples, 28 were nearest that line and 26 showed a wait. This is the
`runBlocking` boundary for the Room transaction. These samples cannot assign
database CPU or allocated bytes to the waiting line. The private report
includes sampled identity hashing and binding work. Do not compare
instrumented timing directly with the original benchmark.

### Profile receipts

Use the [profiling commands](spec.md#app-only-preview-profiling) with
`--build .local/single-phone/profile-2220/build`. The private
`.local/single-phone/profiles/` directories retain APKs, mappings,
counter and stack data, offline HTML and Markdown reports, and trace JSON.
The host validates the guest hashes before a phone install. The owner
report has four tables. Its six relative-time traces were checked against
the recorded RSS values. The reports contain no original app inventory.

| Item | SHA-256 |
|---|---|
| Baseline APK | `efae4253743452e10f0716f40a35fb71ab2863c7e6422e4ba9f00df52542c745` |
| Optimised APK | `c01216c2dc41757fa275ee6a3143643aa2b668b195c0eb32ced88ae8eb056527` |
| `guest-9raqqn2n/profile.json` | `2e01630ecefbbc26da249bde4a115e678bd65329b3de60d6f6e71d095c3891d3` |
| `phone-hx6xopwu/profile.json` | `a18a52c99937d26fc012fbf501fd429c156e6164e7de79a42eb9ac516c0366ba` |
| `phone-hx6xopwu/report.html` | `183f7d1d79ddfd171d17d7971645dcac1b9a8723d5dc344183a14100244c4aff` |

Both profiled builds passed paused route recovery. The original two
installations matched the earlier snapshot across all four temporary
phone removals, including the reverse-order diagnostic. The benchmark,
runner and pilot were absent at final readback. Only app-scoped data was
collected. No settings, grants or personal providers were changed.
