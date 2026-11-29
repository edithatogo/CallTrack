# Specification: Reviewed routing and privacy rules

Requirement: [R34](../../requirements.md#approved-android-product-successors--2026-11-29). Extend the existing source-to-calendar routes with understandable exclusions, work/personal rules and privacy choices, using a dry-run review and deterministic precedence.

Build on Track 23's approved source-to-calendar routing and existing DurableDelivery ownership. New rules need deterministic precedence, a read-only preview of representative matches and explicit confirmation before a new activation period. Treat unmatched/ambiguous inputs conservatively; a source/contact/profile change cannot silently widen disclosure.

Reuse current settings/DataStore, call identity, per-calendar cursors and receipts. Prefer a small typed rule set over a generic rules engine, scripting, plugin framework or another scheduler. Keep per-destination identity validation, pause/cancellation, no silent replay, and preservation of user edits/deletions. Cross-profile data movement, native-provider coverage and any future direct cloud adapter retain their own acceptance boundaries.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
