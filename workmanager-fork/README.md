# Temporary WorkManager 2.12.0 source fork

This isolated integration is experimental until the independent source build,
Android 17 recovery and protected checks pass. Production call-history triggers
remain disabled. It addresses a WorkManager 2.12.0 reconciliation defect that
can reset unrelated scheduled work and adds a persistent retry when Android's
job inventory cannot be read. The retry has a 30-second minimum delay and a
60-second scheduling deadline; Android can still defer it for device or quota
restrictions. See [Track 32's evidence](../conductor/tracks/android17_frontier_20261130/workmanager-reconciliation-regression.md).

The upstream is Google AndroidX commit
`cbf5ea2a1e5a7e5999144c2cb7f170802046e1c9` and is licensed under the
[Apache License 2.0](LICENSE.txt). `source.patch` includes the runtime changes
and their upstream instrumentation controls. The two corrected source files
are in `../workmanager-source` and are compiled with CallTrack's JDK 25 and
`-Xlint:deprecation -Werror`; they are also available to source analysis.
The publisher metadata in `work-runtime-2.12.0.module.json` supplies the same
API, runtime dependencies and atomic-group constraints as WorkManager 2.12.0.
The checked-in file adds one final newline for the repository hook; Gradle
removes that newline and verifies the original publisher bytes before use.

Gradle resolves the original `work-runtime-2.12.0.aar` through the existing
strict dependency-verification policy. The fork task additionally checks that
AAR's SHA-256, the publisher metadata SHA-256, the exact compiled replacement
set and the resulting AAR SHA-256. All other publisher AAR entries, including
inspector and licence metadata, are retained. ZIP timestamps avoid the JDK's
timezone-dependent epoch sentinel. A project dependency supplies the
publisher's transitive graph; the app packages the generated AAR as a local file
dependency so Android's build tools include its classes in the APK. The build
fails configuration if the catalog version changes; future upgrades need a fresh
source and dependency review rather than silently using this fork with another
version.

Google's source build at this revision requires JDK 21. CallTrack continues to
build and run its gates on JDK 25. Independent reproduction of the compiled
classes, full graph parity and all applicable hosted and native gates remain
required before promotion. Android's scheduler can refuse a new persisted retry;
that error is surfaced and is not treated as a successful durable registration.

The [test-only Wi-Fi fixture patch](../conductor/tracks/android17_frontier_20261130/android17-network-test-fixture.patch)
is a separate Android 17 qualification aid. It waits for observable Wi-Fi state
instead of registering a callback after a transition may already have occurred.
It leaves the upstream network-constraint assertions unchanged and turns a
setup timeout into a test failure. It is not included in the application AAR or
in `source.patch`.
