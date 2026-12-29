# Hosted Maven Central rate limit

The callback [main run 46532083942](https://github.com/edithatogo/CallTrack/actions/runs/46532083942)
and lifecycle [main run 46550369568](https://github.com/edithatogo/CallTrack/actions/runs/46550369568)
each received HTTP 429 from Maven Central while downloading
`org.robolectric:nativeruntime-dist-compat:1.0.20`, before their native tests
started. The callback run passed on attempt 2; the lifecycle retry remains
separate evidence.

The existing Google Cloud Maven Central mirror is now exclusive for this exact
module version, alongside the existing Nimbus rule. Other Robolectric versions
and dependencies retain their normal repository selection. Gradle's existing
verification metadata and all build, accessibility and recovery gates remain
unchanged; a missing or mismatched artifact still fails the build.

On 1 December 2026 the mirror returned the 164,809,912-byte JAR with SHA-256
`f25c88ce3a02c5f88cf2fb474c2e9c220ec5fa7ba3ac3deeef3d6d26d7861385`
and its POM with SHA-256
`6ed047e73f94de759b41f00a731f3f21a627881561262f74110a59273b238362`.
Both match the already committed verification metadata. The bytes were streamed
for hashing; no verification exception or dependency change was added.

[Google Cloud](https://docs.cloud.google.com/docs/buildpacks/java) documents the
mirror, and [Gradle](https://docs.gradle.org/current/javadoc/org/gradle/api/artifacts/repositories/InclusiveRepositoryContentDescriptor.html)
documents version-specific exclusive repository content. The integrating source
still requires the existing full hosted checks and their retained receipts.

## Android 17 SDK, 29 December 2026

[PR 266's hosted Android build](https://github.com/edithatogo/CallTrack/actions/runs/52471483098/job/162323970447)
passed Activity resolution and stopped at `:app:prepareRobolectricSdk` with
HTTP 429 from Maven Central. The same mirror now serves only the additional
coordinate `org.robolectric:android-all-instrumented:17-robolectric-16653203-i7`.
I downloaded its JAR (248,937,044 bytes) and POM (1,391 bytes) from the
mirror and checked both SHA-256 digests against the existing entries in
`gradle/verification-metadata.xml`. Both
matched. An SDK update requires a fresh comparison before moving the rule.
