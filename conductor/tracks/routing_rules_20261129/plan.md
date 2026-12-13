# Plan: Reviewed routing and privacy rules

[Track 33](../telecom_accounts_20261213/index.md) will apply these rules to
reviewed account selections. Verify that changing a source invalidates the
review and that holding one account leaves the other approved routes and
their disclosure settings intact.

The bounded Android 17 development increment is qualified and merged. Track 31
remains `in_progress` with `production_adopted: false` until affected
physical/account routes and release gates are qualified. The technical
prerequisites remain the existing native routing writer and bounded journal
reader; the rules implementation does not require callback storage.

- [x] Define a bounded rules vocabulary and precedence against concrete workflows.
- [x] Qualify pure evaluation and preview contracts for overlap, ambiguous numbers,
  source/direction boundaries, saved timezones and caller-detail redaction.
- [x] Persist rules in existing Proto DataStore and bind them to explicit activation
  generations; native round-trip and invalid-version refusal passed.
- [x] Route through the existing durable writer. Host and native provider tests
  passed for exclusions, independent calendars, redacted intent ordering, stale
  ownership, retry and human-edit preservation.
- [x] Verify count-only preview, cancellation, activation, large-text/RTL, keyboard
  and permission/background invalidation on Android 17.
- [ ] Requalify affected physical/account routes and the signed release candidate,
  including controlled observation, before public promotion.

## Implementation and accepted evidence

The increment uses `RouteRules`, `RoutingPreview`, a screen-owned rules editor,
per-destination `RoutingPolicy` version 1 in the existing settings proto, and the
existing activation/scan/durable writer. It adds no library, permission, database,
network adapter or scheduler. Settings without a policy retain their legacy
behaviour and event fingerprints.

Accepted source `044590cf513fc9662348ac3406338bdc4a90101b` has tree
`c5cf5810b9ae2f11f4990e7bd855ba98a9c65fbf`. The
[hosted run](https://github.com/edithatogo/CallTrack/actions/runs/46291774771)
and its [retained artifact](https://github.com/edithatogo/CallTrack/actions/runs/46291774771/artifacts/15322872569)
qualify that exact source. The [native checkpoint](native-checkpoint.json)
records archive, build, schema, APK-receipt and native-receipt digests; all 288
expected input paths and hashes, including the complete keyset, were verified.
The actual synthetic CI checkout has the same complete tree as the accepted head.

Both debug APKs assembled, all 236 JVM tests passed with no failures, errors or
skips, and Android lint reported no issues. All 84 native method invocations
passed across settings (57), imports (15), recovery (10) and accessibility (2).
The five routing cases cover DataStore round-trip and invalid-version refusal,
preview invalidation on edits/pause/revocation, large-text/RTL/native keyboard
handling, explicit preview/Cancel/activation, and per-calendar provider filtering
with preserved redacted events on retry. The combined run also covers the
previously merged notes lifecycle, authored portability and callback journeys,
including preserving Room migration.

All 223 retained UI files, including 111 PNGs, passed complete-keyset, byte-length
and digest verification. Live review screenshots and refreshed native trees
agree: the selected calendar, rules, timezone and counts are present, and both
Cancel and Confirm are visible and enabled. Preview and Cancel write no events;
Cancel leaves the activation generation unchanged. Explicit confirmation starts
one new generation after historical rows, retains the reviewed caller-detail
rule and does not replay that history. All four suites verify fixture cleanup,
package removal and emulator restoration.

All 13 required context/app pairs passed, including strict Compose and all five
CodeQL language analyses; no inline review thread remained. Four benchmark
dry-run cases passed. These are execution checks, not physical-device timing
qualification. The artifact retains APK receipts rather than APK binaries; build
and native APK receipt bindings agree. All four retained Room schemas match the
tracked source bytes.

[PR #157](https://github.com/edithatogo/CallTrack/pull/157) merged normally under
branch protection at `2026-11-29T18:17:17Z` as
`8a22b1430ec3be6130ea29881af3c7b4c071c701`, preserving the complete accepted
tree. Its parents are actual main `d69ad8c6e94430286fa228d8a12cfe58b2dfde78`
and the qualified `044590` head. The protected sequence
**#158 → #159 → #162 → #157** is complete.

## Historical checkpoints and fixture corrections

A standalone Kotlin 2.4.21/JVM 11 compile and the pinned JDK 25 Java compiler with
`--release 11` previously passed 125 JUnit tests, including eight new rule/preview
contracts and three new durable-delivery regressions. The Java 21 test launcher
was a bounded host-test runtime, not Android acceptance. Source hashes, commands
and logs remain in the implementation branch's ignored `.local/rules/receipt.json`.
The two existing tests requiring Android-only classes were outside that standalone
harness and remained in the unchanged Gradle gate.

The native checkpoint preserves failed predecessors with their original scope.
Source `34862fff` passed its builds, lint, 235 JVM tests and 54 settings invocations
before the minimum-duration native text readback timed out. The correction
synchronized the Compose test clock while retaining native focus, IME, viewport
bounds and exact text assertions. That case passed on successor `667a1532` and
on the accepted source; the earlier explanation remains an inference rather
than proof of a production defect.

Source `667a1532` passed both APK builds, lint, 236 JVM tests and 55 settings
invocations, including the corrected notes lifecycle and routing keyboard case.
Its 288 immutable inputs and 121 UI files were verified. Strict CI passed on an
unchanged-source retry after a PR-base detekt plugin dependency could not resolve;
all five CodeQL analyses passed. The next routing journey could not find the app
Cancel action after its first enable tap. The retained preview showed the chosen
rule and count summary, with the enable button below the viewport. Its failure
screenshot was captured after the activity closed, so it did not establish the
live dialog state. No production, permission-prompt or dialog-layout cause was
established.

The accepted fixture keeps the activity open for failure capture, reveals and
settles the enable action, captures its ready state, makes one native tap and
awaits the tagged review message with the selected calendar. It then uses the
unchanged strict Cancel or Confirm helper. Classified diagnostics omit raw call
content, and capture errors preserve the original failure. All original outcome,
permission and no-history-replay assertions remain. No production logic, shared
native interaction guard, dependency or acceptance gate was changed by these
fixture corrections. Historical partial results are not counted as full native
acceptance; the accepted `044590` run supplies that proof separately.

## Remaining scope

Affected physical-device and real-account routes, signed-candidate reproduction
and controlled observation remain open. Prior signed-candidate qualification
does not transfer to this source. The separately authored callback
process-persistence test is outside the accepted `044590` source and did not
execute in this run; it requires its own combined qualification. Broader
Track 29 privacy work and Track 30 physical notification and timing
qualification also remain separate. The
[callback plan](../callback_workflow_20261129/plan.md) records its passed
emulator restart and crash-window recovery.

Technical track dependencies remain Tracks 23 and 25. Use the
[shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
for the integration sequence. Raw native logs remain in the linked Actions
artifact; this record does not claim production adoption or public-release
qualification.

## Synthetic qualification handoff — 2026-12-01

The [scoped host evidence packet](synthetic-qualification-20261201.md) records
57 passing synthetic JVM tests: 51 existing tests and six new composed
policy/privacy/recovery cases. No production defect was demonstrated or production
code changed in that increment. The later receiving result is recorded below.

### Review-dialog fixture follow-up

[Hosted run 46559006975](https://github.com/edithatogo/CallTrack/actions/runs/46559006975)
again could not find the Cancel action after the settings Apply touch. The
retained synthetic captures show that Apply required scrolling; the listener
did not observe a matching click event, which does not by itself establish
whether the touch or handler ran. Cleanup and package removal succeeded.

The receiving fixture now reveals Apply, requires its full bounds to remain
inside the viewport across an idle observation, and performs the original
single physical touch. If it fails, bounded geometry and click-event categories
are retained without user content. The cause of the earlier failure remains
unproven. The dialog, Cancel, activation, accessibility and recovery assertions
remain in hosted qualification.

[PR #184](https://github.com/edithatogo/CallTrack/pull/184) merged the six
follow-up tests after its [receiving run](https://github.com/edithatogo/CallTrack/actions/runs/46509620950)
passed. The subsequent
[combined main run](https://github.com/edithatogo/CallTrack/actions/runs/46756793470)
passed the existing native suites with the corrected dialog fixture. Affected
physical/account and signed-release acceptance remain open.

## Post-release selected-call route comparison (#208)

- [~] Candidate compares an explicitly reviewed, unchanged selected call with the
  same saved automatic activation observed before and after the local ledger
  read. Reuse the actual activation fence and `settings.policy(calendar).includes`
  rather than inventing a routing engine. Each current route is matched,
  excluded or paused, separately from its identity-matched historical local
  state. Unavailable/changed settings or source, excessive routes and duplicate
  matched records withhold comparison. Local record exclusions and truncation
  disclose incomplete evidence. Route ordinal is local-ID order, not provider
  identity or verified writability. Historical receipts outside current routes
  are counted separately; no local ID or caller identifier is presented.
  The actual selected-call identity and lifecycle rechecks are retained. No
  new permission, provider write, scheduling or route activation authority.
  Ten isolated reducer checks passed (Kotlin 1.9/JDK 21; policy/receipt doubles,
  exact candidate helper a58a4edd); new JUnit cases use actual activation rules
  and identity matching but full selected-runtime/Android tests remain pending.
- [ ] Qualify destination identity/name resolution, historical applied-policy
  provenance, full eligible/excluded denominator and independent remote readback.
  Current filter matches are not historical eligibility, sync, or delivery proof.

This is an independent sibling of the row-preview child, both dependent only on
#238's Journal overview and local evidence presentation. Receive the parent to
main first, then retarget and qualify each child; no merge into an unprotected
feature branch or scope expansion of the frozen signed release.

## Private pilot acceptance

- [~] Require explicit approval per review candidate. Recheck the call, generation, source, disclosure rules and bound destination. Test overlapping routes, stale and cancelled approval and restart with zero unauthorised writes.

See [pilot qualification](../telecom_accounts_20261213/qualification.md) for tested scope and remaining checks.
