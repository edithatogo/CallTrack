# Track 29 — Portability, restore and privacy controls

[Specification](spec.md) · [Plan](plan.md) · [Bundle format](formats.md) · [Metadata](metadata.json)

Transfer reviewed authored annotations through a versioned readable JSON file
or a passphrase-protected [encrypted backup](formats.md#encrypted-annotation-backup).
Preview and explicit selection precede atomic restoration; imported content never
authorizes automatic delivery. The first implementation excludes settings,
callbacks and every source/delivery reference.

Approved as part of the [Android product sequence](../../product-roadmap-android17.md).
Implementation is in progress. Shared qualification results belong in the
[current checkpoint](../../product-roadmap-android17.md#implementation-checkpoint);
authored code and local static/API checks are not a public-release claim.
