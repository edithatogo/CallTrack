# Plan: Callback queue and reminders

Approved planned successor; implementation has not started.

- [ ] Define callback state, reminder policy and permission-denied behavior.
- [ ] Implement durable queue and native UI reusing annotations, Room and StateFlow.
- [ ] Implement opt-in notifications with existing WorkManager and safe explicit dialer handoff.
- [ ] Qualify cancellation, completed items, timezone/reboot, duplicates and permission changes.
- [ ] Record device notification/accessibility evidence without making live calls or sending messages.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
