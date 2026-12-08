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
