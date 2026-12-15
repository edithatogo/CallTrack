# Plan: Call summaries and analysis

The initial increment was natively qualified and merged in [PR #155](https://github.com/edithatogo/CallTrack/pull/155). The readable-duration follow-up below has its own acceptance boundary. Public release and affected physical/account acceptance remain separate.

- [x] Define denominators, duration units, timezone boundaries and incomplete-coverage labels.
- [x] Implement summaries over the journal selection without an additional persistence or analytics dependency; source-bound qualification passes at the shared checkpoint.
- [x] Qualify empty/mixed/zero-duration data, overflow handling and date/source selection consistency. Core/ViewModel contracts and the mixed-source/local-midnight export contract passed in the source-bound hosted JVM run at the shared checkpoint.
- [x] Verify that summary totals can be recomputed from the exported matching source rows. The independent JSON contract passed with explicit type/source/day totals, zero-duration and overlapping calls across local midnight. This increment exports call facts, not separate aggregate reports.
- [x] Bind accepted JVM and native checks to the shared checkpoint.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.

## Readable-duration follow-up

The 30 November increment uses platform-localized hours/minutes/seconds in rows,
totals and groups. Recorded seconds, BigInteger totals, selection semantics and
CSV/JSON/ICS serialization are unchanged. Implementation, tests and qualification
are recorded once in the [journal usability plan](../journal_search_20261129/plan.md#journal-usability-increment).
The shared [native checkpoint](../journal_search_20261129/native-checkpoint.json)
records this follow-up's accepted source and artifact. Metadata identifies that
source; PR #155's original checkpoint retains the baseline evidence.

## Configured-hours follow-up

- [x] Merge and test the optional working-hours calculation with local windows
  and daylight saving changes. It classifies call starts outside configured
  hours and preserves the selected window and denominator. [PR #180](https://github.com/edithatogo/CallTrack/pull/180) · [Android 17 result](https://github.com/edithatogo/CallTrack/actions/runs/46554167390)
- [x] Add explicit user-defined working-hours settings and present the result in
  the Journal. Qualify labels, time zones, large text and accessibility on the
  integrating source. The completed baseline summaries remain available.

[PR #194](https://github.com/edithatogo/CallTrack/pull/194) merged reviewed
working days and times for the active Journal session. Apply updates the
outside-hours count from the current selection and snapshot time zone.
Cancel preserves the applied hours, and Clear removes them.

Local strict Gradle checks and screenshot verification passed. The original
phone and expanded captures passed explicit accessibility checks at 200%
text in RTL. Review follow-up `3991ed4` closes the editor when the control is
disabled. The existing native journey now verifies that re-enabling it
leaves the editor closed and preserves the applied result. The receiving
[hosted Android 17 run](https://github.com/edithatogo/CallTrack/actions/runs/47258296840)
executed that journey on PR head `fb5b38eb`. The protected checks passed.

## Post-release recorded intervals (#208)

- [~] Candidate computes the union of whole recorded intervals and the excess of
  summed source durations over that union in exact milliseconds. Zero-duration
  records contribute no interval. All applied matches are included, even if a
  recorded call extends beyond the date boundary; existing duration, denominator,
  timezone and truncation remain unchanged. Display whole seconds, rounded down.
  This is not an observed workload, billable time or fatigue estimate. Local
  isolated JVM validation passed seven named cases and 250 randomized occupancy
  oracle comparisons on Kotlin 1.9.0/JDK 21 using the exact existing CallRecord
  blob and candidate interval implementation; selected Kotlin/JDK and Android
  UI/native checks remain pending.
- [ ] Add explicitly configured roster-overlap measures, local-time heatmaps,
  defined interruption-cluster thresholds and aggregate export only after
  denominator, DST, privacy and native accessibility acceptance.
