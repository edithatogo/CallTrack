# Active architecture — Android 17 only

**Decision (2026-11-29):** Native Android 17 remains the platform boundary. The owner-approved [journal and productivity sequence](product-roadmap-android17.md) extends this architecture through Tracks 25–31. This document supersedes the *implementation order* in [the historical future architecture](future-architecture.md); historical evidence and previous authorisations remain audit records, not live work queues. [Active scope](active-scope.json) is the machine-readable scope. [Track registry](tracks.md) names active and deferred owners.

## Ponytail decision: native instead of multiplatform

One deployable **Android 17 (API 37)** application. Kotlin and native **Jetpack Compose** use Android permission and lifecycle APIs. The launcher owns a typed Navigation 3 stack, and the fixed entry points reuse the same Compose destinations. Material controls replaced the hybrid layouts after [rendered and accessibility qualification](tracks/compose_app_20261021/implementation-evidence.md#android-17-native-screen-roots-and-durable-delivery).

```mermaid
flowchart TD
  P["Android CallLog ContentResolver"] --> Q["Bounded call selection + identity"]
  W["WorkManager / protected phone-state wake"] --> Q
  M["Manual + explicitly confirmed historical input"] --> Q
  Q --> D["Single DurableDelivery writer"]
  D --> L["Room 3 persistence — preserving migration"]
  D --> C["Android CalendarContract"]
  C --> R["Readback / uncertain-write recovery / edit protection"]
  R --> L
  UI["Android Compose + system permission controls"] --> M
  UI --> W
  P --> J["Read-only journal snapshot"]
  J --> S["Search + actual-duration summaries"]
  S --> E["Reviewed CSV / JSON / ICS document"]
  UI --> J
```

The journal, summaries and document export are the first approved successor
increment, currently under implementation. Their provider reads do not enter
DurableDelivery. Keep the raw snapshot/query in memory and disclose its bound;
the explicit document action owns only a reviewed export payload. A selected
document provider may sync that file independently. Later annotations use a
preserving Room contract, callbacks reuse WorkManager, and routing rules continue
through the existing writer; these later stages remain planned.

Room owns both existing database files. The preserving migrations retain their filenames, historical rows, source namespaces and atomic receipt ordering. **Never** invoke `fallbackToDestructiveMigration`, clear app data to retry, or replay an unknown calendar insertion.

## Runtime and dependency choices

- Android `CallLog.Calls` and `CalendarContract` are the correct API boundary. No direct cloud connector unless a proved native-provider gap exists. The app does not need `INTERNET` permission for the first release.
- Opt-in app-call routes use Android 17's unified call log and the calling app's account attribution. Each calendar uses its own existing receipt keys and scan cursor. [Track 23](tracks/android17_call_routing_20261125/index.md)
- WorkManager is the single durable scheduler. Keep generation checks, cancellation and explicit user activation.
- **Room 3.0.3** uses KSP, AndroidSQLiteDriver and suspend DAOs. Receipt, checkpoint and import transactions use Room’s native writer connection. Recovery persists intent before touching the calendar. [Track 22](archive/room3_android17_20261124/plan.md).
- Material 3 Expressive provides the standard controls and shapes. The forms respond to Android window size classes and consume system and keyboard insets. Compose nodes expose stable accessibility labels and keyboard targets.
- Proto DataStore owns settings and migrates the saved choices and logging policy once. Room retains durable delivery and import records. Each Navigation 3 entry has a Hilt ViewModel that exposes immutable state through StateFlow. Explicit reviews are scoped to their screen session. [Track 24](archive/android17_standards_20261125/index.md)
- No Rust, Kotlin Multiplatform production module, cross-platform UI, Swift app or second writer in active builds.

## Test and build execution order

1. **Local macOS Android 17 emulator first**: a dedicated fresh `calltrack-android17-local` AVD, Android 17 / API 37 with a qualified host-ABI system image (for hosted Linux: `system-images;android-37.2;google_apis_ps16k;x86_64`, revision 7), and `scripts/qualify_android17_local.sh SERIAL`. Selection is explicit and rejects physical devices and other AVDs. Native UI/provider/recovery suites own their synthetic cleanup; do not reset unrelated devices.
2. Host-only pre-commit and Python/Kotlin/JVM checks before committing. Source-bound app/test APK build and lint before touching a guest.
3. Hosted Linux Android 17 KVM emulator is the independent fallback/check; remove API 26/33/36 from *active* job matrices. Historical receipts and test sources are preserved but do not claim current API 37 acceptance.
4. **Official GitHub self-hosted runner** on a qualified local Apple Silicon Mac, registered with dedicated `calltrack-android17` label, runs the native macOS host's Android emulator directly. The workflow accepts manual dispatch on protected `main` and checks the owner-provisioned ARM64 host, repository Python, and Temurin JDK before using the dedicated AVD. The local runner is provisioned for one job with an exact dispatch guard. [Runner qualification](https://github.com/edithatogo/CallTrack/issues/117).
5. **Apple `container`** on macOS 26+ is a Linux-container facility. It can optionally run isolated Linux-only build/static/security tools on Apple Silicon, but cannot provide macOS binaries, Xcode, EventKit or a macOS-native Android emulator inside the Linux container. Prefer no container over an unqualified nested-virtualisation stack; a container is not a substitute for the official self-hosted runner process on macOS.

## Release, security and privacy boundary

Keep signed release candidacy, licence/source conveyance, real call and account calendar readback, permission revocation, surviving upgrade, unknown write recovery and human-edited event protection separate from emulator smoke tests. Google Play `READ_CALL_LOG` eligibility is a product/distribution blocker requiring verification; do not promise store distribution. Min SDK 37 is an intentional **new product support boundary**, not permission to destroy or discard existing development user data. Existing historical migration fixtures remain mandatory even though older OS devices are no longer supported.

## Evidence and documentation: one writer, many pointers

| What | Canonical source | Other documents should do |
|---|---|---|
| Runtime platform | `app/build.gradle.kts` | Link, do not copy current versions |
| Python interpreter | `.python-version` | Link, do not hardcode historical patch |
| Dependency pins/trust | Gradle files / `gradle/verification-metadata.xml` | Link to exact graph + SHA |
| Current work scope | `conductor/active-scope.json` and `conductor/tracks.md` | Link to the owner track |
| Approved Android product sequence | `conductor/product-roadmap-android17.md` | Link to current scope, acceptance and shared checkpoint |
| Executable evidence | Source-bound test logs/receipts in ignored `.local/` and GitHub Actions artifacts | Record source SHA, run URL, checksum and one-line disposition |
| Historical immutable evidence | `conductor/archive/` and prior track evidence | Do not regenerate or copy |
| Issues and delivery | GitHub issue/PR | Cross-reference the Conductor track, do not maintain a second backlog |

Use a concise checkpoint per accepted release or major transition: source/artefact SHA, command, environment (API and ABI), exact test result, failures/limitations, evidence URL. **Do not duplicate raw logs or megabyte JSON receipts in Conductor** when a source-bound retained artifact exists. Existing tracked historical evidence must remain available. Promote native/Room work only when verified; until then report unqualified truthfully.

## Explicit deferrals

Android API 26/33/36 and all other OS/runtime targets, macOS, iOS, desktop and cross-platform UI, KMP production reuse, Rust and direct Graph/Google/CalDAV connectors are on the [historical roadmap](roadmap.md), **not** in active product development. Reopen only after an Android 17 production acceptance and a concrete requirement, with a new decision and exact regression evidence.

## GitHub execution links

[Native architecture and scope PR #114](https://github.com/edithatogo/CallTrack/pull/114) · [Room migration issue #115](https://github.com/edithatogo/CallTrack/issues/115) · [native UI cleanup issue #116](https://github.com/edithatogo/CallTrack/issues/116) · [local Apple Silicon runner issue #117](https://github.com/edithatogo/CallTrack/issues/117). These are task pointers only; an open issue or draft PR does not establish acceptance.

## Required checks on GitHub main

Strict branch protection requires native build qualification, hosted Android 17 UI acceptance, workflow lint, secret history scanning, privacy and secrets, call-data fuzzing, and both the CodeQL summary and each configured analysis. The hosted API 37 workflow runs on every pull request and verifies settings, imports, full process recovery, accessibility, and fixture cleanup.

Build qualification runs on pull requests, pushes to main, tag pushes, and
manual dispatch. A feature-branch push leaves qualification to its pull
request.

The [CodeQL ruleset](https://github.com/edithatogo/CallTrack/rules/27936995) requires scan results and blocks new alerts at every severity.
