# Specification: Callback queue and reminders

Requirement: [R33](../../requirements.md#approved-android-product-successors--2026-11-29). Add an opt-in callback workflow and local reminders tied to user-authored call outcomes; opening a dialer remains a separate explicit action.

Support a user-managed callback queue with due time, completion and snooze, preserving authored notes through edits and restore. Use the established Room/StateFlow stack and native notifications, with WorkManager for deferrable reminders. Do not promise exact delivery or request exact-alarm access by default; denied notification permission and OEM scheduling restrictions must have clear behavior.

A reminder does not place a call, send a text/email, add an attendee or trigger calendar delivery. Prefer an explicit ACTION_DIAL handoff over a new call permission. Qualify timezone changes, reboot, process death, duplicate reminders, completion/cancellation races and restoration. Evidence must distinguish queue correctness from actual notification delivery.

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.

## Current implementation contract

The original product sequence placed callbacks after portability. The user has
authorized parallel implementation; the technical dependency is Track 28's
authored-data owner. Track 29's initial annotation bundle explicitly excludes
callbacks and reminders. A callback queue is not represented as backed up by
that format. Shared release and qualification gates remain unchanged.

Callbacks have independent random UUIDs, optimistic revisions and reminder
generations. The optional annotation UUID is historical authored context, with
no cascading foreign key. Deleting a note, losing source history or revoking
call/calendar access does not delete or disable the saved queue. The authored
Room database advances from schema 1 to 2 using an additive callbacks table and
index; annotation rows/tags and installed ledger/import databases are unchanged.
Retain generated schema 1 before integrating schema 2, and qualify the actual
preserving migration rather than inferring it from a successful compilation.
The native migration fixture loads retained schema 1 from test assets, using its
entity/index SQL and Room master setup queries, including its generated identity.
The native build input receipt binds tracked schema JSON; newly generated schema
outputs have a separate output receipt and are not mistaken for changed inputs.
No handwritten replacement schema or invented identity is an accepted baseline.

The queue supports create/edit, due/completed views, one-hour snooze, completion
and confirmed deletion. It stores at most 1,000 callbacks and presents 25 rows
per page. Due times are absolute instants with the reviewed timezone retained;
device timezone changes do not move them. Skipped or ambiguous local times are
rejected for explicit correction. Saved changes survive process death; unsaved
drafts have no process-death recovery promise.

Notifications default off and use only a generic title/body. Labels, phone
numbers and note identifiers are absent from notification content and intents.
Permission or channel denial leaves the queue usable and records a blocked
reminder state. The user explicitly requests notification access or settings;
opening the screen does not grant permission or opt in. Reopening reconciles
previously opted-in reminders after access is restored.

WorkManager uses a unique callback/generation name and a stable callback tag.
For a reminder-enabled save, the coordinator first attempts to commit durable
periodic recovery. When that succeeds, recovery can repair a crash between the
save and one-off scheduling. When scheduling cannot be confirmed, the authored
callback is still saved with an explicit retry state, and reopening the queue
retries scheduling. That failure path does not promise durable background recovery.
There is no exact alarm or delivery deadline. A worker checks due time and the
persisted generation, and a shared coordinator serializes posting with completion,
snooze and deletion. Completion/deletion cancels the stable notification and
invalidates old work. Platform reboot recovery remains WorkManager's responsibility
and must be qualified on Android; changing the clock can delay deferrable work.

A post-before-marker crash can submit a notification again. The stable tag and
`onlyAlertOnce` replace an existing notification quietly, but this is best-effort
at-least-once behavior, not exactly-once delivery or proof that the user saw it.
Only after Android accepts a post is its generation marked submitted.

The optional dialer number is entered by the user, validated as an ordinary
number and shown again for explicit confirmation. The handoff uses ACTION_DIAL;
the user must start the call in the dialer. No CALL_PHONE, SMS, exact-alarm,
calendar-write or networking permission is added for callbacks. The only new
runtime permission is POST_NOTIFICATIONS. Native fixtures use synthetic owned
records and emulator-only generic notifications, with exact cleanup.

## Cancellation failure and reviewed dialing

Commit cleanup intent with every authored edit before platform effects. Guard
notification and WorkManager cancellation independently. Completed/disabled retry
rows remain discoverable, but cleanup must not re-enable or post their reminders.
A known durable save closes its editor and reports reminder retry when platform
cleanup fails. Deletion requires both cancellations before removing durable
identity; a failure leaves the row visible and explicitly reports that it has not
been deleted. A later retry must not overwrite a newer authored revision.

Clear a dial confirmation when the screen pauses, consume it once, and reject a
reviewed row whose current revision or number differs. Model string output must
not contain private labels, numbers or authored/annotation identifiers.
