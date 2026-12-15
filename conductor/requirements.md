# Consolidated requirements

## Approved Android product successors — 2026-11-29

The owner approved the [native Android product sequence](product-roadmap-android17.md) after the feature review. These successor requirements refine the earlier R18/R21–R23 candidates without rewriting their research history. The current status comes from the [track registry](tracks.md).

On 30 November the owner also requested a plan for the practical and experimental Android 17 opportunities in Track 32.

| ID | Requirement | Owner | Acceptance |
|---|---|---|---|
| R28 | Read-only call journal with date, source, direction and text search | [Track 25](archive/journal_search_20261129/index.md) | Bounded stable snapshot and visible paging/coverage; denied/revoked permission and transient-state clearing; no calendar/delivery side effects |
| R29 | Counts and actual-duration summaries for the reviewed selection | [Track 26](archive/call_analytics_20261129/index.md) | Same filter/window as journal/export; zero-duration semantics, invalid/large duration and timezone cases; no completeness or billing inference |
| R30 | Previewed CSV, versioned JSON and ICS document export | [Track 27](archive/call_exports_20261129/index.md) | Identifiers excluded by default, format/escaping/injection tests, deliberate document destination, cancellation/readback; export grants no restore or delivery authority |
| R31 | Durable user-authored notes, tags and outcomes | [Track 28](archive/call_annotations_20261129/index.md) | Identity reuse/disappearance, preserving Room migration, edit/recovery and independent retention; no calendar-note overwrite |
| R32 | Controlled portability, selected restore and privacy controls | [Track 29](archive/portable_privacy_20261129/index.md) | Versioned preview, duplicates/ambiguity/size limits, round trip and transaction rollback; no implicit replay or forensic-erasure claim |
| R33 | User-managed callback queue and opt-in reminders | [Track 30](tracks/callback_workflow_20261129/index.md) | Permission/reboot/timezone/cancellation behavior; explicit dialer action, no automatic call/message or exact-timing promise |
| R34 | Deterministic reviewed routing/exclusion/privacy rules | [Track 31](tracks/routing_rules_20261129/index.md) | Dry-run precedence/disclosure preview; explicit activation; existing identity, receipts, edit/deletion and per-destination recovery preserved |
| R35 | Android 17 reliability, privacy, adaptive interaction and emerging APIs | [Track 32](tracks/android17_frontier_20261130/index.md) | Source-bound qualification for each increment, including provider wake/recovery, permission-limited contact selection, accessible UI and privacy; documented device, model and preview limitations |

## Account-aware call sources — 13 December 2026

| ID | Requirement | Owner | Acceptance |
|---|---|---|---|
| R36 | Select SIM and app sources together for automatic routing, manual logging and historical import | [Track 33](tracks/telecom_accounts_20261213/index.md) | [AC1–AC5](tracks/telecom_accounts_20261213/spec.md#user-decisions-and-acceptance-criteria) cover trustworthy attribution, visible coverage, explicit confirmation, isolated holds, preserving upgrades and per-route evidence. |

## Original requirement inventory and evidence

Source vocabulary: CT = supplied CallTrack static evidence; ACS = AndroidCallLogSync source; CLC = Call-Log-to-Cal source; NEW = proposed quality/product requirement, not legacy functionality. See [audit](research/baseline-audit.md).

| ID | Requirement | Origin | Milestone | Acceptance evidence |
|---|---|---|---|---|
| R01 | Enable/pause automatic logging; filter incoming/outgoing/missed independently | CT | M3 | Each type enabled/disabled produces expected count; pausing prevents writes |
| R02 | Select an available writable device calendar; handle removal/read-only changes | CT + NEW | M2–M3 | Test calendar selection survives restart; inaccessible destination gives recoverable status |
| R03 | Automatic calendar events with direction, name/number/unknown fallback and duration | CT | M3 | Controlled calls agree with system log and actual calendar readback |
| R04 | Correct event timestamps/timezone; explicit zero-duration display policy | CT + NEW | M3 | Seconds, midnight, timezone changes and zero-duration fixtures pass |
| R05 | Optional historical import with date range, preview, cancellation and progress | CT + NEW | M3 | Repeated import creates no duplicate; interruption resumes safely |
| R06 | Stable identity, durable event mapping and retry recovery | CT weak dedup + ACS checkpoint + NEW | M3 | Concurrent triggers and crash between event insert/checkpoint yield one event |
| R07 | Preserve user-edited events and intentional deletions; explicit resync policy | NEW | M3 | Editing title/notes does not cause overwrite or duplicate; deleted event not silently recreated |
| R08 | Runtime permissions, revocation and missing-provider recovery | ACS + NEW | M2–M3 | Denial/regrant and calendar loss produce clear state, no crashes |
| R09 | Background reliability and catch-up | CT + ACS + NEW | M3 | Reboot, process death, offline and Doze tests; after force-stop, reopening catches up |
| R10 | Local calendar mode needs no project backend/account | CT | M2–M3 | Writes work offline; external calendar sync is separately verified and attributed to provider |
| R11 | Explain sync state and failures; redact diagnostics | ACS + NEW | M3 | Pending/succeeded/failed distinguishable; logs omit numbers/names/tokens |
| R12 | Optional endpoint output with documented versioned contract | ACS | Later optional | TLS, authentication, retry and receiving-side idempotency tested; disabled by default |
| R13 | FOSS distribution and contributor reproducibility | User | M1/M4 | Licence notices, build instructions, CI, source/release matching and signing/update policy |
| R14 | Incremental Kotlin migration with preserved behaviour/data | User | M5 | Before/after parity fixtures and upgrade tests pass |
| R15 | Optional Compose UI migration | User | M6 | Screen-by-screen accessibility, state restoration and navigation parity |
| R16 | Optional KMP shared processing core | User | M7 | Shared contract suite passes on Android and selected second target |
| R17 | Optional Compose Multiplatform interface | User | M8 | Demonstrated second-platform user workflow; Android regression suite passes |
| R18 | Notes, tags, reminders, CSV/ICS export, SMS support | CLC/Callvent inspirations | Later candidates | Separate prioritisation; not required for CallTrack parity |

## Proposed contract boundaries

- `CallSource`: records with source namespace, source ID, timestamp, direction, duration seconds, number presentation, optional name and SIM identity. A call-log row ID alone is not globally stable across restore/devices.
- `EventMapper`: pure transformation into title, description, start/end instants and presentation metadata. Locale/timezone and zero-duration policy explicit.
- `CalendarSink`: list writable calendars, insert/read events and return destination identity; no dependence on privileged sync-adapter fields.
- `SyncLedger`: source-to-event mapping, payload fingerprint, last-written fingerprint, pending/succeeded/failed/conflict states and reconciliation. An insert and ledger write span different stores: design recovery for that gap.
- `Scheduler`/`PermissionGateway`: native platform adapters. Trigger observation for responsiveness; periodic reconciliation for recovery; avoid promising exact background timing.
- `EndpointSink`: optional later adapter, isolated from local calendar path.

These are internal design proposals, not recovered CallTrack APIs. Keep boundaries small; do not build a generic plugin framework in advance.

## Decisions to resolve during milestones

Define logging latency target, retained history and diagnostic retention; select test/destination calendar; decide zero-duration rendering, rejected/blocked/voicemail treatment, multi-SIM scope, calendar deletion/resync semantics and imported legacy-event matching. Explicitly exclude audio recording and guaranteed third-party VoIP capture from parity. Optional SMS must not expand initial permissions.

## Future-state additions (2026-10-20)

The following are proposed extensions, not changes to the minimum parity release. See [architecture and feature evaluation](research/future-architecture.md).

| ID | Requirement | Stage | Acceptance |
|---|---|---|---|
| R19 | Provider-neutral device calendar support, including Outlook where exposed | M2/M3 qualification | Event created locally and verified in actual provider; unsupported account/profile reported clearly |
| R20 | Direct Microsoft Graph destination if local route is insufficient | Integration track after M3 | Personal/work test accounts, token refresh/revocation, throttling, timezone and duplicate-retry suite |
| R21 | Rules for work/personal routing, exclusions and redaction | Post-parity | Dry-run preview and deterministic precedence; no unintended cross-profile data movement |
| R22 | Notes, outcomes, contact timeline and callback workflow | Post-parity | User edits persist independently of regenerated event fields |
| R23 | Portable export/restore and conservative legacy migration | M3 preview; fuller post-parity | Round-trip, ambiguous matches and restore identity tests |
| R24 | Capability-aware iOS companion | Early feasibility; M7/M8 implementation | Supported manual/import workflow first; automatic capture only if separately demonstrated |
| R25 | Per-destination mappings, conflict policies and loop prevention | Integration track | Same underlying calendar reached by two routes cannot silently duplicate events |
| R26 | Dependency and Rust feasibility evaluation | M1 planning; bounded spike before M5/M7 | Compatible version matrix and tests; adopt Rust only for demonstrated benefit |
| R27 | Retention, private/free event defaults and redacted diagnostics | M3/M4 | Provider readback and privacy controls tested; deletion scopes explicit |

## Conductor execution policy (2026-10-20)

The [track registry](tracks.md) now owns execution. These inventories are planning hypotheses and dated evidence, not fully specified future implementations. Each later track must map, understand, research and document its requirements and dependency options when activated. Dependencies can be temporary prototype aids, enduring replacements for existing libraries, or replacements for app-owned/native code. Decisions require explicit purpose, evidence, promotion/removal criteria and recovery. See [workflow](workflow.md). Tracks1–3 and Track7 research are complete; Tracks4–6 are active and six tracks remain unstarted. Track7 production adoption is deferred, not delivered.

## Track 1 mapping outcome

Static mapping completed; see [findings](archive/baseline_20261020/findings.md), [refined acceptance and assigned uncertainties](archive/baseline_20261020/requirements.md) and [25 synthetic acceptance scenarios](archive/baseline_20261020/fixtures.json). CallTrack automatic scan is four examined rows; endpoint tests in ACS read real history; neither behaviour is a successor requirement. R01–R27 remain an evolving inventory: later-track evidence and unresolved product policies are explicit in U01–U12.

## Track 2 build outcome

R08/R13/R26 now have a bounded reproducible development build and call-log permission qualification path. Consult [build requirements and limits](archive/build_20261020/requirements.md) and actual [verification](archive/build_20261020/verification.md). No production signing, store acceptance, minimum-OS qualification, real call capture or calendar sync follows from this baseline.

## Track 3 bounded outcome

[Slice verification](archive/calendar_slice_20261020/verification.md) supplies bounded evidence for R02–R04/R06–R08/R10/R19/R27: explicit calendar selection, pure mapping, actual LOCAL event readback, reopened SQLite receipts, retry/crash-gap recovery, edit preservation and denied/revoked permissions. It does not complete their broader M3 requirements. The manual source adapter is implemented but personal call acquisition, background operation, historical import, lost-marker/tombstone/restore policies and remote sync remain unqualified. Known insert IDs are retained on uncertain readback; receipt presence alone is never success.

## Track 5 preparation outcome

R13/R27 now have contributor instructions, a data-lifecycle map, issue/PR templates,
channel research, resolved dependency inventory and a release/upgrade/observation
protocol. [D01–D09](tracks/release_20261020/requirements.md) retain the unmet gates.
This does not establish a source-matched release candidate, store eligibility,
production signing, retention controls or operational acceptance.

## Track 6 bounded migration outcome

R14/R26 now have a Java/Kotlin responsibility map and conditional pure-component
conversion, with Java golden contracts for persisted signatures, JVM interop and
legacy null/whitespace/overflow semantics. [K01–K07](tracks/kotlin_20261020/requirements.md)
separate this bounded qualification from the remaining21 Java files, prerequisite
release acceptance and whole-app migration/upgrade requirements. No Compose/KMP
or coroutine architecture adoption follows from adding Kotlin source.

## Track7 Compose research outcome

R15/R26 now have screen/state/accessibility mapping, dependency comparisons and an
isolated synthetic Compose experiment. [C01–C08](archive/compose_20261020/requirements.md)
distinguish prototype evidence from production adoption. The final decision retains
Views and defers real migration with reopening gates; R15's production UI outcome
remains pending. Conditional research closure does not establish an adopted screen
or waive manual accessibility, permission/provider or process-recovery acceptance.

## Track8 KMP research outcome

R16/R24/R26 have a portable/native ownership map and [S01–S08](archive/kmp_20261020/requirements.md)
for equivalent fixture, transaction, packaging and compatibility acceptance. KMP-D01
retains existing code and defers extraction pending stable Track4/6 boundaries and
Track12 workflow feasibility. No common module or second-target tests exist; R16/M7
production acceptance remains pending.

## Track9 shared-UI research outcome

R17/R24 have [U01–U08](archive/multiplatform_ui_20261020/requirements.md) for capability-aware
shared UI. A standalone desktop experiment tests synthetic destination choice and
preview only. Production adoption is deferred under UI-D01; no iOS or shared
Android/iOS UI, native packaging or manual accessibility acceptance is established.

## Track10 integration research outcome

R12/R19/R20/R25 have [destination contracts](archive/destinations_20261020/requirements.md)
and a staged provider qualification protocol. INT-D01 retains native CalendarContract
first and defers direct clients until a required route gap is measured and Track4
contracts stabilize. Outlook/Google/CalDAV cloud readback remains unqualified; no
new endpoint, multi-destination routing or auth library was implemented.

## Track11 productivity research outcome

R18/R21–R23/R27 have [J01–J12](archive/productivity_20261020/requirements.md) covering
independent annotations, search, recovery/export, callback, rules and time summaries.
The proposed order remains subject to user workflow validation. PROD-D01 defers
implementation and dependencies; no journal, restore, reminder, SMS or routing
feature is delivered. Receipt payload clearing is not journal retention.

## Track12 platform feasibility outcome

R24 now has [F01–F12](archive/platform_feasibility_20261020/requirements.md) and a capability
matrix distinguishing ordinary manual/import companions, conditional iOS26+ default
dialer history and Windows history APIs. A macOS EventKit signature probe typechecks
without runtime API calls. PLAT-D01 recommends a limited native companion experiment
and defers implementation; no iOS/device/calendar runtime qualification is established.

## Track13 Rust evaluation outcome

R26 has [X01–X10](archive/rust_20261020/requirements.md) and an isolated Rust/JVM
source-signature experiment. Four golden cases match, but full Java/UTF-16/legacy
contracts, FFI and native packaging remain unqualified. RUST-D01 retains Kotlin/
native ownership and defers adoption; host micro-timings alone do not justify Rust.

## Track4 accepted emulator outcome — 2026-10-21

R01–R11/R27 now have the selected development implementation and [P01–P10 proof](archive/parity_20261020/closure-audit.md).
R19 is qualified for the native LOCAL route only; real account exposure/cloud
readback remains pending. R23 has a read-only confidence/ambiguity prototype, not
portable export/restore or automatic legacy adoption. Physical calls, release
qualification and operational observation remain with Track5. No future feature
or dependency is promoted by this acceptance.

## Current Kotlin continuation checkpoint — 2026-10-21

R14/R26 active conversion is implemented with36 Kotlin files, one nullable-label
Java bridge and documented inherited-code removal. [Current evidence](tracks/kotlin_20261020/active-migration-evidence.json)
qualifies115 JVM/92 host tests, the full selected native matrix (89 successful
invocations plus one expected termination) and private-state replacement. Original
release/operational acceptance remains pending. R13/R27 now have [current unsigned candidate evidence](tracks/release_20261020/unsigned-kotlin-evidence-20261021.json),
not a production release. Future capabilities remain implementation successors
in the approved iOS-last sequence, with no invented prerequisite deferrals.

## R37 — Supplementary VoIP discovery

Measure supplementary call evidence on synthetic data only. Count false positives, missed calls, attribution errors, timing, exposed fields and enterprise restrictions. No notification listener, audio capture or write authority. [Track 34](tracks/supplementary_voip_20261213/index.md)

## R38 — Extended calendar connectivity

Compare Graph and CalDAV against observed provider gaps. Assess consent, secrets, retry identity, reconciliation, offline recovery and maintenance. Retain the offline core. Any connector needs a separate decision and authorisation. [Track 35](tracks/calendar_connectivity_20261213/index.md)

## R39 — Performance and release optimisation

Measure and optimise the separate pilot. Bind attribution to resolved runtime artifacts. Compare eight paired cold starts and scrolls, memory and import with matching fixtures and hardware. Check minified installs, profiles, resource shrinking, Room, Hilt, serialization, WorkManager, preserving upgrades and recovery. Keep bounded reads unless Paging demonstrates a measurable advantage. [Track 36](tracks/release_performance_20261213/index.md)
