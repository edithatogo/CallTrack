# Track 32: opportunity execution ledger

Assessed **1 December 2026, Australia/Brisbane**, against
`4d964fe16eb4fd29a174169e27fb08bff374ae8f`. This ledger retains ten separate
opportunities. The first Journal shortcut later passed its
[receiving qualification](plan.md#2-adaptive-interaction-and-entry-points) and
merged. The four experimental protocols are in [experiments.md](experiments.md).

All source filenames below are relative to
`app/src/main/kotlin/com/markobl/calllogsync/slice/`. Existing native test classes
use package `com.markobl.calllogsync.slice`. Their names identify future focused
qualification, not tests run for this document.

## Practical increments

| Opportunity and status | API assessment and bounded next increment | Ownership, integration and acceptance |
| --- | --- | --- |
| **1. Prompt scan — recovery qualification open** | Existing WorkManager 2.12.0 supports [content-URI constraints](https://developer.android.com/reference/androidx/work/Constraints.Builder). A debug-only worker woke for synthetic phone and unified-provider changes on Android 17, but the [hosted process-death probe](trigger-recovery-observations.md) remains unresolved. A generation-bound production request and separate periodic recovery remain to be qualified. | Track 23 handoff: `AutomaticScheduling.kt`, `AutomaticLogWorker.kt`, existing scan/delivery contracts. Test repeated notifications, production rearming races, inactive routes, permission loss, process death and reboot. Prove each selected provider emits notifications; keep duplicate and uncertain-write protections. |
| **2. Work diagnostics — merged** | [PR #199](https://github.com/edithatogo/CallTrack/pull/199) extends the existing [WorkInfo](https://developer.android.com/reference/androidx/work/WorkInfo) status with eligibility, prior stop reasons and notification settings. API 37 adds [getPendingJobReasonStats](https://developer.android.com/reference/android/app/job/JobScheduler). | No supported WorkManager UUID-to-system-job-ID mapping is established. The app shows unavailable when it cannot identify owned work. Eligibility never promises delivery. |
| **3. Contact picker — merged** | API 37 provides [ContactsPickerSessionContract.ACTION_PICK_CONTACTS](https://developer.android.com/about/versions/17/features/contact-picker) and a temporary result URI. [PR #199](https://github.com/edithatogo/CallTrack/pull/199) requests phone MIME data and fills the existing draft from the selected number. | Android 17 covered selection from a two-number fixture and cancellation without broad contacts access. Managed work-profile policy still needs an eligible profile. Picking does not save, schedule or dial. |
| **4. Sensitive surfaces — merged** | [PR #199](https://github.com/edithatogo/CallTrack/pull/199) applies [Modifier.sensitiveContent](https://developer.android.com/reference/kotlin/androidx/compose/ui/sensitiveContent.modifier) to call, note and callback surfaces. | A consented Android 17 screen-sharing session masked a synthetic callback draft and showed the generic screen after Back. Android's built-in recorder has a platform exemption. |
| **5. Adaptive scenes — merged, further qualification open** | Existing [Material list-detail scenes](https://developer.android.com/guide/navigation/navigation-3/recipes/material-listdetail) support adaptive panes. [PR #200](https://github.com/edithatogo/CallTrack/pull/200) added Journal, details and note-editor scenes with Navigation 3. | Phone and 900 dp Android 17 checks cover list, detail, editor and system Back, as well as the actual Journal and annotation journeys. Complete foldable, desktop and bubble, keyboard/pointer, RTL, large text, insets, recreation and predictive-back cancellation checks. |

## 6. Generic entry points: separately qualified parts

- **6a Journal shortcut — merged and qualified.** The generic launcher resources
  open the existing Journal without loading records on entry. The
  [shortcut decision](shortcut-decision.md) records the entry contract and the
  [plan](plan.md#2-adaptive-interaction-and-entry-points) links the native result.
- **6a callback queue/delivery review — merged.** Fixed shortcut
  routes open the existing views without reconciling a synthetic pending reminder
  or persisting payload expiry on entry. Explicit actions retain their existing
  behavior. [PR #200](https://github.com/edithatogo/CallTrack/pull/200) passed
  the protected [Android 17 run](https://github.com/edithatogo/CallTrack/actions/runs/47350703244)
  and merged.
- **6b widget — merged.** The implementation uses stable
  [Glance 1.2.0](https://developer.android.com/jetpack/androidx/releases/glance)
  for a generic Journal entry without private call details. Android 17 displayed
  and resized the current build at 200% text size with RTL forced, exposed its
  accessible label and opened Journal with call and calendar access denied.
  The final build reopened Journal after app process termination and launcher
  restart. An earlier build survived reboot. The same protected Android 17 run
  passed for PR #200, which merged. Widget rendering and refresh must not
  activate call logging or reminders.

## Experimental increments

| Opportunity and status | Next independently scoped experiment and integration gate |
| --- | --- |
| **7. Local authored-note AI — assessed/planned** | Synthetic, non-clinical selected-note capability and preview state machine; no automatic downloads, inference or saves. Note ownership, model availability, terms, foreground limits and fidelity remain gates. |
| **8. AppFunctions — assessed/planned** | Disabled, narrowly scoped Journal entry returning an immutable explicit intent capability. Separate library availability from Connected Apps enrollment and version-specific authorization. Callback entry waits for its no-write contract. |
| **9. Handoff — assessed/planned** | Non-sensitive destination-only context; receiving device resolves its own data. Two eligible devices, supported API and interruption/recovery evidence remain unproved. |
| **10. Hybrid signing — partially qualified** | [Disposable API 37 test](hybrid-signing-qualification.md) verified official hybrid signatures, streamed install/update, signer rejection and local restoration of encrypted test stores. Managed rollback, incremental install, CTS and production lineage remain open; the release candidate is unchanged. |

See [experimental protocols and official sources](experiments.md) for all four.

## Qualification and integration

The initial workspace could not download the Gradle wrapper. The
[receiving run](plan.md#2-adaptive-interaction-and-entry-points) supplied the
Android 17 result for the first shortcut. Preserve
`./gradlew ktlintCheck detekt lintDebug testDebugUnitTest` and affected native,
accessibility, recovery, security, cloud and release gates. Future focused host
selectors use `:app:testDebugUnitTest --tests '<fully-qualified-class>'`; native
selectors use `:app:connectedDebugAndroidTest` with
`-Pandroid.testInstrumentationRunnerArguments.class=<fully-qualified-class>`.
Any Python source-contract checks must use the repository's `unittest` workflow.

Each increment needs its own source-bound evidence and integrator acceptance.
