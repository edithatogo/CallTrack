# Track 29 — Portability, restore and privacy controls

[Specification](spec.md) · [Plan](plan.md) · [Bundle format](formats.md) · [Metadata](metadata.json)

Transfer reviewed authored annotations through a versioned readable JSON file
or a passphrase-protected [encrypted backup](formats.md#encrypted-annotation-backup).
Preview and explicit selection precede atomic restoration. The separate
[saved-filter transfer](supported-settings-increment.md#android-17-integration--2-december-2026)
uses readable JSON for up to three All sources filters. Restore fills selected
empty slots. The journal still requires Apply. Callback transfer, source-specific
filter mapping, retention and bulk erasure remain open.

Approved as part of the [Android product sequence](../../product-roadmap-android17.md).
Implementation is in progress. Shared qualification results belong in the
[current checkpoint](../../product-roadmap-android17.md#implementation-checkpoint);
authored code and local static/API checks are not a public-release claim.
