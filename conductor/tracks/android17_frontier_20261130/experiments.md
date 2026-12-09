# Four separately scoped frontier experiments

Assessment date: **1 December 2026, Australia/Brisbane**. Source baseline:
`4d964fe16eb4fd29a174169e27fb08bff374ae8f`. AI and AppFunctions have limited
[disposable emulator probes](bounded-platform-probes.md); neither is integrated
into the product. Handoff has a [platform payload checkpoint](adaptive-interaction-qualification.md),
and the hybrid-signing experiment has a [partial disposable Android 17 qualification](hybrid-signing-qualification.md);
managed rollback and the other stated gates remain open. No production signing
key, model, inference, preview membership or cross-device service was used.

Paths below are proposals unless the linked qualification says otherwise. Kotlin
production, unit-test and instrumentation roots respectively mean:

- `app/src/main/kotlin/com/markobl/calllogsync/slice/`
- `app/src/test/kotlin/com/markobl/calllogsync/slice/`
- `app/src/androidTest/kotlin/com/markobl/calllogsync/slice/`

The [Journal shortcut decision](shortcut-decision.md) supplies the first generic
entry contract. Callback and delivery-review entries remain gated on their
owners' open-time side effects. Experiments cannot authorize call loading,
calendar writes, reminder scheduling or restoration of previous authority.

## 7. Local AI over a selected authored note

### Available API and limitations

The official [ML Kit summarization guide](https://developers.google.com/ml-kit/genai/summarization/android)
documents `com.google.mlkit:genai-summarization:1.0.0-beta1` and
`Summarizer.checkFeatureStatus()`: unavailable, downloadable, downloading or
available. An Android version alone does not prove eligibility. The guide also
warns that the first inference can initiate a model download. Do not use an
inference request as an availability probe. Respect its supported languages and
input limits; reject ineligible text instead of silently truncating it.

The isolated Android 17 emulator reported `UNAVAILABLE` using this actual
availability API, with AICore absent. The fixture supplied no note and requested
neither inference nor model download. This establishes only the unsupported
emulator result, not the behavior of an eligible device.

The [GenAI overview](https://developers.google.com/ml-kit/genai) describes local
input/output processing, foreground-only inference and quotas. Local inference
does not establish zero downloads or vendor metrics. The
[additional terms](https://developers.google.com/ml-kit/genai-terms) exclude
clinical practice, medical advice and regulated medical-device use, and require
notice of Google's metrics processing. This is a material provider-selection
constraint for CallTrack: the initial experiment uses invented, non-clinical
notes only. It does not approve that service for clinical authored material.

### Bounded increment and ownership

Propose `AuthoredNoteSummaryPolicy.kt` and `AuthoredNoteSummaryController.kt`,
with matching `AuthoredNoteSummaryPolicyTest.kt` and
`AuthoredNoteSummaryControllerTest.kt`. Start with a fake inference boundary and
pure state tests; add a provider adapter only after dependency and terms review.
Do not add an unused production interface or model dependency in this shortcut PR.

Use exactly one explicitly selected authored note. Disable the feature initially;
separate the actions to check availability, download a model and run inference.
Show a transient generated summary preview, preserving the original text.
Cancellation, foreground loss, stale completions, unsupported hardware/language,
quota errors and unavailable models must leave the source unchanged. No cloud
fallback, journal aggregation, call audio, transcript inference or automatic
follow-up creation. Future save integration belongs to the annotation owner and
must check the source revision before an explicitly reviewed save.

Unit selectors, once those proposed tests exist:

```sh
./gradlew :app:testDebugUnitTest \
  --tests 'com.markobl.calllogsync.slice.AuthoredNoteSummaryPolicyTest' \
  --tests 'com.markobl.calllogsync.slice.AuthoredNoteSummaryControllerTest'
```

Acceptance covers all capability states; no inference or download before the
corresponding action; selection/input bounds; no implicit persistence; stale
response rejection; foreground cancellation; and loss of transient previews on
process recreation. A later supported-device trial must record OS, hardware,
AICore/runtime version, observed feature/model state, exact dependency/source
identities and synthetic fidelity results. Invented names, dates and follow-up
instructions must be counted as errors, not silently accepted as authored facts.

## 8. AppFunctions for generic entry

### Available API and limitations

[Jetpack release notes](https://developer.android.com/jetpack/androidx/releases/appfunctions)
list **1.0.0 stable, 18 November 2026**, including compiler and testing artifacts.
The 8 December review also found 1.1.0-alpha01, published on 2 December;
the bounded experiment retains the stable 1.0.0 selection until a newer stable
release is qualified.
The [overview](https://developer.android.com/ai/appfunctions) still labels the wider
integration experimental, and Gemini testing/publication requires Connected Apps
developer-preview admission. These are distinct states. Admission is unproved.
The [integration guide](https://developer.android.com/ai/appfunctions/add-appfunctions)
requires compileSdk 37+ and AGP 9.1+ and describes disabled functions and generated
service registration. Source-declared versions are not installed-tool proof.

The [quality guidance](https://developer.android.com/ai/appfunctions/quality-guidelines)
supports returning an explicit immutable `PendingIntent` for a screen entry.
[AppFunctionAccessLevel](https://developer.android.com/reference/androidx/appfunctions/AppFunctionAccessLevel)
is experimental: native access-level enforcement starts at Android 17.2; earlier
platforms require optional best-effort compatibility enforcement. The repository
targets API 37 and compiles 37.1. Do not assume 17.2 enforcement on that baseline.
Callers may use cloud models, so an on-device function must not disclose private
records through arguments, metadata, errors, logs or return values.

### Bounded increment and ownership

Propose `GenericEntryAppFunctions.kt`, `GenericEntryAppFunctionTest.kt` and
`GenericEntryAppFunctionPlatformTest.kt`. The dependency owner would separately
qualify `appfunctions`, `appfunctions-compiler` through existing KSP and
`appfunctions-testing`, all at the chosen qualified version. The integrator owns
manifest/service wiring; this lane changes none of it now.

Begin with a disabled-by-default, same-package synthetic harness returning only
a fixed immutable Journal-entry pending intent. Accept no arbitrary component,
URI, search query, date, call ID or note payload. Use fixed request identity and
safe task flags. No records are returned and invocation grants no write authority.
Fail closed if the selected platform cannot demonstrate the required caller
authorization. Check unsupported/null manager, disabled function, unauthorized
caller, malformed arguments, immutable intent, empty payload, cancellation,
repetition, permission denial and zero provider/reminder writes.

Proposed unit selector:

```sh
./gradlew :app:testDebugUnitTest \
  --tests 'com.markobl.calllogsync.slice.GenericEntryAppFunctionTest'
```

Native class selector: `com.markobl.calllogsync.slice.GenericEntryAppFunctionPlatformTest`.
Use the repository's guarded authorized-emulator invocation after the test is
implemented; registration/indexing evidence and actual invocation are separate.
No Connected Apps enrollment, bundle upload or agent installation is included.

The disposable probe compiled the official Jetpack library and compiler, and
verified system indexing and the default-disabled state. A shell invocation
opened only the synthetic Journal activity after an explicit enable; a separate
unprivileged app was denied. This does not qualify an authorized agent or a
production service. The fixture was restored to default and removed.

## 9. Non-sensitive Handoff / Continue On

### Available API and limitations

[Continue On implementation guidance](https://developer.android.com/develop/better-together/continue-on/enable-support)
documents per-activity opt-in, `setHandoffEnabled`,
`onHandoffActivityDataRequested` and `HandoffActivityData.Builder(ComponentName)`.
The transfer may be prepared while foregrounded or cached on stopping, so only
constant generic navigation context is suitable. `isHandoffEnabled()` is a local
setting, not evidence that a receiving device or service is ready.

The [setup guide](https://developer.android.com/develop/better-together/continue-on/setup),
updated 19 October 2026, still prescribes eligible Pixel devices, matching Google
accounts, beta cross-device/system services, Bluetooth and shared Wi-Fi, and
calls Android 17 beta. That wording conflicts with the official
[Android 17 release announcement](https://developer.android.com/blog/posts/android-17-is-here).
Record the API as documented and end-to-end service/device availability as
unverified; do not silently resolve the documentation mismatch by assuming
access. No device pair, account setup or enrollment was inspected or changed.

### Bounded increment and ownership

Propose `JournalHandoff.kt`, `HandoffNavigationContractTest.kt` and
`JournalHandoffTest.kt`. Use the fixed Journal entry component, **empty extras
and no web fallback**. No call/note identifiers, numbers, queries, time windows,
document URIs, credentials or pending-operation tokens cross devices. The
receiving app checks its own permissions and waits for its own explicit Load.

Default to off and require a deliberate user choice. Handle cold creation and
`onNewIntent` without replaying navigation over restored drafts or pending
review. Existing local pending-operation identities stay local. Have the
integrator qualify the receiving-component/export contract before enabling the
feature; the shortcut's internal screen does not automatically establish that
a Handoff service can start it.

Proposed unit selector:

```sh
./gradlew :app:testDebugUnitTest \
  --tests 'com.markobl.calllogsync.slice.HandoffNavigationContractTest'
```

Native class selector: `com.markobl.calllogsync.slice.JournalHandoffTest`.
Test fixed package/component identities, empty payload, rejected injected values,
permission denial, restoration/repeated entry, no loading or scheduling, and
accessible navigation. Actual suggestion, receiving launch, interruption and
unavailable-service behavior need two proved eligible devices in a separately
authorized trial. An emulator payload test cannot establish cross-device success.

The initial `JournalHandoffPlatformTest` uses Android 17's actual payload builder
to verify a fixed Journal component, empty extras and no fallback URI. It also
confirms that Handoff is disabled and the current shortcut is not exported. It
does not register Handoff or establish that the service can launch that shortcut.

## 10. Hybrid APK signing with a disposable lineage

### Available scheme and limitations

[AOSP APK Signature Scheme v3.2](https://source.android.com/docs/security/features/apksigning/v3-2)
specifies a hybrid block with a new classical signer and ML-DSA-65 or ML-DSA-87
signer, matching ancestry and SDK ranges, and classical fallback blocks. It
identifies `HybridSignatureVerificationTest.java` in AOSP CTS as validation
coverage. Ordinary multiple-signature examples do not prove v3.2 output.

The public [apksigner reference](https://developer.android.com/tools/apksigner)
documents verification/certificate reporting but omits hybrid-specific flags.
Immutable [AOSP apksig help at 7caa995](https://android.googlesource.com/platform/tools/apksig/+/7caa995b5416f1dbf116073cc392a7191e0db650/src/apksigner/java/com/android/apksigner/help_sign.txt)
documents `--hybrid-signer-role`, `--hybrid-min-sdk-version`,
`--hybrid-max-sdk-version` and `--signer-lineage`. Official source support does
not establish their presence in an installed SDK binary.
The subsequent emulator qualification recorded the actual binary digests, hybrid
help options, ML-DSA-65 provider and fixture provenance. Its evidence and
remaining gaps are in the linked qualification.

### Bounded increment and ownership

The standalone `scripts/qualify_frontier_hybrid_signing.py` and
`tests/test_frontier_hybrid_signing.py` implement the disposable fixture without
CI or release-script wiring. The linked qualification records the actual tool,
local emulator and cleanup evidence; managed rollback and CTS remain open.
Use a separate synthetic fixture identity, such as
`org.calltrack.frontier.signingfixture`, and wholly disposable test ancestors:
baseline classical K0, new classical C1 and PQC P1. This models an upgrade from
an existing lineage without reading or importing the real release lineage.

Stop as unsupported/unverified before creating keys if tool capabilities,
provider or fixture identity cannot be established. Private material stays in
an isolated temporary directory and is removed on exit; retain only public
fingerprints, source/tool/APK digests and result receipts. Future custody/recovery
exercises use the disposable lineage. Fresh keys give different signed bytes;
do not claim byte-identical signatures across new key generations.

Proposed selector:

```sh
.venv/bin/python -m unittest discover -s tests -p test_frontier_hybrid_signing.py -v
```

Host tests cover capability rejection, input restrictions, public-only receipts,
cleanup and failure classification. Later artifact verification must identify
the hybrid scheme and lineage and cover expected rejection cases using the
official verifier/CTS where available. Android 17 installation, in-place update,
rollback and disposable-key recovery are separate device gates. The signed 0.1.0
candidate, real keys, release signing configuration and publication stay outside
this experiment.
