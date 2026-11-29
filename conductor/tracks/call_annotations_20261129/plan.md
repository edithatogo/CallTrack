# Plan: Notes, tags and call outcomes

Implementation in progress; the initial source-bound schema export is retained and native acceptance remains pending.

- [x] Specify annotation linkage, retention and editing semantics. References are explicitly historical and never automatically reattached; establish the provider UUID contract before any future automatic linkage.
- [x] Choose storage ownership and reuse. Use a separate Room schema-1 annotation database, preserve installed ledger/import schemas unchanged, and require preserving future annotation migrations. Reuse existing queries before considering a search dependency; see the specification's audit decisions.
- [~] Implement notes, tags and outcomes with tests for edits, source disappearance/reuse and lifecycle recovery. Separate schema-1 storage, conditional revision updates, atomic tags, conservative source verification, and Save/Cancel/delete screens are authored. Native Room and editor journeys are wired into the existing harnesses.
- [~] Extend journal search and explicit exports without overwriting user-owned calendar content. The journal opens the independently searchable Saved annotations list and an editor for a reviewed source selection. Track 29 supplies deliberate authored export/restore through the shared repository and navigation hook; no automatic join with current call rows is permitted.
- [ ] Qualify future-schema refusal, permission loss, accessibility and deletion boundaries; record source-bound evidence. Preserve the generated schema-1 artifact before the callback schema upgrade. Existing ledger/import migration gates remain unchanged.

## Implemented candidate boundaries

The store accepts at most 10,000 annotations, 16,384 note characters, 20 tags and
64 characters per tag. Tags are trimmed, Unicode compatibility-normalized for
case-insensitive uniqueness, and kept with their authored display spelling.
Empty note text is allowed when a tag or typed outcome is present. Outcomes are
unset, follow-up needed, completed and no further action; choosing an outcome
does not schedule work.

Saved annotations are read in keyset pages of 50 with literal note/tag search.
A whole-store snapshot is refused before materialization when its conservative
byte estimate exceeds 5 MiB; paged reading, editing and deletion remain available.
Selected restore batches contain at most 1,000 records, commit atomically, retain
existing UUIDs on conflict, and discard imported call references. Identical
authored content is unchanged even if the local item has a historical reference.

Editing keeps the expected revision and retains a conflicting draft. Source loss,
permission loss and leaving the source editor never delete stored content. A new
source-based draft needs a successful fresh check, or an explicit user choice to
continue unlinked. Saved historical references are not consulted when editing
without permission. Committed data is durable; unsaved text remains in memory.

The authored native suite covers reopen, competing editors, rollback after a
triggered tag failure, whole-batch restore rollback, literal paging, future-schema
refusal, permission-free navigation and editing, and large-text/RTL/native keyboard
access. Authored tests are not passing qualification evidence until executed.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.

### Initial schema provenance

[Hosted run 46265420769](https://github.com/edithatogo/CallTrack/actions/runs/46265420769)
generated the real Room schema 1 for source
`ef2dfc9962b20b2274ea54aeb5a81f17568dd05d`.
[Artifact 15312307285](https://github.com/edithatogo/CallTrack/actions/runs/46265420769/artifacts/15312307285)
retains the schema and output/build receipts. All 233 recorded build inputs match
that immutable source; the actual synthetic checkout was
`09774bc2bedef97d03a644b35a8f565ad564b0c3`. The schema-output receipt's
build-receipt hash and every generated schema hash were verified. Both APKs
assembled and 184 JVM tests passed, but the build later failed one
`ComposeViewModelForwarding` lint finding. No native journey ran on this source;
the callback-hoisting correction requires fresh hosted qualification.

| Retained object | SHA-256 |
| --- | --- |
| Downloaded artifact ZIP | `772085f98314a6c2f596c31f2802a19fa0e0e34294a0b77dba4169bcdffef35e` |
| Generated schema 1 bytes | `4517b66773d3c1d8eca12a4254be8aa4f745aeb61e03a5d57cd69ec95aed1038` |
| Checked-in schema 1 bytes | `bea54c78683b6273d2d12973708ac54376e4e915a13e0c83b922162bbcda0823` |

The checked-in schema at
`app/schemas/com.markobl.calllogsync.slice.AnnotationRoomDatabase/1.json` differs
only by the terminal newline required by the repository hooks. Parsed JSON is
identical and the compiler-generated Room identity remains
`4f19d3d8919f97c1ca04585d88a3a7b4`. Future preserving migrations must use this
retained schema; its identity was not synthesized manually.

### Native navigation checkpoint

[Hosted run 46275522006](https://github.com/edithatogo/CallTrack/actions/runs/46275522006)
tested source `3089e4e9b982cbef4dab945949a3e8dd0c66143a`.
[Artifact 15316844490](https://github.com/edithatogo/CallTrack/actions/runs/46275522006/artifacts/15316844490)
has verified ZIP SHA-256
`3275f5bb9296ac9a0af64c99b59d490f0aa6cfa7931e31bcb56e2bb834e46873`.
All 233 recorded inputs match that source; both APKs assembled, 184 JVM tests
passed, lint found no issues, and all 24 retained UI files match their recorded
hashes. [Strict checks](https://github.com/edithatogo/CallTrack/actions/runs/46275521987)
also passed.

The navigation journey returned to the list after Cancel and passed the
unchanged-note assertion. It then timed out at `AnnotationNavigationTest.kt:118`
waiting for the list after the edit's Save click. The after-Cancel PNG shows the
list, while its native text tree still describes the old editor; these sequential
captures must not be treated as an atomic state snapshot. The fixture did not yet
read back either edited draft before acting. The settings suite failed, with
fixture cleanup and package removal verified; later suites did not execute.
Native acceptance remains pending. The corrected fixture adds draft readback,
settled native Save/Cancel interactions, and status/revision diagnostics from the
real store, while preserving all persistence and permission assertions. A fresh
hosted run must qualify that correction.

### Passing recorded source and lifecycle follow-up

The [native checkpoint](native-checkpoint.json) binds source
`d631374403f44a209e86b7610908b4aaf9da42df` to its verified hosted artifact:
184 JVM tests, clean lint, all 69 native invocations including nine annotation
methods, and 183 UI files passed verification. All four suites verified fixture
cleanup and package removal; schema 1 remained unchanged. Strict passed after
one retry of a network-unreachable dependency fetch, without source or gate
changes. Four emulator benchmark dry-run cases also passed.

That historical pass did not cover cancelling an editor after pausing or
recreating the activity. [Review finding 4731805529](https://github.com/edithatogo/CallTrack/pull/158#discussion_r4731805529)
correctly identified that this sequence left the saved list empty until an
explicit refresh. Cancel now reloads the authored list, retaining the cancelled
status and discarding unsaved edits. The regression covers existing and new
drafts without writes or provider access; the native journey recreates while
editing and checks the returned row without a search that could hide the bug.
The pinned standalone Kotlin/JVM probe reproduced this regression on the old
ViewModel as the only failure among ten tests, then passed all ten with the fix,
using fresh classes and resources generated from the actual annotation strings.
Fresh source-bound hosted qualification remains pending for this correction.
