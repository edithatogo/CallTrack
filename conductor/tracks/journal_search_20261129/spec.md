# Specification: Call journal and search

Requirement: [R28](../../requirements.md#approved-android-product-successors--2026-11-29). Read the Android call history as a bounded journal with source, direction, date and text filters. Reuse the existing Android attribution and call model; browsing does not activate logging, create import sessions or write calendar events.

The journal is a read-only view of Android's available call history. The initial screen supports a deliberate bounded query, clear empty/permission/error states, chronological rows, and filtering by source, direction, date and text. An installed app is not evidence of captured calls; show only correctly attributed shared history and preserve unknown identities.

Load at most 10,000 rows ordered by date descending and row ID descending. Filters apply across that complete loaded snapshot; render 50 rows per page. Keep the query and raw snapshot in memory and clear them on pause or permission loss. Do not claim that matches outside the loaded bound were searched.

Reuse the existing CallLog access, CallRecord/CallIdentity selection rules, Compose controls, Navigation 3, Hilt and StateFlow. Do not create a second call-history database or copy raw phone history into delivery receipts. A bounded result must disclose truncation instead of presenting itself as complete history. Calendar-delivery status is a separate fact and must not be inferred from source presence.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.

## Persistent filter preset follow-up

Use the existing typed Proto DataStore, with an additive field and three fixed
numbered slots. Persist only relative date choice (today, yesterday, week, month
or all), selected source (all, phone, unattributed or a bounded valid app
package identifier) and direction flags. Do not persist search text, identity
choices, call rows, calendar IDs or activation/delivery state. The user explicitly
saves/replaces/clears a slot. Saving a custom absolute range is unsupported in
this first contract unless it exactly matches a relative shortcut; explain the
relative semantics before save. Recall recomputes the relative bounds against
the currently loaded snapshot, preserves transient query/identity choices and
requires the existing Apply action before refresh or export. A source with zero loaded calls
stays selected and gets an explanatory message. Closing the dialog abandons
its unsaved review. A stale slot update leaves newer values intact. No automatic
query, export or delivery.

- [x] Qualify typed slot capture/recall, validation and atomic DataStore
  save/replace/clear, preserving unrelated settings and failed-write recovery.
- [x] Integrate explicit UI actions after the journal detail and date picker
  branches qualify; test dirty-state/export blocking, cancellation, lifecycle,
  source availability, localization and accessibility. No preset content enters
  a durable navigation key. The protected Android 17 suite includes this journey.
