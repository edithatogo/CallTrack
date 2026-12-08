# Android 17 interaction and Handoff payload checkpoint

The dedicated `calltrack-android17-local` emulator ran the synthetic tests on
API 37. The app and instrumentation APKs were built from base
`3342d2287f838999ab4181bc3c49b063b9370e41` with the test sources in this
increment. The test-source SHA-256 values are:

- `AdaptiveAnnotationInteractionTest.kt`: `b2c94bc2023caa00d95fd45d23f7025f710a564505c3c050e09f0c08f7f9aef7`.
- `JournalHandoffPlatformTest.kt`: `e8787bb282d6830f33fc6786acb57d41e948d76759e613bb216065bfc6e2d66b`.

With accessibility checks enabled, the actual annotation screen passed mouse
selection, multiline keyboard input and Shift+Tab focus movement at compact
`945x1890` and expanded `3150x2232` display overrides. The test verified the
draft after editing, after dismissing the software keyboard, during Back
progress, and after cancellation. Completing Back left the repository snapshot
unchanged. The test uses AndroidX's Back dispatcher events; it is not evidence
of a physical edge gesture, foldable hinge, screen reader or desktop hardware.
The active-window check rejects a system dialog covering the app.

The platform Handoff payload test passed with the fixed Journal component, no
extras, no fallback URI and Handoff disabled. The existing shortcut is not
exported; receiving authorization and actual cross-device delivery remain open.

The local receipt and images are retained at
`/Volumes/PortableSSD/calltrack-track32-20261208/adaptive-native-v5/`. The
receipt SHA-256 is `967ad34f496f9aaded24f3bf395e9eaf8130d65e51fd9fc514eb30efe3a0a5a4`;
the compact and expanded images have SHA-256 values
`4cb43344ce5afe63474fcbe556155552e16c55ecdb895665ff5be9f6d1fdd512` and
`27fc6564fbde49b417225456c61b390ea4b9f1cfedd613a904e27286fbf165d9`.
The receipt records all five passing selectors, restoration of the original
display size and removal of both test packages. These checks do not replace the
existing accessibility, recovery or protected hosted gates.

An additional synthetic touchscreen check used the Android system's left-edge
gesture on the same compact and expanded emulator sizes. Completing the gesture
closed the editor after a draft had been entered. For cancellation, the captured
screens showed the system Back indicator during the gesture, and the draft was
still present after the pointer returned to the edge. The original display size
was restored and the test package removed. The receipt locations and fingerprints
are in the [bounded probes](bounded-platform-probes.md). This does not replace
physical touch, screen reader or foldable-device qualification.

The settled source also passed `ktlintCheck`, `detekt`, `lintDebug`,
`testDebugUnitTest`, `verifyRoborazziDebug` and the Android test APK build, plus
the 61 parity-driver safety tests. The local Gradle log is retained in the
receipt's parent directory as `settled-interaction-gates.log`; hosted
qualification remains a separate gate.
