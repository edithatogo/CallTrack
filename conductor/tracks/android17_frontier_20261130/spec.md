# Specification: Android 17 usability, reliability and emerging APIs

Requirement [R35](../../requirements.md) follows the 30 November 2026 request
to incorporate all Android 17 opportunities, including the experimental ones.
The [plan](plan.md) orders executable increments and names the existing owners
whose contracts they extend. The first generic Journal shortcut has implementation
source and focused tests, with Android compilation and native acceptance pending;
see the [decision](shortcut-decision.md) and [handoff](handoff.md). The remaining
opportunities are separately scoped in the [execution plan](opportunity-plan.md)
and [four experiment plans](experiments.md); they are not implemented or qualified.

## Platform and existing contracts

Use Android 17 / API 37, the native CallLog and CalendarContract providers,
Compose Material 3 Expressive, Navigation 3, Room, DataStore and WorkManager.
The existing durable delivery engine remains the calendar writer. Calls appear
only where the calling application shares records with Android's unified
history. Maintain explicit route activation, per-destination receipts, duplicate
protection, review of uncertain writes and user-edited event protection.
[Android unified history](https://developer.android.com/develop/connectivity/telecom/call-log-integration)

Preserve the existing accessibility, process recovery, schema migration,
security, physical route, cloud readback and signed-release gates. A new
candidate's evidence belongs to its source and APK. The existing release
candidate remains a separate qualification while these increments are developed.

## Practical increments

1. Use supported WorkManager content-URI triggers to investigate prompt scans
   after shared call-history changes. Verify the actual provider and each tested
   calling app emit observable changes, re-arm safely and retain periodic
   recovery. Avoid duplicate or implicit writes when wakes overlap or fail.
   [WorkManager constraints](https://developer.android.com/reference/androidx/work/Constraints.Builder)
2. Make queued, blocked, stopped and unknown work understandable using
   WorkManager state, notification settings and supported Android scheduler
   diagnostics. Android 17's pending-reason statistics require a system job ID;
   use them only when a supported mapping to the owned request is available.
   Present eligibility and delay as best effort. The reboot observation in
   [Track 30](../callback_workflow_20261129/plan.md#emulator-reboot-and-reminder-delivery)
   illustrates the need. [JobScheduler](https://developer.android.com/reference/android/app/job/JobScheduler)
3. Add the Android 17 contact picker to the callback editor for a user-selected
   number. Consume its temporary selection while available and retain the
   existing manual entry and reviewed ACTION_DIAL path. Request only the fields
   needed and keep the callback usable without broad contacts access.
   [Android contact picker](https://developer.android.com/about/versions/17/features/contact-picker)
4. Apply Compose's sensitive-content hint to displayed call details, numbers and
   authored notes where appropriate. Qualify screen sharing in supported
   environments together with accessibility and ordinary navigation.
   [Compose sensitive content](https://developer.android.com/reference/kotlin/androidx/compose/ui/sensitiveContent.modifier)
5. Extend the existing adaptive Navigation 3 scenes to journal, call details
   and notes where useful. Qualify compact and expanded windows, desktop input,
   and predictive-back progress and cancellation for the journal's custom back
   handling. Preserve drafts and review/confirmation state.
   [Navigation 3 list-detail](https://developer.android.com/guide/navigation/navigation-3/recipes/material-listdetail)
6. Provide generic static launcher shortcuts to the callback queue and delivery
   review, then a privacy-preserving Glance widget for useful status. The widget
   and shortcuts open existing screens without displaying names, numbers or
   note content. Respect notification permission, user activation and the
   existing provider and recovery flows. [Jetpack Glance](https://developer.android.com/develop/ui/compose/glance)

## Emerging opportunities

7. Offer an optional on-device summary or follow-up draft from user-selected,
   authored notes using a supported AICore / ML Kit GenAI API. Check device and
   model availability and applicable licence and service terms. Keep inference
   local, show an unavailable state when unsupported, and require review before
   saving generated content. Test factual fidelity and do not infer call audio
   or transcription. [Gemini Nano](https://developer.android.com/ai/gemini-nano)
8. Prototype Android AppFunctions for a minimal user-directed journal or
   callback workflow. The Jetpack library is stable; the wider integration remains
   experimental and Gemini integration has its own preview prerequisites. Apply
   platform-version-specific caller authorization, disclose exposed
   data and retain the same review and confirmation rules as the app UI.
   [AppFunctions](https://developer.android.com/ai/appfunctions)
9. Qualify Android 17 Handoff between supported Android devices for resuming a
   screen. Send only non-sensitive navigation context; the receiving device must
   obtain its own data, handle missing state and preserve pending-operation
   identity. Do not put call details, notes, credentials or phone numbers in
   handoff extras. [Handoff](https://developer.android.com/develop/better-together/continue-on/enable-support)
10. Evaluate Android 17 hybrid APK Signature Scheme v3.2 with isolated test keys
    and an upgrade from the current signing lineage. Qualification must cover
    installation, update, rollback and custody/recovery before any release key
    transition. The scheme uses new classical and post-quantum keys with the
    appropriate signing ancestry. [APK Signature Scheme v3.2](https://source.android.com/docs/security/features/apksigning/v3-2)

WorkManager, the existing Room stores and native APIs are the first choices.
Qualify any added dependency, platform availability and experimental service
requirements through the existing dependency workflow. No direct cloud calendar
client, background recording, new cross-platform application or new writer is
required by this track.

## Approved pilot extension

Test pause races, guarded resumption, locked surfaces, opt-in Glance status and private review notifications. Compare Remote Compose. Qualify subscription signals, content changes, delayed rows and periodic recovery independently.

## Ambient renderer decision

Keep [Glance](https://developer.android.com/develop/ui/compose/glance) for
the existing Android widget and its optional aggregate status. The widget
requires a launch action and a short label. A second rendering path with
[Remote Compose](https://developer.android.com/jetpack/androidx/releases/compose-remote)
would require host compatibility, fallback and accessibility checks without
solving an observed display problem. No additional runtime dependency is needed.
