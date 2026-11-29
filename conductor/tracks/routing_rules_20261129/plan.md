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

The [native checkpoint](native-checkpoint.json) retains source-bound partial
results and their failed predecessors. Source `667a1532` passed both APK builds,
lint and all 236 JVM tests; all 288 immutable inputs and 121 UI files were
verified. Strict CI passed on its unchanged-source retry after the PR-base
detekt plugin could not resolve; all five CodeQL languages passed.

The settings suite completed 55 method executions, including the corrected
notes lifecycle and routing minimum-duration keyboard/large-text/RTL case.
The earlier Compose-clock synchronization correction therefore passed. The next
routing journey failed to find the app Cancel action after its first enable tap.
The retained preview showed the chosen rule and count summary, with the enable
button below the viewport. Its failure screenshot was captured after the activity
closed, so it cannot establish the missing live dialog state. No production,
permission-prompt or dialog-layout cause is established.

The next fixture keeps the activity open during failure capture, reveals and
settles the enable action, captures its ready state, makes one native tap and
awaits the tagged review message with the selected calendar. Only then does it
use the unchanged strict Cancel or Confirm helper. Classified diagnostics report
preview/enable/activation state without raw call content. Original failures are
preserved if evidence capture also fails. The zero-write, generation, new-period,
caller-detail and no-history-replay assertions all remain. No production code,
shared native interaction guard, build dependency or acceptance gate changes.
This partial run is not full native acceptance; the corrected review boundary
and remaining suites require a fresh run of the exact combined source.

The final candidate integrates notes, annotation portability and callbacks so the
combined native harness qualifies their shared navigation and migration together.
PR #158, PR #159 and PR #162 have merged with their accepted content trees.
PR #157 is the remaining combined candidate; technical track dependencies remain
Tracks 23 and 25. Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
for accepted PR/CI source revisions. Raw native logs remain in Actions artifacts;
preceding signed-candidate qualification does not transfer to this source.
