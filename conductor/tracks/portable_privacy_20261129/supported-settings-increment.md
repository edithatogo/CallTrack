# Saved journal-filter transfer: first supported settings increment

## Android 17 integration — 2 December 2026

[PR #192](https://github.com/edithatogo/CallTrack/pull/192) integrates the
All sources filter transfer with the current app. The settings suite runs the
six DataStore cases, the document-provider case and both large-text RTL review
cases with call, calendar and notification permissions denied. A tenth case
opens and cancels Android’s system picker, recreates the activity and checks
the settings, document grants and return navigation.

On the dedicated 16 KiB Android 17 emulator, all ten methods passed. Both
review tests and the system-picker case also passed at tablet width, for
13 successful executions. The review used right-to-left layout, double-size
text, Android accessibility checks and 48 dp touch-target assertions. The
phone used 1080 × 2400 pixels at 420 dpi. The tablet used 1600 × 1200 pixels
at 240 dpi. The run captured the review and the recreated screen on each
layout, restored the emulator display and removed both test packages.
The [hosted Android run](https://github.com/edithatogo/CallTrack/actions/runs/46743249172)
passed settings, import, recovery, accessibility and benchmark checks.

During review, export cleanup moved to a single coroutine completion handler.
It clears the export buffer before publishing an idle state, including when
cancellation happens before the write starts. A dispatcher-controlled test
cancels a queued write, checks that the provider received nothing, then
completes a fresh export. The [pull request checks](https://github.com/edithatogo/CallTrack/pull/192/checks)
record qualification of the reviewed source.

The [original branch](https://github.com/edithatogo/CallTrack/commit/da55b68effa5ce2ce2267c14de213d1c2dd2f8a9)
supplied the historical checks below. Its [first privacy run](https://github.com/edithatogo/CallTrack/actions/runs/46738242503)
flagged eleven SHA-256 entries. Recomputing the digests from six dependency
JARs and the original host-API receipt verified every match. The integration
stores the same artifact digests in standard checksum manifests. Each receipt
names its manifest. From the evidence directory, `shasum -a 256 -c receipts.sha256`
checks the retained files. [Original receipt checksums](supported-settings-evidence/original-receipts.sha256)
identify the seven byte-for-byte records at the original commit. Both the
original scanner result and the failed historical protobuf test are retained.

## Scope and decision — 1 December 2026

Base: `4d964fe16eb4fd29a174169e27fb08bff374ae8f` (`main`, merge of PR 179).
This Track 29 increment adds transfer of the existing three saved journal-filter
slots. It does not expand either accepted annotation format or its encrypted JWE
transport. It uses the current Android system document APIs, strict `JsonReader`,
Proto DataStore and native Compose controls, with no dependency or schema change.

The public open-PR and branch inventory at that base showed no open Track 29 or
Track 30 implementation. PR 176 was the unrelated scanner lane. Public metadata
cannot exclude unpublished work. All new implementation files use the
`PortableSettings` prefix. The only existing product file changed is the Track 29
`AnnotationPortabilityScreen.kt` entry, which opens a separate settings form.
The shared registry/index, release candidate, dependencies, CI and other tracks
remain owned by their existing workstreams.

The current settings protobuf also contains calendar IDs, source namespace,
automatic activation, destination bindings, routing policy and execution state.
Copying the whole protobuf would transfer device identity and authority. A
separate allowlist permits only a saved filter's slot, relative date choice and
four call-type switches. No reader or writer for calendar, call history,
notification or WorkManager state is injected into the new workflow.

Only filters already using **All sources** are supported. Source-specific filters
are excluded as whole records and the export preview reports their count. They
are not silently changed into broader filters. Supporting source-specific filters
requires a later reviewed mapping contract for a changed installation.

## Version 1 contract

The file is `calltrack-saved-filters.json`, MIME type `application/json`, with a
16 KiB maximum at both the resolver boundary and decoder. It is readable JSON,
not encrypted. It contains no free text, caller data, search queries, absolute
date range, account identity, notes, callbacks, calendars or delivery state.

| Field | Contract |
| --- | --- |
| `schema` | Exactly `io.github.edithatogo.calltrack.saved-filters`. |
| `version` | Canonical integer `1`; unknown versions fail before persistence. |
| `exported_at_ms` | Canonical nonnegative integer epoch milliseconds. |
| `record_count` | Exactly the number of entries in `saved_filters`. |
| `saved_filters` | Zero to three records, unique slots, sorted on output. |

Every record has exactly `slot`, `date_preset`, `incoming`, `outgoing`, `missed`
and `other`. Slots are 1–3. The date is one of `TODAY`, `YESTERDAY`, `WEEK`,
`MONTH`, `ALL`. The four switches are JSON booleans. There is no `source` field.
The reader rejects duplicate or missing fields, unknown fields, duplicate slots,
coerced types, noncanonical numbers, malformed UTF-8 and trailing content.

## Explicit restore and failure behaviour

The reachable entry is **Annotation files and privacy → Transfer saved filter
settings**. Opening it performs no automatic file read or settings mutation.
Export reads and freezes a bounded snapshot only after a user action. Neither
export nor restore selects records automatically. Every incoming slot is shown as
new, already present or conflicting; conflicts show the existing filter as well.

Restore accepts only explicitly selected new slots and rechecks the current store
inside one `DataStore.updateData` transaction. A slot written or edited after the
preview wins over the imported value. Repeated identical imports are unchanged.
A failure cannot leave a persisted prefix of the selected batch. The preserving
protobuf builder retains every non-filter field, including unknown fields.
An existing enabled activation stays as it was; a disabled or absent activation
cannot become enabled through this operation. No imported filter is applied to
the journal automatically. The user still chooses **Apply** there.

Document reads and writes use one-shot `content://` grants. No persistable grant
is taken. Output is generated before opening the destination. Success is reported
only after the provider closes the stream. Failure or cancellation may leave an
empty or partial external file, which the UI discloses. Temporary byte arrays are
cleared; this is not a promise of forensic erasure.

Pause clears the preview and selection. Only an outstanding explicit system-picker
request retains its frozen payload while that picker is open. Leaving the settings
form, disposing it or process death requires a fresh request; an expired callback
cannot restore settings or save an unreviewed file. Clearing a preview does not
undo a transaction already explicitly confirmed and committed. A failed restore
retains its review for a deliberate retry, with no background replay.
Cancellation clears review immediately but keeps further transfer actions blocked
until the previous operation finishes. A document provider can be inside a
blocking write when cancellation arrives; that older writer must close before a
later export can open and report success. A process-wide settings-document writer
guard also holds through stream close across different screen/ViewModel instances.

## Track 30 handoff and remaining Track 29 scope

This change intentionally does not modify `CallbackRecord`, `CallbackStore`,
`CallbackPersistence`, `CallbackCoordinator`, the Room schema or Track 30 files.
The integrator should coordinate the following contract with the Track 30 owner
before callback portability or callback erasure is implemented:

1. Preserve authored UUIDs, revisions, timestamps, labels, optional dialer numbers,
   absolute due times, timezone and completion history independently of local
   reminder execution state. Agree how optional authored `annotationId` links
   behave when the referenced note is absent or conflicted.
2. Add a dedicated, atomic keep-existing Room import transaction. Do not call
   `CallbackCoordinator.save()` for import: its normal edit path stages `RETRY`
   and invokes cancellation/recovery work. Restored reminders must start disabled
   in `OFF`, with local execution bookkeeping and no scheduler/notification call.
3. Require a fresh explicit action before reminder scheduling. No file restores
   provider permissions, notification authority, calendar bindings or automatic
   logging authority.
4. Retention and bulk erasure need a reviewed preview and revision-safe deletion.
   Callback deletion must keep the current durable cleanup contract: identity is
   retained until both notification and WorkManager cancellation succeed. A direct
   callback-table delete would bypass that contract. Notes, callback records,
   provider call history, external calendar events and exported documents must
   have separately explained deletion scopes.

Source-specific filter mapping, callback portability, age-based retention and
bulk erasure remain open. This first increment does not close Track 29 or any
release gate. No Track 30 owner acceptance is inferred from this handoff.

## Verification and source-bound handoff

Codec and repository test files were authored before their corresponding
implementation. ViewModel, UI and document tests accompany the increment.
Execution results, exact candidate identity and limitations are recorded below
when known; test presence is not an execution receipt. No failing Gradle run is
claimed while the full Android build prerequisites are unavailable.

Focused JVM selectors under `com.markobl.calllogsync.slice`:

```sh
./gradlew :app:testDebugUnitTest \
  --tests '*PortableSettingsBundleCodecTest' \
  --tests '*PortableSettingsDocumentWritesTest' \
  --tests '*PortableSettingsViewModelTest' \
  --tests '*JournalSavedPresetTest' \
  --tests '*CallJournalSavedFiltersStateTest' \
  --tests '*AnnotationBundleCodecTest' \
  --tests '*AnnotationPortabilityViewModelTest' \
  --tests '*EncryptedAnnotationBackupTest'
```

Build-only Android selectors are `:app:assembleDebugAndroidTest` and
`:app:lintDebug`; the existing strict Compose/static and screenshot gates still
apply. Authored native selectors are `PortableSettingsRepositoryTest`,
`PortableSettingsUiTest` and `PortableSettingsDocumentTest`. They require the
separately authorised Android acceptance harness. No device execution is
authorised by this workstream.

The native document test uses the existing debug-only `FileProvider` and unique
synthetic files; it checks actual resolver round trips, truncation, bounds, denied
provider permissions and unchanged settings/grants. The UI tests exercise
unselected review, conflict preservation, minimum targets and large-text RTL
scrolling. Actual system-picker navigation, process recreation and complete
Android acceptance remain for the integrator's authorised native qualification.

### Executed checkpoint

The [source-bound checkpoint](supported-settings-evidence/checkpoint.json) links
the retained compiler and JUnit receipts and records SHA-256 values for every
tested source and all candidate feature files. Results are deliberately separated:

| Check | Observed result |
| --- | --- |
| Strict codec, actual platform JSON under Robolectric API 37 | 9 tests passed. |
| Process-wide document writer guard, actual coroutines 1.11.0 | 2 tests passed. |
| Bounded actual-source Kotlin compilation | Passed using Kotlin 2.4.21, Temurin 25.0.5.1+2, JVM 11 and `-Werror`; includes the codec, reader, DataStore adapter and their unchanged source dependencies. |
| Existing Python repository helper regressions | 275 passed under the repo-local Python 3.15.2 environment. These are host fixtures, not device executions. |
| Conductor integrity | Passed: 303 documents, 32 tracks, 25 synthetic scenarios. |
| Kotlin formatting | Candidate Kotlin files formatted using the checksum-pinned ktfmt 0.65.1. |

The first combined codec/repository JUnit run executed 15 tests: nine codec
passes and six failures constructing existing protobuf-lite fixtures. The retained
[failed host receipt](supported-settings-evidence/historical-protobuf-jvm.json)
shows `RoutingPolicy.Builder.build` failing in `sentinel()` before seeding
DataStore or calling restore. Protobuf-lite 4.36.2 requires Unsafe for those
fixtures under this host setup, whereas the repository's existing JDK 25 policy
denies it. No JVM flag, provider or dependency was changed. The six preserving
DataStore assertions moved intact to `androidTest`, matching the existing native
settings/migration acceptance boundary. Their actual native result remains
unknown. The later codec-only run is a separate successful receipt; the failed
combined result has not been relabelled.

The host codec runner uses the same pinned instrumented Android 17 runtime plus
an Apache-2.0 AOSP parent API JAR with an official Maven checksum; its
[source and licence receipt](supported-settings-evidence/host-api.json) is retained.
It is a supplemental host harness artifact, not a new app/Gradle dependency or an
accepted Android SDK installation. No SDK licence or device state was changed.

Fourteen ViewModel tests and nine native test methods are authored but unexecuted.
The full app, generated Hilt/resources, Compose UI and document adapters have not
been compiled in this environment. Android Gradle, strict lint/static/screenshot
checks, actual resolver/picker behavior, persistence/rollback, recreation and
accessibility require the integrator's qualified build and authorised native
run. No current-head hosted or release acceptance is claimed.

### Original branch handoff

This candidate is supplied as a scoped branch commit. The existing
`track14-hosted-ui.yml` runs for every `pull_request`, including a draft, and
starts a hosted Android emulator. A feature-branch push does not trigger that
workflow. Providing the commit without opening a PR respects the current
no-device-mutation boundary without disabling or changing a gate. The integrator
can open the PR and perform the existing acceptance workflow within its own
authorised scope. No merge is performed by this workstream.
