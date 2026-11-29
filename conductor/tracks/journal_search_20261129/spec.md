# Specification: Call journal and search

Requirement: [R28](../../requirements.md#approved-android-product-successors--2026-11-29). Read the Android call history as a bounded journal with source, direction, date and text filters. Reuse the existing Android attribution and call model; browsing does not activate logging, create import sessions or write calendar events.

The journal is a read-only view of Android's available call history. The initial screen supports a deliberate bounded query, clear empty/permission/error states, chronological rows, and filtering by source, direction, date and text. An installed app is not evidence of captured calls; show only correctly attributed shared history and preserve unknown identities.

Load at most 10,000 rows ordered by date descending and row ID descending. Filters apply across that complete loaded snapshot; render 50 rows per page. Keep the query and raw snapshot in memory and clear them on pause or permission loss. Do not claim that matches outside the loaded bound were searched.

Reuse the existing CallLog access, CallRecord/CallIdentity selection rules, Compose controls, Navigation 3, Hilt and StateFlow. Do not create a second call-history database or copy raw phone history into delivery receipts. A bounded result must disclose truncation instead of presenting itself as complete history. Calendar-delivery status is a separate fact and must not be inferred from source presence.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
