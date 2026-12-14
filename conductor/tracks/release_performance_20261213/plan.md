# Track 36 — Performance and release optimisation

- [~] Measure and optimise the separate pilot.
- [~] Bind attribution to resolved runtime artifacts. Compare eight paired cold starts and scrolls, memory and import with matching fixtures and hardware. Check minified installs, profiles, resource shrinking, Room, Hilt, serialization, WorkManager, preserving upgrades and recovery. Keep bounded reads unless Paging demonstrates a measurable advantage.
- [x] Record the tested scope, results and remaining limitations.

## 14 December 2026 checkpoint

See [local results for `43132f40`](qualification.md) and the open hardware gate.

- [x] Verify attribution and packaged licences for both builds, the runner identity and the profiles. Inspect the separate unsigned pilot.
- [x] Rehearse the baseline and optimised cold start, scroll and synthetic preview with both compilation settings on Android 17.
- [x] Verify a test-key update, Room import checkpoint, serialised paused routing state and WorkManager result across process restart.
- [x] Rehearse the [personal phone comparison](spec.md#personal-phone-comparison) for both verified builds and both ART modes, including process exits, synthetic preview and removal.
- [x] Collect eight app-only trials per build and ART mode on the owner's phone. Verify the existing packages before and after, then report these measurements separately from the trace comparison. See [phone comparison for `e9300791`](qualification.md#owner-phone-comparison-on-14-december-2026).
- [x] Investigate the [higher anonymous memory on the phone](qualification.md#managed-memory-investigation-on-14-december-2026) with matched launch, preview, scroll and repeat measurements. Rehearse the benchmark-only profiler and verify the two original installations after cleanup. Signed source `f9ecb436`.
- [x] Measure [sustained preview memory](qualification.md#sustained-preview-memory-on-14-december-2026) across multiple natural collections in one continuous process per build. Verify both original installations after cleanup. Signed host source `de13bac0`.
- [x] Add benchmark-only [process high-water measurements](qualification.md#process-high-water-measurement-on-14-december-2026) and rehearse both builds in both modes on the isolated guest. Signed source `d2c81e1f`.
- [x] Collect eight high-water readings per case on the unlocked owner phone. All 32 [phone trials](qualification.md#phone-high-water-results-on-14-december-2026) passed with the rehearsed focus preflight at `f6019925` and benchmark builds from `d2c81e1f`.
- [ ] Record eight repetitions per case on the same dedicated phone for each build, retain the raw measurements and traces, and compare matched results. Check peak memory separately from post-scroll and retention readings.
- [x] Qualify the [preserving update under the intended pilot signing identity](qualification.md#signed-pilot-update-on-15-december-2026) on the isolated Android 17 emulator. Keep phone deployment separate.

See [pilot qualification](../telecom_accounts_20261213/qualification.md) for the baseline and packaging checks.
