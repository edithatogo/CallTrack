# Track 29 — Portability, restore and privacy controls

[Specification](spec.md) · [Plan](plan.md) · [Bundle format](formats.md) · [Metadata](metadata.json)

Transfer reviewed authored annotations through a versioned readable JSON file
or a passphrase-protected [encrypted backup](formats.md#encrypted-annotation-backup).
Preview and explicit selection precede atomic restoration. The separate
[saved-filter transfer](formats.md#saved-journal-filters) uses readable JSON for
up to three filters. Restore reviews source-specific slots against this device
and fills selected empty slots. The journal still requires Apply.

[Encrypted callback transfer](formats.md#encrypted-callback-transfer) restores
selected callbacks with reminders off. [Retention and erasure](formats.md#retention-and-erasure)
preview app-owned annotations and callbacks by age or across all ages before
deleting the confirmed revisions.

Approved as part of the [Android product sequence](../../product-roadmap-android17.md).
See the [development qualification](plan.md#source-mapping-callback-transfer-and-erasure)
and the [signed release gates](../../tracks/release_20261020/verification.md#active-release-gates).
