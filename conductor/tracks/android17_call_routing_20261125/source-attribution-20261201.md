# Track 23 — conservative source attribution

## Decision and acceptance

Reviewed base: `4d964fe16eb4fd29a174169e27fb08bff374ae8f`.

A UUID-marked integrated call with malformed component `phone/.Calls` currently
parses to `phone`, colliding with the carrier-source sentinel. This is a synthetic
boundary defect; no real app is alleged to emit that value. Reuse
`CallRecord.isAppSource` when parsing account components in
`AndroidCallLogSource.appPackage`. A rejected component remains unattributed and
cannot satisfy a carrier or app route. The same helper supplies observed-package
discovery. No new parser, policy, dependency or calendar writer is needed.

Acceptance: the new `CallSourceAttributionTest` must reject the sentinel and
malformed/missing attribution, preserve valid short/full components and exact
package matching, and preserve both null-UUID and legacy-projection carrier rows.
Existing per-calendar, duplicate, edited-event and recovery contracts remain
required. Record actual execution separately from planned native/provider checks.

## Evidence boundaries

| Claim | Available evidence | Remaining qualification |
| --- | --- | --- |
| Android 17 can expose participating app calls | Official API 37 `CONTENT_URI_WITH_VOIP_CALLS`; the adapter already uses it. | App participation and the user's integration settings determine actual coverage. `CONTENT_VOIP_URI` only exposes the caller app's own logs; it is not a private-database route. |
| A row belongs to the selected app | UUID-marked row plus a valid parsed account-component package; exact package matching in the frozen import scope. | An installed app, callback declaration or friendly label alone does not establish observed history. The new regression addresses malformed component attribution. |
| One call reaches each approved destination independently | Existing host contracts and recorded local-provider fixtures use distinct calendar receipts and scan operations. | Re-run source-matched native acceptance for this candidate. A passing JVM fake does not prove Calendar Provider execution. |
| A replaced destination cannot inherit consent | `AndroidCalendarSink` binds account name/type, calendar name and owner account; guarded insertion asserts that writable identity in the same provider batch. Recorded fixtures reject a reused numeric calendar ID. | Exact selected account/calendar remains required for any real route. A label is not its identity. |
| Retries prevent duplicates and preserve edits and uncertain outcomes | Existing delivery tests cover single-marker recovery, lost/ambiguous markers, missing or edited events, source changes and independent progress. | Host crash injection and a real native process stop are different evidence. No replay or repair is authorized by an unknown outcome. |
| Synthetic Telecom app delivery | The public [development checkpoint](plan.md#development-checkpoint) records one four-second fixture call and local calendar delivery on 30 November. | Historical evidence for that fixture/build only. No new call or receipt inspection was performed here; named-app automatic delivery and unattended periodic pickup remain open. |
| Outlook cloud delivery | Microsoft's documentation supports two-way calendar export for specified account configurations. The app already uses eligible CalendarContract destinations. | Independent remote readback in the exact approved mailbox/calendar is still absent. Local row existence, `DIRTY`, `_SYNC_ID` or an Outlook-like name are insufficient. |

The public checkpoint is inherited evidence, not a new verification of its
private receipt. No private call history, account or device inspection is needed
for this increment. Disabling an app's integrated logging can purge its native
history, so an empty result does not prove that app never participated; do not
change logging or synchronization settings to qualify this work.

## Executed host evidence

| Check | Observed result |
| --- | --- |
| New attribution regression, original adapter | Five methods ran: three passed; two failed at the expected assertions (`phone/.Calls` became `phone`; `org..calls/.Calls` became `org..calls`). |
| Same regression, corrected adapter | Five passed. The test file was identical; inputs remained unchanged during each run. |
| Existing routing/recovery contracts | 60 passed across `SliceTest`, `DurableDeliveryTest`, `PagedCallsTest`, `ScanDeliveryTest`, `ActivationControlTest` and `AutomaticDeliveryTest`, freshly compiled from this checkout. Those sources are unchanged by the adapter fix. |
| Repository host gates | Exact repository-local Python 3.15.2 runtime guard, declared pre-push hooks (host regressions and Conductor integrity), Kotlin formatter check and diff whitespace check passed. |
| Independent source review | No material defect found in the fix, new tests or scoped handoff. |
| Full Gradle build, APK/lint, emulator, named app and remote cloud | Not performed for this candidate; remain separate acceptance gates. |

The focused simulation compiled the actual adapter and settings dependencies,
with freshly generated protobuf classes. It used Kotlin 2.4.21, Temurin
25.0.5.1+2, JVM 11 bytecode, JUnit 4.13.2, Robolectric 4.18.1 and
`android-all-instrumented-17-robolectric-16653203-i7`. Compiler/runtime dependency
bytes were checked against the repository verification metadata. No application
or Android class was replaced by a test stub, and no retained application class
was used.

The initial standalone default-runtime attempt failed before assertions because
Conscrypt probed `Build.VERSION` on the outer JVM's instrumented Android
classpath. The paired assertion runs used `-Drobolectric.conscryptMode=OFF`
only for this scratch invocation. No cryptography was exercised, and no
repository test/runtime configuration or security gate changed. This is bounded
simulated attribution evidence, not successful standard Gradle or native
qualification. The setup failure is retained separately from the two valid
regression failures.

Source SHA-256 bindings:

- Original `AndroidCallLogSource.kt`:
  `e2037b23b90acc68e917c869e72ab92f1498a89b23b4c0183674789277f05cfb`.
- Corrected adapter:
  `50130672d5feeb249d3825094af40764ea7c421bbda9da2fc59e0aec8373f45f`.
- Unchanged `CallSourceAttributionTest.kt`:
  `3d547039468785dd9f0347416fbfb0e447f9284ab4e32609b019157f1b67c473`.

The source/tool/command receipts and logs are retained under the task's ignored
`.local/track23-evidence/` directory. The standard Gradle command below is the
integration gate; the standalone simulation is not a replacement for it.

### Hosted formatting follow-up

[Strict Compose CI job 141928450103](https://github.com/edithatogo/CallTrack/actions/runs/46441776702/job/141928450103)
on the original published head stopped at ktlint's `standard:multiline-if-else`
rule in the new test, before the app build/test stage. Add explicit braces to
both branches of that test-only conditional. The repository-pinned ktlint 1.8.0
and ktfmt checks now pass for the changed sources, and a fresh run of the same
bounded Robolectric simulation passes all five methods. Production source is
unchanged. The updated test SHA-256 is
`0afe4a136972f2e7a61b71b0c992240951fe23c156aa305e9e65e63009507de0`.
The original paired regression evidence above remains historical; current-head
hosted/native results must be checked again after publishing this follow-up.

## Reproduction and native handoff

The new regression uses Robolectric's API 37 `MatrixCursor` and `ComponentName`;
it never queries a live provider, creates an event, starts a call or enumerates
accounts. On the qualified repository toolchain:

```sh
./gradlew --no-daemon --console=plain :app:testDebugUnitTest \
  --tests com.markobl.calllogsync.slice.CallSourceAttributionTest
```

The original implementation should fail the sentinel and malformed-package
cases. The corrected implementation should pass all five methods. Genuine
carrier rows remain eligible for the phone route; a valid attributed app stays
eligible only for its exact package route. The fixture preserves its account ID
and exact 61-second duration.

For source-matched native acceptance, the integrator must first select the
existing authorized dedicated, account-free API 37 AVD (never a physical phone,
signed-in emulator or another lane's active guest). Use the repository's guarded
harnesses with its qualified JDK/SDK and absent fixture packages. The commands
below are a handoff recipe, not a claim that they were run in this task:

```sh
.venv/bin/python scripts/run_slice_build.py \
  --jdk "$TRACK23_JDK" --sdk "$TRACK23_SDK"
.venv/bin/python scripts/qualify_parity_ui.py \
  --serial "$TRACK23_SERIAL" --suite settings \
  --receipt-dir .local/track23-native/settings
.venv/bin/python scripts/qualify_parity_ui.py \
  --serial "$TRACK23_SERIAL" --suite imports \
  --receipt-dir .local/track23-native/imports
.venv/bin/python scripts/qualify_parity_ui.py \
  --serial "$TRACK23_SERIAL" --suite recovery \
  --receipt-dir .local/track23-native/recovery
```

The existing settings suite invokes
`CallRoutingProviderTest.nativeSharedHistoryRoutesIndependentlyAndRetriesWithoutDuplicates`:
an approved app fixture produces one matching event per approved calendar across
repeated runs; the combined phone/app destination contains exactly two events;
the removed/replaced destination receives zero. The imports suite invokes
`renderedHistoricalAppImportPersistsItsSourceAndWritesOnlyTheSelectedCall`:
preview/recreation writes zero events; explicit confirmation writes exactly one
selected app event, excluding carrier and similarly named app rows. The recovery
suite retains the persisted pending-delivery/review process-stop checks. Each
harness must verify fixture and package cleanup; keep failed/uncertain receipts
and stop rather than clearing unrelated state. These suites remain local-provider
and native recovery evidence, never named-app or remote-cloud acceptance.

## Real-provider prerequisites retained

- **Named app:** separately authorized environment; exact app and Android build;
  the app's own supported Telecom integration and existing logging eligibility;
  an attributable record in authorized shared history; a confirmed route and
  exact local-calendar readback. Existing history can qualify historical import,
  but cannot establish new automatic/unattended delivery. The physical call
  retest is deferred.
- **Outlook:** an explicitly approved test mailbox/calendar already exposed as a
  writable native destination; independent authorized remote access; matching
  calendar identity and event contents/times plus duplicate count. A future
  synthetic write needs its own authority. Do not equate an Android event ID or
  `_SYNC_ID` with a cloud event ID, and do not add a direct cloud connector to
  this app for this increment.
- **Integration:** the single integrator receives the scoped branch/commit and
  verifies current-head hosted/native checks and review before any merge.
  Track 31 policies, Track 32 content triggers, shared registry/index,
  dependencies, CI and release/signing files remain outside this change.

## Official sources checked 1 December 2026

- [Unified call history](https://developer.android.com/develop/connectivity/telecom/call-log-integration)
  — API 37 URI, callback participation, per-call exclusion and per-app controls.
  The guide's Jetpack example has its own library requirement; this change adds
  no Telecom dependency.
- [CallLog.Calls](https://developer.android.com/reference/android/provider/CallLog.Calls)
  — unified versus own-app URI; account component and account ID columns.
- [Calendar Provider](https://developer.android.com/identity/providers/calendar-provider)
  — account name/type identity, local calendars and separate calendar/event rows.
- [CalendarContract.SyncColumns](https://developer.android.com/reference/android/provider/CalendarContract.SyncColumns)
  — local synchronization metadata. Treating it as insufficient independent
  cloud evidence is an evidence rule, not a claim that Android reports remote
  readback.
- [Microsoft Outlook Android calendar export](https://support.microsoft.com/en-us/outlook/how-do-i-sync-my-outlook-calendar-to-the-default-calendar-app-s)
  — supported two-way export; no account or synchronization settings were opened
  or changed in this task.
