# CallTrack

**A private call journal, calendar logger and follow-up app for Android 17.**

CallTrack helps you review phone and participating app calls, keep your own notes
and callbacks, and log selected calls to calendars available on your device. It
uses native Android services and has no Internet permission. Calendar and document
providers can still synchronize the events and files you choose to create.

**Development status:** the first public release is still in qualification.
The features below describe the development app on `main`, not a published APK.
The unpublished release draft, separately rehearsed signed candidate and newer
development commits have distinct evidence. See [release acceptance #205](https://github.com/edithatogo/CallTrack/issues/205)
and the [release verification record](conductor/tracks/release_20261020/verification.md).

[Feature status](FEATURES.md) · [Build and qualification](#build-and-qualification) ·
[Contributing](CONTRIBUTING.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md) ·
[Current work](#current-work)

## What the development app can do

| Capability | Current scope |
|---|---|
| **Call journal and search** | Browse the latest available phone and app-attributed calls; filter by text, source, direction and date; save filters; open details, related history and local delivery review. |
| **Summaries** | See counts and recorded durations, with optional working-hours summaries. Coverage, snapshot date and timezone remain visible. These are summaries of loaded call metadata, not billing or workload estimates. |
| **Calendar logging** | Log the latest phone call manually, enable automatic logging for selected sources and writable calendars, or preview and confirm a historical import. Reviewed routing rules control exclusions, time profiles and caller details. |
| **Delivery recovery** | Review durable per-destination receipts and uncertain writes. Existing calendar edits and deletions are protected; an uncertain write is reconciled before another insert is allowed. |
| **Notes, tags and outcomes** | Create and edit your own annotations, optionally link a reviewed historical call, and keep saved notes available without call-history or calendar permissions. |
| **Callbacks** | Maintain a due/completed queue, snooze or edit entries, and opt into private reminders. Opening the dialer requires a separate review; the user starts the call. |
| **Files and portability** | Export filtered calls as CSV, JSON or ICS. Separately export or back up authored notes, transfer saved filters with reviewed source mapping, and restore encrypted callbacks with reminders off. Preview retention and bulk erasure before applying them. |
| **Convenient entry points** | Open Journal, callbacks or delivery review through launcher shortcuts; use the generic Journal widget, selected-contact picker and sensitive-screen protection. |

The [feature matrix](FEATURES.md) links each capability to its implementation and
qualification evidence. App-call coverage depends on which apps share attributed
history with Android. A verified local calendar entry does not establish that an
account provider has synchronized it remotely.

## Using the app

### Review calls and export a selection

Open **Call journal, summaries and export** from the launcher. Grant call-history
access, then load up to the newest **10,000** available calls. The screen states
when that limit is reached. Results use **50-row pages**; filtering, counts,
duration summaries and exports cover all matching loaded rows, not just the
visible page. Calendar access is not needed for the journal itself.

Search cached names or numbers and choose source, call-type or local-date filters.
Today, Yesterday, This week and This month use the loaded snapshot's date and
timezone; weeks start on Monday. **Clear dates** preserves the other filters.
Apply filters explicitly, or refresh history for a new snapshot. Saved filters
retain your selections without storing a copy of the call history.

Review the filtered selection before saving CSV, versioned JSON or ICS through
Android's document picker. Names and numbers are separately opt-in, and restricted
identities stay hidden. Displayed durations use localized hours, minutes and
seconds; exported durations retain exact recorded seconds. A journal export is a
document, not a backup of notes or a calendar-delivery receipt.

### Choose the app colours

CallTrack uses Lagoon by default. To match the phone’s palette, scroll to
**Appearance** at the bottom of the home screen and turn on **Use Android
colours**. Turn it off to return to Lagoon. Both palettes follow the
device’s light and dark modes. This preference stays on this device.

### Log calls to calendars

Choose a writable calendar exposed by Android for manual logging or a confirmed
historical import. In **Automatic logging settings**, select the sources,
destinations and rules, then review and explicitly enable automatic logging.
Automatic work and callback reminders use WorkManager and may be delayed by
Android or device settings. Review uncertain deliveries through the recovery
controls rather than repeatedly inserting an event.

Google, Outlook and DAVx5 routes depend on calendars actually exposed on the
device. Each claimed account route needs its own independent remote readback;
CallTrack does not connect directly to those cloud APIs. See
[call-route qualification](conductor/tracks/android17_call_routing_20261125/plan.md).

### Keep notes and follow-ups

Saved notes and the callback queue remain available without call-history or
calendar access. A source call disappearing does not delete an authored note.
Private callback notifications are optional and require notification access.

Use the separate portability screens for authored data. Review what will be
restored: existing content is retained on conflict, restored notes start unlinked,
and restored callbacks have reminders off. Backups do not transfer calendar
receipts or authorize automatic logging. See the
[portability and privacy track](conductor/tracks/portable_privacy_20261129/plan.md).

## Privacy and data safety

CallTrack has no Internet or microphone permission and does not record calls.
Contact selection uses Android's picker without broad contacts access. Calendar
entries contain no attendees or invitations. Calendar services and document
providers can nevertheless share or synchronize the content you send to them;
private/free calendar flags are not encryption.

The journal snapshot and search text are held in memory and cleared on pause or
observed permission loss. Saved annotations, callbacks, settings and delivery
records are separate durable data. Review [PRIVACY.md](PRIVACY.md) for the actual
retention, export, restore and deletion boundaries, and use
[SECURITY.md](SECURITY.md) for vulnerability reporting. Do not attach real call
logs, calendar dumps, database files, credentials or signing keys to public issues.

## Build and qualification

The active app supports **Android 17 (API 37) only**. It uses Kotlin, Jetpack
Compose, Navigation 3, Room 3, Proto DataStore, Hilt and WorkManager with Android's
`CallLog` and `CalendarContract` providers. See the
[architecture](conductor/architecture-android17.md) and
[machine-readable scope](conductor/active-scope.json).

Use the checked-in selections rather than copying versions from historical
qualification records:

| Prerequisite | Selection and setup |
|---|---|
| Build JDK | Temurin JDK 25; set `JAVA_HOME`. |
| Analysis JDK | JDK 21 for ktlint and the general Detekt parser; set `CALLTRACK_ANALYSIS_JAVA_HOME` if Gradle does not discover it. |
| Android SDK | Platform 37.1; Build Tools 36.0.0 and 35.0.0 for native qualification. Set `ANDROID_HOME` and accept the SDK licences. |
| Gradle and Android dependencies | Use `./gradlew`; selections live in [the wrapper](gradle/wrapper/gradle-wrapper.properties), [version catalogue](gradle/libs.versions.toml), [root build](build.gradle) and [app build](app/build.gradle.kts). |
| Python and hooks | Read [.python-version](.python-version), create the repository-local `.venv`, and install the checked-in pre-commit/pre-push hooks. The helper/test suite needs no third-party Python packages. |

From a checkout of the commit you want to qualify:

```sh
uv python install "$(cat .python-version)"
uv venv --python "$(cat .python-version)" .venv
uv tool install pre-commit
pre-commit install --hook-type pre-commit --hook-type pre-push

export JAVA_HOME=/path/to/qualified/jdk-25
export ANDROID_HOME=/path/to/android-sdk
# Set this if Gradle cannot discover the installed analysis JDK:
export CALLTRACK_ANALYSIS_JAVA_HOME=/path/to/qualified/jdk-21

.venv/bin/python scripts/verify_python_runtime.py
.venv/bin/python -m unittest discover -s tests -v
.venv/bin/python scripts/verify_conductor.py
.venv/bin/python scripts/run_slice_build.py --jdk "$JAVA_HOME" --sdk "$ANDROID_HOME"
./gradlew detekt lintDebug testDebugUnitTest verifyRoborazziDebug assembleDebug --stacktrace
```

The debug package is `org.calltrack.community.dev`; the distribution identity is
`io.github.edithatogo.calltrack`. Debug qualification does not qualify a signed
release or an upgrade from the original CallTrack. See
[CONTRIBUTING.md](CONTRIBUTING.md) for build details, screenshots, dependency trust
and test guidance, and [RELEASING.md](RELEASING.md) for distribution gates.

### Android 17 native checks

The dedicated local emulator is the first native acceptance option. Create the
`calltrack-android17-local` AVD with an SDK-manager-listed Android 17 image matching
the host architecture, and confirm that it reports API 37. Apple Silicon needs an
ARM64 image. Use the actual serial of that dedicated emulator:

```sh
bash scripts/qualify_android17_local.sh emulator-5554
```

The harness rejects physical phones, other AVDs and the wrong API. It performs
source-bound builds and synthetic settings, import, recovery and accessibility
journeys, preserving cleanup evidence. The
[hosted Android 17 workflow](.github/workflows/track14-hosted-ui.yml) provides
independent acceptance. The [optional local runner](.github/workflows/android17-local.yml)
requires its own configured runner, toolchain and Android 17 AVD.

## Current work

| Priority | Work and remaining acceptance |
|---|---|
| Release | [#205](https://github.com/edithatogo/CallTrack/issues/205): freeze and qualify the selected signed source, complete physical call/account/reminder checks, record seven accepted 24-hour intervals, and verify publication assets. |
| Engineering | [#207](https://github.com/edithatogo/CallTrack/issues/207): qualify compatible dependencies, preserve CodeQL and native gates, and reconcile shared maintenance/runner evidence. [#91](https://github.com/edithatogo/CallTrack/issues/91) is the Renovate dependency dashboard. |
| Android 17 qualification | [#206](https://github.com/edithatogo/CallTrack/issues/206): resolve provider-trigger recovery, finish adaptive/form-factor checks, and assess bounded local-AI, AppFunctions, Handoff and hybrid-signing experiments. Production content triggers remain disabled while existing periodic recovery stays authoritative. |
| Post-release improvements | [#208](https://github.com/edithatogo/CallTrack/issues/208): follow-up inbox, delivery coverage, richer summaries, structured notes, privacy options and measured device performance. These do not block the first release. |

See the [Conductor execution checkpoint](conductor/tracks.md#execution-issue-reconciliation)
and [approved roadmap](conductor/product-roadmap-android17.md) for evidence and
ordering. Older Android targets, desktop/mobile companions, multiplatform UI,
production Rust and direct cloud APIs are deferred. Earlier experiments and
qualification records remain [historical evidence](conductor/archive/index.md).

## Repository and licence

| Location | Purpose |
|---|---|
| `app/` | Native Android implementation, migrations, JVM and instrumentation tests. |
| `macrobenchmark/` | Dedicated Android performance qualification. |
| `scripts/`, `tests/` | Build, evidence, safety and Conductor helpers with host regressions. |
| `conductor/` | Active scope, track plans, decisions and qualification references. |
| `.github/workflows/` | Protected CI, security checks and qualification workflows. |
| `qualification/`, `prototypes/` | Retained qualification procedures and historical research; consult active scope before using them. |

CallTrack developed from an AndroidCallLogSync fork. Original project
contributions use [Apache-2.0](LICENSE); inherited code, assets, third-party terms
and historical grants retain their documented scope. Read
[LICENSING.md](LICENSING.md) and [NOTICE.md](NOTICE.md) for provenance.

Keep source-bound evidence once and link to it: current dependency settings in
build files, active scope and status in Conductor, and exact receipts in their
local or hosted evidence stores.
