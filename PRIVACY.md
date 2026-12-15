# Development data lifecycle

This development note includes pilot changes as of 13 December 2026.
Publication and retention checks remain open. See the
[release readiness track](conductor/tracks/release_20261020/index.md).

The account-aware pilot reads bounded unified history on request. The manual
review shows the latest eligible call or up to 50 selected calls. Review is
required before writing. With optional phone access, account discovery uses
enabled Telecom handles and permitted subscription metadata. Matching uses
profile, component and account ID. Only fingerprints of these account identifiers
are saved as route tokens. Treat fingerprints as sensitive.

An explicitly created local calendar is unsynced. Other applications with
Android calendar access may read it. The pause tile, optional widget counts and
review alerts omit names, numbers and calendar labels. Review notifications
open the app and have no direct write action. Pending reviews retain the local
row ID, call time, route, generation, calendar binding and call fingerprint.
Dismissal or verified approval removes that candidate. A changed activation
blocks approval of older candidates. The user can still dismiss them.

Explicitly enabled automatic logging and confirmed historical imports read bounded call metadata.
Fields include row ID, time, duration, type, cached name, number, number presentation
and phone-account ID. App routes also use the system's shared call history and
record the calling app's package in its calendar entry. The source picker uses
targeted installed-app lookups and inspects app attribution from shared entries.
It does not request contacts, SMS,
microphone or location access. The manifest omits INTERNET. Calendar software may
still synchronize an event to the chosen account and disclose it to that calendar's
members. Private/free event flags do not encrypt content or revoke calendar access.

| Location | Data and purpose | Retention/deletion behaviour now |
|---|---|---|
| Android call-log provider | Source call metadata | Owned by the system; this app does not delete source rows |
| Proto DataStore `calltrack_settings.pb` | Random source namespace, selected calendar ID and versioned automatic activation settings (generation, enabled state, selected source and calendar pairs, calendar identity hashes, timezone, start and type flags) | Preserving migration from private `slice` preferences; retained across restart; no in-app reset workflow |
| Pending reviews in Proto DataStore | Row ID, time, hashed binding, source token or group, calendar ID and policy generation. No caller text. | Retained across restart for approval or dismissal. Uncertain sources and stale approvals require a new review. Per-route readback records contain source, calendar and generation only. |
| Reviewed per-calendar rules in the same DataStore | Optional time profile, minimum duration, hidden-presentation exclusion, caller-detail policy and explicitly entered excluded phone numbers | Saved only on explicit activation and retained while logging is paused. Changing rules applies to a new activation period; clearing an exclusion does not erase old settings pages or provider copies |
| Private `calltrack-ledger.db`, schema7 | Source/destination keys, event IDs, fingerprints, outbox state, operation owner/generation and source instant/actual duration/raw type/presentation | Room 3 owns preserving migrations and transactions; retained for duplicate prevention and recovery; no age-based expiry |
| Outbox personal payload | Frozen event title/description/time data for interrupted delivery | DurableDelivery clears payload on confirmed/review/suppressed transitions; remaining payload expires seven days after storage, checked on access and in bounded maintenance batches; migration gives existing payloads of unknown age seven days from migration |
| Private scan checkpoints | Operation owner/generation, source namespace, frozen upper and last processed IDs and hashed source bindings | Retained for recovery; no expiry or automatic cleanup yet; no caller names/numbers stored |
| Private `calltrack-imports.db`, schema3 | Import ID, selected call source and destination/timezone/range/type policy, phase/revision, counts, source checkpoints and candidate IDs/keys/hash bindings and per-candidate result codes | Room 3 owns preserving migrations; retained across cancellation/completion for progress/review; no expiry or deletion UI yet. No names/numbers or rendered event payload stored in preview rows |
| WorkManager private database and execution status | Work IDs/class names, activation generation, scheduling/retry metadata and nonpersonal result/timestamp/counts, per-attempt random status token and recorded failure count; callback work carries only opaque callback UUID/generation or a recovery flag | Framework-managed work retention; latest status preferences retained until replaced/uninstall. No caller names/numbers, callback labels or annotation UUIDs in work inputs/outputs; an uncertain status commit is hidden in-process until a successful publication or disk reload after restart |
| Selected calendar provider | Title, description, start/end, timezone and app marker; name/number may be included | Remains after uninstall; calendar/provider controls cloud retention and deletion |
| Journal screen memory | Up to 10,000 latest source rows, filtered views, cached-name/number search and derived actual-duration summaries | No journal database, saved-state payload or persistent search index. Raw snapshot/results and search text clear on pause and observed permission loss. Read jobs cancel and late results are ignored; discarded memory is not a forensic-erasure guarantee |
| Rules review memory | User-authored draft rules and count-only preview of the bounded recent journal | Raw source rows are discarded after evaluation. Permission loss, backgrounding or changed rules/selections invalidate the preview. Draft rules and approval are not stored in process-state bundles; committed rules remain in DataStore |
| Explicit document export | CSV, versioned JSON or ICS of all filtered loaded rows; names and numbers are independent opt-ins and presentation restrictions override them | Reviewed encoded bytes may remain only during an explicit picker/save operation; consumed/cancelled buffers are cleared. Process death invalidates pending export. Permission is checked again before/during writing. Files at the selected provider can outlive the app, may sync to cloud and must be managed by the user; failure can leave a partial file |
| Private `calltrack-annotations.db`, schema2 candidate | User-authored notes, tags and outcomes with UUID, revision and timestamps; optional historical reference stores hashed source identity/binding and original time/duration/type/source, without copying cached caller names/numbers | Independent Room storage, explicit revision-checked edit/delete, no age expiry or automatic deletion when the source disappears. The additive callback migration preserves annotation rows/tags; generated schema-1 retention and actual native migration acceptance remain gates. Saved content is available without provider permissions. Historical references never automatically attach to current call rows; notes may themselves contain personal information the user types |
| Callback table in the authored database | User-entered label and optional reviewed phone number, due instant/saved timezone, completion, independent UUID/revision/reminder generation and optional authored annotation UUID | At most 1,000 saved callbacks; explicit edit/snooze/complete/delete. No age expiry, source-field copy or cascading deletion with notes. Completion disables reminders; deletion removes only this callback and cancels its notification/work. Call/calendar permission loss leaves the queue available |
| Android callback notifications | Generic due-callback title/body and opaque stable notification tag; opening the notification navigates to the queue without note, phone or annotation extras | Explicit opt-in and POST_NOTIFICATIONS access required. Completion, snooze, editing and deletion cancel the previous notification; user dismissal is controlled by Android. A submitted notification does not establish that the user saw it |
| Annotation editor memory | Unsaved text, tags, outcome and an explicitly reviewed source selection | Unsaved changes remain in memory and are not saved-state/backup content. Pause discards uncommitted source authority; returning requires a fresh source check or explicit choice to continue unlinked. Committed notes remain independently durable |
| Explicit annotation file | Selected authored UUIDs, revisions, timestamps, notes, tags and outcomes in a passphrase-protected JWE backup or a deliberately selected readable JSON file | The passphrase is required to open an encrypted backup on any installation. Readable files can expose typed personal information. Preview and select records before atomic restore, which keeps existing content on conflict and leaves restored notes unlinked. Process death invalidates the picker request. The storage provider can retain copies and interrupted writes can leave partial files |
| Local developer evidence | Toolchain paths, hashes, synthetic fixture receipts and test output | `.local` excluded from Git; no automated expiry implemented |

Callbacks add no exact-alarm, call, SMS, contact, calendar-write or network permission.
Only an explicit number review can open ACTION_DIAL; the user must start the call
in the dialer. WorkManager reminders and periodic recovery can be delayed by
Android, reboot, clock changes or device settings. Permission/channel denial
retains the queue and records a blocked reminder. Stable tags and only-alert-once
reduce duplicate alerts after an interrupted post, without promising exactly-once
delivery. Unconfirmed scheduling keeps the authored callback in a visible retry
state; reopening the queue retries scheduling. That failure path does not promise
durable background recovery. The separate annotation portability contract excludes
callbacks and reminders; saving an annotation file is not a callback backup. Cleanup retries also retain completed or disabled callbacks without reactivating reminders. If notification or work cancellation fails during deletion, the callback remains saved and the UI explicitly reports that deletion has not completed.

The manual latest-call action and automatic worker now share DurableDelivery receipts.
Per-calendar caller-detail rules can omit the number or both name and number from
new automatic events. Time, duration, direction and source-app metadata remain;
cached names can contain identifying information. This is not anonymisation.
The rules do not rewrite previously saved events or broaden already frozen pending
payloads. Source signatures and deduplication receipts keep their original meaning.
Automatic settings require explicit activation; opening that settings screen can
request recovery only for a previously enabled policy. Historical import controls now expose bounded preview/confirmation, saved sessions
and stop/resume/cancel. Recovery controls can now check existing effects or suppress a receipt without
calendar writes. A separate, explicit reapproval can insert an unchanged, never-attempted
frozen event after showing its original data and destination; it uses fresh ownership
and does not reactivate the original operation. Suppression clears the pending personal payload but retains source
facts/keys/hashes and any event ID; it is not deletion of all personal metadata or
of calendar data. Recovery includes a bounded expired-payload clearing action.
An expired never-attempted receipt cannot insert automatically: a confirmed historical
import must collect matching fresh source data. Inactivity, clock changes and Android
background deferral can delay clearing; this is not a wall-clock erasure guarantee.
[Track4](conductor/archive/parity_20261020/handoff.md) records selected-emulator
acceptance; [Track6](conductor/tracks/kotlin_20261020/index.md) separately binds the
Kotlin migration. The [release verification record](conductor/tracks/release_20261020/verification.md)
separately records selected signed-candidate physical and Google readback evidence;
remaining physical and operational acceptance is not inherited by new feature code.
Schema1–6 receipts and pending rows have preserving migration paths to schema7,
and import schemas1–2 migrate to schema3. Older source facts
remain unknown; they are never inferred from event marker length. New source facts
survive payload clearing and remain potentially sensitive; no age-based expiry is
implemented for them or operation metadata. Clearing an outbox payload is logical
removal from that row; it is not forensic erasure of SQLite pages/backups. Hashes and
source/event identifiers remain potentially linkable metadata, not anonymized data.
Track6 removes the unreachable inherited HTTP sync/settings code, old unexported
activity and disabled boot receiver. Old preference/data files are not cleared or
reactivated. No direct network connector is implemented; artifact/licence review
remains a release gate.

Backup and device-transfer rules explicitly exclude app data; those declarations
are not a cross-device recovery guarantee. Clearing app data or uninstalling loses
receipts/namespace while calendar events can remain, creating a duplicate risk on
later import. Do not use either action as a normal retry or downgrade procedure.
Revoking access prevents future permitted operations; it does not retract events
already shared with the calendar. No automatic delete-all or remote erasure is
implemented. Manually review the exact destination/provider copies before deletion.

Before an alpha: retain source-bound native retention/recovery/UI and namespace
qualification for the candidate, complete release/operational acceptance, and audit
merged release permissions and logging; explain calendar sharing before first write;
verify actual backup/restore behaviour. Do not publish a policy promising those
controls before their runtime evidence exists. Direct Graph/Google/CalDAV adapters
would require a fresh lifecycle and consent review in the destinations track.
