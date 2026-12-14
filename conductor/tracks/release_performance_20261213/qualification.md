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

## Sustained preview memory on 14 December 2026

Signed host source `de13bac0` reused the exact [profiler builds](#profile-receipts)
from `f9ecb436` with ART speed-profile compilation. The [retention runner](spec.md#sustained-preview-retention)
used `.local/single-phone/profiles/phone-hx6xopwu` as its source. Both
APKs first completed a two-round guest rehearsal. The phone run took
place between 22:51 and 22:54 AEST with the optimised build first.

Each build ran for about a minute in one continuous process, with 12
rounds of three cancelled 10,000-row previews. Each produced 132
checkpoints, nine natural collections and about 1,310 MiB of managed
allocations across 360,000 fictional rows. No collection was forced.
These are cumulative allocation figures. The highest sampled anonymous
RSS was 262.61 MiB optimised and 275.34 MiB baseline.

### Does the initial 61% difference persist?

The first post-scroll sample again showed the difference. Baseline had
collected during scrolling and measured 59.36 MiB. Optimised had yet to
collect and measured 94.62 MiB. On round two both collected during
scrolling and measured 61.68 and 55.44 MiB respectively. Across twelve
rounds the post-scroll medians were 110.88 and 106.25 MiB. This same-process
workload differs from the [cold trials](#owner-phone-comparison-on-14-december-2026).

Each block contains four rounds. Take the first checkpoint after each
increase in the collection counter, including across rounds. The table
shows the minimum observed for each metric independently in MiB.

| Build | Previews | Samples | Managed heap | Native heap | Anonymous RSS |
|---|---|---:|---:|---:|---:|
| Optimised | 1–12 | 3 | 8.22 | 12.99 | 55.44 |
| Optimised | 13–24 | 3 | 9.87 | 13.41 | 60.11 |
| Optimised | 25–36 | 3 | 9.98 | 13.37 | 60.12 |
| Baseline | 1–12 | 4 | 6.36 | 12.58 | 59.36 |
| Baseline | 13–24 | 2 | 10.54 | 13.48 | 66.20 |
| Baseline | 25–36 | 3 | 10.43 | 13.46 | 66.27 |

Both builds rose initially. Between the last two blocks the optimised
RSS minimum rose 8 KiB and baseline rose 76 KiB. The optimised build
showed no sustained 61% excess in this test. Its first post-scroll
reading is sensitive to collection timing. Keep the production reader,
collection policy and build settings unchanged. One run per build cannot
exclude slower growth or measure the exact live heap. Dedicated traces
for both compilation modes, peak memory and the intended signing
identity update remain open.

### Retention receipts

Both builds passed paused recovery. Each removal left both existing
installations with the same version codes, names, APK hashes and
permission grants as before this test and the earlier profiler run.
The benchmark, runner and pilot were absent. The checks used no personal
history, private app databases, settings changes or system tracing.

Private paths below are relative to `.local/single-phone/profiles/retention/`.
The HTML chart and both app-only trace files were checked against the
recorded checkpoints. The traces omit the original installation inventory.

| Item | SHA-256 |
|---|---|
| `guest-qpao1iub/retention.json` | `fd271f5f5514850b5a88416ffe0174be97061d357d67bac49283cb36938b3e5f` |
| `phone-uiq5hnig/retention.json` | `3da6bb0ad15ba4e52b68a8e2c8a8a53f4f870a089a7d8d339b67c481021a5bd7` |
| `phone-uiq5hnig/report.html` | `916923a60dff7ece0bba6a7a76d41e1632c6117a8c8f2e0f97c035cf6664aa21` |
| `phone-uiq5hnig/baseline.trace.json` | `a55f777783041c8efabcec5e7ca7b75f122b31500eb81c7def24e6ab059d68f6` |
| `phone-uiq5hnig/optimised.trace.json` | `a6486e673aaff985011e28c5a68a3015cb4b45c7a644492066d04edd0be15bc1` |

## Process high-water measurement on 14 December 2026

Signed source `d2c81e1f` adds two benchmark-only measurements. The
synthetic activity reads its own `/proc/self/status` once after scrolling.
It returns anonymous RSS, current total RSS and the kernel high-water
mark for total RSS from process launch through the read. The last two
include file-backed and shared pages. [Linux documents these process counters](https://man7.org/linux/man-pages/man5/proc_pid_status.5.html)
as approximate. The high-water mark cannot locate the maximum within
launch, preview or scrolling, or establish the maximum anonymous RSS.
The dedicated phase traces remain open.

The runner checks that the three measurements are positive and ordered.
It rejects mixed old and new measurements in the same matrix. Earlier
five-field receipts remain readable. All new measurements are confined
to the synthetic build. No system tracing or extra permissions are needed.

### Emulator rehearsal

The final two test-signed APKs are retained privately in
`.local/single-phone/peak-2311/v3/{false,true}/app-benchmark.apk`.
Both passed `:app:verifyRuntimeAttribution :app:assembleBenchmark`
with strict offline dependency verification. A formatting failure and
an Android lint synthetic accessor error were fixed before the final
rehearsals. The final `detekt`, ktfmt, ktlint, debug and benchmark lint
checks passed. Both lint reports recorded zero errors, zero warnings and
two hints. All 463 host tests passed under repo-local Python 3.15.2.

All four cases produced the new counters and passed paused recovery.
The first full rehearsal recorded one dropped frame callback in the
optimised verify case during concurrent analysis. The same binaries
then completed a separate rehearsal after analysis with zero dropped
callbacks. Both receipts and all measurements were retained. Each
emulator case has one trial per rehearsal. Use the results only to
verify collection and cleanup.

| Item under `.local/single-phone/` | SHA-256 |
|---|---|
| Baseline APK | `ca4f91363a3056ceaceeaf8c63a8f2feba35697158c7a2108cb1656c18be02b3` |
| Optimised APK | `e96178037a5ab5ff3ab8a45020724690396f6795aeb5433bc9f4db8d1ad34a9d` |
| `rehearsal-uc0qyfrz/receipt.json` | `14a2cc2915853f0f6e1b4ff33b8511524e272b8288b84069720a80f66567730e` |
| `rehearsal-_1dyz_nx/receipt.json` | `0205f5b5358a46af0d7a104d384df4f75724c9ef07ecb4c003abfba7c82231fa` |

### Phone preflight

One authorised USB phone was connected. The initial preflight confirmed
that both original installations matched the previous retention receipt,
and that the benchmark, runner and pilot were absent. The phone locked
before installation. The follow-up preflight after the final rehearsal
also reported a locked device through the end of the bounded wait.
No APK was installed on the phone. No new hardware peak result is available.
Leave the [earlier sustained comparison](#sustained-preview-memory-on-14-december-2026)
intact. Its sampling points cannot supply the missing high-water values.

## Unlocked phone and window focus on 14 December 2026

The owner unlocked the phone. At 23:28 AEST the prior original package
snapshots matched and all temporary packages and the pilot were absent.
The first baseline preview timed out. A diagnostic run found that the
test process survived the timeout with the owner session still unlocked.
An app-only window check found the preview resumed and visible on display
zero, with `mHasWindowFocus=false` throughout the observed interval.
The graphics service reported just five frames. The activity requires
focus to start its scroll and at least ten valid frame callbacks for a
sample. A separate 150-second wait on the test launcher never found
focus, including after requesting the existing test activity come forward.
The checks did not establish what held focus.

No valid hardware trial was recorded. The optimised APK was never
installed on the phone during this attempt. Every temporary baseline
installation was removed by verified digest, including the app-window
diagnostic. Both original installations still matched the earlier
[retention receipt](#retention-receipts) by APK and split hashes,
versions and recorded grants. A final independent inventory confirmed
the same state and absence of the benchmark, runner and pilot.
No personal app database or provider was opened. No settings changed.

Signed host source `f6019925` adds the optional
[focus preflight](spec.md#window-focus-before-sampling) without changing
either APK or any timing threshold. On the private Android 17 guest
an initial run after boot stopped at the notification denial check
and verified cleanup. A subsequent run verified explicit denial, waited
for the launcher to gain focus, stopped it before compilation and
completed all four cases with 474 frames and zero dropped callbacks.
Both builds passed paused recovery and were removed. The guest was
stopped. Ruff checks and all 467 host tests passed. The 32 hardware
trials remain open. Preserve the earlier measurements independently.

Private evidence is under `.local/single-phone/`. Partial receipts describe
verified removal with the overall run incomplete. The app-only window
diagnostic has a separate log.

| Evidence | SHA-256 |
|---|---|
| `usb-ruxw56nm/receipt.json` | `1525474fa6a36bd42e1118482db1dbbbebeda3045608050e8a67c5bfd1f0d6a5` |
| `usb-u6ct0nbu/receipt.json` | `85a91cbb18f527470bc896b784ad4d7eca7fc85a022fb5250fcc592ececeeb38` |
| `peak-2311/v3/focus.log` | `a6160b7eb788a2e06c0ba542bbd67dcf93d8140866626aeecac55f4aa5ee080e` |
| `usb-uuuej786/receipt.json` | `dcd2e3e0da26535c1d68560ff2e5b9a6f689395dc1bc5bb0efc3941bb396baf5` |
| `rehearsal-ev7jihzr/receipt.json` | `5590464648cbcdc823ce1fe3878bd52b5b23e8a5e83936c5c1c190d41e1ae3db` |
| `rehearsal-itzfc0wx/receipt.json` | `cdcd8c634d696a24327f5fc9d0af9aa4ba772691ee73e4ffad0726df89106bf0` |

## Phone high-water results on 14 December 2026

From 23:39:00 to 23:41:45 AEST the owner phone completed all 32
trials. The owner started from the unlocked home screen. The runner
at `f6019925` verified the [rehearsed APKs from `d2c81e1f`](#emulator-rehearsal)
and used the [focus preflight](spec.md#window-focus-before-sampling).
Both untimed launches acquired focus and exited before seeding and
compilation. The earlier [incomplete attempts](#unlocked-phone-and-window-focus-on-14-december-2026)
contributed no samples.

```sh
.venv/bin/python -u -m scripts.qualify_single_phone --phone --wait-for-focus --build .local/single-phone/peak-2311/v3
```

Each case comprised eight cold starts, each with one 10,000-row fictional
preview and a completed scroll. The table reports medians in milliseconds
and MiB. Scroll is the median of the per-trial frame-overrun P95 values.
Anonymous and total RSS are readings after scrolling. High water is the
process's approximate maximum total RSS from launch to that reading.

| Build | ART mode | Cold ms | Preview ms | Scroll ms | Anonymous | Total | High water | High-water range |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| Baseline | Verify | 168.0 | 354.14 | −10.99 | 54.26 | 166.96 | 212.39 | 211.81–219.05 |
| Optimised | Verify | 132.5 | 280.77 | −11.39 | 51.87 | 145.16 | 189.47 | 188.73–196.09 |
| Baseline | Packaged profile | 142.5 | 365.40 | −12.00 | 58.30 | 179.53 | 224.37 | 223.39–224.91 |
| Optimised | Packaged profile | 112.0 | 315.56 | −12.15 | 52.56 | 148.20 | 193.16 | 192.66–193.81 |

The optimised median high-water mark was 10.8% lower under verification
and 13.9% lower with the packaged profile. In both modes every optimised
high-water reading was below every baseline reading. With the profile,
cold launch took 21.4% less time and preview took 13.6% less time. Every
trial's P95 was within budget. The runner measured 2,392 frames per case,
9,568 overall, and recorded no dropped callbacks.

The [earlier 60.8% increase](#owner-phone-comparison-on-14-december-2026)
concerned anonymous memory at a single point. That increase did not recur
here. The profiled optimised reading was 9.8% lower at that point. Preserve
the earlier result and [collection timing evidence](#managed-memory-investigation-on-14-december-2026).
This run used different benchmark binaries and did not isolate garbage
collection timing. The baseline ran first. Thermal conditions and competing
workloads were uncontrolled. Keep the optimisation for further testing.
Dedicated phase traces and the intended signing identity update remain open.

Both [route and recovery checks](../telecom_accounts_20261213/qualification.md#phone-recovery-during-high-water-trials-on-14-december-2026)
passed. Private files are under `.local/single-phone/usb-h7jee_xx/`.
The offline report contains the aggregate results and every measured trial.
The package inventory stays in the private receipt.

| Item | SHA-256 |
|---|---|
| `receipt.json` | `5ed454c887896a37ca96933f28f85769ac8d1f387229d52579a1c5b8b4e48ec6` |
| `report.html` | `cb6f46ad557ca2bd2d76ba99a4782f8071e95e34ccc2ee71f2428ac7ed6d75cf` |
| `report.md` | `3e2d4e4606686643bbdfac8b65e7e969a2f694f90d903a7fef135625d84e6912` |
| `memory.svg` | `dde13c007d8d1d2dbf7442121952c5c1e3648387ee263f19d32aca65e18357fc` |
| `memory.png` | `bd8d73b7ffa3edd865948f5247b8a4b829d4a65b6c415c7545f89a7d3ab22074` |

## Signed pilot update on 15 December 2026

Signed source `a3031f29` integrates the redesigned app with main
`5d9d5013` and the Gradle 9.9.4 repair `e015c3ea`. Strict assembly,
runtime attribution, formatting, detekt, lint and all 434 JVM tests
passed. Eleven of those cases checked screenshots. All 21 selected
instrumentation tests passed on the isolated Android 17 guest and
the two test packages were removed. The main-based Gradle repair
passed 425 JVM and 18 selected device tests separately.

The two optimised, non-debuggable APKs use `org.calltrack.community.dev.pilot`.
Both passed profile, notice, capability, signing and alignment checks.
The local pilot certificate matched the retained pilot certificate from
13 December. That earlier draft used a different package name. The
update below starts with the same-package build from the main-based
repair. It cannot migrate the different package.

| Pilot version | Source | Signed APK SHA-256 |
|---|---|---|
| 14 | `e015c3ea` | `dd01dfe54182598dd8bb43808ea6309e759aaf27a775aabb5b36c3fac87ee454` |
| 15 | `a3031f29` | `d1bd3f37d7c2fe57601ee7e4583f7fc84b0b5d891c5bc41c795b01a929f95f1d` |

On the guest, version 14 started with the optional widget count off.
Turning it on persisted through process termination. An in-place update
to 15 retained this choice on a cold start. Review notifications stayed
off and automatic logging stayed inactive. A separate fresh version 15
install showed no selected calendar, both preferences off and automatic
logging off. Each installed APK matched the signed bytes and version,
with no sensitive permission granted. This exercises a real preference
update. Separate benchmark evidence covers Room and worker recovery.
No personal data, live account migration or release installation was used.

### Redesigned benchmark rehearsal

The baseline and optimised benchmark variants built at `64ec76f5`
precede the pilot-only version override. SHA-256 values were
`8550c4ace1cb3bb186ff6f6a804a11d78a1a3710f0e3ec791db59ae525dcf791`
and `4ff5942b54d32aa66c7569e94dc329a054a6d8f4c33be52a2479c708b3948eb1`.
Each passed one cold trial per ART mode, paused restart, profiling
and two sustained retention rounds on the guest. The guest verified
removal after both builds. The owner's protected inventory matched
before rehearsal. The USB transport was absent afterwards. These
runs provide no redesigned phone timings or dedicated hardware traces.
