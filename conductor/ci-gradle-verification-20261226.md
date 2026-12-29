<!-- SPDX-License-Identifier: Apache-2.0 -->

# Restore verified Gradle inputs

## Receiving evidence for PR 266

[Engineering maintenance #207](https://github.com/edithatogo/CallTrack/issues/207)
owns the follow-up. [PR 265](https://github.com/edithatogo/CallTrack/pull/265)
landed the Gradle update grouping and build observation. [PR 266](https://github.com/edithatogo/CallTrack/pull/266)
merged into `main` on 29 December 2026 at 13:04:15 UTC. The
[final PR head](https://github.com/edithatogo/CallTrack/commit/4fd0ca45b5414d1bd728f6a5c8777a00334aa5f3)
and [merge commit](https://github.com/edithatogo/CallTrack/commit/9046086afd7071b4efda49e5cd1588b540c68b64)
share Git tree `d6ec3ef2b7148ab13ddd57724c3c235ecdb427b1`.

The six Activity 1.13.1 verification entries, matching runtime attribution,
catalog regression and [pinned Robolectric mirror](ci-maven-mirror-20261201.md#android-17-sdk-29-december-2026)
passed the [strict build](https://github.com/edithatogo/CallTrack/actions/runs/52516237401).
The [Android 17 UI and benchmark run](https://github.com/edithatogo/CallTrack/actions/runs/52516237294)
passed on API 37. The host suite passed all 480 tests. This satisfies the
hosted build and emulator work requested in the earlier notes below.
[Track 5 release acceptance](tracks/release_20261020/verification.md#active-release-gates)
and physical-device qualification remain separate.

At 12:36 UTC, 19 check runs had passed on the head, covering 14 of the 15
required checks. The [compiler experiment](https://github.com/edithatogo/CallTrack/actions/runs/52516237275)
passed. The [managed run](https://github.com/edithatogo/CallTrack/actions/runs/52516230423)
reported Actions, Python, Rust and Swift only. No separate
`Analyze (java-kotlin)` result appeared on the head or the merge commit.
The merge does not establish that this check passed.

On the merge commit, the [build](https://github.com/edithatogo/CallTrack/actions/runs/52526619330)
and [compiler experiment](https://github.com/edithatogo/CallTrack/actions/runs/52526619280)
passed. The [weekly Android dependency audit](https://github.com/edithatogo/CallTrack/actions/runs/52526619370/job/162509214809)
failed and its follow-up job was skipped. Track these outcomes separately
in the [Track 6 plan](tracks/kotlin_20261020/plan.md#engineering-maintenance-29-december-2026).
The dated notes below retain the evidence available at each attempt.

## Integration update, 28 December 2026

[PR 263](https://github.com/edithatogo/CallTrack/pull/263) restored the
verified build declarations on `main`. This proposal keeps that PR's shared
Go version for actionlint. The remaining changes isolate future updates in
Renovate, test the declared inputs and narrow the conflict observer to build
qualification. Reverting them preserves the build declarations from PR 263.

## Build decision, 26 December 2026

[PR 260](https://github.com/edithatogo/CallTrack/pull/260) updated seven Gradle
versions alongside Python. The Gradle trust policy did not change. Both the
[Compose build](https://github.com/edithatogo/CallTrack/actions/runs/51918502679)
and the [Gradle dependency submission](https://github.com/edithatogo/CallTrack/actions/runs/51945851142)
rejected the OpenRewrite 7.41.0 plugin marker. A cold Gradle 9.9.4 run of
`./gradlew help` on JDK 21 reproduced the rejection at `ffc3a245`. The same
command passed on the exact preceding build at `d0218402`.

The [trust procedure](../qualification/release/trust/README.md) requires origin,
licence and resolution evidence before changing the allow-list. The official
[plugin marker](https://plugins.gradle.org/m2/org/openrewrite/rewrite/org.openrewrite.rewrite.gradle.plugin/7.39.0/org.openrewrite.rewrite.gradle.plugin-7.39.0.pom)
matches the approved checksum. Neither Maven repository used by the standalone
audit returned that marker for 7.41.0. The Plugin Portal returned the new
marker but the policy has no approved checksum for it. Approving a cache or
disabling metadata checks would discard this control.

Keep Python 3.15.3. Restore only the Gradle coordinates to their last approved
versions. Preserve the app's dependency roles, variant restrictions, existing
trust policy, licensing records and all other build settings. This work
qualifies no device, APK, deployment or release.

| Input | Restored | Pending qualification |
| --- | --- | --- |
| OpenRewrite plugin | 7.39.0 | 7.41.0 |
| KSP | 2.3.15 | 2.3.16 |
| Roborazzi | 1.81.0 | 1.82.0 |
| Protobuf | 4.37.0 | 4.37.1 |
| JavaParser | 3.28.2 | 3.29.0 |
| Tink, compile only | 1.23.0 | 1.24.0 |
| Error Prone annotations, compile only | 2.52.0 | 2.54.0 |

## Acceptance and next update

The Python qualification job now reports missing plugin markers, metadata
and direct artifacts for these inputs. It complements strict Gradle resolution.
Allow Renovate to propose these updates in a separate group with automatic
merge disabled. Override the shared group slug as well as its display name
to prevent unrelated updates from sharing the branch.

All 18 restored files matched existing SHA-256 entries when fetched from
Maven Central or the Gradle Plugin Portal. Each restored version was the
highest stable version of that coordinate in the existing policy. With Python
3.15.3 unchanged, `./gradlew --dependency-verification=strict help` passed
on Linux with JDK 21 and again offline with JDK 25. These checks cover build
configuration. Android compilation and emulator acceptance remain separate.

Renovate 45.47.1 validated the configuration. With the shared preset at
[`06834ec4`](https://github.com/edithatogo/renovate-config/commit/06834ec4663fde05d6062ecf0fc934385b02a5e9),
the Gradle parser and package rules isolated all ten intended dependencies
in 50 test cases. The remaining 420 cases retained their earlier behaviour.

In isolated copies the regression test rejected each of the seven unqualified
version changes, deletion of any of the 18 matching entries, four changes
to the compile-only declarations and four regressions in the Renovate rule.
Both unchanged controls passed. To repeat the policy tests, run
`.venv/bin/python -m unittest discover -s tests -p test_gradle_verification_policy.py`.

For the next update, compare the resolved graph and licences, verify the
proposed checksums against upstream publications, and qualify the Linux and
macOS classifiers. Include the new evidence and declarations in the same
change. Run the strict build and applicable Android suites. Reconsider the
group restriction once updates routinely include verified metadata.

## Activity verification, 29 December 2026

[PR 264](https://github.com/edithatogo/CallTrack/pull/264) selected AndroidX
Activity 1.13.1. The [hosted build](https://github.com/edithatogo/CallTrack/actions/runs/52469638330)
stopped before the Android tests because all three module entries were missing.

For activity, activity-compose and activity-ktx, I checked the module, AAR and
POM bytes for 1.13.0 and 1.13.1 against the SHA-256 files in
[Google Maven](https://dl.google.com/dl/android/maven2/androidx/activity/).
The published module metadata also bound each AAR to its digest. The Apache
2.0 declarations and embedded notices matched the prior version. The module
dependencies outside the Activity group were unchanged. The policy adds the
six module and AAR digests after a second download and retains the old entries.

The catalog regression test reported all six missing files before the change.
It now checks the Activity family and the existing Renovate rule that requires
manual integration. The five policy tests and 479 host tests passed. A strict
hosted build and an Android 17 run are still required. This host lacks an
Android emulator. The analysis compiler deadline remains unchanged.

### Matching runtime notices

The [next hosted build](https://github.com/edithatogo/CallTrack/actions/runs/52472805113/job/162328279747)
reached `:app:verifyRuntimeAttribution`. The runtime table still named
1.13.0. I checked the three new source archives against Google Maven's
SHA-256 publications and verified the retained licence bytes against both
the AARs and source archives. All six notices matched. The KTX archive
remains metadata-only. The source inventory records the new AAR, source
and POM hashes. Historical audit records are unchanged.

The host regression reproduced the stale coordinates on `63202643`. It now
uses the release bundle attribution check and compares the Activity assets
with the catalog and the reviewed AAR hashes. Gradle still checks the
resolved release graph separately.
