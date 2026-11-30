# Plan: Android 17 usability, reliability and emerging APIs

The [specification](spec.md) records the owner-approved planning scope. Work can
proceed in focused increments using the existing owner tracks. Hardware, model or
preview access limitations affect the relevant qualification only. Existing
release, accessibility and recovery checks remain in force.

The 1 December 2026 [execution ledger](opportunity-plan.md) scopes all ten
opportunities. The [first shortcut decision](shortcut-decision.md) and
[handoff](handoff.md) distinguish implemented source from pending Android
qualification. The [four experiments](experiments.md) record current official
availability, proposed paths, selectors and unresolved prerequisites.

## 1. Responsiveness, diagnosis and privacy

- [ ] Add and qualify a WorkManager content-URI-triggered scan for eligible
  Android call-history updates with [Track 23](../android17_call_routing_20261125/plan.md).
  Exercise attribution, changes during scheduling, repeated wakes, process death,
  reboot, denied permissions and inactive routes. Retain periodic recovery and
  the existing per-calendar duplicate, edited-event and uncertain-write checks.
- [ ] Extend the existing status and callback screens with WorkManager status,
  notification settings and supported Android 17 pending-job diagnostics.
  Verify delayed, stopped, blocked and unavailable cases, and disclose that the
  next eligible time is not a delivery guarantee. Keep the
  [Track 30](../callback_workflow_20261129/plan.md) notification and recovery gates.
- [ ] Add the Android 17 contact picker to the callback editor. Qualify a
  selected phone number, cancellation, temporary URI lifetime, multiple numbers,
  work-profile restrictions, recreation, manual entry, reviewed dialing and
  keyboard and accessibility behaviour without broad contacts permission.
- [ ] Add sensitive-content protection to relevant Compose call, note and
  callback surfaces. Verify supported screen sharing, accessibility, existing
  screenshot tests, activity recreation and the privacy behaviour of exports.

## 2. Adaptive interaction and entry points

- [ ] Extend Navigation 3 adaptive scenes to journal, details and notes for
  compact, tablet, foldable, desktop and small app-bubble windows. Qualify
  keyboard focus, pointer input, edge-to-edge insets, screen reader navigation,
  and predictive-back completion and cancellation with unsaved drafts.
- [~] Implement and qualify the first generic static Journal shortcut already
  planned by [Track 14](../compose_app_20261021/plan.md), with focused host,
  Robolectric and native tests. Source is implemented; native evidence is pending.
- [ ] Add callback and delivery-review shortcuts only after owner handoffs
  qualify entry without implicit reminder reconciliation or payload expiry;
  retain their existing recovery and retention behavior.
- [ ] Add a separately scoped Glance widget with generic status and screen
  entry points after dependency review. Verify
  launcher updates, resize, accessibility, permission denial, process restart,
  cleanup and absence of private call details in launcher-visible content.

## 3. Experimental opportunities

- [ ] Prototype optional on-device AI over selected authored notes using the
  supported Gemini Nano / ML Kit GenAI API. Check device availability, model
  downloads, foreground restrictions, applicable terms, generated-output
  accuracy, user review and unsupported-device behaviour. Keep inputs and
  inference local and preserve the existing authored-note ownership.
- [ ] Prototype narrowly scoped Android AppFunctions for user-directed journal
  and callback entry. Verify caller authorization, user-visible data scope,
  preview availability, cancellation and the app's existing confirmation rules.
  Record the Google Connected Apps preview prerequisites for Gemini testing.
- [ ] Implement and test supported Android 17 Handoff for non-sensitive screen
  context across two eligible Android devices. Verify unavailable destination
  data, no sensitive extras, lifecycle interruption and duplicate-free recovery.
- [ ] Qualify hybrid APK signing with disposable keys and a test signing lineage.
  Verify Android 17 install and in-place update, signer lineage, rollback,
  reproducible artifacts and key recovery. Keep the current signed 0.1.0
  candidate and its [release qualification](../release_20261020/plan.md) distinct.

## 4. Acceptance and integration

- [ ] Qualify each changed increment with source-bound host and Android 17
  emulator evidence. Run `./gradlew ktlintCheck detekt lintDebug testDebugUnitTest`
  and the affected native, multi-form-factor, screenshot and accessibility
  checks. Keep existing recovery, security and protected hosted checks intact.
- [ ] Record actual device, provider and cloud outcomes where applicable; retain
  partial results and unresolved limitations. Reconcile completed increments
  with Tracks 14, 23 and 25–31 and the release plan without marking untested
  physical delivery, cloud synchronization or release acceptance as passed.
