# Track 33 — Implementation plan

[Specification and acceptance criteria](spec.md) · [Workflow](../../workflow.md)

R36 is in progress. See the [qualification record](qualification.md). Keep the signed release, held dependency
draft and existing pilot separate. Each checkpoint records the tested revision,
commands, results, limitations and one link to the evidence. Keep private data
and signing material out of Git.

## Phase 1 — Establish what Android can identify (AC1)

- [x] Task: Map the current reader, permissions and account data before changing behaviour.
  - [x] Trace AndroidCallSources, AndroidCallLogSource, CallRecord and journal reads through the automatic, manual and historical paths. Record when the component, account ID or UUID is absent.
  - [x] Compare existing package discovery, public Telecom and subscription APIs, Core-Telecom and deferral. Record the least-access decision and unresolved device variations against the [Android references](spec.md#privacy-and-scope).
  - [x] Define the matching table for exact accounts, explicitly chosen groups, observed app-only history, missing data, conflicting identities and stale saved choices. Separate stable account identity from call identity.
- [x] Task: Phase verification and checkpoint. Manually trace each case to a permitted API, an explicit hold or a documented coverage limit using the [workflow](../../workflow.md#phase-checkpoint).

The [14 December evidence for `e6103c3f`](qualification.md#routing-checkpoint-on-14-december-2026)
covers the following software checkpoints on the dedicated emulator.
Account changes use injected identities. The [follow-up at `43132f40`](qualification.md#routing-and-accessibility-follow-up-on-14-december-2026)
exercised an emulator modem call, pending review across process death, a
secure lock, the tile and widget, phone-state revocation during approval,
and TalkBack keyboard focus. A live account swap, third-party app coverage,
spoken verification, protected CI and dedicated Track 36 traces remain open.

## Phase 2 — Discover sources and preserve existing choices (AC1, AC4)

- [x] Task: Write failing discovery, matching and upgrade tests.
  - [x] Cover two SIMs, swapped slots, the same ID in different components or profiles, identical labels, two accounts in one app and an integrated app absent from the managed list.
  - [x] Cover denied and revoked permissions, hidden metadata, malformed attribution, empty or incomplete pages, removed apps and account ID reuse. An unknown row cannot satisfy a specific route.
  - [x] Freeze legacy Phone and package groups, active and paused settings, single-source imports, saved filters, pending work and edited-event receipts as upgrade fixtures.
- [x] Task: Implement and refactor the shared source model and readers.
  - [x] Combine enabled handles from `getCallCapablePhoneAccounts()`, permitted subscription information, saved selections, callback candidates and attributed rows from `CONTENT_URI_WITH_VOIP_CALLS`. Keep discovery read-only.
  - [x] Carry account evidence through every path. Version settings and preserve existing scopes. Require preserving migration and recovery tests before changing any Room schema or stored import session.
- [x] Task: Phase verification and checkpoint. Compare fixtures before and after upgrade, restart and failed migration. Inspect redacted diagnostics and verify no automatic activation or calendar writes using the [workflow](../../workflow.md#phase-checkpoint).

## Phase 3 — Review and run independent routes (AC2, AC4)

- [x] Task: Write failing Compose and delivery tests for simultaneous selection, zero destinations, overlapping routes, stale review, pause and permission loss.
  - [x] Share one calendar across SIM A and an app. Route SIM B separately. Replace SIM A, then assert that only its route is held, the app still delivers and its receipt survives retry.
  - [x] Exercise unchanged labels after replacement, unavailable calendars, duplicate rows, pending writes and process death. See [native route retries](qualification.md#route-retries-and-disappearing-history-on-14-december-2026) at `de13bac0`.
  - [x] Check the [source change before activation](qualification.md#source-change-before-activation-on-14-december-2026) using a synthetic subscription replacement and native settings readback in `f9ecb436`.
- [x] Task: Implement the complete route list and isolate delivery failures.
  - [x] Show each source, selected calendars and separate discovery, observed-history and delivery status. Keep system settings reachable with zero discovered apps and explain deletion risk before navigation.
  - [x] Reuse the [Track 31 review](../routing_rules_20261129/spec.md) and invalidate stale previews. Apply edits to future calls only after confirmation. Preserve direction filters, exclusions, redaction, calendar bindings and pause controls.
  - [x] Define how held rows remain reviewable while other sources advance on the same calendar. Reuse the durable writer, existing receipts and periodic recovery. Never broaden, skip silently or replay a held route on reconnection.
- [~] Task: Phase verification and checkpoint. Manually review accessibility, cancellation, the full mapping and exact event counts after retry on Android 17 using the [workflow](../../workflow.md#phase-checkpoint).

## Phase 4 — Preview the latest call and combined history (AC3, AC4)

- [x] Task: Write failing tests for a newer unselected call, a match beyond page one, equal timestamps, page limits, overlapping groups, changed rows and interrupted imports.
  - [x] Assert zero writes for empty selection, preview, cancellation, lost access and stale approval. Exercise an automatic write racing with manual confirmation and import resume.
- [x] Task: Implement shared multi-selection and explicit confirmation.
  - [x] Find the newest eligible call in deterministic order. Display coverage limits when a bounded search cannot decide. Merge and deduplicate historical results before preview.
  - [x] Freeze the reviewed selection, call references and calendar binding. Revalidate before writing and after restart. Retain the scope of legacy sessions and require renewed review on changed inputs.
- [x] Task: Phase verification and checkpoint. Compare preview with native calendar readback. Prove one event per eligible call per approved destination across all three paths, preserving user edits, using the [workflow](../../workflow.md#phase-checkpoint).

## Phase 5 — Qualify the account-aware pilot (AC1–AC5)

- [~] Task: Verify the exact build on the dedicated Android 17 emulator before hosted qualification.
  - [x] Run focused regressions, migration and recovery tests, then applicable full build, lint, security and provider checks. Use two synthetic SIM identities and two integrated apps. Distinguish injected rows from calls actually recorded by Telecom.
  - [x] Check keyboard, TalkBack focus, large text, recreation, offline recovery and [disappearing synthetic history](qualification.md#previously-visible-app-history). Verify unapproved destinations receive zero events. Remove only test-owned fixtures.
  - [x] Verify [a controlled calling app withholding one call](qualification.md#per-call-history-exclusion-on-14-december-2026) between two included calls with the Android 17 Telecom framework, signed source `d2c81e1f`.
  - [ ] Verify spoken screen-reader behaviour with a human listener. Keep the physical checks separate.
- [x] Task: Qualify isolated routing and recovery before deploying the pilot. See [single-phone rehearsal](qualification.md#single-phone-rehearsal-on-14-december-2026).
  - [x] On the emulator, check both benchmark variants with fictional routes. Verify independent review and automatic choices, a held source, pending review and receipt preservation, paused worker recovery and cleanup.
  - [x] On the owner's phone, run the same verified APKs with no sensitive grants. Compare original versions, APK digests and grants before and after each build. Retain the private receipt. See [phone results for `e9300791`](qualification.md#owner-phone-qualification-on-14-december-2026).
- [ ] Task: Record pilot coverage without extending the release claim.
  - [ ] When authorised, verify the separate non-debuggable package and signature, installed digest, unchanged original app, initial pause and permissions on one phone. Do not change system integration switches for testing.
  - [ ] With [Track 23](../android17_call_routing_20261125/plan.md), record each available SIM or app, controlled call, observed row, rule outcome, local event count and independent remote readback separately. Leave unavailable accounts and calls needing a second endpoint unverified.
- [ ] Task: Phase verification and checkpoint. Manually reconcile R36 against the evidence, record remaining gaps and hand off to [Track 5](../release_20261020/plan.md) under the [workflow](../../workflow.md#phase-checkpoint). Keep observation and publication separate.

## Private pilot acceptance

- [~] Offer progressive permissions, no default calendar and independent review mode per source and destination. Retain limited functionality on denial. Verify all phases with Track 36 before device deployment.

## Visual refinement — 15 December 2026

- [x] Apply the [approved layouts](../../../docs/mockups/2026-12-14-calltrack-routes.html)
  to the home, routing and recovery screens. Preserve behavioural guards,
  inspect synthetic renders and exercise the affected Android 17 paths.
  [Local and emulator evidence](qualification.md#home-and-route-layout-verification-on-15-december-2026) for `46db72a9`.
