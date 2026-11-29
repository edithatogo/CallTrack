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

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
for accepted PR/CI source revisions. Retain generated native evidence in Actions,
including the five newly registered settings journeys. Do not duplicate raw logs
or inherit release qualification from the preceding signed candidate.
