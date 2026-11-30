# CallTrack — Android 17 native development

CallTrack is an Apache-2.0 Android application for **Android 17 (API 37)**, developed from an AndroidCallLogSync fork. See [licensing scope](LICENSING.md) for current original code, third-party terms and historical provenance. It uses Kotlin, Jetpack Compose, WorkManager, Room 3, Android `CallLog` and `CalendarContract`. The first public release is in qualification.

- [Implemented and planned features](FEATURES.md)
- [FOSS comparison and approved roadmap refinements](conductor/product-review-20261129.md)
- [Apache 2.0 licence and scope](LICENSING.md)
- [Approved Android product sequence](conductor/product-roadmap-android17.md): call journal and search, activity summaries, CSV/JSON/ICS export, then annotations, portability, callbacks and routing rules.
- [Current architecture and rationale](conductor/architecture-android17.md) · [machine-readable scope](conductor/active-scope.json) · [Conductor tracks](conductor/tracks.md)
- [Ponytail scope PR #114](https://github.com/edithatogo/CallTrack/pull/114) · [Room migration #115](https://github.com/edithatogo/CallTrack/issues/115) · [UI simplification #116](https://github.com/edithatogo/CallTrack/issues/116) · [local runner #117](https://github.com/edithatogo/CallTrack/issues/117)
- [Release gates](RELEASING.md) · [privacy](PRIVACY.md) · [security](SECURITY.md) · [source provenance](NOTICE.md)

## Call journal, summaries and files

Open **Call journal, summaries and export** from the launcher. Grant call-history
access, then load up to the newest 10,000 available phone and attributed app calls.
Search cached names or numbers, select call types and sources, and apply optional
local-date boundaries. Today, Yesterday, This week and This month fill the date
fields using the loaded history's date and timezone; weeks start on Monday.
Clear dates removes only the date limits. Apply filters to update results, or
refresh history to use a new snapshot date.

Results use 50-row pages; counts and recorded-duration summaries cover all matching
loaded rows. Durations display localized hours, minutes and seconds while exports
retain exact recorded seconds. The screen states when the read is capped.

Save the filtered selection as CSV, versioned JSON or ICS through Android's document
picker. Names and numbers are separately opt-in and restricted identities stay
hidden. The selected storage provider may synchronize files to the cloud. Export
does not write calendar events and is not backup/restore. No new runtime dependency,
call database or Android permission is added. See [privacy](PRIVACY.md) for the
memory-only journal and explicit export lifecycle, and the
[implementation checkpoint](conductor/product-roadmap-android17.md#implementation-checkpoint)
for the qualification status of this development increment.

## Build and qualification

Use the versions in `gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties` and `.python-version` as the authoritative selections. At this checkpoint the application expects Temurin JDK 25, Android SDK platform 37.1, Gradle 9.9.3, AGP 9.5.3 and Kotlin 2.4.21.

```sh
uv venv --python "$(cat .python-version)" .venv
uv tool install pre-commit
pre-commit install --hook-type pre-commit --hook-type pre-push
export JAVA_HOME=/path/to/qualified/jdk
export ANDROID_HOME=/path/to/android-sdk
.venv/bin/python -m unittest discover -s tests -v
.venv/bin/python scripts/verify_conductor.py
.venv/bin/python scripts/run_slice_build.py --jdk "$JAVA_HOME" --sdk "$ANDROID_HOME"
```

**Local Android 17 emulator is the first native acceptance option.** Create the dedicated `calltrack-android17-local` AVD with an SDK-manager-listed Android 17 image matching the host architecture (Apple Silicon needs ARM64), and confirm it reports API 37. Do not assume a package exists until it is listed by the installed SDK Manager. An explicit test command rejects physical phones, other AVDs and the wrong API.

```sh
bash scripts/qualify_android17_local.sh emulator-5554
```

This performs source-bound builds and synthetic settings, import, recovery and accessibility journeys. It requires a prepared `.venv` and Android SDK and preserves cleanup evidence. [Hosted API37 UI checks](.github/workflows/track14-hosted-ui.yml) are the independent fallback. The [official self-hosted macOS runner workflow](.github/workflows/android17-local.yml) is opt-in and cannot execute until a runner, Android17 ARM64 AVD and toolchain have actually been configured. Apple `container` is for optional Linux CLI/static checks, not a macOS or Android emulator host.

## Data safety and unfinished acceptance

Manual, automatic and confirmed historical calls use a durable intent/receipt ledger. Unknown writes require reconciliation rather than automatic re-insertion; user-edited/deleted calendar events must not be overwritten. No `INTERNET` permission or automatic email invitations. Prior schema versions and migrations are still test-critical despite Android 17-only runtime support.

Public release remains gated by source-matched candidate qualification, remaining
physical call/OEM acceptance and operational observation. Existing signed candidate
and Google readback evidence belong to the [release verification record](conductor/tracks/release_20261020/verification.md),
and do not qualify later feature commits. The selected distribution channel is
GitHub Releases; Google Play eligibility requires a separate decision.

## Documentation and historical evidence

**Write once, link elsewhere.** Runtime and dependency settings belong to Gradle files; Python to `.python-version`; active scope to `conductor/active-scope.json`; GitHub issues/PRs to the execution record; source-bound local receipts to ignored `.local/`, and hosted receipts to immutable Actions artifacts. Keep only short referenced dispositions in Conductor.

The earlier Android 26/33/36 tests, KMP, Rust, macOS and iOS research, experiments, release receipts and decisions are **historical evidence**, not active development. Browse [Conductor archive](conductor/archive/index.md), [prior research roadmap](conductor/roadmap.md) and [qualification history](qualification/README.md) without treating their previously selected versions as live settings.
