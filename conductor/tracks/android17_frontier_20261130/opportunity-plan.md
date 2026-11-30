# Track 32: opportunity execution ledger

Assessed **1 December 2026, Australia/Brisbane**, against
`4d964fe16eb4fd29a174169e27fb08bff374ae8f`. This ledger retains ten separate
opportunities. Only the first Journal shortcut has source implemented; it remains
unqualified. No other opportunity below has been implemented or executed in this
increment. The four experimental protocols are in [experiments.md](experiments.md).

All source filenames below are relative to
`app/src/main/kotlin/com/markobl/calllogsync/slice/`. Existing native test classes
use package `com.markobl.calllogsync.slice`. Their names identify future focused
qualification, not tests run for this document.

## Practical increments

| Opportunity and status | API assessment and bounded next increment | Ownership, integration and acceptance |
| --- | --- | --- |
| **1. Prompt scan — planned** | Existing WorkManager 2.12.0 supports [content-URI constraints](https://developer.android.com/reference/androidx/work/Constraints.Builder) from API 24. Add a generation-bound, one-time trigger request; retain separate periodic recovery. Underlying [content-triggered jobs](https://developer.android.com/reference/android/app/job/JobInfo.Builder) cannot be periodic or persisted. No added runtime dependency. | Track 23 handoff: `AutomaticScheduling.kt`, `AutomaticLogWorker.kt`, existing scan/delivery contracts. Extend `AutomaticWorkTest` and `AutomaticDeliveryTest` for repeated notifications, re-arming races, inactive routes, permission loss, process death and reboot. Prove each tested provider emits notifications; keep duplicate and uncertain-write protections. |
| **2. Work diagnostics — planned** | Present existing [WorkInfo](https://developer.android.com/reference/androidx/work/WorkInfo) state, stop reason and earliest eligibility. API 37 adds [getPendingJobReasonStats](https://developer.android.com/reference/android/app/job/JobScheduler); API 36 supplies reasons/history. Durations overlap and reset after reboot/completion/cancellation. No new dependency. | Tracks 14/30 handoff: `HomeStatusViewModel.kt`, `HomeStatusPanel.kt`, `CallbackWork.kt`, `WorkStatus.kt`, `AndroidWorkStatusStore.kt`. No supported WorkManager UUID-to-system-job-ID mapping is established: show unavailable rather than inspecting internal databases. Test delayed, stopped, blocked, unknown and denied-notification cases through `AutomaticStatusPanelTest` and `CallbackWorkerTest`. Eligibility never promises delivery. |
| **3. Contact picker — planned** | API 37 provides [ContactsPickerSessionContract.ACTION_PICK_CONTACTS](https://developer.android.com/about/versions/17/features/contact-picker) and a temporary result URI. Request only phone MIME data through existing Activity Result APIs; no broad contacts permission or new dependency. | Track 30 handoff: `CallbackPanels.kt`, `CallbackQueueScreen.kt`. Consume only the selected number while permission lasts; preserve manual entry and reviewed dialing. Extend `CallbackQueueUiTest` for cancellation, expiry, missing handler, multiple numbers, work profiles, recreation and accessibility. Picking must not save, schedule or dial. |
| **4. Sensitive surfaces — planned** | Existing Compose UI provides [Modifier.sensitiveContent](https://developer.android.com/reference/kotlin/androidx/compose/ui/sensitiveContent.modifier), added in 1.8.0. It is a hint for supported screen sharing; no extra dependency. | Journal/notes/callback owners must hand off `CallJournalScreen.kt`, `JournalResultsPanels.kt`, `AnnotationScreen.kt`, `CallbackPanels.kt`. Protect actual sensitive surfaces and test sharing, transitions, restoration, `CallJournalAccessibilityTest`, `AnnotationAccessibilityTest` and existing screenshots. Do not infer universal screenshot or export protection. |
| **5. Adaptive scenes — planned** | [Navigation 3 1.2.2 is stable](https://developer.android.com/jetpack/androidx/releases/navigation3), matching the repository. Existing [Material list-detail scenes](https://developer.android.com/guide/navigation/navigation-3/recipes/material-listdetail) support adaptive panes. No new dependency. | Track 32 owns expansion after Track 25 handoff for `CallTrackRoute.kt`, `CallJournalScreen.kt`, and note integration. Preserve custom back handling and transient drafts. Extend `AdaptiveCallTrackNavigationTest`, `CallJournalNavigationTest` and `AnnotationNavigationTest`: compact/expanded/foldable/desktop/bubble, keyboard/pointer, RTL, large text, insets, recreation, predictive-back cancellation and completion. |

## 6. Generic entry points: separately qualified parts

- **6a Journal shortcut — source implemented, unqualified.** Follow the
  [shortcut decision](shortcut-decision.md) and new `LauncherShortcutActivity.kt`.
  Generic launcher resources open the existing Journal without loading records
  on entry. `LauncherShortcutActivityTest` covers the bounded entry contract;
  native launcher, accessibility and recovery evidence remain required.
- **6a callback queue/delivery review — owner-contract gated.** Opening those
  destinations currently invokes recovery/reconciliation paths. Obtain concrete
  no-write entry contracts from the owners of `CallbackQueueActivity.kt`,
  `CallbackQueueViewModel.kt` and `ReceiptRecoveryActivity.kt` before adding
  shortcuts. Do not change their behavior in this increment.
- **6b widget — planned separately.** [Glance 1.2.0 is stable](https://developer.android.com/jetpack/androidx/releases/glance);
  alpha examples do not establish a reason to adopt alpha dependencies. Glance is
  absent: dependency-owner review is needed for `glance-appwidget` and optional
  `glance-material3`. Begin with generic Journal entry and no private counts,
  names, dates, numbers or notes. Qualify resize, update, host/process restart,
  removal, permission denial, RTL, large text and accessible targets. Widget
  rendering and refresh must not activate work.

## Experimental increments

| Opportunity and status | Next independently scoped experiment and integration gate |
| --- | --- |
| **7. Local authored-note AI — assessed/planned** | Synthetic, non-clinical selected-note capability and preview state machine; no automatic downloads, inference or saves. Note ownership, model availability, terms, foreground limits and fidelity remain gates. |
| **8. AppFunctions — assessed/planned** | Disabled, narrowly scoped Journal entry returning an immutable explicit intent capability. Separate library availability from Connected Apps enrollment and version-specific authorization. Callback entry waits for its no-write contract. |
| **9. Handoff — assessed/planned** | Non-sensitive destination-only context; receiving device resolves its own data. Two eligible devices, supported API and interruption/recovery evidence remain unproved. |
| **10. Hybrid signing — assessed/planned** | Disposable test keys and isolated test lineage only. Verify tool support, install/update/rollback and reproducibility without touching release signing or the existing candidate. |

See [experimental protocols and official sources](experiments.md) for all four.

## Qualification and integration

Full Gradle execution is blocked at wrapper download by unavailable network
access. No Android SDK/device capability is proved. Preserve
`./gradlew ktlintCheck detekt lintDebug testDebugUnitTest` and affected native,
accessibility, recovery, security, cloud and release gates. Future focused host
selectors use `:app:testDebugUnitTest --tests '<fully-qualified-class>'`; native
selectors use `:app:connectedDebugAndroidTest` with
`-Pandroid.testInstrumentationRunnerArguments.class=<fully-qualified-class>`.
Any Python source-contract checks must use the repository's `unittest` workflow.

Each increment needs its own source-bound evidence and integrator acceptance.
This ledger changes no shared registry/index, dependencies, CI, release candidate
or another owner's implementation.
