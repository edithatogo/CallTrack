# Track 30 — Callback queue and reminders

[Specification](spec.md) · [Plan](plan.md) · [Metadata](metadata.json)

Add an opt-in callback workflow and local reminders tied to user-authored call outcomes; opening a dialer remains a separate explicit action.

The bounded queue, explicit saved-note entry, generated schema and preserving
migration are accepted and merged through PR #162. The native harness also includes
a separate process-persistence and delete-approval recovery gate. The [plan](plan.md)
records notification delivery after a normal Android 17 emulator restart and
the [hosted crash-window pass](plan.md#crash-window-candidate-on-android-17) in
PR #188. Autonomous timing, physical notification delivery and release
qualification remain open.

Approved as part of the [Android product sequence](../../product-roadmap-android17.md). Shared implementation and qualification results belong in the [current checkpoint](../../product-roadmap-android17.md#callback-recovery-candidate--track-30). A planned or in-progress track is not a public-release claim.
