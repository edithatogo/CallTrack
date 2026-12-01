# Track 32 PR #186 hosted failure repair

Date: 1 December 2026 (Pacific/Auckland).
Inspected PR head: `affc7ebd4c71e2491709606a055a4e89a589eaec`.
Inspected main: `4d964fe16eb4fd29a174169e27fb08bff374ae8f`.
Remote lane: `track32/generic-launcher-shortcuts-20261201`.
Disposition: bounded repair; retain draft status and every qualification gate.

## Exact failure evidence and causes

- [Strict Compose run 46442400980, job 141930674139](https://github.com/edithatogo/CallTrack/actions/runs/46442400980/job/141930674139)
  stopped at `:ktlintCheck`: `LauncherShortcutNavigationTest.kt:155:17`,
  `Missing { ... } (standard:multiline-if-else)`. This was the required multiline
  conditional style rule, not a Kotlin compiler missing-brace diagnostic.
- [Hosted Android 17 run 46442401020, job 141930675068](https://github.com/edithatogo/CallTrack/actions/runs/46442401020/job/141930675068)
  stopped at `:app:testDebugUnitTest`: **274 tests, 49 failures**. All 49 XML
  failure records, including all three `LauncherShortcutActivityTest` cases,
  report the same package setup error: `Invalid taskAffinity name
  org.calltrack.community.dev.journal-shortcut` and `bad character '-'`.
  The test bodies never reached their assertions. This is an owned manifest
  defect, not a reason to bypass Robolectric manifest parsing or relax tests.
- The full XML reports came from artifact `android17-hosted-acceptance-1`,
  ID `15390876640`, SHA-256
  `45081c9490c4bc12ded5c327ed1f2454275aafdaeb2d4995d1648aeea49eaafb`.
  The [AOSP task-affinity parser](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/com/android/internal/pm/pkg/component/ComponentParseUtils.java)
  independently confirms that nonempty task affinities undergo compound-name
  validation. The exact hosted artifact establishes the failure on this head.

## Bounded correction and preserved contracts

1. Change the Journal task affinity from `${applicationId}.journal-shortcut`
   to `${applicationId}.journal_shortcut`. The application-relative, separate
   Journal task remains; the trampoline's empty affinity and both activities'
   export boundaries are unchanged.
2. Add braces around the existing lifecycle callback conditional. The condition,
   latch, timeout, cleanup and every Kotlin assertion remain unchanged.
3. Retain the existing exact metadata assertion with the corrected valid value,
   and add a host regression that expands the affinity for main, community and
   benchmark package identities, checks valid name characters and rejects the
   default application task affinity. This catches the malformed name without
   pretending to replace Android manifest parsing or native task-reuse tests.

No production activity logic, owner-lane source, shared Conductor record, CI,
dependency, signing configuration, accessibility or recovery gate is changed.
`LauncherShortcutActivityTest.kt` is unchanged; its three original cases remain
selected by the normal Android host suite.

## Focused local evidence

- Repository-local Python **3.15.2** passed `scripts/verify_python_runtime.py`
  in the isolated repair worktree based on the exact published head.
- The added affinity regression failed for all **three** package variants with
  the original manifest. After the correction, all **four** shortcut metadata
  tests passed:

  ```sh
  .venv/bin/python -m unittest discover -s tests -p test_launcher_shortcuts.py -v
  ```

- The changed Kotlin test passed repository-pinned **ktfmt 0.65.1**, using
  `--kotlinlang-style --dry-run --set-exit-if-changed`.
- Verified Gradle **9.9.3** distribution SHA-256 against the unchanged wrapper:
  `4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b`.
  Using that distribution with an isolated cache, the focused command below
  stopped during settings classpath resolution: no cached
  `com.android.tools:r8:9.5.33` is available for offline mode. Neither ktlint nor
  the Android unit-test task executed locally.

  ```sh
  gradle --offline --no-daemon --gradle-user-home <isolated-cache> \
    ktlintCheck :app:testDebugUnitTest \
    --tests com.markobl.calllogsync.slice.LauncherShortcutActivityTest
  ```

- No local Android SDK, ADB or dedicated emulator capability was established.
  No device, account, real caller data, or key was accessed.

## Hosted follow-through and integrator boundary

Publish only to PR #186's existing branch, using the inspected head as the
fast-forward parent. The [PR](https://github.com/edithatogo/CallTrack/pull/186)
must record the new exact head and its completed hosted runs, with local hook
results and any runner or owner limitation. Do not reuse the failed head's
results as repair acceptance and do not move the head just to record results.

The unchanged Strict Compose and Hosted Android 17 workflows remain the gates.
The full Android unit suite is required because the malformed manifest affected
49 cases, not only the three shortcut cases. Retain accessibility, screenshot,
recovery, security, cloud and release checks. The existing
[handoff](handoff.md#exact-selectors-and-remaining-acceptance) continues to define
the native shortcut class selector and its outstanding device matrix. Passing
a workflow does not imply that a class absent from its allowlist executed.

No merge is authorized in this lane. Shared CI selectors and any unavailable
runner remain concrete handoffs to the single integrator; do not alter them to
obtain a passing check.
