# CallTrack feature status — 5 December 2026

The application targets **Android 17 (API 37)** and remains in development and
release qualification. There is no published release at this checkpoint. A passing
emulator or source test does not qualify a signed public release. Consult
[the active scope](conductor/active-scope.json), [Conductor tracks](conductor/tracks.md)
and [release gates](RELEASING.md). New development features below have their own
[implementation checkpoint](conductor/product-roadmap-android17.md#implementation-checkpoint).

| Capability | Code | Qualification / limitations |
|---|---|---|
| Manual log-latest-call to selected writable calendar | Implemented | Native CallLog/CalendarContract, explicit action, receipt readback; permission gating |
| Automatic call-log capture | Implemented | Incoming/outgoing/missed filters; enable/pause; WorkManager prompt and periodic catch-up; best-effort, not exact scheduling |
| Call sources and calendar routing | Implemented in the dev app | Phone calls and app calls shared with Android 17. Choose one or more writable calendars per source in **Automatic logging settings** and review the routes before applying. [Track 23](conductor/tracks/android17_call_routing_20261125/index.md) |
| Call event mapping | Implemented | Direction, start/end/duration, timezone, name or privacy-preserving fallback, private/free, no invitations |
| Historical range import | Implemented in the dev app | Select phone calls or a participating app and a writable calendar. The read-only preview and saved session bind the selected source and destination. Earlier sessions retain phone-call scope. |
| Durable delivery and reconciliation | Implemented | Original source identities, per-destination deduplication, pending attempts, uncertain write review, edit/deletion protection; no silent duplicate insert |
| Recovery and retention | Implemented | Existing event readback, review/suppress/reapprove, bounded payload retention, no auto-overwrite |
| Android permissions/lifecycle | Implemented | Read-call-log, phone state and calendar permissions, revocation, process-death/reboot/Doze/offline recovery tested synthetically |
| Android UI | Implemented | Native Compose roots for manual logging, automatic settings, import and recovery. [Track 14](conductor/tracks/compose_app_20261021/implementation-evidence.md) |
| Android Calendar Provider integration | Implemented | Select writable local or account-backed calendars exposed in Android. The calendar service handles sync. The Outlook cloud route awaits a writable exported test calendar and independent readback. |
| Debug/privacy hardening | Implemented | No raw call fields in worker input/logs; backup/data extraction exclusions; synthetic tests and code/security workflows |
| Room 3.0.3 databases | Implemented | Suspend DAOs and preserving migrations for both existing database files. [Track 22](conductor/archive/room3_android17_20261124/plan.md) |
| Call journal and search | Implemented; date-shortcut follow-up natively qualified in PR #165 | Up to the latest 10,000 available unified-history rows, ordered by start and ID; 50-row pages. Name/number search handles accents, case and literal punctuation. Source/type/date/text filters apply to all loaded rows. Today/yesterday/Monday-week/month shortcuts use the loaded snapshot's date and zone; Clear dates preserves other filters. Apply remains explicit. No calendar permission needed. [Track 25](conductor/archive/journal_search_20261129/plan.md#journal-usability-increment) |
| Activity and duration summaries | Implemented; readable-duration follow-up natively qualified in PR #165 | Counts by type, source and start date; sums recorded seconds once per row, including zero. Rows and summaries display localized hours/minutes/seconds without changing exported seconds or aggregate precision. Coverage, timezone and snapshot time remain visible. No calendar-marker/billing rounding or overlap deduction. [Track 26](conductor/archive/call_analytics_20261129/plan.md#readable-duration-follow-up) |
| CSV, JSON and ICS files | Implemented; source-bound native acceptance passed in PR #155 | Explicit export of all filtered loaded rows through the document picker. Names/numbers separately opt-in; withheld identities remain hidden. Frozen review, 5 MiB limit, cancellation/permission checks, partial-file reporting. Files are not portable backups or delivery receipts. [Track 27](conductor/archive/call_exports_20261129/index.md) |
| Notes, tags and outcomes | Implemented; accepted and merged in PR #158 | Independent Room store; permission-free saved notes, literal note/tag search, explicit editing and deletion, stable UUIDs and revision conflicts. Editor recreation followed by Cancel is qualified. A fresh check can attach an explicitly historical call reference; source disappearance never deletes authored content. [Track 28](conductor/archive/call_annotations_20261129/native-checkpoint.json) |
| Authored annotation portability | Readable JSON and encrypted backup | Select notes, tags and outcomes for a passphrase-protected backup or readable JSON export. The file carries up to 1,000 annotations and 5 MiB of readable content. Preview and select what to restore. Existing content is retained on conflict and recovered notes start unlinked. [Track 29](conductor/archive/portable_privacy_20261129/index.md) |
| Callback queue and private reminders | Bounded native/migration increment accepted and merged in PR #162 | Durable due/completed queue, editing, one-hour snooze and confirmed deletion; 25-row pages and a 1,000-record cap. Saved notes can explicitly open the queue with their authored UUID. Generic notifications are opt-in and use existing WorkManager; denied access leaves the queue usable. An entered number requires separate review before ACTION_DIAL. Android 17 emulator restart and native process-death crash windows passed; physical notification, autonomous timing and release checks remain. [Track 30](conductor/tracks/callback_workflow_20261129/index.md) |
| Reviewed rules per calendar | Bounded native increment accepted and merged in PR #157 | Source/direction filters plus exact number exclusions, minimum duration, hidden-presentation exclusion, weekday/weekend/work-hour profiles and caller-detail redaction. Count-only preview, Cancel, explicit activation and per-calendar provider filtering passed on source `044590cf`; existing events remain protected. Affected physical/account routes and release gates remain. [Track 31](conductor/tracks/routing_rules_20261129/native-checkpoint.json) |

## Planned active Android 17 work

| Priority | Work / owner | Acceptance |
|---|---|---|
| P0 | FOSS first release and privacy/legal suitability — [release track](conductor/tracks/release_20261020/index.md) | Production package/signing/key custody, code/source/licence, `READ_CALL_LOG` distribution eligibility, physical/OEM and cloud route acceptance and observation |
| P1 | Qualify Android 17 call routes — [Track 23](conductor/tracks/android17_call_routing_20261125/plan.md) | A controlled call and provider readback establish coverage for each selected app and nominated calendar |
| Complete development increment | Journal, summaries and export — [Tracks 25–27](conductor/product-roadmap-android17.md) | PR #155 retains its initial acceptance. The [PR #165 usability checkpoint](conductor/archive/journal_search_20261129/native-checkpoint.json) qualifies date shortcuts and readable durations; serializers and exact exported seconds are unchanged |
| Complete development increment | Notes, outcomes and tags — [Track 28](conductor/archive/call_annotations_20261129/index.md) | PR #158 merged after fresh Android/Room/editor and cancel-after-recreation acceptance; generated schema 1 retained. Public release remains separate |
| Complete development increment | Privacy and portable recovery — [Track 29](conductor/archive/portable_privacy_20261129/index.md) | PR #198 completed reviewed saved-filter source mapping, encrypted callback transfer (reminders off), retention and bulk erasure. Delivery receipts and authority are not restored; release remains separate |
| P3 · qualifying | Callback workflow — [Track 30](conductor/tracks/callback_workflow_20261129/index.md) | Preserving migration, native methods, emulator restart and native crash-window checks passed; autonomous timing, physical notification and release checks remain |
| P3 · release qualifying | Reviewed routing — [Track 31](conductor/tracks/routing_rules_20261129/index.md) | Source `044590cf` passed all five routing cases and all four native suites, then merged in PR #157. Requalify affected physical/account routes and the signed release candidate; the existing durable writer remains authoritative |
| Partially qualified | Android 17 usability, reliability and emerging APIs — [Track 32](conductor/tracks/android17_frontier_20261130/index.md) | Diagnostics, picker, screen protection, launcher shortcuts and widget merged; trigger recovery #201, adaptive checks, local AI, AppFunctions, Handoff and residual hybrid-signing gates remain |

The approved bounded development increments have merged in sequence: journal,
summaries and exports in PR #155, then notes #158, portability #159, callbacks
#162 and routing #157. Accepted routing source `044590cf` passed 236 JVM tests
and 84 native instrumentation executions, including fixture operations. This
completes that merge sequence; Track 29 development follow-up and Track 30
native crash windows are now accepted. Physical notification, autonomous timing,
physical/account routes and signed release remain open. Benchmark execution was a dry run and qualifies no performance timing.

Android's attributed history confirms which installed apps share calls. CallTrack
finds candidates such as Messenger through targeted package visibility and apps
such as Google Meet through the standard callback. Automatic routes apply to
calls after confirmation. Historical imports use an explicitly selected source
and the existing preview, confirmation and recovery flow.

For current actionable work, see the [Conductor issue reconciliation](conductor/tracks.md#execution-issue-reconciliation). The draft release still contains an older candidate; these development capabilities do not describe a published APK.

## Deferred product possibilities (not implemented in the Android app)

SMS support, direct Microsoft Graph/Google/CalDAV APIs, per-provider conflict
routing, macOS/iOS companions, KMP/Compose Multiplatform, Windows/Linux desktop,
Rust components and hosted endpoint integrations remain deferred. The approved
portability, callback and routing increments above retain their individual
implementation and acceptance records; their broader unfinished scope is not
included in the completed notes increment.

The active platform contract remains Android 17 only; older Android versions are retained **only as historical upgrade fixtures**, not a development or support matrix. See [requirements](conductor/requirements.md) for original R01–R27 and successor R28–R34 provenance and [historical roadmap](conductor/roadmap.md) for dated research.
