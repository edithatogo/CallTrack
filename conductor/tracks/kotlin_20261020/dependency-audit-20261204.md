# Android dependency audit, 4 December 2026

## Current disposition — 6 December 2026

[PR #202](https://github.com/edithatogo/CallTrack/pull/202) remains a draft.
Kotlin 2.5.0 is a proposed compiler update; main retains the qualified 2.4.21
compiler. The compatible KSP, Roborazzi and Hilt increments have been received
separately in PRs [#210](https://github.com/edithatogo/CallTrack/pull/210),
[#213](https://github.com/edithatogo/CallTrack/pull/213) and
[#214](https://github.com/edithatogo/CallTrack/pull/214). The independently
qualified Compose update merged in
[#216](https://github.com/edithatogo/CallTrack/pull/216) as `b9af5513`.

The [retained CodeQL failure](https://github.com/edithatogo/CallTrack/actions/runs/47368605483)
shows CodeQL 2.27.6 rejecting Kotlin 2.5.0. Keep the strict freshness audit and
all protected security and Android acceptance gates. Reassess the compiler at
the next CodeQL bundle release, at the maintenance review no later than
13 December 2026, and before any promotion. The exact receiving candidate must
pass CodeQL and the existing qualification checks; earlier native results do
not establish acceptance of a later merge.

The conflict reconciliation receives main `5bd2565` into candidate `9cc9d123`.
The candidate XML already contains all 1,428 main components and 2,516 artifact
identities with identical checksums and provenance attributes. Retaining its
exact bytes preserves both parents: 1,513 components and 2,666 artifacts, with
no generated or changed trust entries. Namespace, policy configuration and
duplicate-identity checks passed, as did the existing preservation validator,
15 trust/issue-mapping regressions, Conductor integrity and the scoped pre-commit
and pre-push hooks, including host regressions, on repo-local Python 3.15.2.
This is merge-preservation evidence, not a fresh canonical download, Android
build, emulator run or CodeQL pass.

Receiving Compose main `b9af5513` into `0e9c793e` required retaining the proposed
Kotlin version and rejecting Git's local XML auto-merge: it repeated 53
Compose components and 87 artifacts, and the existing trust validator rejected
the duplicate identities. Neither parent contained those duplicates. The
resolution retains the exact candidate XML,
including all 1,481 main components and 2,603 artifacts with identical checksums
and provenance. Its 1,513 components and 2,666 artifacts remain unchanged. The
same preservation, trust/issue-mapping, Conductor and hook checks passed on the
repo-local Python 3.15.2 interpreter. This receiving merge adds no new checksum
or native qualification; the CodeQL hold remains.

## Historical qualification

The results below describe the original 4 December qualification. They do not
qualify later dependency-metadata repairs or the current receiving tree.

The [post-merge version audit](https://github.com/edithatogo/CallTrack/actions/runs/47356415991)
found newly published versions after the preceding candidate was qualified. This
increment proposed updating the Kotlin compiler to 2.5.0, the Android Compose BOM
to 2026.12.00, Hilt to 2.61, KSP to 2.3.15 and Roborazzi to 1.81.0. Unused
declarations for the retired multiplatform prototype are removed; the
Android-only scope is unchanged.

Hilt 2.61's processor initially rejected Kotlin 2.5 metadata. Its published
compiler depends on an older `kotlin-metadata-jvm`; the Hilt processor
configurations now resolve the reader matching the selected Kotlin compiler.
This applies only to annotation processing. The [Dagger maintainer's guidance](https://github.com/google/dagger/issues/5001)
describes this unshaded dependency and version alignment. The existing strict
warnings and version checks remain enabled.

The verification policy preserves every previously approved entry and adds 193
artifacts. `scripts/audit_room3_metadata.py` checked the additions against
canonical repository bytes; the local receipt is bound to the prior and new
policy. This is checksum evidence, not a signature or a release approval.

The candidate passed `ktlintCheck`, `detekt`, strict `lintDebug`, all 380 debug
unit tests, the existing Roborazzi baselines, debug and release assembly, and
324 host tests. A source-bound Android 17 emulator run passed the recovery
journey, including process restoration, permission review and fixture cleanup;
the dedicated accessibility journey passed on the same APKs. Phone and
expanded-window checks also passed for Journal, notes, the widget and shortcuts,
including large-text and keyboard accessibility. The later KSP patch produced
identical app and instrumentation APK hashes, so those native results remain
applicable. Hosted checks remain separate acceptance gates.
This work does not alter or publish the selected signed release candidate.

## Analysis-only compatibility experiment — 6 December 2026

Owner requests a bounded Kotlin 2.5 compatibility exception. The diagnostic
workflow `.github/workflows/kotlin-codeql-compatibility.yml` is scoped to PR
#202, expires on 13 December 2026 UTC, and verifies the publisher's exact
Java-only CodeQL 2.27.6 bundle digest. It attempts to extract the identical
candidate source with the supported Kotlin 2.4.21 compiler, undoing only the
2.5-specific Hilt metadata-reader force for that analysis checkout. The Gradle
verification metadata remains unchanged. Production CI continues to compile
Kotlin 2.5.0; the experiment neither publishes SARIF to GitHub code scanning nor
changes its default setup or required contexts. It retains the exact revision,
profile diff, tool identity, SARIF and extracted source coverage; missing
production files fail the experiment. A pass would still not establish 2.5
compiler/plugin semantic equivalence or justify silently accepting the
protected check. Review results and residual coverage risk before changing
branch protection or switching to advanced setup. No exception has been
activated and no new qualification result is claimed at publication.

## Verified compatibility result and managed-profile candidate — 6 December 2026

The [independent run](https://github.com/edithatogo/CallTrack/actions/runs/47645058087)
on PR head `6d161de74523a94b363f348a44eaa86bf8fd89bd`, checkout
`441e625894ed34587aa2b7bb921c19093a19bc12`, completed. The downloaded
[artifact 15985273933](https://github.com/edithatogo/CallTrack/actions/runs/47645058087/artifacts/15985273933)
matched GitHub SHA-256
`9f6a9e1856e52a950ba508f257bdaf348e37327e09652f41c33891dc12921c07`.
The extracted-element coverage query observed 153/153 tracked production
Java/Kotlin sources and no missing other tracked app/benchmark files. The
built-in CodeQL count was 309/328, a distinct denominator. SARIF contained
zero results and no error/warning-level tool execution notifications. This
qualifies the prior analysis-only profile on that checkout, not Kotlin 2.5
extractor semantics or the current head.

The [managed failure](https://github.com/edithatogo/CallTrack/actions/runs/47645053253/job/146067955805)
shows action 4.39.5 / CLI 2.27.6, steady-state default setup and initialization
markers. Its native Gradle autobuilder requests testClasses, uses JDK 21 and
passes `-Dorg.gradle.dependency.verification=off` itself. The independent
checksum-pinned diagnostic therefore remains necessary; it runs with the
repository's normal verification policy. Do not emulate the managed
autobuilder's verification disablement in application builds.

The owner requested a narrowly scoped compatibility exception. The candidate
selects the already tested 2.4.21 catalog version only in the observed exact
GitHub-managed action context, or the separate pinned diagnostic job, in
edithatogo/CallTrack. Normal CI and the catalog retain 2.5.0. Gradle 9.9.3
[default catalog import](https://github.com/gradle/gradle/blob/v9.9.3/subprojects/core/src/main/java/org/gradle/configuration/BuildTreePreparingProjectsPreparer.java)
appends the TOML to the existing version builder, whose explicit version
wins. No source file is rewritten, no CodeQL rule or required status is
suppressed, and no administrator configuration is changed. The Hilt force is
conditional on actual 2.5.0; the analysis task includes the tested variants.
The profile logs its compiler and expires after 13 December UTC. An unknown
action version uses the normal compiler (and will fail if still unsupported);
the diagnostic separately asserts both catalog selections and every tracked
Java/Kotlin source without modifying the checkout. This profile must pass
both managed and independent analysis, production Kotlin 2.5 checks and
all required native acceptance before merge. The two compiler versions
remain distinct; source coverage does not prove compiler/plugin semantic
equivalence. Reassess at any extractor update and before expiry. No
production promotion or security exception activation on main is claimed.

### Managed action update — 11 December 2026

The [new managed run](https://github.com/edithatogo/CallTrack/actions/runs/48726467812/job/149785068297)
used CodeQL action 4.39.6 with CLI 2.27.6. Its earlier WorkManager AAR
fingerprint error was resolved, exposing the existing Kotlin 2.5 extractor
incompatibility because the guard recognized only action 4.39.5. Extend the
same expiring, analysis-only profile to the observed 4.39.6 action. The
independent diagnostic now exercises that exact managed selection and an
unrecognized-version control, in addition to its production and diagnostic
catalog checks. Keep the 13 December UTC expiry, source coverage, SARIF,
dependency verification and required managed analysis unchanged. Fresh hosted
managed and independent passes are required before accepting this update.

## Managed compatibility qualification and receiving-main continuity

The [managed run](https://github.com/edithatogo/CallTrack/actions/runs/47647027766/job/146074199773)
on `e5ac2f0f` logged the 2.4.21 analysis compiler twice, completed its
build and uploaded results successfully. The protected CodeQL aggregate
reported no new alerts. The [independent run](https://github.com/edithatogo/CallTrack/actions/runs/47647030752)
also passed; [artifact 15986529279](https://github.com/edithatogo/CallTrack/actions/runs/47647030752/artifacts/15986529279)
matched the provider's SHA-256
`6eb49aab974ede767892492d7110a73156b0ddf3a44463d1c162fda902c81be7`.
Its profile identifies checkout `8cc10590deb37624c716788bd45364d95abae281`.
The catalog logs independently confirm 2.5.0 ordinary and 2.4.21 analysis;
153/153 production files and every other tracked app/benchmark source
were extracted. SARIF has zero results and no warning/error notifications.
These are prior-head qualification results, not acceptance of this new tree.

Receive accepted main `cd500eb9e2d768039d48bd218f68d9c026f17737` from #218 without changing
any dependency-catalog or verification-metadata bytes. Extend the pinned
diagnostic to all PRs targeting main and pushes to main, with read-only
permissions and no PR-number exception. The receipt records event and actual
checkout; subsequent diagnostic runs fail on any SARIF finding or
warning/error notification until independently reviewed. Retain the existing
managed required checks and the 13 December expiry. No direct Kotlin 2.5
extractor semantics are claimed. Require both scans and native 2.5 acceptance
for the receiving head; after integration inspect the receiving-main
diagnostic. The diagnostic check is not currently a GitHub branch-protection
context; explicitly verify it on every proposed merge while the exception
exists. An administrator can add it as a required context before promotion
if available. Do not silently accept failed or missing diagnostic evidence.

## Diagnostic runtime-policy correction — 6 December 2026

Prior head `7ad3f22e` passed all 13 required contexts, both native recovery
suites and the independent compatibility diagnostic. Receiving head
`27c495a6` incorporates #221's restored offline scanning; both exact-event
offline scans, managed Java/Kotlin analysis, lifecycle/callback and
[diagnostic 47651717094](https://github.com/edithatogo/CallTrack/actions/runs/47651717094)
passed at review. The previous diagnostic used the hosted image's global
Python for its evidence and acceptance scripts, contrary to repository
runtime policy. Do not treat that interpreter as qualified.

Address the review by selecting `.python-version` through the existing
pinned setup action, creating the repository-local environment, invoking
`verify_python_runtime.py` before diagnostic acceptance and retaining the
actual runtime JSON with the other artifacts. Both diagnostic heredocs
now explicitly use `.venv/bin/python`. Two focused regressions ran RED
against the exact prior workflow blob `39ffbb5e` and GREEN after correction
on available local Python 3.13.5 (static workflow-contract tests only;
the selected 3.15.2 and complete hosted qualification remain necessary).
No compiler profile, expiry, extraction coverage, SARIF finding checks,
dependency trust entries or other gates changed. Require the current
head's new independent diagnostic and all protected checks before merging.

## Maven Central rate-limit mitigation — 7 December 2026

The first receiving diagnostic [run 47658007304](https://github.com/edithatogo/CallTrack/actions/runs/47658007304/job/146108838643)
on #220 failed during catalog configuration, before extraction, with Maven
Central HTTP 429 for the pinned Kotlin serialization POM. A targeted retry
was requested, independently of this change. The existing verified-dependency
artifact cache is reused by the diagnostic on its exact key, restore only,
without metadata or task outputs, fallback keys or PR cache writes.
Gradle's checked-in verification remains authoritative. Catalog checks use
a fixed two-mode shell helper; only a failed Maven Central GET with HTTP 429
is eligible for one 15-second retry. Verification/checksum errors are not
eligible; a failed second attempt fails the job. Each attempt log is retained,
and a success log exists only after the actual catalog assertion succeeds.
Extraction, database creation, analysis, coverage, SARIF and native checks
are not retried or waived by the helper. The compiler profile and expiry
remain unchanged.

Five focused shell-wrapper fault-injection tests ran RED before the helper
existed and GREEN afterward on available Python 3.13.5. Bash syntax passed.
These are bounded host tests with a fake Gradle process, not actual Gradle
or CodeQL qualification. Require the selected-runtime hosted suite, both
actual compiler selections, independent diagnostic and all existing checks
on the receiving revision. No speed or rate-limit resolution is claimed
until observed. Coordinate the independent change with Renovate #226 if
its action-pin updates receive main first.

### Rate-limit mitigation qualification

The corrected [diagnostic 47660016273](https://github.com/edithatogo/CallTrack/actions/runs/47660016273/job/146115280894)
on `252ff870` restored the same exact main dependency cache key and
completed both catalog checks on their first attempts. Independently
downloaded [artifact 15993095083](https://github.com/edithatogo/CallTrack/actions/runs/47660016273/artifacts/15993095083)
matches SHA-256 `9dfdb55a9e0123dcec94d221170811369d8e1e6799977d1f896c1c07bbac18dc`.
Its profile binds checkout `0d7aa6171ef53feb8751fc4090485c577e0c50d9`;
verified repo-local Python 3.15.2, 153/153 production sources, no missing
other tracked sources, zero findings and warning/error notifications.
Both attempt and successful catalog logs are retained. This qualifies
cache restoration and the ordinary hosted path; the retry branch has
focused fault-injection evidence, not an observed hosted 429 recovery.

Workflow lint passed following removal of the unused variable. The
separate [Scorecard check](https://github.com/edithatogo/CallTrack/actions/runs/47660016281/job/146115174802)
failed on GitHub's ListStatuses HTTP 502, not a reported vulnerability.
Preserve the failure history and run receiving-head qualification rather
than retrying the stale head. Receive the independently merged #224 Rust
prototype patch at `b31738006dc86b7671dc338a71710672044a9810` without changing the rate-limit helper,
regression tests, compiler profile or verification metadata.
