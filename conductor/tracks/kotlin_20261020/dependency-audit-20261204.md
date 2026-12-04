# Android dependency audit, 4 December 2026

The [post-merge version audit](https://github.com/edithatogo/CallTrack/actions/runs/47356415991)
found newly published versions after the preceding candidate was qualified. This
increment updates the active Kotlin compiler to 2.5.0, the Android Compose BOM
to 2026.12.00, Hilt to 2.61, KSP to 2.3.15 and Roborazzi to 1.81.0. Unused
declarations for the retired multiplatform prototype are removed; the
Android-only scope is unchanged.

Hilt 2.61's processor initially rejected Kotlin 2.5 metadata. Its published
compiler depends on an older `kotlin-metadata-jvm`; the Hilt processor
configurations now resolve the reader matching the selected Kotlin compiler.
This applies only to annotation processing. The [Dagger maintainer's guidance](https://github.com/google/dagger/issues/5001)
describes this unshaded dependency and version alignment. The existing strict
warnings and version checks remain enabled.

The verification policy preserves every previously approved entry and adds 193
artifacts. `scripts/audit_room3_metadata.py` checked the additions against
canonical repository bytes; the local receipt is bound to the prior and new
policy. This is checksum evidence, not a signature or a release approval.

The candidate passed `ktlintCheck`, `detekt`, strict `lintDebug`, all 380 debug
unit tests, the existing Roborazzi baselines, debug and release assembly, and
324 host tests. A source-bound Android 17 emulator run passed the recovery
journey, including process restoration, permission review and fixture cleanup;
the dedicated accessibility journey passed on the same APKs. Phone and
expanded-window checks also passed for Journal, notes, the widget and shortcuts,
including large-text and keyboard accessibility. The later KSP patch produced
identical app and instrumentation APK hashes, so those native results remain
applicable. Hosted checks remain separate acceptance gates.
This work does not alter or publish the selected signed release candidate.
