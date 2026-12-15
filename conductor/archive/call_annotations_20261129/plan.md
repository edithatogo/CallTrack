# Plan: Notes, tags and call outcomes

Completed development increment, accepted at source
`bc227efa6a30333b970d74583c9f320288559a7e` and merged through
[PR 158](https://github.com/edithatogo/CallTrack/pull/158). This acceptance includes
the editor recreation and Cancel correction. Production adoption remains false;
signed-candidate physical/OEM/cloud acceptance and controlled observation remain
separate release gates.

- [x] Specify annotation linkage, retention and editing semantics. References are explicitly historical and never automatically reattached; establish the provider UUID contract before any future automatic linkage.
- [x] Choose storage ownership and reuse. Use a separate Room schema-1 annotation database, preserve installed ledger/import schemas unchanged, and require preserving future annotation migrations. Reuse existing queries before considering a search dependency; see the specification's audit decisions.
- [x] Implement notes, tags and outcomes with tests for edits, source disappearance/reuse and lifecycle recovery. Separate schema-1 storage, conditional revision updates, atomic tags, conservative source verification, and Save/Cancel/delete screens passed their scoped JVM/native gates, including recreation while editing followed by Cancel.
- [x] Complete the journal entry, independent annotation search, and shared snapshot/restore/navigation contracts without overwriting user-owned calendar content. The journal opens Saved annotations and an editor for a reviewed source selection. Track 29's deliberate authored export/restore UI has separate acceptance; this Track 28 increment does not claim that successor's qualification or automatically join notes with current call rows.
- [x] Qualify future-schema refusal, permission-free editing, accessibility and deletion boundaries; retain source-bound evidence. Preserve the generated schema-1 artifact before the callback schema upgrade. Existing ledger/import migration gates passed unchanged.

## Accepted development boundaries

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

The passing native suite covers reopen, competing editors, rollback after a
triggered tag failure, whole-batch restore rollback, literal paging, future-schema
refusal, permission-free navigation and editing, and large-text/RTL/native keyboard
access. The corrected editor recreation and Cancel sequence passed on the accepted
source; unsaved-draft recovery after process death is not part of this contract.

## Accepted evidence

The [native checkpoint](native-checkpoint.json) binds the accepted source and tree
to [hosted run 46285582949](https://github.com/edithatogo/CallTrack/actions/runs/46285582949)
and [artifact 15320652146](https://github.com/edithatogo/CallTrack/actions/runs/46285582949/artifacts/15320652146).
Independent verification matched the artifact digest, all 233 expected input paths
and hashes, both APK receipt bindings across all four native suites, and every
retained UI file. The artifact retains APK receipts rather than APK binaries.

Both debug APKs assembled, all 185 JVM tests passed, and lint found no issues.
All 69 native invocations passed, including all nine annotation methods. The 187
verified UI files include 93 PNGs. Every suite verified fixture cleanup, package
removal and emulator restoration. Annotation schema 1, import schema 3 and ledger
schema 7 are byte-identical to the tracked source. Four emulator benchmark cases
passed in dry-run mode; this does not claim measured physical-device performance.
[Strict run 46285582969](https://github.com/edithatogo/CallTrack/actions/runs/46285582969)
passed on its first attempt, and all 13 required context/app pairs succeeded.

The final reviewer resolved the addressed lifecycle thread after this fresh
qualification. Normal protected squash merge
[`4be911ab002d79ab95ddccde2c3d810b5b2c859c`](https://github.com/edithatogo/CallTrack/commit/4be911ab002d79ab95ddccde2c3d810b5b2c859c)
has tree `48b9c387dcb29ca0f52e4bd7a2c5be27d88c4cbf`, identical to the accepted
source tree, with parent `092b6f105662eb15199d50dba75212aa640204b9`.

The [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint)
tracks combined successor and release gates. Historical evidence below retains
its original source and coverage; it does not establish acceptance of later fixes.

## Historical evidence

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
`ComposeViewModelForwarding` lint finding. No native journey ran on this source.
That run establishes initial schema provenance; the accepted source above
includes the later callback-hoisting correction and its fresh qualification.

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

### Failed native navigation checkpoint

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
Native acceptance was pending at this checkpoint. The corrected fixture added
draft readback, settled native Save/Cancel interactions, and status/revision diagnostics from the
real store, while preserving all persistence and permission assertions. Later
source-bound runs qualified those interactions; this failed run is not counted
as a passing native result.

### Passing recorded source and lifecycle follow-up

The historical section of the [native checkpoint](native-checkpoint.json) binds
source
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
The accepted `bc227efa` hosted run then passed the corrected native journey.
It recreated the activity with an explicitly checked draft, checked that draft
again after recreation, and restored the original saved row directly after
Cancel without another search. Independently inspected before/after PNGs show
the discard draft followed by the saved row, cancellation status and empty search
field. Subsequent Save persisted the edited note at revision 1 after revision 0,
preserving tags and outcome. The retained local probe, fresh native result and
actual merge provenance are distinct records in the checkpoint.
