# Specification: Callback queue and reminders

Requirement: [R33](../../requirements.md#approved-android-product-successors--2026-11-29). Add an opt-in callback workflow and local reminders tied to user-authored call outcomes; opening a dialer remains a separate explicit action.

Support a user-managed callback queue with due time, completion and snooze, preserving authored notes through edits and restore. Use the established Room/StateFlow stack and native notifications, with WorkManager for deferrable reminders. Do not promise exact delivery or request exact-alarm access by default; denied notification permission and OEM scheduling restrictions must have clear behavior.

A reminder does not place a call, send a text/email, add an attendee or trigger calendar delivery. Prefer an explicit ACTION_DIAL handoff over a new call permission. Qualify timezone changes, reboot, process death, duplicate reminders, completion/cancellation races and restoration. Evidence must distinguish queue correctness from actual notification delivery.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
