# Plan: Android 17 usability, reliability and emerging APIs

The [specification](spec.md) records the owner-approved planning scope. Work can
proceed in focused increments using the existing owner tracks. Hardware, model or
preview access limitations affect the relevant qualification only. Existing
release, accessibility and recovery checks remain in force.

The [execution ledger](opportunity-plan.md) scopes all ten opportunities.
The [first shortcut decision](shortcut-decision.md) and [initial handoff](handoff.md)
retain the design and early evidence. The [four experiments](experiments.md)
record the API assessments, proposed paths, selectors and prerequisites.

## 1. Responsiveness, diagnosis and privacy

- [x] Extend the existing status and callback screens with WorkManager status,
  notification settings and supported Android 17 pending-job diagnostics.
  Verify delayed, stopped, blocked and unavailable cases, and disclose that the
  next eligible time is not a delivery guarantee. Keep the
  [Track 30](../callback_workflow_20261129/plan.md) notification and recovery gates.
  [PR #193](https://github.com/edithatogo/CallTrack/pull/193) merged read-only
  status for the unique work associated with a pending reminder and generation.
  The local Android 17 phone and expanded layouts passed explicit accessibility
  checks and captured the unavailable state. The exact PR passed
  [hosted Android 17](https://github.com/edithatogo/CallTrack/actions/runs/47254847194)
  and the existing lifecycle and callback crash-window checks. The follow-up
  displays the owned periodic logging request and generation-specific callback
  work, including earliest eligibility and documented previous stop reasons.
  The callback screen distinguishes permission, app and channel controls and
  opens the relevant Android settings. JobScheduler reason statistics require
  a supported link from WorkManager's request UUID to a system job ID.
- [x] Add the Android 17 contact picker to the callback editor. It requests
  phone data only, reads the temporary selection and fills the current draft.
  The Android 17 fixture selected one of two numbers and reported that number
  through the session without broad contacts permission. The system picker
  cancel path and the manual entry and reviewed dialing controls remain available.
  Managed work-profile policy still needs an eligible profile for readback.
- [x] Apply Compose's sensitive-content hint to displayed call details and
  numbers, saved notes and tags, and callback fields and confirmations. The
  Android 17 test verified that opening and closing an editor adds and removes
  the platform view sensitivity marker. Phone and expanded accessibility and
  keyboard checks use the same controls. A consented, non-exempt Android
  MediaProjection session hid a synthetic callback draft and exposed the
  generic screen again after the editor closed. Android exempts its built-in
  screen recorder from that protection. [Framework exemption](https://android.googlesource.com/platform/frameworks/base/+/caa556be3233cf62484577f04e19bcda0614a5d1/services/core/java/com/android/server/SensitiveContentProtectionManagerService.java#185)
- [~] Qualify a WorkManager content-URI-triggered scan for eligible Android
  call-history updates with [Track 23](../android17_call_routing_20261125/plan.md).
  On the dedicated Android 17 emulator, a debug-only worker woke from synthetic
  phone and unified-provider changes. The test confirmed each registration across
  Android job namespaces, observed the CallLog authority in the worker, rearmed
  the second request, and removed the fixture rows. The probe makes no automatic
  delivery attempt. An earlier [process-recovery probe](trigger-recovery-observations.md)
  failed after prior completed WorkManager requests on local and hosted Android
  17 emulators. [PR #201](https://github.com/edithatogo/CallTrack/pull/201)
  merged a source-derived WorkManager 2.12.0 correction after the hosted
  process-recovery and retry checks passed; it is a locally maintained fork,
  not an upstream WorkManager release. The [qualification record](workmanager-reconciliation-regression.md)
  retains the earlier failures and limits. Production rearming across process
  death, reboot, permissions and activation changes, and real calling-app
  emissions need their own evidence. Existing periodic recovery and durable
  per-calendar delivery remain authoritative; production triggers remain disabled.
  Sources `00d393b` and `e526dff` add the generation-bound
  `CallHistoryTriggerPolicy`, `CallHistoryTriggerCoordinator`, and 8 Robolectric
  API 37 unit tests covering URI selection, paused/revoked refusal, generation
  rotation, and catch-up fallback without pruning work history.

### Android 17 development checkpoint

Source `78866cd` passed the dedicated 16 KiB Android 17 emulator checks for
picker selection and cancellation, WorkManager trigger delivery and explicit
rearming, status and notification intent routing, the sensitive view marker,
and retained callback, Journal and note accessibility. The phone and 720 dp
profiles used the same application and instrumentation APKs. The hosted settings
suite includes these cases alongside the original import and recovery gates.
[PR #199](https://github.com/edithatogo/CallTrack/pull/199) merged the tested
tree after the protected hosted checks passed.

## 2. Adaptive interaction and entry points

- [~] Extend Navigation 3 adaptive scenes to journal, details and notes for
  compact, tablet, foldable, desktop and small app-bubble windows. Qualify
  keyboard focus, pointer input, edge-to-edge insets, screen reader navigation,
  and predictive-back completion and cancellation with unsaved drafts. The
  [PR #200](https://github.com/edithatogo/CallTrack/pull/200) added list, detail
  and editor scenes and preserves the
  existing draft and navigation actions. Android 17 phone and 900 dp tests
  passed for the adaptive editor and the actual Journal and annotation
  journeys. [Additional emulator checks](trigger-recovery-observations.md#adaptive-emulator-checks)
  cover the component and actual Journal and note journeys at small and expanded
  sizes, plus three reported foldable postures. The
  [interaction checkpoint](adaptive-interaction-qualification.md) adds mouse,
  keyboard and simulated predictive-Back cancellation and completion on compact
  and expanded Android 17 windows, with accessibility checks enabled. Later
  synthetic touchscreen input also exercised system edge completion and
  cancellation on both sizes. Source `00d393b` adds
  `AdaptiveRecordReviewContractTest` (Robolectric API 37 Compose checks at
  320 × 480 dp 200% RTL small app-bubble and 1280 × 800 dp desktop keyboard
  navigation with draft retention), and `26e8a60` extends
  `AdaptiveRecordReviewTest` with native Android 17 keyboard navigation and
  unsaved-draft retention checks. Physical form factors remain separate checks.
- [x] Implement and qualify the first generic static Journal shortcut. It opens
  Journal without access or automatic work, survives recreation and resumes the
  same Journal task on repeated entry. The two native selectors and the existing
  accessibility and recovery suites passed in the [receiving Android 17 run](https://github.com/edithatogo/CallTrack/actions/runs/46503926413).
  [PR #186](https://github.com/edithatogo/CallTrack/pull/186) merged the tested
  tree as `88a8c373`. Both selectors also passed in the
  [combined main run](https://github.com/edithatogo/CallTrack/actions/runs/46756793470).
- [x] Add callback and delivery-review shortcuts only after owner handoffs
  qualify entry without implicit reminder reconciliation or payload expiry;
  retain their existing recovery and retention behavior. PR #200 added
  fixed, payload-free routes and a read-only projection for expired payloads.
  Android 17 opened each route. A native synthetic fixture verified that opening
  the shortcuts neither reconciled a pending reminder nor cleared an expired
  stored payload. The delivery view showed the expired state without offering
  reapproval.
- [x] Add a separately scoped Glance widget with generic status and screen
  entry points after dependency review. PR #200 uses Glance 1.2.0 and
  shows a generic Journal button with no call or calendar data or widget-specific
  state. Android 17
  displayed it at 200% text size with RTL forced, retained its accessible
  action label and a target larger than 48 dp, resized it horizontally and
  opened Journal with call and calendar permissions denied. The final build
  reopened Journal after app process termination and launcher restart. An
  earlier build survived an emulator reboot. Test packages and widgets were
  removed from the dedicated emulator after qualification.

## 3. Experimental opportunities

- [~] Prototype optional on-device AI over selected authored notes using the
  supported Gemini Nano / ML Kit GenAI API. Check device availability, model
  downloads, foreground restrictions, applicable terms, generated-output
  accuracy, user review and unsupported-device behaviour. Keep inputs and
  inference local and preserve the existing authored-note ownership. A
  [synthetic availability probe](bounded-platform-probes.md) returned
  unavailable on an emulator without AICore. Sources `153b887` and `3912195`
  implement the disabled-by-default `AuthoredNoteSummaryPolicy`,
  `AuthoredNoteSummaryController`, opt-in `AuthoredNoteSummaryPanel` (EN/DE,
  sensitive-content protected) and 9 unit/Compose tests behind a fakeable local
  boundary. Provider dependency/terms review, real model download/inference and
  supported-device fidelity trials remain open.
- [~] Prototype narrowly scoped Android AppFunctions for user-directed journal
  and callback entry. Verify caller authorization, user-visible data scope,
  preview availability, cancellation and the app's existing confirmation rules.
  Record the Google Connected Apps preview prerequisites for Gemini testing.
  A [disposable platform probe](bounded-platform-probes.md) verified default-off
  indexing, a privileged synthetic Journal entry and rejection of an unprivileged
  caller. Sources `153b887` and `26e8a60` add the disabled-by-default
  `GenericEntryAppFunctions` contract (fixed immutable Journal `PendingIntent`),
  `GenericEntryAppFunctionTest` (3 Robolectric tests), and native
  `GenericEntryAppFunctionPlatformTest`. Product integration, authorized-agent
  contracts and Connected Apps preview remain open.
- [~] Implement and test supported Android 17 Handoff for non-sensitive screen
  context across two eligible Android devices. Verify unavailable destination
  data, no sensitive extras, lifecycle interruption and duplicate-free recovery.
  The [platform payload checkpoint](adaptive-interaction-qualification.md)
  uses a fixed Journal component with no extras or fallback and confirms that
  Handoff remains disabled. Sources `153b887` and `26e8a60` add
  `JournalHandoff`, default-off `JournalShortcutActivity` Handoff callbacks and
  `onNewIntent` payload sanitization, `HandoffNavigationContractTest` (3
  Robolectric tests), and native `JournalHandoffTest`. Cross-device delivery
  across two eligible devices remains open.
- [~] Qualify hybrid APK signing with disposable keys and a test signing lineage.
  Verify Android 17 install and in-place update, signer lineage, rollback,
  reproducible artifacts and key recovery. Keep the current signed 0.1.0
  candidate and its [release qualification](../release_20261020/plan.md) distinct.
  The [disposable emulator experiment](hybrid-signing-qualification.md)
  verified streamed install and update with restored test stores. The dedicated
  Android 17 probe in [PR #219](https://github.com/edithatogo/CallTrack/pull/219)
  rejected a same-signer downgrade and preserved the installed version. Its
  no-fallback v4 incremental attempt failed because the hybrid block lacked a v4
  signing-info block; [Google's documentation](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)
  describes hybrid signing as incompatible with APK v4. Managed rollback, a
  supported incremental path if available, CTS, a second device and production
  signing remain unqualified. Earlier hosted checks applied to the then-current
  base; each receiving head requires its own qualification.

## 4. Acceptance and integration

Track execution is tracked by [issue #206](https://github.com/edithatogo/CallTrack/issues/206). [PR #201](https://github.com/edithatogo/CallTrack/pull/201) merged the qualified synthetic process-recovery correction; it does not qualify production trigger activation. [PR #203](https://github.com/edithatogo/CallTrack/pull/203) and [PR #219](https://github.com/edithatogo/CallTrack/pull/219) provide partial native signing evidence, not a completed signing promotion.

- [~] Qualify each changed increment with source-bound host and Android 17
  emulator evidence. Run `./gradlew ktlintCheck detekt lintDebug testDebugUnitTest`
  and the affected native, multi-form-factor, screenshot and accessibility
  checks. Keep existing recovery, security and protected hosted checks intact.
  Sources `00d393b`, `153b887`, `e526dff`, `3912195`, `26e8a60` and `f240e02`
  (merged with `origin/main` at `69f779d`) passed strict `:detektCore`,
  `:ktfmtCheck`, `:ktlintCheck`, `:detekt`, `:app:lintDebug`,
  `:app:verifyRoborazziDebug`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`,
  all 407 debug unit tests and all 413 Python host regressions. On dedicated
  `calltrack-qualification-api37` (API 37, 16 KiB pages, `69f779d` APKs
  `f87bb113...` / `d545aa0d...`), `SettingsMigrationTest` (2/2),
  `GenericEntryAppFunctionPlatformTest` (1/1), `JournalHandoffPlatformTest`
  (1/1) and `AdaptiveRecordReviewTest` (2/2, accessibility enabled) passed with
  disposable package cleanup verified. `JournalHandoffTest` caught an
  `ActivityScenario` launch-intent mismatch from `onCreate`'s `setIntent(...)`,
  fixed in `f240e02` and updated in test teardown (`callActivityOnNewIntent` and
  restoring the launch intent before `ActivityScenarioRule` close). On
  `calltrack-qualification-api37` (API 37.2, 16 KiB pages, rebuilt APKs
  `4c23dfd1...` / `1379d90f...`), `JournalHandoffTest` (1/1),
  `JournalHandoffPlatformTest` (1/1) and `GenericEntryAppFunctionPlatformTest`
  (1/1) passed (`3/3` in `19.901s`) with disposable package cleanup verified;
  protected hosted CI remains open for these additions.
  The [12 December follow-up](handoff.md#android-17-qualification-repair--12-december-2026)
  supersedes the test teardown workaround. It records the repeat-entry and
  lifecycle results and keeps the physical release checks separate.
- [ ] Record actual device, provider and cloud outcomes where applicable; retain
  partial results and unresolved limitations. Reconcile completed increments
  with Tracks 14, 23 and 25–31 and the release plan without marking untested
  physical delivery, cloud synchronization or release acceptance as passed.

### 9 December execution reconciliation

#201 remains the independent recovery draft. Its upstream test patch contains
six proposed regression controls, including failed enumeration followed by a
reliable read and completion at the inventory boundary; those new upstream
cases are not native qualifications. Preserve the existing released-library RED
and periodic recovery. The previous modified-library local receipt remains
unavailable for independent assessment. #219 merged the partial disposable
signing result; its v4 failure, managed rollback, CTS and second-device evidence
remain open. No product Handoff receiver, authorized AppFunction, supported
AICore inference or physical form-factor qualification has been established.
The [post-release execution matrix](../../product-roadmap-android17.md#post-release-execution--9-december-2026)
keeps these gates explicit and separates them from the first-release freeze.

## Private pilot acceptance

- [~] Test pause races, guarded resumption, locked surfaces, opt-in Glance status and private review notifications. Compare Remote Compose. Qualify subscription signals, content changes, delayed rows and periodic recovery independently.

See [pilot qualification](../telecom_accounts_20261213/qualification.md) for tested scope and remaining checks.
