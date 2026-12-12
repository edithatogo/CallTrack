<!-- SPDX-License-Identifier: Apache-2.0 -->

# Product review and approved refinements — 29 November 2026

For the current disposition of this review's recommendations, see the
[execution sequence](product-roadmap-android17.md#execution-sequence) and the
[track registry](tracks.md). The receiving tables and sequence below retain
their 29–30 November scope.

The owner approved incorporation of the FOSS comparison and Ponytail recommendations
on 29 November 2026. The product direction is a private call journal for remembering
context, deliberately following up, and placing selected activity in existing
calendars. These refinements belong to the current Android 17 tracks; they do not
create a second implementation sequence or qualify a public release.

[Execution roadmap](product-roadmap-android17.md) · [Track registry](tracks.md) ·
[Requirements](requirements.md) · [Licensing scope](../LICENSING.md)

## Current receiving state

Original review baseline: [092b6f105662eb15199d50dba75212aa640204b9](https://github.com/edithatogo/CallTrack/commit/092b6f105662eb15199d50dba75212aa640204b9).
Receiving state refreshed on 30 November 2026 against
[460c7304e5ca2144d63991f882736b48bdc90c30](https://github.com/edithatogo/CallTrack/commit/460c7304e5ca2144d63991f882736b48bdc90c30).

| Existing work | Observed state and receiving responsibility |
|---|---|
| Journal, summaries and CSV/JSON/ICS — Tracks 25–27 | [#155](https://github.com/edithatogo/CallTrack/pull/155) is merged and its accepted checkpoint is reconciled. Source 88c84367b3c66b74e74c5d5b971137caa388277a has its own [hosted acceptance](https://github.com/edithatogo/CallTrack/actions/runs/46262019408); retain that evidence when qualifying later journal refinements. |
| Notes, tags and outcomes — Track 28 | [#158](https://github.com/edithatogo/CallTrack/pull/158) is accepted and merged, including the editor-recreation correction and generated schema. Preserve the independent authored-data contract in dependent work. |
| Annotation portability — Track 29 | [#159](https://github.com/edithatogo/CallTrack/pull/159) is accepted and merged. Its bounded format is readable, unencrypted JSON for notes, tags and outcomes. Settings, callbacks, reminders, source links, calendar events and delivery/activation state remain excluded. |
| Callbacks — Track 30 | [#162](https://github.com/edithatogo/CallTrack/pull/162) is accepted and merged with preserving annotation-schema migration. [#163](https://github.com/edithatogo/CallTrack/pull/163) adds process-persistence qualification. Broader physical notification, reboot and release acceptance remain separate. |
| Routing and caller disclosure — Track 31 | [#157](https://github.com/edithatogo/CallTrack/pull/157) is accepted and merged with time profiles, minimum duration, exact-number exclusions and per-calendar caller disclosure. Affected physical/account routes still need their own qualification. |
| First release — Track 5 | Current feature commits need their own source-bound candidate acceptance. Preserve physical/OEM/provider, signing, observation and publication gates. |

This is a dated source/PR review. Recheck live heads before integration. The
[shared implementation checkpoint](product-roadmap-android17.md#implementation-checkpoint)
retains the source-specific acceptance and merge evidence; this review does not
extend that acceptance to a later source or a public release.
A passed source or emulator check is not a side-by-side comparison with another app.

## FOSS alternatives and the build-or-reuse decision

Sources were checked on 29 November 2026. The verdicts below concern documented
capability and release availability, not measured device reliability.

| User's job | Existing FOSS option | Decision for CallTrack |
|---|---|---|
| Browse, filter, analyse and export phone history | [Logger](https://github.com/Sanmeet007/logger), GPL-3.0-or-later. [F-Droid](https://f-droid.org/en/packages/com.logger.app/) lists 3.4.2 and Android 5+; [release notes](https://github.com/Sanmeet007/logger/releases) include iCal export in addition to CSV/JSON, quick filtering and CSV restoration. | Logger is the stronger ready-to-use general journal/export option on this evidence. Benchmark common tasks against it before expanding overlapping features. Export formats alone do not distinguish CallTrack. |
| Review missed calls and calling patterns | [CallScope](https://github.com/clintmoyer/callscope), GPL-3.0-only. Its [F-Droid listing](https://f-droid.org/en/packages/com.clintmoyer.callscope/) documents review queues, contact rankings, trends, sample data and no network permission; initial release 0.1.0. | Use its review flow as a comparator. Its feature fit does not prove mature reliability. CallTrack's follow-up tasks must retain explicit user-owned completion. |
| Back up and restore system call logs/messages | [SMS Import / Export](https://github.com/tmo1/sms-ie), GPL-3.0, documents JSON/NDJSON-based transfer and scheduled exports. | Prefer a specialist for general phone backup. Track 29 owns recovery of CallTrack-authored content; journal files are not system backups. |
| Log calls into Google Calendar | [SMS Backup+](https://github.com/jberkel/sms-backup-plus), Apache-2.0, documents calendar integration but also known calendar-logging problems and testing on Android 4–10. | Useful prior art; no verified superior Android 17 calendar alternative was established by this review. |
| Original endpoint-oriented call-log sync | [AndroidCallLogSync](https://github.com/MarkoBL/AndroidCallLogSync), GPL-3.0, sends JSON to a configured HTTP endpoint. | Retain accurate upstream provenance. Current CallTrack uses the Android provider boundary instead of that original product architecture. |
| View and synchronise existing calendars | [Etar](https://github.com/Etar-Group/Etar-Calendar) and [DAVx5](https://www.davx5.com/faq/system-integration), GPLv3 projects. DAVx5 is a sync adapter; Etar reads Android calendar storage. | Qualify a FOSS calendar route using separately installed applications. They are companions, not embedded dependencies or proved CallTrack integrations. |

[Fossify Phone](https://github.com/FossifyOrg/Phone) is an adjacent FOSS dialler,
phonebook and multi-SIM reference. This review does not propose becoming a default
dialler. No INTERNET permission and iCal export are not unique to CallTrack.

Do not copy competitor GPL-only source into the Apache-distributed application. Reuse
requires file-level provenance/licence review; separate-app interoperability does
not mean importing the companion's source. See [the licensing decision](../LICENSING.md).

## Approved work and acceptance by existing owner

The receiving table above distinguishes accepted increments from remaining work.
The following criteria continue to govern each next bounded increment.

| Priority and owner | Smallest useful increment | Acceptance |
|---|---|---|
| P0 — [Tracks 5](tracks/release_20261020/index.md) and [14](tracks/compose_app_20261021/index.md) | Complete the qualified public-release path and a coherent setup/landing screen using existing permission, source, destination and recovery controls. | A new user can understand disclosure, select a writable calendar, inspect a controlled call and reach recovery. Actual device/provider acceptance remains separate from UI checks. |
| Accepted increment — [Track 28](archive/call_annotations_20261129/index.md) | Retain notes/tags/outcomes, explicit editing and permission-independent saved notes; extend call-detail navigation separately. | Preserve UUID/revision ownership, concurrent-edit conflicts, missing-source and permission-loss behaviour. Historical references never silently reattach to current provider rows. A follow-up outcome alone does not schedule anything. |
| P1 remaining — [Track 29](archive/portable_privacy_20261129/index.md) | Preserve accepted notes-only transfer, then separately qualify password-protected portable archives and supported preferences/callback data. | Name each format and included fields. Encryption needs an established interoperable design and new-device recovery evidence. Preview, keep-existing conflicts, cancel/rollback and bounded validation are mandatory. Restored data cannot authorise calendar writes or reminders. |
| Accepted bounded increment — [Track 30](tracks/callback_workflow_20261129/index.md) | Retain the durable queue, explicit completion, one-hour snooze and optional private reminders; qualify remaining recovery/device scope separately. | Reuse Room and WorkManager. No automatic completion from a later outgoing call. The queue works without notification permission; reminders are best effort. Explicit phone dialler handoff does not establish a VoIP callback route. |
| Accepted bounded increment — [Track 31](tracks/routing_rules_20261129/index.md) | Retain #157's bounded rule vocabulary and explain the existing preview. | Saved policy and preview agree; no unreviewed broadening of disclosure. Preserve activation generations, per-destination receipts and the sole durable writer. |
| Accepted date/duration increment; remaining P2 — [Track 25](archive/journal_search_20261129/index.md) and [26](archive/call_analytics_20261129/index.md) | Today/yesterday/week/month choices and readable durations are [natively qualified in PR #165](archive/journal_search_20261129/native-checkpoint.json). Standard date controls and saved non-sensitive date/source/type presets remain separate increments. | Reuse the same frozen snapshot/filter. Preserve timezone and coverage warnings, exact recorded seconds in files and clearing of sensitive query/history on backgrounding. |
| P2 — [Tracks 25](archive/journal_search_20261129/index.md) and [28](archive/call_annotations_20261129/index.md) | Tap a call for details and matching known-number/source history; later link existing delivery review when source identity is verified. | Do not group people by cached name, assume a number proves a person, or join annotations by row position/fact similarity. Distinguish missing, inaccessible and outside-loaded-window. Browsing has no external write. |
| P2, small — [Track 14](tracks/compose_app_20261021/index.md) | Show existing enabled/paused state, last-run result, access/destination problems and attention counts together; add static Journal/Notes/Callbacks shortcuts as destinations become available. | Reuse existing state and navigation. Generic shortcut labels carry no caller data and do not activate logging/calling. Retain TalkBack, keyboard, 48dp, large-text and RTL acceptance. |
| P2 — [Track 23](tracks/android17_call_routing_20261125/index.md) | Qualify a selected DAVx5-backed calendar and document a FOSS setup recipe. Distinguish installed candidates, observed shared history and qualified routes. | Verify local creation and independent remote readback, external edits/deletion and unavailable destinations. A local receipt is not cloud confirmation; no observed history is not proof of incompatibility. |

### Privacy and data ownership

Track 29's controls must separately name Android source history, authored notes,
delivery evidence, calendars and exported files. Deleting a note must not imply
retracting an exported or synchronised copy. Receipt deletion can weaken duplicate
prevention; do not offer a universal erase action without an explicit recovery
design. App-lock options can be reconsidered after a concrete shared-device need;
they are not evidence of encrypted portable recovery.

[Track 27](archive/call_exports_20261129/index.md) continues to own deliberate
CSV/JSON/ICS documents. Any annotation fields need a versioned explicit opt-in:
notes and tags can identify people even when name/number options are off.
Do not rename these documents as Track 29 backups.

### Summaries after the core workflow

Extend Track 26 only to answer selected questions: recorded duration by source or
chosen category, calls starting outside explicitly configured working hours, and
user-authored outstanding follow-ups. Preserve the selected window and denominator.
A start-time classification is not a duration allocation across a shift boundary.
Multiple tags produce non-additive group totals unless a mutually exclusive
category is chosen. Recorded call seconds are not billable time or proof of work.

Use current collections, time APIs and Compose controls first. Add a chart/search
dependency only when a chosen interaction or measured scale requires it.

## Execution and comparison sequence

1. Retain the accepted merge sequence (#155, #158, #159, #162 and #157) and the
   #163 callback recovery follow-up; continue Track 5 release/device work.
2. Retain the qualified journal date shortcuts and readable durations using the
   accepted snapshot/filter contract. Keep exact seconds in exported files and summaries.
3. Add call-detail flow, visible status and static shortcuts as separate bounded
   increments using the current navigation and state owners.
4. Keep encrypted/settings/callback portability and broader retention controls
   separately specified and qualified under Track 29.
5. Qualify the selected FOSS calendar route and remaining callback/routing
   physical/account behavior before public promotion.

The next product milestone is one coherent workflow: find a call, save context,
choose a follow-up, understand its calendar delivery, and recover authored content.

Before asserting that CallTrack is better than Logger or CallScope, use synthetic
fixtures on the same supported device and record actual app versions. Compare
finding a known call, filtering a week/source, inspecting duration, reviewing a
missed call and exporting a reviewed selection. Measure task success, steps,
accessibility and data correctness; evaluate battery/performance only with a
defined repeatable method. Keep unsupported tasks explicit rather than inventing
scores. No comparative device execution was performed for this review.

## Owner-approved continuation — 30 November 2026

Preserve all preceding criteria and deferrals; the date/duration increment
(#165) is merged, not a replacement for the remaining roadmap. The following
order is the current work queue, with non-overlapping release preparation
permitted in parallel:

1. Engineering housekeeping: qualify Detekt compatibility and checksums before
   changing the deliberately selected Compose Rules/Detekt pair (weekly audit
   [46334229665](https://github.com/edithatogo/CallTrack/actions/runs/46334229665));
   review bot-owned [#164](https://github.com/edithatogo/CallTrack/pull/164) against
   Renovate, self-hosted runners and container execution; investigate the Maven
   Central rate-limit warning in [#91](https://github.com/edithatogo/CallTrack/issues/91)
   and the queued optional offline-AI runner. No gate suppression or unverified
   upgrade.
2. Track 14: [home/status follow-up](tracks/compose_app_20261021/plan.md#home-and-operational-status-follow-up--30-november-2026).
   First show saved policy and generation-matched local attempt on the launcher;
   then permission/destination readiness, current attention counts and coherent
   onboarding. Neither stored policy nor a local attempt proves remote sync.
3. Tracks 25/28: call detail, exact known-number/source history, notes/outcomes,
   callback entry and verified delivery-review links.
4. Tracks 25/26/14: standard date controls, non-sensitive saved filter presets,
   static generic launcher shortcuts and narrowly defined additional analytics.
5. Tracks 29/30: encrypted authored backup, settings/callback transfer, selective
   restore, explicit deletion/retention, reminder crash/reboot/device qualification.
6. Tracks 5/6/23/31: release candidate freeze, reproducibility, signing, physical
   calls, account routes (including DAVx5), observation, and approved distribution.
   Keep the older signed draft and its exact evidence separate until replacement
   qualification. F-Droid and comparative device testing remain planned.

The initial home status implementation is a development candidate until its own
exact-head and native checks pass. All earlier milestones and limitations remain
in force; no public release or physical-device action is authorised by this plan.

## Deliberate deferrals

The 30 November follow-up plans selected authored-note AI and a private widget
in [Track 32](tracks/android17_frontier_20261130/index.md). The other deferrals
below remain current.

- Recording and transcription remain deferred. Track 32 plans optional on-device
  summaries of user-selected authored notes, with review before saving.
- Full CRM, team accounts or a hosted service: revisit when individual authored
  notes and follow-ups cannot meet the intended workflow.
- Direct Graph/Google/CalDAV clients: revisit only for a demonstrated provider gap.
- Static generic launcher shortcuts remain first. Track 32 also plans a private
  generic widget. Dynamic caller shortcuts remain deferred.
- Interactive sample mode: first use clearly synthetic screenshots/walkthrough;
  demo records must never enter real delivery if a mode is later implemented.
- Broader platforms, older Android and generic rule languages remain deferred
  under the active architecture.

## Validation of this incorporation

This change adds planning/licensing documentation, grants and comment cleanup;
it does not implement the proposed product features. After the execution environment
recovered, repository-local Python 3.15.2 and its runtime guard passed, all 272
host regression tests passed, and Conductor validated 296 documents, 31 tracks
and 25 synthetic scenarios. Pinned pre-commit hooks passed for the changed files.
An additional whole-repository hook run found pre-existing formatting issues in
unrelated historical records and retained third-party licence bytes; its edits
were restored without changing their recorded hashes or the hook configuration.
The initial incorporation source
[6b569a1b7aa15056cd46e4cae80cab4d7021d8b9](https://github.com/edithatogo/CallTrack/commit/6b569a1b7aa15056cd46e4cae80cab4d7021d8b9)
subsequently passed all 13 required check contexts, including
[qualification](https://github.com/edithatogo/CallTrack/actions/runs/46269944064),
[strict Compose](https://github.com/edithatogo/CallTrack/actions/runs/46269943987)
and [hosted Android UI](https://github.com/edithatogo/CallTrack/actions/runs/46269943887).
The 30 November integration with accepted main needs its own checks; the PR binds
those results to the resulting head rather than carrying forward an earlier pass.

Structural checks against the pinned GitHub tree validate the changed relative
links, final newlines, whitespace/conflict markers, unchanged functional XML
and build settings after comment removal, and an Apache root licence identical
to the retained repository text. The [licence transition review](../qualification/release/apache-transition-20261129.md)
records the current-source provenance and retained historical GPL scope. These checks do not replace the repository's Python/hook or native
acceptance gates. The PR records subsequent exact-source review and CI evidence.

## Primary platform references

- [Android unified call history](https://developer.android.com/develop/connectivity/telecom/call-log-integration):
  app participation/user control determine coverage; do not promise universal capture.
- [Android common intents](https://developer.android.com/guide/components/intents-common#Phone):
  explicit ACTION_DIAL phone handoff; separately qualify other app behaviour.
- [WorkManager scheduling](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work):
  delays and system constraints do not establish exact reminder delivery.
- [Native shortcuts](https://developer.android.com/develop/ui/compose/system/shortcuts/creating-shortcuts).
- [DAVx5 provider integration](https://www.davx5.com/faq/system-integration).
