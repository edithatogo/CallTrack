# Specification: Call summaries and analysis

Requirement: [R29](../../requirements.md#approved-android-product-successors--2026-11-29). Compute call counts, actual duration and direction/source summaries from the reviewed journal selection. Show the time window and incomplete-coverage caveats with the results.

Derive summaries from the exact journal result used for review/export. Report call counts, actual talk duration and counts by direction; add source/day breakdowns only when their input and labels are available. Zero-duration missed calls do not acquire a talk minute because calendar display uses a one-minute marker.

Reuse Kotlin collection operations and java.time. No analytics SDK, charting package, telemetry backend or persistent aggregate database is needed for the first slice. Overflow, invalid duration, empty data, local dates/timezones and truncated query coverage require explicit behavior. Summaries describe available source records, not verified calendar delivery, clinical activity, billable work or complete app-call coverage.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
