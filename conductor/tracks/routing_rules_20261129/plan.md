# Plan: Reviewed routing and privacy rules

Implementation in progress under the owner-approved parallel sequence. The
technical prerequisites are the existing native routing writer and bounded
journal reader; this implementation does not require callback storage.

- [x] Define a bounded rules vocabulary and precedence against concrete workflows.
- [x] Qualify pure evaluation and preview contracts for overlap, ambiguous numbers,
  source/direction boundaries, saved timezones and caller-detail redaction.
- [~] Persist rules in existing Proto DataStore and bind them to explicit activation
  generations; native round-trip and invalid-version tests are authored.
- [~] Route through the existing durable writer. Host tests pass for exclusions,
  redacted intent ordering, stale ownership, retry and human-edit preservation;
  native provider tests are authored and wired into the settings suite.
- [~] Verify count-only preview, cancellation, activation, large-text/RTL, keyboard
  and permission/background invalidation on Android 17. Authored tests are not
  accepted native results.
- [ ] Requalify affected physical/account routes and the signed release candidate
  before public promotion.

## Implementation and evidence

The increment uses `RouteRules`, `RoutingPreview`, a screen-owned rules editor,
per-destination `RoutingPolicy` version 1 in the existing settings proto, and the
existing activation/scan/durable writer. It adds no library, permission, database,
network adapter or scheduler. Settings without a policy retain their legacy
behaviour and event fingerprints.

A fresh Kotlin 2.4.21/JVM 11 compile and the pinned JDK 25 Java compiler with
`--release 11` passed 125 JUnit tests, including eight new rule/preview contracts
and three new durable-delivery regressions. The Java 21 test launcher is a bounded
host-test runtime; it does not establish Android build, DataStore or UI acceptance.
Source hashes, commands and logs are retained in the branch's ignored
`.local/rules/receipt.json`. The two existing tests requiring Android-only classes
are outside this standalone core harness and remain in the unchanged Gradle gate.

The [native checkpoint](native-checkpoint.json) retains the exact source, artifact
digest and partial results for `cbf9da3a`: 195 JVM tests, lint and both APKs pass;
all 245 immutable build inputs and 78 screenshot/tree files were verified. Both
new rules state tests and all nine annotation tests pass before the panel test
fails while locating a field after IME resize. The actual capture shows a normal
keyboard and a field below the resized viewport. The corrected fixture waits for
focus and the IME, re-scrolls with bounded attempts, and checks full stable bounds
before the existing native text action. All original behavioral assertions remain.
This is partial evidence, not accepted native qualification for the corrected head.

The final candidate integrates notes, annotation portability and callbacks so the
combined native harness qualifies their shared navigation and migration together.
The merge sequence is PR #158, PR #159, PR #162, then PR #157; technical track
dependencies remain Tracks 23 and 25. Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
for accepted PR/CI source revisions. Raw native logs remain in Actions artifacts;
preceding signed-candidate qualification does not transfer to this source.
