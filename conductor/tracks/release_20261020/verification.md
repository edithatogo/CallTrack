# Verification and readiness boundary

## Active release gates

Use the [D01–D09 requirements](requirements.md) and [release runbook](../../../RELEASING.md)
for the full acceptance criteria. Select the exact release candidate and bind the
source, artifacts, licences, trust evidence and independent reproduction to it.
Record production identity and key custody, supported install/upgrade and recovery,
and the corresponding-source and distribution-channel evidence. Use the existing
physical-call, account-calendar and seven-day observation protocols. Review the
remaining privacy, platform support and accessibility criteria before closing the
track.

## Partial physical Android 17 session — 2026-12-12

The frozen signed `c2219dd1` (`v0.1.0`) APK
(`2ff002382429a1d83be8babfc3f1c46eaa5c62a4d094a1b7bda53ca0934d063c`, owner
signer `8afa1f6256d889f24e63233c8e982980c152cc690ba49fc873df63d46839c669`) was
updated in place on a physical Android 17 (SDK 37.2, `arm64-v8a`) handset,
preserving existing call-log, phone-state, and calendar permissions as well as
the selected dedicated Google test calendar and paused automatic logging state.

- **Passed:**
  - **Track 30** physical callback notification delivery, tap-through navigation,
    notification dismissal, and confirmation cleanup (1s after due time, no
    number or annotation link).
  - **PC03** missed incoming carrier call (`0s`, 1-minute visual marker,
    `Private`/`Free`, zero attendees) verified locally and remotely in the
    dedicated Google test calendar.
  - **PC07** remote description edit preserved after CallTrack reconciliation
    (`Existing calendar content verified; no event was created.`), zero
    duplicates.
  - **PC08** remote event deletion preserved after CallTrack reconciliation
    (`Existing calendar content verified; no event was created.`), no automatic
    recreation.
  - **PC09** reopen and refresh duplicate protection (`Review count in that
    attempt: 0`), edited event retained once and deleted event stayed absent.
- **Partial:** **PC02** (`0s` unanswered outgoing call delivered locally and
  remotely; `>0s` completed outgoing call remains open).
- **Still open:** **PC01** (answered incoming `>0s` call), **PC02** (`>0s`
  completed outgoing call), **PC04–PC06**, third-party app calls, Outlook/DAVx5
  remote readback, and the seven-day observation window (`0/7` intervals).

Automatic logging was paused at the end of the session; private receipts are
retained under `.local/release-evidence/physical-session-20261212/`.

## Draft candidate reconciliation — 2026-12-08 UTC

The unpublished GitHub draft for `v0.1.0` now targets the selected source commit
`c2219dd1f3a4d6ca2f66c1821f1a0be795b02e8a`. Its signed APK, corresponding-source
archive and checksum file were downloaded from the draft and verified. The APK
SHA-256 is `2ff002382429a1d83be8babfc3f1c46eaa5c62a4d094a1b7bda53ca0934d063c`;
its signer matches the owner certificate recorded below. The source archive
SHA-256 is `433a6d0cc180f393989d529752b670e9792293afde8e3ac222b43683745373e6`
and its `SOURCE_REVISION.txt` names the same commit. The earlier `a2c7a8a2`
draft assets and metadata were downloaded and checksum-verified before replacement
and are retained in the private `calltrack-draft-reconcile-20261208.v0tU39`
evidence directory.

This readback does not qualify physical calls, physical reminders, Outlook or
DAVx5 cloud delivery, or the observation window. The physical retest remains
deferred, zero observation intervals are accepted, and the release is unpublished.

## Release evidence handoff — 2026-12-01

The [bounded readback and remaining-gates handoff](handoff-20261201.md) records
fresh checks of the existing draft metadata, the downloaded cold-Linux evidence
and unsigned APK, and the distinct `4d964fe1` source inventory. Exact results are
in [the evidence packet](readback-20261201.json). No release asset was changed,
no new Android build or signing occurred, and device/account/observation gates
remain open. Earlier source-bound receipts retain their original scope.

## Local signed candidate and hosted reproduction — 2026-12-04

The local signed candidate is bound to source commit
`c2219dd1f3a4d6ca2f66c1821f1a0be795b02e8a`. The hosted cold-Linux
reproduction succeeded in [run 47125897611](https://github.com/edithatogo/CallTrack/actions/runs/47125897611)
and published the `cold-linux-release-evidence` Actions artifact. Its unsigned
APK SHA-256 is
`3c09d45408e4362cd9bc3fa743d89d1d6b17430a080bd1d6814eea2182d8a33f`, matching
the two clean macOS builds. Each macOS build and the cold-Linux run passed 358
release unit tests. The source-and-notices archive SHA-256 is
`433a6d0cc180f393989d529752b670e9792293afde8e3ac222b43683745373e6` (1,284
files, including 105 runtime source records); archive readback and repeatability
passed. These receipts do not establish independent dependency-from-source
rebuild, and this candidate is not release-ready.

The owner-signed local APK SHA-256 is
`2ff002382429a1d83be8babfc3f1c46eaa5c62a4d094a1b7bda53ca0934d063c`; its
certificate fingerprint is
`8afa1f6256d889f24e63233c8e982980c152cc690ba49fc873df63d46839c669`. The
signing check matched all 201 ZIP payload entries to the reproduced unsigned
APK. The signed APK passed 16 KiB alignment and v2/v3 signature verification.
The corresponding-source archive identifies the same Git revision, and the
staged release checksums cover both files.

The exact signed APK was exercised on the dedicated Android 17 emulator with
one simulated missed carrier call. The one-minute marker matched the Google
Calendar server event at second precision, had no attendees, and produced one
remote event. Force-stop and manual replay retained the same event, and the
Journal displayed the simulated missed call. The fixture call and calendar row
were removed from Android. Google independently returned the same server event
as cancelled, with no active event in its original time window.

On a separate clean Android 17 emulator, the exact signed APK started with
call-history, calendar and notification access denied. Two hardware Tab presses
focused Saved annotations and then Call journal. After opting into notifications,
one synthetic callback with no number survived a guest reboot. Android posted
one generic notification one second after its due time, before CallTrack reopened.
Tapping it opened the saved callback queue and dismissed the notification. The
test removed the callback through the confirmation screen. Call-history and
calendar access stayed denied.

The [hosted UI suite](https://github.com/edithatogo/CallTrack/actions/runs/46756793470),
[lifecycle recovery](https://github.com/edithatogo/CallTrack/actions/runs/46756792958)
and [callback crash windows](https://github.com/edithatogo/CallTrack/actions/runs/46756792905)
passed at the same source commit using development builds. The signed APK's
missed-call and reminder journeys provide separate emulator evidence. Its initial
accessibility smoke check showed TalkBack focus on the main title and Journal
Back control and accepted two Switch Access key assignments. The later signed
rehearsal completes manual emulator qualification below.

At this 4 December checkpoint the unpublished 0.1.0 GitHub draft was still bound
to `a2c7a8a2650134c7bb45311efbdd477f22e69a8d`. The later draft reconciliation
above records the replacement and readback.
[Earlier draft checkpoint](#current-signed-draft--2026-11-30) · [Observation and release handoff](seven-day-observation.md#release-handoff)

## Signed Android 17 rehearsal — 2026-12-04

The frozen `c2219dd1` APK passed the rehearsal on a disposable Android 17
arm64 guest with 16 KiB pages. The same signed bytes, owner certificate,
Mac and Linux reproduction, simulated Google Calendar and reminder reboot
evidence apply.

| Case | Observed result |
|---|---|
| Fresh signed install | Android Package Installer installed the matching APK. First launch had denied runtime access, no selected destination, paused logging and an empty delivery review. |
| Manual accessibility | Keyboard Tab, Shift+Tab and Enter worked. Live TalkBack and two USB Switch Access controls reached and opened Journal, Automatic logging, Historical imports and Delivery review. The expanded layout supported 200% text, RTL and the dark theme. The sampled light and dark labels met 4.5:1 contrast, and the checked touch targets met 48 dp. |
| Same-key replacement | The earlier unpublished `a2c7a8a2` draft and candidate both use version code 1. In-place replacement retained the installation, selected calendar, paused automatic logging, two delivery records and an unapproved import preview. Android rejected a disposable wrong-signer APK. |
| Preserving recovery | Read-only review flagged one edited event and one deleted event. The edit and original event ID survived, and the deleted event stayed absent. Revoked calendar access and a removed destination caused zero fallback writes. |
| Interrupted import | After five of forty new events reached Calendar Provider, a force-stop ended the signed process. Reopening kept the partial batch and displayed resumable work. Explicit continuation yielded exactly forty new events and retained the first five IDs and three earlier event IDs. |
| Uninstall and reinstall | The independently owned calendar event survived. Reinstalling the exact APK restarted with denied access, no destination and no delivery records. |

The [first-release baseline](first-release-baseline.md) has an empty
issued-predecessor set. Historical schema, downgrade and narrow crash-window
fixtures retain their source-bound development evidence. Physical calls,
applicable account readback, seven-day observation and publication remain
open. At this checkpoint the unpublished draft still targeted its earlier source.

## Current signed draft — 2026-11-30

At this 30 November checkpoint the unpublished 0.1.0 draft targeted source commit
`a2c7a8a2650134c7bb45311efbdd477f22e69a8d`. The signed APK SHA-256 is
`fb026c2cbaf6f9e9be7c632116d55f8ab5db910f003c53764d73b1f4b08bc8e7`.
The unsigned cold Linux build matched the release reproduction; the source
archive and draft assets were checked against the candidate. [Cold Linux run](https://github.com/edithatogo/CallTrack/actions/runs/46352563564)
The private source-bound receipt is
`~/.codex/native-evidence/calltrack/release-010-a2c7a8a2.nBEIZh/release-qualification.json`.

The signed candidate was used for the [synthetic Telecom app-call check](../android17_call_routing_20261125/plan.md#development-checkpoint)
and [emulator reminder reboot check](../callback_workflow_20261129/plan.md#emulator-reboot-and-reminder-delivery).
These checks do not qualify its Google or Outlook cloud readback, physical
acceptance, complete release accessibility and recovery gates, or the seven-day
observation. The physical answered-incoming retest remains deferred. The
observation has not started and the draft has not been published.

## Signed replacement checkpoint — 2026-11-29

The signed CallTrack Community 0.1.0 replacement is source commit
`1e43a62d39ec7f5007ce8f66f932cb30fc6c3a02`. Its source tree matches protected
commit `84f48bb43909276900b3ce007267594d1650f870`. The two macOS builds and
the cold Linux reproduction matched the unsigned APK. The signed APK
SHA-256 is `831d21d4b4a04306ce056e035be932d2814e278187ccab2267052c4963c3f5ef`.
[Cold Linux reproduction](https://github.com/edithatogo/CallTrack/actions/runs/45849966671/attempts/2)

The exact signed APK passed fresh installation through Downloads on a
16 KiB Android 17 emulator. Keyboard, TalkBack, Switch Access, large text,
compact and expanded layouts, and force-stop recovery passed. Local call
fixtures exercised repeat logging and preservation of user edits and deletions.

On 29 November, the same APK sent one simulated answered incoming call and
one missed-call marker to the dedicated Google Calendar through Android’s
Calendar Provider and Google’s sync adapter. After a stalled calendar job
was cleared and the queued upload ran with scheduling constraints in place,
independent server readback matched both Android event IDs, start times to
the second, and durations. Repeat logging preserved both event IDs. Cleanup
was verified on Android and Google. The private receipt is
`google-calendar-sync-qualification.json`.

The physical answered-incoming retest remains deferred. Physical acceptance
for the chosen signed APK and the seven-day controlled observation remain
open. At that checkpoint the draft targeted the earlier candidate below. The
current signed draft is recorded above.

## CallTrack Community 0.1.0 candidate

The frozen candidate is commit `4c404f879a5f504450639fff4f0c4ebc8149341e`.
Two clean macOS builds and the cache-disabled Linux build matched the unsigned
APK SHA-256 `4297b315933a40679608c00971b5f310c286e11933d547ceac777e242845249d`.
Each ran 120 release JVM tests with zero failures, errors or skips. [Cold Linux reproduction](https://github.com/edithatogo/CallTrack/actions/runs/45596161826)

The corresponding-source archive covers 77 runtime source records and has
SHA-256 `dd6a158553d54dd4a3387623be46c8865c64deeff2c3397506cb7aae1ca2af44`.
It rebuilt the production variant. Only the APK entry with embedded Git metadata
differed from the checkout build.

The owner signed the candidate as `io.github.edithatogo.calltrack` version 0.1.0,
code 1. The signed APK SHA-256 is
`f30169edc248b3b187f55fdbb3d643d2d9ced34f8223b188a37b5fb917bd8622`.
The encrypted recovery copy reopened with the same certificate. The dedicated
16 KiB Android 17 emulator installed the exact signed APK through Downloads,
launched it in both themes and verified the standard call-log permission flow.

The selected Android 17 phone installed the same signed APK through Files by
Google. Readback verified the installed bytes, the separate development app and
restoration of the installation-source setting. A confirmed missed test call
produced one local event and one matching event in the dedicated Google
Calendar. The event used a one-minute marker with zero actual call duration.
Repeating the manual action returned the original event on the phone and on
Google. The exact call and event identifiers are retained privately.

A controlled answered outgoing call produced one event on the phone and one
matching private event in the dedicated Google Calendar. Independent server
readback matched the direction, time and actual call duration.

The exact signed APK also passed an answered incoming call and a missed call
on the dedicated 16 KiB Android 17 emulator on 2026-11-26. The emulator modem
drove Telecom, the answered call appeared in Phone Recents, and CallTrack
saved one local calendar event. Repeating the action returned the same event.
A user edit survived reconciliation, and a separate deleted event stayed
deleted. The fixture calls, calendar and app installation were removed.

The physical answered incoming case remains open after the retest was
deferred. Complete the remaining physical-call and Google Calendar cases
before starting the seven-day controlled observation. Publish the signed APK
and corresponding source after the release gates pass. Keep results for any
later source revision with that revision's artifacts.

## Android 17 unsigned baselines

Two clean macOS builds and a cache-disabled Linux build produced identical unsigned development APKs for `5bcb512a30af1263c6eea389f8a7e18501807b37`. Each local build passed 119 release JVM tests and lint with zero errors. Source and notices readback covered 77 runtime dependency records. Repeat these checks for the production identity. [Cold Linux reproduction](https://github.com/edithatogo/CallTrack/actions/runs/45394800204)

The earlier Android 17 unsigned baseline was `f85b2f15d7a3caaa9a3941b6e91e74c085a84eaf`. [Baseline commit and receipts](https://github.com/edithatogo/CallTrack/pull/114) · [cold Linux reproduction](https://github.com/edithatogo/CallTrack/actions/runs/45245637176)

A controlled outgoing call previously synced once to the dedicated Google calendar and passed independent readback and cleanup. Carry that baseline into candidate-bound physical-call and account-route acceptance, then start the seven-day observation after the prerequisites in the [release plan](plan.md) are met.

## Historical unsigned candidate — 2026-10-24

See [candidate qualification](current-candidate-qualification-20261024.md),
[candidate evidence](candidate-build-evidence-20261024.json),
[canonical runtime audit](canonical-runtime-audit-20261024.json) and
[review](review-current-candidate-20261024.md). Source revision
`ae39ef9e109158191b33d7047e93bc3ae39a8fbd` produced the same unsigned APK in
two clean same-host builds and hosted cold-Linux run 40081001647. Each reports
119 JVM tests, zero failures/errors/skips and zero lint Error/Fatal findings.
The refreshed runtime audit covers92 artifacts; source/notices packaging covers
all92 coordinates and passed full archive readback/repeatability.

The hosted workflow does not prove independent native physical-host acceptance.
The archive has not been published; licence/legal clearance, dependency-from-source
rebuild, production signing/key custody, physical calls, selected calendar routes
and seven-day operational observation remain pending. `release_ready=false`.

## Historical trust and schema/provider continuation — 2026-10-21

See [current qualification](licence-tool-upgrade-qualification-20261021.md) and
[current review](review-licence-tool-upgrade-20261021.md). Native fixture scope
passes15 invocations with provider/package/key cleanup; source-pinned ledger1–5→6
and import1→2 are qualified on the dedicated emulator.736 independently compared
binary/POM/module trust entries now fail closed in ordinary builds, with actual
wrong/missing-entry negative tests.239 unique artifact binaries match repositories.
The toolchain's payload-origin checks pass with an explicit unqualified JDK bundle
resource seal.121 host tests and current document verification pass.

Two fresh clean5578bf5 unsigned builds match,115 JVM tests each,zero lint errors,
69 warnings/two hints. Production signing, independent/hosted reproduction, complete
source/asset conveyance, supported real release baselines, physical/cloud and
operational acceptance remain pending. No full-M4/archive claim follows.

## Earlier local continuation — 2026-10-21

See [local qualification handoff](local-qualification-20261021.md),
[repository audit](canonical-runtime-audit-20261021.json),
[asset hash audit](assets-audit-20261021.json) and
[artifact/source checks](local-artifact-checks-20261021.json).
The current unsigned Kotlin candidate is787ae35, not the historical6b353f4 below.
Two same-host builds match with115 JVM tests each and zero lint errors; their exact
APKs are rechecked unsigned. The [new native upgrade/rejection evidence](development-upgrade-evidence-20261021.json)
passes four instrumentation invocations with development signing, two controlled
rejections, preserved private state and verified cleanup;105 host tests pass. Full D01–D09 and release_ready=false remain.

## Historical unsigned checkpoint — 2026-10-21

Unsigned development qualification and review pass: see [current review](review-20261021.md),
[source/artifact evidence](unsigned-evidence.json) and [runtime inventory](runtime-artifacts-20261021.json).
Two clean checkouts at6b353f4 produced identical unsigned APKs in230.9s total,
110 release JVM tests each andzero lint errors (32 warnings,5 hints).78 host tests
pass. The user selected retaining development identity and leaving production
signing pending. No runtime dependency or app change, native release acceptance,
publication or key generation occurred.89 runtime artifact hashes/POM declarations
are inventoried; per-artifact trust/licence/asset clearance remains open.

The sections below are the retained preparation checkpoint, not current M3
status. Track4 is now archived for selected-emulator acceptance. The original
D01–D09 release gates stay open where not actually observed.

## Preparation history — 2026-10-20

Date: 2026-10-20. This track implements community preparation documents/templates,
not app behaviour. No new runtime or build plugin dependency is added. No APK was
installed, permission granted, call made, account registered or artifact uploaded.

### Preparation readback — 2026-10-20

- Track4 metadata/plan confirm unfinished automatic scheduling, paging/import and
  full recovery; its bounded store-foundation evidence cannot satisfy M3/M4.
- Root package/version/build/manifest, SQLite schema2, manual launcher path,
  preferences, backup exclusions, legacy code and source provenance inspected.
- No Git remote configured. Hosted CI, public repository and reporting route absent.
- Native Gradle releaseRuntimeClasspath report completed successfully in24s.
  [Recorded requested/selected modules](dependency-report.json) carry the private
  report SHA256. This is a graph inventory, not a per-artifact licence or binary
  contents audit. It includes existing Kotlin/coroutines transitives despite Java
  app-owned source.
- Official dated channel/signing/dependency sources are cited in findings/decisions.
  Versioned Gradle8.13 documentation could not be opened with the web tool; current
  docs were used for concepts only, not untested configuration changes.

### Requirements identified at preparation

D01–D09 in requirements remain explicit gates. No signed release candidate,
independent bitwise reproduction, upgrade/rollback execution, provider-cloud
acceptance, physical-call acceptance or seven-day observation is claimed. User
chose emulator tests and left physical-call acceptance pending. Stable identity/key
custody and a reporting channel are genuine future choices, not guessed settings.

## Preparation verification results

[Evidence summary](preparation-evidence.json) binds the new successful build receipt
and artifact hashes. Current app inputs were checked against that receipt after
building: unchanged. Build/test APKs and lint succeeded in101.7s; 31 JVM contracts
passed with zero failures/errors. Lint has zero errors/fatal issues; warning count
is recorded in the summary. No native test ran in Track5 and this build does not
replace the earlier Track4 native receipt.

`python3 -m unittest discover -s tests -v`: 19 passed. The first run exposed the
verifier test's fixed root-document copy list; it omitted newly linked release
files. The fixture now copies root Markdown documents and retains LICENSE. A
follow-up run caught a stale variable in that correction; it was fixed before the
final passing run. No verifier checks were relaxed. Fault-injection tests print
expected failure receipts while the unittest suite itself passes.

`python3 scripts/verify_conductor.py --private-sources`: passed; 13-track graph,
25 baseline synthetic scenarios, document links and retained private input hashes.
A separate Markdown link pass covered root/community/GitHub documents as well as
Conductor. `git diff --check` passed. No external hosted CI or public reporting
configuration was tested.

The track stays active until its original release acceptance is satisfied;
preparation alone is not grounds for completion or archive.
