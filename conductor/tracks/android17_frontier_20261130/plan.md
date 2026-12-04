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

- [ ] Add and qualify a WorkManager content-URI-triggered scan for eligible
  Android call-history updates with [Track 23](../android17_call_routing_20261125/plan.md).
  Exercise attribution, changes during scheduling, repeated wakes, process death,
  reboot, denied permissions and inactive routes. Retain periodic recovery and
  the existing per-calendar duplicate, edited-event and uncertain-write checks.
- [~] Extend the existing status and callback screens with WorkManager status,
  notification settings and supported Android 17 pending-job diagnostics.
  Verify delayed, stopped, blocked and unavailable cases, and disclose that the
  next eligible time is not a delivery guarantee. Keep the
  [Track 30](../callback_workflow_20261129/plan.md) notification and recovery gates.
  [PR #193](https://github.com/edithatogo/CallTrack/pull/193) merged read-only
  status for the unique work associated with a pending reminder and generation.
  The local Android 17 phone and expanded layouts passed explicit accessibility
  checks and captured the unavailable state. The exact PR passed
  [hosted Android 17](https://github.com/edithatogo/CallTrack/actions/runs/47254847194)
  and the existing lifecycle and callback crash-window checks. Notification
  settings and broader pending-job diagnostics remain open.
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
- [x] Implement and qualify the first generic static Journal shortcut. It opens
  Journal without access or automatic work, survives recreation and resumes the
  same Journal task on repeated entry. The two native selectors and the existing
  accessibility and recovery suites passed in the [receiving Android 17 run](https://github.com/edithatogo/CallTrack/actions/runs/46503926413).
  [PR #186](https://github.com/edithatogo/CallTrack/pull/186) merged the tested
  tree as `88a8c373`. Both selectors also passed in the
  [combined main run](https://github.com/edithatogo/CallTrack/actions/runs/46756793470).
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
