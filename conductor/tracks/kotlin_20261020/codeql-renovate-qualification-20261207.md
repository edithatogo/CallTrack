# Renovate release age and Kotlin CodeQL qualification

## Current containment

On 7 December 2026, Merget merged [#226](https://github.com/edithatogo/CallTrack/pull/226)
while its `renovate/stability-days` status was pending. Merget's autonomous mode
was observing GitHub's required checks, which did not include that status. The
CallTrack Merget queue is paused and GitHub native auto-merge is disabled while
the replacement guard is qualified. Existing required checks, the CodeQL
ruleset, accessibility and recovery acceptance remain unchanged.

The repository's Renovate configuration disables platform auto-merge, including
the inherited package-rule override. Renovate-controlled auto-merge retains the
three-day release-age check. This setting does not by itself constrain Merget.

## Proposed guard and activation

The trusted-default-branch guard supplies a `renovate/stability-days` check run
for ordinary PRs and requires the latest native status on a Renovate PR or a
Renovate-authored head commit to be a success from `renovate[bot]`. A separate status-event wakeup reruns
a waiting guard after the trusted bot reports success. Both workflows check out
only `main`, never PR code. Missing, pending, failed, or untrusted statuses block.

An [isolated test](https://github.com/edithatogo/CallTrack/pull/229) established
that a pending same-named commit status blocked an app-pinned required check,
success cleared it, and a later pending status blocked it again. The test also
showed that a same-named status on a synthetic merge commit changes GitHub's
evaluation. Therefore activation requires native readback confirming the guard
and Renovate status are evaluated on the PR head; a proxy status on a merge or
batch commit is not sufficient evidence.

GitHub now blocks `pull_request_target` by default on public repositories. Do
not require this guard until its trusted, read-only workflow has a narrowly scoped
Actions event policy and an actual successful PR run. Then add the new check to
the existing branch protection without removing any required context. Verify a
real Renovate PR remains blocked for missing or pending status and clears only
after its trusted success; verify ordinary PRs and Merget's landing path as well.
Keep the queue paused if any of those conditions has not been demonstrated.

## CodeQL

The latest stable CodeQL bundle at qualification was 2.27.6 and its managed
analysis still selects Kotlin 2.4.21; production uses Kotlin 2.5.0. The official
7 December CodeQL nightly lists Kotlin 2.5.0. Its SHA-256-verified Linux
[qualification run](https://github.com/edithatogo/CallTrack/actions/runs/47827295288)
observed all 309 tracked app and benchmark source files, but failed with 54
extractor errors, including 28 in production files, and the existing test-fixture
[alert #46](https://github.com/edithatogo/CallTrack/security/code-scanning/46).
Observed files alone do not establish complete extraction. The nightly is not
qualified and does not replace the required CodeQL checks or their compatibility
profile. The attempted macOS trace failed before compilation with `Bad CPU type
in executable`; it is not analysis evidence. Promote a stable CodeQL bundle only
after its Kotlin 2.5 extraction, full source coverage and existing protected
checks pass, and retire the temporary profile at that point.

## Receiving state — 8 December 2026

The trusted guard is now an app-pinned required context on `main`, alongside
the existing checks. Ordinary PRs have passed it, and strict branch protection
still applies to administrators. A real Renovate PR's pending-to-success
transition remains to be observed; the earlier synthetic status test does not
replace that evidence.

The owner selected normal protected GitHub merges and requested removal of
Merget. Its queue is paused, but the installation is still present: the current
CLI token cannot manage the app installation. Do not treat the optional Merget
check as a required gate or claim removal before native readback.

## Kotlin 2.5 extractor diagnostic — 8 December 2026

The latest published stable CodeQL bundle remains 2.27.6. A supplementary
[8 December nightly run](https://github.com/edithatogo/CallTrack/actions/runs/48103649070)
used Kotlin 2.5.0 and CodeQL `2.27.7+202612071454` on merge candidate
`b872fb746dcfc77722204bfc9c8d0c34f07b34d4` (PR head `ac05d99f`). It observed
all 311 tracked Java and Kotlin files and found no security alerts, but reported
55 extraction errors, including 28 in production files. This is a failed
qualification, not complete extraction.

The retained diagnostic identifies unrecognised `IrRichFunctionReferenceImpl`
and `IrRichPropertyReferenceImpl` expressions. The
[upstream extractor](https://github.com/github/codeql/blob/2d0d1eeebc2a2d67f4dfa5d22e8c79990ca01010/java/kotlin-extractor/src/main/kotlin/KotlinFileExtractor.kt)
handles the older reference nodes but not these newer nodes. The run's
`extraction-diagnostics.csv` SHA-256 is
`08ad8c395e28641d84fbecdd14fc101f3410d4ad375c6a782c0be0a653312c5a`;
`summary.json` is `5779a72a8f80718b0d3860d793d910b5bb07d4c3260525c83aaf251e5847e85a`.
The temporary nightly workflow was used only for the diagnostic and was not
promoted to managed analysis.

The obsolete pre-Android-29 test-fixture shell path was removed for the active
Android 17-only scope; the scoped provider permissions and deletion checks
remain. This removes the fixture's cleartext-storage finding without a
suppression. Local build, unit tests and lint passed on `ac05d99f`. The local
Android 17 lifecycle attempt timed out during activity launch under heavy host
load; fixture cleanup and package removal were verified. It is not a recovery
pass. The hosted recovery and accessibility gates remain required.

Keep the analysis-only Kotlin 2.4.21 profile and its 13 December UTC expiry.
After a stable extractor supports the rich reference nodes, rerun the full
tracked-source and zero-diagnostic qualification with production Kotlin 2.5.0,
then verify GitHub's managed analysis before retiring the profile. Do not
substitute a nightly or treat file observation alone as a pass.

## Reassessment checkpoint — 12 December 2026

A 12 December 2026 check of `github/codeql-cli-binaries` confirmed that the
latest official stable CodeQL CLI release remains `v2.27.6` (published
`2026-11-24T11:06:05Z`). Because no stable extractor with Kotlin 2.5.0 rich
reference support has been released before the 13 December 2026 UTC review
gate, this bounded increment extends the analysis-only Kotlin `2.4.21`
compatibility profile expiry from `2026-12-13` to `2026-12-27` UTC while
retaining production Kotlin `2.5.0`, strict SARIF/source-coverage validation,
managed CodeQL checks, and [PR #237](https://github.com/edithatogo/CallTrack/pull/237)
as the compiler-aligned fallback contingency.

The merged workflow update in #245 left a separate 13 December deadline in
Gradle. Both now read the [same UTC date](../../../gradle/codeql-compatibility-expiry.txt).
The [diagnostic for the updated PR](https://github.com/edithatogo/CallTrack/actions/runs/48966264308)
at `d28ecfb1` covered 166/166 production files. Independent verification of
the seven profile digests and SARIF found no missing files, findings, warnings
or validation errors. The diagnostic remains separate from managed analysis.

## Merget removal — 12 December 2026

The owner's installed GitHub Apps list initially included MergetAI. The
repository-scoped API request was denied. A later native check found that
the former installation URL returned 404 and MergetAI was absent from both
pages of the refreshed list. This verifies removal without attributing it
to the denied request. The app's earlier action-required result remained
attached to `d28ecfb1`. Normal protected GitHub merges and the original 14
required checks remain in place.

## Security settings and privacy follow-up

On 12 December 2026 the owner assigned CallTrack security settings to the
[Track 32 integrator](../android17_frontier_20261130/handoff.md).
GitHub reported extended CodeQL analysis for local and remote threats.
The [CodeQL rule](https://github.com/edithatogo/CallTrack/rules/27936995)
blocks all severities for both security and other alerts on main. A
[second rule](https://github.com/edithatogo/CallTrack/rules/29360896)
requires the GitHub Actions checks for offline security, Scorecard and
Kotlin compatibility on an up-to-date branch. Both rules are active with
no bypass actors. The combined set has 17 distinct required checks.

External fork workflows require approval for every contributor. GitHub
Actions requires full commit pins. The 17 allowed references include the
shared actions' dependencies. Check the exact new references when updating
actions. The default token is read-only and cannot approve pull requests.
Secret scanning, push protection and Dependabot security updates are enabled.
Generic secret patterns and validity checks still read as disabled.
The owner requested signed commits on main after #244 merges.

The [separate sensitive scan](https://github.com/edithatogo/CallTrack/actions/runs/48971069014)
failed on `9f5e932d`. The pinned scanner reproduced its report locally.
Main at `aad934c1` had the same 1,185 matches by file, entity, matched
value and frequency. The one hit in the 113 changed files was an existing
emulator fixture moving from line 25 to 26. Both scans excluded seven
binary files. These results include Android logs, test fixtures and numeric
timings. They do not establish that every historical record is safe to share.
The owner directed separate follow-up for the full-tree scan. Preserve
the original evidence, review historical matches and binary coverage, and
keep the PR privacy and secret checks enforced. No matches were suppressed.

## Conflict observer and privacy review — 13 December 2026

The [Track 32 integrator](../android17_frontier_20261130/handoff.md) owns
the observer workflow and this review on
`codex/observer-privacy-review-20261213` in
`/Users/doughnut/.codex/worktrees/8158/calltrack`. The scope covers the
read-only GitHub observer, an offline review of reported matches and the
seven skipped files at `c0dd4cd8`. Verify the signed change through the
protected checks. Leave #242, #247, the release and physical devices intact.

### Observer trigger

GitHub reported startup failure on the last 50 direct PR events sampled
on 13 December, including [the #246 edit](https://github.com/edithatogo/CallTrack/actions/runs/48986081178).
No job started for that edit. [Completed CI](https://github.com/edithatogo/CallTrack/actions/runs/48986123531)
successfully woke the observer for the same head and base. Its report
recorded the draft hold.

The caller now matches the [reviewed central template](https://github.com/edithatogo/repository-standards/blob/3992143597183b232fa9f3ab74c5750543e73adc/scripts/merge_conflict_enroll.py)
with the existing source pin and main branch. It runs on completed workflows,
main pushes, scheduled checks and manual dispatch. A PR metadata change with
no CI activity may wait for the next scheduled run. The observer still has
read-only access to contents and pull requests. The separate Renovate guard,
required checks, source verification and merge rules are unchanged.

### Sensitive scan review

The pinned recognizers reproduced all 1,185 matches in 28 files at
`c0dd4cd8`. The review grouped masked contexts, checked their source
locations and reconciled counts by file, line and detector. All affected
files and the seven binary files were identical on `ad9ee028`.

| Source of matches | Count | Review |
|---|---:|---|
| Android diagnostics and timing fields | 1,089 | Timestamps, elapsed time, scheduler identifiers and dump values |
| Android component names | 16 | WorkManager service names in scheduler output |
| Controlled emulator examples | 55 | Synthetic calls, fixtures and test instructions |
| Other test literals | 18 | Routing, callback and working hours examples |
| Technical and licence references | 7 | Tool coordinates, build and release metadata, issue reference and licence address |

The six PNG test baselines contained only image header, pixel and end chunks
with valid checksums. Visual inspection showed test controls, dates and
empty states. Tesseract 5.5.5 text extraction followed by the same recognizers
returned no matches. The Gradle wrapper JAR passed ZIP integrity checks and
matched the upstream SHA-256 for Gradle 9.9.2, 9.9.3 and 9.9.4.

The review found no evidence of personal identifiers in these matches.
The full sensitive profile still reports them. No exclusions, altered
evidence or changes to the privacy gate were applied. This review covers
the identified matches and skipped files at the stated revisions only.

## Compiler compatibility review, 29 December 2026

[PR 266](https://github.com/edithatogo/CallTrack/actions/runs/52471482990)
stopped at the shared 27 December deadline. The latest stable release is
[2.27.7](https://github.com/github/codeql-cli-binaries/releases/tag/v2.27.7),
published on 14 December. The [managed build with this release](https://github.com/edithatogo/CallTrack/actions/runs/49436057841/job/152173210964)
rejected Kotlin 2.5.0. The [26 December compatibility run](https://github.com/edithatogo/CallTrack/actions/runs/51918492860)
passed at `d0218402`. The app sources, compiler versions, compatibility
workflow and profile selection at `a1159da3` match that run. The catalog
change since then is Activity 1.13.1.

Keep Kotlin 2.5.0 for production and renew the existing analysis-only 2.4.21
profile for one review interval through 10 January 2027 UTC. The same file
sets the inclusive deadline in both checks. Require new hosted results on
this revision. Reassess when stable support changes or by the deadline,
whichever comes first. The version checks and development release guard
remain in force.
