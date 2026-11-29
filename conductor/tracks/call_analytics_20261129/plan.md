# Plan: Call summaries and analysis

Implementation in progress; acceptance remains pending until recorded.

- [x] Define denominators, duration units, timezone boundaries and incomplete-coverage labels.
- [~] Implement summaries over the journal selection without an additional persistence or analytics dependency; code is present and qualification is pending.
- [~] Qualify empty/mixed/zero-duration data, overflow handling and date/source selection consistency. Initial core/ViewModel contracts passed at the shared checkpoint; the mixed-source/local-midnight export contract awaits the corrected-source JVM run.
- [~] Verify that summary totals can be recomputed from the exported matching source rows. An independent JSON contract now asserts explicit type/source/day totals, zero-duration and overlapping calls across local midnight; execution remains pending. This increment exports call facts, not separate aggregate reports.
- [ ] Bind accepted tests and remaining native checks to the shared checkpoint.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
