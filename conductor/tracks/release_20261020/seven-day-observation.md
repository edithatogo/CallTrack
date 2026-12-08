# Seven-day operational observation

Updated 2026-11-24. The owner selected controlled sessions on the dedicated
Google Calendar. The window starts after the signed candidate passes physical
and calendar qualification and the participant is ready.

## Starting state and prerequisites

Complete the [physical acceptance procedure](physical-calendar-qualification.md)
for the selected phone and Google Calendar before starting.

The existing app filters directions, not individual phone numbers. During normal
use, calls in enabled directions may disclose number/name/time/duration to the
selected calendar and its existing sync service. The user must choose normal use
on a specific private destination, or explicitly narrower controlled test sessions.
Do not enable unattended logging while that choice is pending. Controlled-session
results must retain that scope; they do not establish all-day normal-use acceptance.

Bind the cohort to the observed signed APK/certificate and source, selected device/
OS, destination account/calendar alias, sync adapter/version where observable,
logging settings/generation and usage scope. Verify that the installed APK is the
signed distribution candidate. Preserve the existing development installation and
use the selected calendar.

The first-release cohort covers controlled sessions on the selected Google
Calendar. Bind each operational claim to its selected route and calendar.
Qualifying Google and Outlook for seven days each
requires separately accounted route windows; alternating calendars during one week
does not establish seven days on both. Do not run duplicate writers or replay the
same receipts to manufacture cross-route coverage.

The retained journal at `.local/release-evidence/observation-20261022/state.json`
records an earlier candidate with no observation start and zero accepted intervals.
Preserve that journal. When the prerequisites pass, start a cohort record for the
accepted signed candidate. Commit only aggregate outcomes and aliases. Keep phone
numbers, account identifiers and private event content in the private record.

## Real time and exposure

Start only after actual prerequisite readback and explicit participant readiness.
Record UTC start plus device time/timezone; earliest final review is start+168 hours.
Use seven successive24-hour UTC intervals, preserving local timezone context.
Do not count calendar date changes, scheduler ticks or seven receipts as seven days.
The readiness/preparation period earns no observation time.

Record actual app exposure and sampling separately. The phone can operate without
USB; disconnection alone is neither app failure nor proof that it kept logging.
Daily evidence and the participant's bounded journal must account for calls and
outcomes. A daily snapshot alone does not prove every call during the preceding day.
Missing evidence stays unknown, not zero. Reconstruct a gap only from retained
source/receipt/event evidence; otherwise extend or restart an explicitly recorded
window with a justified coverage decision, never sum unrelated sessions silently.

A verified zero-call interval may be recorded as such with latency samples empty,
but seven idle days cannot establish call-logging reliability. Sample every enabled/
claimed direction and relevant declared conditions, or retain those exclusions.
Normal-use and controlled-session cohorts must not be combined into a broader claim.

## Daily record

At the agreed daily check, inspect only the selected device/destination and bounded
observation interval. Avoid bulk call-history or calendar export. When the phone or
account is unavailable, record missing readback and ask for participant evidence
only when necessary; do not bypass permissions or alter accounts to gain access.

For each interval record:

- Expected calls by direction from actual source history/participant record, enabled
  filters, explicit exclusions and an opaque private identity to avoid double-counting
  the same call across repeated checks. Preserve denominator provenance.
- App receipt/operation state where observable, local provider event counts/IDs,
  unresolved review/pending work, duplicates and unexplained misses. A UI success
  message is not a durable receipt. Mark an observability gap when fields are absent.
- Remote event readback for each claimed Google/Outlook route in the exact selected
  account/calendar, with the identity/payload/time semantics established in physical
  qualification. Local-only state does not count as remote delivery.
- Actual local and remote delivery delay samples separately, sample counts, median,
  relevant upper percentile and maximum where meaningful; leave statistics unknown
  without samples. Prompt when possible/recover later is not a promised deadline.
- User edits/deletions and their preservation; call direction/duration rendering,
  permission changes, reboot, offline/Doze, screen/background and battery/OEM context
  actually encountered. Explicitly list unsampled conditions and manual accessibility.
- Candidate/configuration changes, incidents, recovery action, evidence references
  and whether the interval can be accepted. Never fill planned rows with defaults
  or overwrite an earlier incident to make the window appear clean.

Do not call, text or invite people automatically. Additional controlled calls require
participant readiness. Do not delete normal-use calendar events as test cleanup.
Preserve human edits and retained receipts, and use only individually identified
agreed test-event cleanup. Do not change battery policy, sync settings or permissions
merely to obtain a pass.

## Incidents, candidate changes and final review

An unexplained miss/duplicate, privacy/data-loss problem or unsafe recovery blocks
stable promotion. Retain redacted evidence, investigate and apply authorised fixes.
Repeat affected controlled acceptance and start a fresh observation window for the
corrected candidate as required by the release runbook. Preserve failed windows.
Source/build/signature/identity or material configuration/OS/adapter changes require
an explicit cohort/requalification decision; do not mix results under the old hash.
Host-only evidence/document changes do not relabel the running candidate.

After at least168 actual elapsed hours, reconcile all seven intervals against their
evidence and resolve pending remote delivery/review work. Final review checks source/
artifact/certificate bindings, denominators, coverage/exclusions, uniqueness, missing
and duplicate events, edit/deletion preservation, recovery, privacy and actual latency.
Prepare a report of passed/failed/unqualified scopes and apply findings. A scheduler
may request this review; it cannot mark it passed because seven days elapsed.
Any material fix triggers affected acceptance and a new qualified window rather than
closing against observations from the preceding build.

Original production signing, hosted/channel/source/support and wider-device gates
remain independent. Passing this window does not publish a release or complete M4
unless every original requirement is satisfied.

## Release handoff

The physical retest is deferred and zero intervals are accepted. The staged
`c2219dd1` signed APK, source archive and checksums passed local readback on
4 December 2026. The source archive's 1,042 tracked files matched the frozen Git
tree, and all 1,283 manifest digests matched. The unpublished GitHub draft was
subsequently reconciled to these assets and independently read back. The earlier
`a2c7a8a2` assets remain in private evidence.
[Signed candidate evidence](verification.md#local-signed-candidate-and-hosted-reproduction--2026-12-04)
· [Draft readback](verification.md#draft-candidate-reconciliation--2026-12-08-utc)

After the seven accepted intervals are reconciled and the remaining release
gates pass, read back the GitHub draft's target and assets again. Verify the APK
digest and signer and the source archive's digest and revision against the
accepted candidate.
Publish, verify the published downloads, then close the release, Kotlin K07
and Compose checkpoints for Tracks 5, 6 and 14.
[D01–D09 gates](requirements.md) · [Release runbook](../../../RELEASING.md#publication-handoff)

## Scheduled follow-up

Use one thread heartbeat at09:00 Australia/Brisbane each day. First recheck this
protocol, the physical baseline and private observation state. Until prerequisites
are real, keep start/end dates null and accepted days0. Check only non-sensitive
readiness metadata; request help on a meaningful readiness change, not every run.

Once the user-selected cohort is active, reconcile available bounded evidence and
record only observed facts. A missed scheduler run is not automatically a missed
phone call, and a completed run is not automatically an accepted day. Notify only
for meaningful readiness/completion/failure or genuinely required user action.
After final outcome review, retire the observation follow-up while retaining the
journal and unresolved release gates. Do not silently restart an observation under
a different candidate or grant consent/permissions through the scheduler.
