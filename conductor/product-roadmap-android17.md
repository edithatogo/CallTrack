# Android product roadmap — 29 November 2026

The owner approved the sequence below after reviewing implemented and planned
features. It extends the native Android 17 product while preserving the release
and device-qualification work already in progress. The October productivity
research is provenance for this decision; it no longer means these approved
Android successors are indefinitely deferred.

[Active scope](active-scope.json) · [Track registry](tracks.md) ·
[Current feature status](../FEATURES.md) ·
[Original requirements](requirements.md#approved-android-product-successors--2026-11-29)

## Execution sequence

| Order / track | Deliverable | Current disposition | Requirement |
|---|---|---|---|
| A · 25 | [Call journal and search](tracks/journal_search_20261129/index.md) | Merged and natively qualified · PR #155 | R28 |
| B · 26 | [Call summaries and analysis](tracks/call_analytics_20261129/index.md) | Merged and natively qualified · PR #155 | R29 |
| C · 27 | [Explicit CSV, JSON and ICS exports](tracks/call_exports_20261129/index.md) | Merged and natively qualified · PR #155 | R30 |
| D · 28 | [Notes, tags and call outcomes](tracks/call_annotations_20261129/index.md) | Accepted and merged · PR #158, including lifecycle correction | R31 |
| E · 29 | [Portability, restore and privacy controls](tracks/portable_privacy_20261129/index.md) | Readable-JSON increment accepted and merged · PR #159; broader privacy scope remains | R32 |
| F · 30 | [Callback queue and reminders](tracks/callback_workflow_20261129/index.md) | Native/migration increment accepted and merged · PR #162; physical/release gates remain | R33 |
| G · 31 | [Reviewed routing and privacy rules](tracks/routing_rules_20261129/index.md) | Implemented; partial native pass, live confirmation boundary pending | R34 |

The owner subsequently authorised implementation of the remaining priorities in
parallel with PR monitoring and merging. Tracks 25–27 share the first read-only
journal, summaries and explicit export increment. Track 28 and the bounded first
increments of Tracks 29 and 30 are accepted and merged. Tracks 29–31 remain in
progress through their broader scope, physical/release or native acceptance gates.
Merge qualified increments in dependency order. Keep one issue/PR thread per
bounded change, cross-reference its owner track, and update this checkpoint after
accepted work.

The original product ordering is retained above. Track 30's technical dependency
is Track 28's authored repository and navigation contract; it does not require
Track 29's file workflow. Callbacks and reminders are excluded from the initial
annotation bundle, and restoring that bundle cannot schedule them.

Track 5 continues to own public release. Track 23 continues to own real
participating-app and calendar-route acceptance. Development of a read-only
journal does not wait for a physical test call, and it does not complete those
external gates. The historical KMP/macOS/iOS sequence and completed research stay
intact; this decision activates no additional operating system or direct cloud API.

## First increment: journal, summaries and exports

The journal reads at most the newest 10,000 call-history rows into
memory, ordered by date descending and then row ID descending. Date range, text, direction and source
filters apply to that frozen snapshot. Show visible results in bounded pages,
initially 50 rows, and disclose when the read limit is reached. A filter cannot
establish that there are no older matches outside the loaded window.

Reuse Android's attributed call history and distinguish source records from
calendar-delivery receipts. Search selects cached names and/or numbers, and a
separate source filter selects attribution. It must not invent a contact or expose an unattributed app call as a
qualified integration. Unknown and withheld identities retain their presentation
semantics. Source call fields and the query remain transient; clear sensitive
state on permission loss or backgrounding. Browsing never activates scheduling,
confirms a historical import or writes calendar events.

Counts and duration summaries use the same filtered records shown to the user.
Report actual call duration, including zero as recorded; the calendar's one-minute
display marker is not conversation time. Summaries retain their query/window and
coverage caveats. They do not imply billing, complete device/app coverage or
successful calendar synchronization.

Save CSV, versioned JSON or ICS only after preview and an explicit action.
Names and phone numbers are excluded by default and have separate inclusion
choices. Android's document picker chooses the destination; a chosen document
provider may sync the file to cloud storage. Explain that choice in the export
flow. The app adds no network client, automated upload, email sender or calendar
write. Exports are documents for review and exchange, not a backup, supported
restore format or transferable delivery authority.

After the user explicitly opens the document picker, the pre-encoded reviewed
bytes may remain in memory while that picker is open or the activity rotates;
the raw journal snapshot and search text still clear on pause. Recheck permission
before and during the file write; denial destroys the pending bytes. Process
death invalidates the pending export and requires a fresh review. Do not persist
raw history, pending export content or the sensitive query in saved-state bundles.
The three file formats have a 5 MiB output limit and a
[versioned field contract](tracks/call_exports_20261129/formats.md).

## Dependency and simplification decision

The smallest first implementation uses the qualified native stack already in
the app. This decision authorizes no dependency update solely for freshness.

| Need | Reuse first | Add only if a measured or contractual gap remains |
|---|---|---|
| History and attribution | Existing Android CallLog adapter, CallRecord/CallIdentity selection | No second history database or generic source framework |
| Screen and state | Compose/Material, Navigation 3, Hilt, StateFlow | Paging library only for a demonstrated paging/scale requirement |
| Summaries and dates | Kotlin collections and java.time | Charting/analytics libraries only for a chosen visual workflow |
| Export files | Android document APIs, existing JSON/identity helpers and small format encoders | A serializer only after format tests demonstrate that reuse is insufficient |
| Later authored content | Existing Room 3 compiler, suspend DAOs and preserving migrations | FTS/AppSearch only for demonstrated search requirements |
| Later reminders | Existing WorkManager and Android notifications | Exact-alarm access only for an independently justified requirement |
| Later rules | Typed source/calendar rules and existing DataStore/durable writer | No generic scripting, rule engine or competing scheduler |

Inspect the historical CallLogExport prototype before reuse. Its frozen
cross-platform contract remains historical evidence; a new Android export schema
must be versioned and must not silently relabel that prototype as a restore engine.
Room remains the durable data owner; DataStore remains settings owner;
DurableDelivery remains the sole calendar writer.

## Acceptance and release boundary

- Use synthetic data for source-selection, query, aggregation and export tests.
  Cover mixed sources, duplicate timestamps, source identity, empty/revoked access,
  invalid/large durations, local date boundaries, result truncation and query changes.
- Exercise independent CSV/JSON/ICS format expectations: quoting, Unicode,
  control characters, spreadsheet formula prefixes, ICS escaping/UTF-8 line folding,
  valid instants/UIDs and exclusion of names/numbers by default.
- Verify the journal creates no call-log mutation, calendar insertion, delivery
  receipt, worker activation or import session. A saved file does not prove a
  supported import/restore or remote delivery.
- Qualify Android navigation, permission changes, background/recreation, keyboard,
  large text, accessibility, document-picker cancellation, save/readback and cleanup.
  A host test or successful APK build does not replace native acceptance.
- Reuse strict dependency verification, lint/security checks, existing migrations,
  and protected GitHub checks. Require independent review of the exact candidate.
  Keep rejected or incomplete evidence visible.
- Preserve the existing signed-candidate source and receipts. New application
  changes require a new release freeze, reproduction, signing and affected device
  qualification before public promotion.

[Latest signed candidate and retained release gates](tracks/release_20261020/verification.md)
and [controlled observation](tracks/release_20261020/seven-day-observation.md)
remain canonical. No live call, account/calendar change, user data export,
automated message or public release is implied by implementing these tracks.

## Implementation checkpoint

Planning baseline: main `729df8d2aec4ae20964e081924557aeba6ec4599`.
Tracks 25–27 are natively qualified and merged in PR #155; the acceptance checkpoint below supersedes the earlier failed qualification attempts.
Track 28 is accepted and merged, including the corrected editor lifecycle.
Portability and callbacks passed fresh source-bound native acceptance and merged
in dependency order. The routing candidate's native gate remains incomplete.
The merge sequence is
[notes #158](https://github.com/edithatogo/CallTrack/pull/158),
[portability #159](https://github.com/edithatogo/CallTrack/pull/159),
[callbacks #162](https://github.com/edithatogo/CallTrack/pull/162), then
[routing #157](https://github.com/edithatogo/CallTrack/pull/157). The routing
candidate integrates all four increments for final combined acceptance; this
sequence does not add callback storage as a technical prerequisite for rules.
Track 31 has typed rules, review and persistence code with passing JVM/lint gates.
Its corrected text-input fixture now passes; the next live review-dialog boundary
still needs qualification. The [track checkpoint](tracks/routing_rules_20261129/native-checkpoint.json)
and [plan](tracks/routing_rules_20261129/plan.md) distinguish those partial results
from full native acceptance.
The first increment adds `CallJournal`, `JournalSummary`,
`AndroidJournalDataSource`, a Hilt journal ViewModel/Navigation 3 destination,
CSV/JSON/ICS encoding and document creation, English/German resources, and
synthetic tests. No production dependency, permission or database schema changed.
The native settings harness now invokes journal panel/navigation, unified-provider,
document byte-readback and actual system-picker cancellation tests. The restricted
FileProvider used for synthetic byte readback exists only in the debug manifest;
it is absent from the release variant.

### Earlier journal candidates (historical)

The following attempts are retained to explain the corrections. The accepted
source and merge below supersede their pending status.

The implementation was first submitted in
[PR #155](https://github.com/edithatogo/CallTrack/pull/155), initially based on main
`9770f1330f51684252024542ce2214a2ec6eec7d`. Initial implementation commit
`6355e554d51396716c60e98913ac9523d69e730f` has tree
`fcbf0c704feb10bce212a965b530d1b6db842730`.

Local qualification of that initial tree on 29 November passed the selected
Python 3.15.2 runtime guard, all 270 host regression tests, ordinary/pre-push hooks,
Conductor integrity (295 documents, 31 tracks, 25 retained synthetic scenarios),
pinned ktfmt and detektCore/Compose analysis, resource-key/placeholder parity,
and `git diff --check`. A fresh Kotlin 2.4.21 compilation with `-jvm-target 11`
and `-Werror` passed all six `CallJournalTest` contracts using JUnit 4.13.2.
The Java 21 launcher is a bounded host contract/static-analysis runtime;
it does not establish the Android/JDK 25 build or native integration.

[Hosted run 46252727606](https://github.com/edithatogo/CallTrack/actions/runs/46252727606)
compiled and assembled the debug app and instrumentation APKs for that source,
then failed Android lint with 23 findings. Its emulator journeys did not run.
[Strict run 46252727589](https://github.com/edithatogo/CallTrack/actions/runs/46252727589)
stopped on eight multiline-if brace findings. These failed runs remain evidence
of incomplete qualification. The follow-up fixes the brace findings and the
reported empty superclass call, preserves a selected source filter when a refresh
no longer contains that source, and adds the missing journal large-text/RTL,
accessibility and keyboard journey. The build helper now prints the current
lint report on failure, and hosted CI retains source-bound build, JVM, lint and
native evidence for 30 days using the existing pinned artifact action.
The correction snapshot passes pinned ktlint 1.8.0, ktfmt 0.65.1 and
detektCore 2.0.0-alpha.6 with Compose 0.6.8 across all 118 Kotlin files,
with unchanged input hashes; ordinary/pre-push hooks and the 270 host tests
also pass. These static and host results do not replace the remaining native gates.

Correction commit `6d60eeb6997a51a7f06b9ea77fe01afb2f11de9a` was then exercised by
[hosted run 46254817441](https://github.com/edithatogo/CallTrack/actions/runs/46254817441).
Its retained [build and test artifact](https://github.com/edithatogo/CallTrack/actions/runs/46254817441/artifacts/15307527820)
has SHA-256 `e3668720b50d847af43fd0e410cba2866f0e685950eb1aeba9269c0d852e6fe7`.
All 214 recorded source inputs were compared with that immutable commit and
matched; inputs remained unchanged during the build. All 170 JVM tests passed
with no failures or skips, including 6 journal-core, 10 encoder, 16 ViewModel
and 2 query contracts. Both debug APKs assembled. Android lint still reported
22 findings, so no emulator journey ran. The subsequent correction uses the
existing lifecycle-state key and URI extension, moves helpers to their owning
classes, uses count labels that are grammatical for zero/one/many in both locales,
and reuses the existing source-heading resource. No lint rule is suppressed.
After that refactor, fresh Kotlin compilation and all six core contracts pass;
bytecode inspection confirms the affected helper bridges are absent. All 118
Kotlin files pass the three pinned style/analysis checks, and both journal locales
have 52 matching resource keys and placeholders. A mixed-source JSON
summary reconciliation contract was added for the next hosted JVM run.

Candidate `3db3f2fce5c4a94976c22ecd0dcd4ab3529aa7d5` passed the complete
source-bound build step, all 171 JVM tests (35 new journal contracts), both APKs
and Android lint with no findings in
[hosted run 46256511787](https://github.com/edithatogo/CallTrack/actions/runs/46256511787).
The retained [artifact](https://github.com/edithatogo/CallTrack/actions/runs/46256511787/artifacts/15308409403)
has SHA-256 `c01480159a523229e3a2804b3cc0b5b860d2186a0e9e707dc38a95443b9e4bc2`;
all 214 input hashes match that immutable source and remained unchanged during
the build. The three journal panel journeys passed on the fresh API 37 emulator.
The subsequent large-text/RTL journey failed when its whole-tree target check
measured `journal_export_json` after scrolling to CSV. Native navigation,
provider/document/picker and the remaining harness journeys did not run.
Fixture cleanup and package removal were verified. The correction brings each
named control fully into view, verifies stable native bounds against its full
Compose layout, retains the 48dp/label/focus checks, and uses native taps for
Apply and all three formats. Screenshots now precede assertions, including a
visibility timeout. The failed run did not capture the export state, so clipping
remains a hypothesis until this correction passes a new native run.
[Strict run 46256511836](https://github.com/edithatogo/CallTrack/actions/runs/46256511836)
stopped before app checks because the shallow PR merge checkout lacked the event's
recorded base commit after main advanced. The workflow now fetches that exact
commit only when absent, retaining the dependency comparison and all app gates.
A synthetic depth-two merge checkout reproduced the missing-base condition and
passed comparison after the same exact-SHA fetch. Main
`8a868e7740007424eb19960c37a7fc84d562e0ce` is reconciled, preserving its private
physical-benchmark evidence handling; all 272 host regressions pass after that merge.

Merged candidate `8e578613d62ec37da6f3079baed94fba71ceebdd` passed dependency
comparison, Compose/architecture/screenshot verification and Java formatting in
[strict run 46258982729](https://github.com/edithatogo/CallTrack/actions/runs/46258982729).
Its [hosted run 46258982479](https://github.com/edithatogo/CallTrack/actions/runs/46258982479)
stopped while compiling the revised instrumentation test: `DpRect.width` and
`height` are extension properties whose imports were missing. The correction
adds those two imports only; application code is unchanged. The native suite
still requires a newly built test APK and an actual passing run.

Candidate `1b678446b5e9785160ceb2718814e3c286673032` passes
[Strict Compose CI](https://github.com/edithatogo/CallTrack/actions/runs/46260040118).
Its [hosted Android run](https://github.com/edithatogo/CallTrack/actions/runs/46260040120)
passes the source-bound build, all 171 JVM tests, both debug APKs and Android lint
with no findings. The retained [artifact](https://github.com/edithatogo/CallTrack/actions/runs/46260040120/artifacts/15310600772)
has SHA-256 `dfde5c2293a586d380167db83aeb7df4613f6056311633aa441f94bcddb2290e`;
all 214 input hashes match the immutable source and remain unchanged during build.
The complete settings suite passes, including all eight new journal journeys,
the large-text/RTL/native-touch correction, document round trips and picker
cancellation, existing settings, Room migrations and source routing. All 70
settings screenshots/trees are hash verified, with fixture cleanup and package
removal verified. The subsequent import suite fails at the repeat preview after
the first import completes: cancellation, confirmation and three calendar events
were already verified. Its screenshot retains the completed session after
scrolling back to the enabled Create preview control; no new session appears.
The correction explicitly reveals and captures that control before tapping and
requires a different session ID in PREVIEW. This is a targeted test-interaction
correction pending a new hosted run, not a claim that the broad native gate passes.
The 22 retained import screenshots/trees and its cleanup are hash verified;
recovery, accessibility and benchmark stages were not reached. Offline AI jobs
are queued for their configured self-hosted runner; no protected check is waived.

The initial local JDK 25 attempt was interrupted by a workspace disconnect;
subsequent bounded attempts ended when the Gradle daemon disappeared. They
produced no accepted native result. The remaining native acceptance and protected
CI at that point still required the corrected source before track completion.
The corrected test APK must be rebuilt with all existing lint and JVM gates.
Authored tests are not passing tests.

The accepted commit and CI/PR evidence are recorded below.
Keep raw native logs, screenshots and cleanup receipts in Actions artifacts rather
than copying them into Conductor. Physical call-route qualification, signed-release
replacement and operational observation remain separate until their actual
evidence is accepted.


## Accepted journal increment — PR #155

[PR #155](https://github.com/edithatogo/CallTrack/pull/155) merged through GitHub's
normal protected merge on 29 November 2026. Accepted source is
`88c84367b3c66b74e74c5d5b971137caa388277a`; merge commit is
`092b6f105662eb15199d50dba75212aa640204b9`, with the same content tree.
[Hosted run 46262019408](https://github.com/edithatogo/CallTrack/actions/runs/46262019408)
passes all four native suites and the hosted startup/history benchmark dry-run
stage. That stage is not a numerical performance result.
Its [retained artifact](https://github.com/edithatogo/CallTrack/actions/runs/46262019408/artifacts/15310868289)
has SHA-256 `38852176c4b219be27c05125034258a4de83f481fb9ec3dc8097e800556e826d`.
All 214 recorded build inputs match the immutable accepted source and remain
unchanged through build; both APK hashes are in the receipt. All 171 JVM tests pass
without failures, errors or skips; Android lint reports no issues.

The native receipts contain 60 successful instrumented method executions:
settings 33 (including all eight new journal journeys), imports 15, recovery 10 and
accessibility 2. All 168 retained screenshot/tree sizes and hashes were verified,
and every suite verified fixture cleanup and package removal. The strengthened
repeat-preview test now passes without dropping cancellation, confirmation or
three-event duplicate-protection assertions. Independent review of the final
test correction found no weakened gate or production behavior change.

[Strict Compose CI](https://github.com/edithatogo/CallTrack/actions/runs/46262019436),
build qualification, privacy/secrets, security checks, fuzzing, Scorecard and all
configured CodeQL language analyses pass. Offline AI runs remain queued for their
configured self-hosted runner; GitHub permitted the normal merge without disabling
or bypassing any check. This completes the bounded development acceptance for
Tracks 25–27. It does not complete physical route coverage, seven-day observation,
new release signing/reproduction or distribution suitability.

## Accepted notes increment — Track 28

The accepted increment implements authored identity/contracts, independent Room
schema-1 storage, revision-conditional edits/deletion, atomic tag changes and
restore contracts, permission-free saved-note search and explicit editor flows.
Journal selections require fresh source verification before initial linkage;
references remain historical and never reattach automatically. Notes survive
provider denial, source disappearance and deletion of source rows.

It reuses Room 3.0.3, Hilt, Navigation 3, Compose/StateFlow and the existing
CallLog adapter. No application dependency or permission is added. The legacy
ledger and import schemas remain unchanged. Track 29 and Track 30 consume the
authored repository and explicit navigation hooks in separate increments.

The actual generated schema 1 is retained with
[source/build provenance](tracks/call_annotations_20261129/plan.md#initial-schema-provenance).
The [native checkpoint](tracks/call_annotations_20261129/native-checkpoint.json)
accepts source `bc227efa6a30333b970d74583c9f320288559a7e`: both APKs, lint,
185 JVM tests and all four native suites passed. All 69 native invocations,
including the nine notes methods, and 187 UI files were verified. The checkpoint
retains the complete input/keyset, schema, APK receipt and cleanup bindings.

The fresh native journey recreates with an editor open, verifies the retained
draft, then restores the original saved row directly after Cancel without a
search masking a missing reload. The earlier `d6313744` pass did not cover that
sequence. The source-bound local red/green regression and historical evidence
remain separately identified in the checkpoint. The review finding was resolved
only after the corrected source passed full qualification.

[PR #158](https://github.com/edithatogo/CallTrack/pull/158) then merged through the
normal protected squash path as
[`4be911ab002d79ab95ddccde2c3d810b5b2c859c`](https://github.com/edithatogo/CallTrack/commit/4be911ab002d79ab95ddccde2c3d810b5b2c859c).
Its tree exactly matches the accepted source. Track 28 is complete for this
development increment with `production_adopted: false`; unsaved-draft recovery
after process death and public-release qualification are not claimed.

## Portability increment — Track 29

The bounded first increment transfers authored notes, tags and outcomes through a
separate versioned JSON envelope. It provides frozen revision review, initially
empty selections, explicit document selection, strict UTF-8/JSON validation and
full-content import/conflict preview. Selected new records restore in one Room
transaction; existing UUIDs/content are retained, including conflicts that arise
after preview. Imported references and all activation/delivery authority are
excluded. The file limit is 1,000 annotations and 5 MiB.

The screen is reachable from the launcher and Saved annotations without call-log
or calendar permission. Temporary review content is cleared on cancellation or
leaving; an active explicit picker request is one-shot and process death
invalidates it. Failed writes disclose potentially partial provider files.
Independent annotation deletion remains in the notes editor. Files are readable,
not encrypted, and the selected provider may retain or synchronize copies.
Encrypted archives, settings/callback portability, age-based retention and bulk
erasure remain outside this bounded increment and are not reported as completed.

The implementation adds no dependency or permission: it reuses SAF, platform
JSON/JsonReader, Hilt, Navigation 3, Compose/StateFlow and the authored Room
repository. English/German resources have matching keys and placeholders.
Independent source review found no material correctness/privacy issue. Eight
codec and nine state tests plus two native document/picker journeys pass on
accepted source `4d52e542c51e2013f965b03d9777610c1238de12`. Its own
[hosted artifact](https://github.com/edithatogo/CallTrack/actions/runs/46288772320/artifacts/15321029584)
binds 202 JVM tests, all four suites with 71 successful native executions and
191 UI files to that exact source. Both real document/restore and picker
cancellation passed, as did the corrected notes recreation/Cancel journey.
Input/keyset, APK receipt, unchanged-schema and cleanup bindings were verified;
the [track checkpoint](tracks/portable_privacy_20261129/native-checkpoint.json)
retains source-specific evidence and historical provenance.

[PR #159](https://github.com/edithatogo/CallTrack/pull/159) merged through the normal
protected path as
[`3a4657a768fbde385dd029b1e108b221a6d8b749`](https://github.com/edithatogo/CallTrack/commit/3a4657a768fbde385dd029b1e108b221a6d8b749)
after its own required checks passed. Its tree matches the accepted source;
the earlier identical-content `6e608325` result remains historical provenance.
This acceptance does not qualify the separate routing candidate. Track 29 remains
in progress: encrypted archives, settings/callback transfer, age-based retention
and bulk erasure remain outside the accepted readable-JSON scope.

## Callback recovery candidate — Track 30

The accepted callback increment includes the notes lifecycle correction
and authored portability implementation, with both annotation navigation hooks,
launcher routes and native journeys retained. Its own source-bound native and
preserving-migration acceptance is complete and PR #162 has merged.
Earlier recovery and fixture checkpoints retain their original source scope in
the [track evidence](tracks/callback_workflow_20261129/plan.md).

Navigation 3 exposes the queue from the main screen and saved annotations.
Annotation navigation passes only its authored UUID; creating a callback requires
explicit input and save, with no automatic number/name copy and reminders off.
Callbacks have independent retention, revisions and scheduling generations, and
survive annotation deletion and call/calendar permission denial.

WorkManager schedules deferrable work. Generic private notifications contain no
label, number, note or annotation UUID. Posting and completion are serialized by
one app-scoped coordinator; generation checks reject stale work. Stable tags and
only-alert-once reduce duplicate alerts without promising exactly-once delivery.
The explicit dialer handoff requires review, clears confirmation on pause and
rejects a changed reviewed row. Authored-model string representations redact
private content and identities.

A known durable save is never reported as an unsaved draft merely because
notification/work cancellation failed. Cleanup intent is committed with the row;
completed or disabled RETRY rows remain discoverable for cleanup without posting
or re-enabling reminders. Both cancellation paths are attempted independently.
Deletion retains the row and reports that deletion has not completed until both
paths confirm cancellation. Unconfirmed background scheduling still requires
explicit queue reopening to retry; no exact deadline or recovery guarantee is
claimed for a failed scheduler.

The real schema-1 asset and unchanged Room identity retain the [Track 28
provenance](tracks/call_annotations_20261129/plan.md#initial-schema-provenance).
The native migration fixture executes its entity/index SQL and master setup
queries before opening the additive schema-2 database. Tracked schema JSON is a
build input; new KSP exports retain their separate output receipt. No hand-made
identity or destructive fallback is used.

The increment contains 23 callback JVM cases and eight native methods. The
[JVM checkpoint](tracks/callback_workflow_20261129/jvm-checkpoint.json) retains the
earlier focused source-bound validation; the
[native checkpoint](tracks/callback_workflow_20261129/native-checkpoint.json)
records complete qualification of accepted source
`bb54c6c3b326a60bc59e4947cb8404398f7e0fb0`. Its
[hosted run](https://github.com/edithatogo/CallTrack/actions/runs/46286707119)
passed both APK builds, lint, 225 JVM tests and all four native suites: 79 successful
native executions and 199 verified UI files. All eight callback methods passed,
including the actual preserving schema-1-to-2 migration, note-deletion/reopen,
completed cleanup persistence, notification denial/privacy/exact cancellation,
real WorkManager delivery/completion and large-text/RTL/native-IME access.
The corrected notes recreation/Cancel journey also passed on this combined source.

The checkpoint retains input/keyset and APK receipt bindings, unchanged generated
schemas, fixture cleanup and emulator restoration. The hosted benchmark step was
a dry run without a numerical performance claim.
[PR #162](https://github.com/edithatogo/CallTrack/pull/162) merged through the normal
protected path after PR #159 as
[`d69ad8c6e94430286fa228d8a12cfe58b2dfde78`](https://github.com/edithatogo/CallTrack/commit/d69ad8c6e94430286fa228d8a12cfe58b2dfde78),
with the same tree as accepted `bb54c6c3`. This callback acceptance does not certify
the separate routing candidate or replace physical notification,
reboot/process-death and signed-release gates.

Technical dependency is Track 28; the original product order remains recorded
above. Annotation portability files exclude callbacks and scheduling authority.
No dependency, exact-alarm/calling/SMS permission or automatic calendar effect is
added. POST_NOTIFICATIONS is requested only by an explicit user action. Track 30
remains in progress through the remaining physical, reboot/process-death and
release gates.

## Partial routing qualification — Track 31

The typed rule increment adds reviewed exclusions, duration and time profiles,
and caller-detail policy per selected calendar while retaining the existing
durable calendar writer. Last executed source
`667a153200eceb2a06688e0f08da47584d91c3ba` passed both APK builds, lint and all
236 JVM tests. The [native checkpoint](tracks/routing_rules_20261129/native-checkpoint.json)
records 55 successful native executions and 121 verified UI files, with complete
source input and APK receipt bindings. These are partial results, not a passing
native suite. The previously failing keyboard/large-text/RTL text-input fixture
now passes with its exact draft, focus, privacy and preview assertions intact.

The next routing journey could not find the Cancel action after requesting the
activation review. Its failure capture occurred after the activity closed, so it
does not establish the live dialog state or a production cause. The next bounded
fixture captures inside the live activity, reveals and records the trigger,
performs one native touch, and waits for the tagged review message before the
unchanged strict Cancel/Confirm actions. Classified diagnostics preserve the
failure state without relaxing permission guards or retrying activation.
The [qualification plan](tracks/routing_rules_20261129/plan.md) retains this pending
boundary and the remaining native/provider gates. Track 31 remains in progress;
the full final source must pass its own protected checks and native acceptance.
