# Plan: Call journal and search

The initial increment was natively qualified and merged in [PR #155](https://github.com/edithatogo/CallTrack/pull/155). The usability follow-up below has its own acceptance boundary. Public release and affected physical/account acceptance remain separate.

- [x] Map the existing provider/model, native screen state and permission boundaries; record the reuse decision.
- [x] Implement a bounded read-only journal and search using the existing native stack; source-bound native qualification passes at the shared checkpoint.
- [x] Qualify direction/source/date/text selection, empty/denied/revoked access, stable ordering and truncation. JVM contracts passed in the source-bound hosted run recorded at the shared checkpoint; native provider and screen acceptance now pass at the shared checkpoint.
- [x] Verify browsing creates no calendar event, receipt, scheduler activation or import session.
- [x] Verify navigation, recreation, large text, keyboard and accessible result descriptions on Android 17.
- [x] Bind accepted source/tests to the shared checkpoint; retain physical and release gates.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.

## Journal usability increment

The owner authorised continued implementation on 30 November 2026. This implements
the date shortcuts and readable durations approved in the
[product review](../../product-review-20261129.md), within Tracks 25 and 26.
Metadata now identifies this follow-up's accepted source; the PR #155 checkpoint
retains the initial increment's separate evidence.

Today, Yesterday, This week and This month populate the existing inclusive-start,
exclusive-end fields from the loaded snapshot's local date and timezone. Weeks
explicitly start on Monday. java.time preserves calendar boundaries, including
23/25-hour daylight-saving days. Clear dates resets only the two date fields.
Custom dates and Apply remain; shortcuts preserve source/type/search and identity
choices. Exports stay disabled until the changed selection is applied.

Rows, totals and groups display localized hours/minutes/seconds using Android ICU
MeasureFormat. BigInteger arithmetic and CSV/JSON/ICS integer seconds are unchanged.
No serializer, dependency, permission, schema or database changes. Busy/picker
states reject shortcut changes; pause or revoked access clears the reference with
cached history. A shortcut can repair invalid dates without rereading history.

- [x] Implement shortcuts and localized durations through existing native APIs.
- [x] Add five JVM regressions for zone/calendar/DST boundaries, explicit Apply and invalid-date recovery, duration precision and unchanged exports; strengthen existing picker/privacy tests.
- [x] Extend the already-registered panel and accessibility journeys for all five controls, custom dates, rendered duration and large-text/RTL/native-keyboard behavior.
- [x] Pass pinned ktfmt and changed-file hooks; match all English/German resource keys and positional placeholders.
- [x] Pass source-bound Android compilation, lint, JVM suites and native journeys.
- [x] Bind accepted source and hosted artifacts in the [native checkpoint](native-checkpoint.json).

The local environment has Python 3.15.2 and the pinned formatter but no qualified
JDK 25, Android SDK or dedicated AVD. Hosted workflows supplied the Android/JVM/native
evidence. Source review is not test execution. Existing physical/account and
public-release gates remain separate.

## Accepted usability evidence

The [native checkpoint](native-checkpoint.json) binds accepted feature source
[`e10b3e4`](https://github.com/edithatogo/CallTrack/commit/e10b3e4f2be56078e26c91f8b9c3384fab69e70f)
to its complete source-input map, hosted run, retained artifact and receipt hashes.
It records 241 passing JVM tests, including all five new cases, and all four native
suites: 85 successful instrumentation invocations including fixtures and cleanup.
All eight journal methods passed, including the complete localized duration-row
assertion, date shortcuts, large text, RTL, native keyboard and export journeys.
All 239 retained UI files were verified; the week-control and pre-export frames
were also visually inspected. Every suite verified fixture cleanup, package
removal and emulator restoration.

All 13 required check/App pairs passed on that feature source. The hosted benchmark
was a smoke run; physical timing is not qualified. APK hashes agree between build
and native receipts, but APK binaries are not retained in the archive. Actions
retains the raw artifact for 30 days; this checkpoint preserves the verified facts
and digests. Earlier failed candidates retain their recorded scope in PR #165.

This record remains bound to the tested feature source when documentation is
updated. The final documentation revision's required checks and merge are recorded
in the PR. The follow-up increments below have their own receiving evidence.
Public-release and affected physical/account gates remain open.

## Call detail and related history follow-up

The detail and related-history increment uses the existing read-only journal.
It merged in [PR #174](https://github.com/edithatogo/CallTrack/pull/174) with
the [Android 17 receiving run](https://github.com/edithatogo/CallTrack/actions/runs/46356529041).

- [x] Qualify detail navigation for one visible, applied snapshot row; refuse
  stale/unknown tokens, dirty filters, denied access and active export work.
- [x] Show related calls only for an exact visible, nonblank number, known source
  and same namespace. The newest 50 other matches and their bounded-snapshot
  count are context, not evidence of a person's identity. Hidden or unattributed
  calls have no related-number search. No normalization or cached-name grouping.
- [x] Preserve explicit annotation editing; no new receipt, calendar write,
  call, reminder or automatic activation. Detail state is memory-only and clears
  on pause, refresh, filter change, page change or access loss.
- [x] Verify the bounded detail/return case, related-history contracts and
  existing accessibility suite. Keep the accepted result on the checked source.

[PR #182](https://github.com/edithatogo/CallTrack/pull/182) added explicit
review of verified local delivery evidence for the selected call.
[Android 17 qualification](https://github.com/edithatogo/CallTrack/actions/runs/46588391657)
covered the integrated provider, navigation, accessibility and recovery checks.
Remote calendar acceptance remains with [Track 23](../../tracks/android17_call_routing_20261125/plan.md).

## Calendar-date controls follow-up

- [x] Integrate standard Material 3 date dialogs beside the existing ISO fields
  in PR #174. The native dialog case verified Cancel and Confirm. JVM tests
  verified UTC date conversion, invalid values and the supported range. Picker
  dates use the existing snapshot zone and inclusive-start/exclusive-end
  semantics at Apply. Keep typed dates and all five existing relative shortcuts.
  A missing snapshot or busy/picker state cannot open the dialog. Losing the
  loaded reference discards it.
- [x] Qualify the picker in English and in German at 200% text with RTL.
  Select a new start date and scroll to a date in the final calendar row for
  the end date. Confirm updates only the selected bound. Cancel and system Back
  discard the pending selection. Applying the draft remains an explicit action.

At 200% text, the original dialog clipped calendar dates and a month navigation
button. The fix retains the Material 3 picker in a scrollable dialog with
abbreviated, localized month headings.
[Implementation](https://github.com/edithatogo/CallTrack/commit/1ec8eae509497538d614e3f5829b5fd8da9c9a26)

The Android 17 settings suite runs English on the default phone and German in
a 360 × 720 dp window, with accessibility checks enabled. The harness restores
the app locale, system font scale and display size. The local Android 17 run
also passed German at the default phone and 720 × 900 dp sizes and passed the
existing Journal keyboard journey. The existing JVM tests cover UTC conversion
and the 1900–2100 year range.
[Picker coverage](https://github.com/edithatogo/CallTrack/commit/2a1f7ed64fe6dc0f369ea72c6f1f7af2c52f3)

## Saved-filter controls

The saved-filter controls merged in [PR #175](https://github.com/edithatogo/CallTrack/pull/175)
and passed the [Android 17 qualification](https://github.com/edithatogo/CallTrack/actions/runs/46372588768).
They use the typed preset store accepted in PR #174. Portable All sources
filter transfer has its own [Track 29 evidence](../portable_privacy_20261129/supported-settings-increment.md).

Use **Saved filters** below **Apply filters** after loading the journal. The
Material 3 dialog shows three numbered slots and the choices each slot stores.
Save or replace the current relative date, source and call types, use a slot to
fill the draft, or clear a slot. Closing the dialog leaves the slots alone.

- [x] Use the existing Proto DataStore field. Compare the reviewed slot inside
  the atomic write so stale replacements and clears preserve newer selections.
- [x] Recompute recalled dates against the loaded snapshot and keep current
  search text and export identity choices in memory. An absent saved source
  remains selected and is reported. Apply is required before export.
- [x] Require Apply before refresh or export can use a recalled filter. A pause
  or loss of access closes the dialog and discards any unapplied recall.
- [x] Reject arbitrary absolute dates for saving unless their boundaries exactly
  match a relative shortcut. Keep recall and clear available.
- [x] Verify save, replace, cancel, recall, Apply and clear on API 37 at 411 dp
  and 1067 dp with 2× text and RTL. Check 48 dp targets, keyboard regression and
  preserving migration. The integrating change passed hosted accessibility
  and process recovery.

## Phase: Review Fixes

- [x] Task: Apply review suggestions 67b214e

## Post-release follow-up overview and local coverage (#208)

- [~] Candidate first increment: explicit read-only follow-up overview with separate
  bounded missed-call, authored FOLLOW_UP and pending/due callback counts; absent
  sources are unavailable, not zero. It reads aggregate authored-store queries,
  retains no identities and clears on pause. Generic navigation leads to existing
  owners; no inferred completion or implicit write. Selected-call delivery review
  displays matched local receipt counts separately from remote synchronization.
  Hosted DAO/UI/source qualification pending; first signed release stays frozen.
- [ ] Extend the overview to a bounded row-level inbox with exact owner handoffs,
  independent pagination and permission/cancellation tests; no inferred identity
  links or summed cross-lane task denominator.
- [ ] Qualify eligible/excluded destination denominators and independent remote
  readback before claiming full coverage; keep route/permission history explicit.

See [post-release execution](../../product-roadmap-android17.md#post-release-execution--9-december-2026).

The first candidate [Detekt job](https://github.com/edithatogo/CallTrack/actions/runs/48241572194/job/148089658735)
reported eight static-analysis violations. Keep the existing authored DAOs
unchanged by introducing one SELECT-only aggregate DAO on the same database,
extract the navigation registration and UI sections, and name the interval
presentation divisor. SQL statements, state contract and regression assertions
are unchanged; no Detekt threshold or suppression changed. Fresh hosted checks
are required for the refactor.

### Bounded row preview child — 9 December 2026

- [~] Explicitly requested row previews over the existing overview, at most ten
  per lane: missed calls in already ordered snapshot order, explicit FOLLOW_UP
  notes newest first, pending callbacks earliest due first. Author queries select
  only preview text and timestamp; no record IDs or raw phone-number field.
  Notes are truncated to 160 characters; caller labels are names only where
  presentation allows. All preview text is transient and marked sensitive;
  aggregate-only refresh and pause clear it. Counts and authored previews are
  separate reads, not an atomic cross-store snapshot. UTC timestamp labels and
  generic owner navigation are explicit. No row-level action or inference.
  Isolated projection RED/GREEN used exact CallRecord blob df26f6d0 and candidate
  helper ee0229e5: seven assertions passed (Kotlin 1.9/JDK 21); eight query-only
  SQLite assertions passed against reconstructed tracked schema definitions.
  Native DAO/UI and selected compiler qualification remain pending.
- [ ] Independent full lane pagination and exact owner handoffs with revalidated
  transient identity, denial/revocation and stale-selection tests. Do not persist
  source keys in navigation state or treat preview text as identity evidence.
