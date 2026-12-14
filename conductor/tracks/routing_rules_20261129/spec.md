# Specification: Reviewed routing and privacy rules

Requirement: [R34](../../requirements.md#approved-android-product-successors--2026-11-29). Extend the existing source-to-calendar routes with understandable exclusions, work/personal rules and privacy choices, using a dry-run review and deterministic precedence.

Build on Track 23's approved source-to-calendar routing and existing DurableDelivery ownership. New rules need deterministic precedence, a read-only preview of representative matches and explicit confirmation before a new activation period. Treat unmatched/ambiguous inputs conservatively; a source/contact/profile change cannot silently widen disclosure.

Reuse current settings/DataStore, call identity, per-calendar cursors and receipts. Prefer a small typed rule set over a generic rules engine, scripting, plugin framework or another scheduler. Keep per-destination identity validation, pause/cancellation, no silent replay, and preservation of user edits/deletions. Cross-profile data movement, native-provider coverage and any future direct cloud adapter retain their own acceptance boundaries.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.


## Implemented vocabulary and precedence

Source and direction selection are the outer boundary. Within each destination,
all enabled filters must match: minimum actual seconds (0–86,400), hidden-presentation
exclusion, up to 50 exact dial-number exclusions and a call-start time profile.
Profiles are any time, weekdays, weekends, or weekdays from 09:00 inclusive to
17:00 exclusive in the activation's saved timezone. Multiple calendars may
intentionally match the same call; their receipts and cursors stay independent.

Number matching strips only ASCII spaces, parentheses, dots and dashes and retains
an optional leading plus. It does not infer country codes or match contacts. With
any number exclusion, unavailable, withheld or unparseable identities are excluded
conservatively. Persisted exclusions contain the explicitly entered numbers.
A removed/reselected destination retains its draft rules for review.

Caller-detail choices are the unchanged legacy mapping, cached name only without
number fallback, and hiding both name and number. Event time, duration, direction,
calling app and deduplication marker remain. A cached name may itself identify a
person. These controls are not anonymisation and do not rewrite old events or
source signatures. Pending payloads remain bound to their original operation and
new generations cannot take ownership of them.

## Review and persistence

A changed or nondefault rule set requires an explicit read-only preview of the
bounded recent journal snapshot. Only counts per destination, coverage and the
captured timezone survive evaluation; raw call records are discarded. The preview
is illustrative and neither replays history nor predicts future calls. Changing
rules, source selection, directions, permissions or screen lifecycle invalidates
it. Confirmation displays each calendar's filters, caller-detail policy and
normalised exclusions, then publishes a new activation period through the existing
DataStore and scheduling commit boundary. Invalid input blocks activation.

Draft rules and preview authority are not saved in process-state bundles. Existing
committed rules are loaded after process recreation and need a fresh review before
reactivation. Opening settings and choosing a time profile do not enable logging.
Legacy settings without `RoutingPolicy` decode unchanged; unknown policy versions
and enum names fail closed. No destructive migration or settings reset is added.

## Approved pilot extension

Require explicit approval per review candidate. Recheck the call, generation, source, disclosure rules and bound destination. Test overlapping routes, stale and cancelled approval and restart with zero unauthorised writes.
