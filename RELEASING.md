# Release qualification runbook

Track 5 owns the first release. Publish CallTrack Community 0.1.0 as a GitHub Release
with a signed APK and corresponding source after the release and observation gates pass.
Track 4 parity is a prerequisite.

## Candidate and source evidence

1. Complete Track4 and review its exact acceptance evidence. Record every open
   limitation; physical-call acceptance now awaits a selected connected phone and
   participating controlled second phone. Emulator
   evidence cannot establish OEM telephony or cloud-account behaviour.
2. Verify CallTrack Community uses `io.github.edithatogo.calltrack`, version code 1
   and version name 0.1.0. Preserve the original and development installations.
   Audit inherited assets and translations.
3. Freeze a clean Git commit. Build from a fresh checkout using the selections in the
   [build guide](README.md#build-and-qualification) and the [contributor guide](CONTRIBUTING.md).
   Preserve test and build evidence. The root build must work from the public source.
4. Capture the actual releaseRuntimeClasspath graph and all artifact licences and
   notices. Audit repositories, resolved versions and plugin/tooling dependencies
   as well as direct declarations. Review dependency locks and verification
   checksums against trusted upstream provenance before enabling them. Do not
   treat auto-generated checksums as independent trust or a dependency report as
   an SBOM. Retained legacy code remains part of the shipped artifact audit.
5. Build the unsigned release variant on two clean isolated environments from
   that source. Compare artifacts; investigate nondeterminism and document tools,
   OS, dependency graph and hashes. Reproduce those candidate bytes in the
   cache-disabled hosted Linux workflow. If claiming F-Droid
   upstream-signature reproducibility, test its exact recipe/comparator and the
   build-tools35 signing compatibility issue identified in Track5 findings.
6. Keep source archive/commit, build scripts/configuration, toolchain manifest,
   resolved artifact checksums/licences, unsigned and signed APK hashes, application
   ID/version/SDK, signer SHA256, merged manifest, test results and review together.
   Source-bound debug receipts are useful inputs, not a production release receipt.
   Publish corresponding source and licence material with the chosen conveyance
   route when distribution is authorised; exclude credentials and private evidence.

## Unsigned same-host qualification

After committing the source, run:

```sh
.venv/bin/python scripts/qualify_release_build.py --output .local/release-evidence/UNIQUE-RUN \
  --jdk "$JAVA_HOME" --sdk "$ANDROID_HOME"
```

The output directory must not exist. The runner refuses dirty source, clones the
exact commit twice without local hardlinks, builds/tests/lints the release variant,
records raw dependency reports and APK badging, verifies the expected unsigned
signature result with apksigner, and compares unsigned APK SHA256.
It does not sign, install, upload, or use private reference inputs. Failure leaves
a failed receipt; keep it and use a fresh output directory after investigating.
Both checkouts share the host and dependency cache. Use the cold Linux workflow
below for independent reproduction and retain the separate security, licence,
upgrade and readiness checks.

## Local development upgrade probe

```sh
.venv/bin/python scripts/qualify_release_upgrade.py --serial emulator-5582 \
  --output "$PWD/.local/release-evidence/UNIQUE-UPGRADE-RUN"
```

Set up the verified local JDK bundle and archive as described in [README](README.md)
before running this check. Only the exact dedicated emulator is accepted; both development packages must be
absent. Requires the existing debug key and successful source-matched debug/test
receipt. A clean committed-source checkout uses a recorded temporary Gradle
`finalizeDsl` overlay and `calltrackDevelopmentRelease` to build release mode
at version code 11 with that existing key. The development baseline is version
code 10. The distribution variant is built unsigned for owner-local signing.
The probe seeds synthetic private state at10, force-stops its app, upgrades in
place to11, reads back state, then verifies downgrade and wrong-certificate
rejections followed by unchanged state. The latter uses a one-day disposable
fixture key removed on exit; it is never a production signing key. Cleanup checks
both package removals. No phone permissions or provider writes occur.

This covers paused settings, source namespace and READY/IN_FLIGHT/REVIEW/CONFIRMED
receipts in schema6. It does not cover old schema1/2 production upgrades, human-edited
provider events across upgrades, recovery execution after upgrade, uninstall/restore,
permanent identity/key custody, physical devices or cloud synchronization. Use the
full matrix below before supported release acceptance.

## Local runtime repository and asset audit

```sh
.venv/bin/python scripts/audit_release_artifacts.py \
  --inventory .local/release-runtime.json \
  --output .local/release-evidence/UNIQUE-RUNTIME-AUDIT
```

The output must be new. The audit downloads each unique runtime artifact and POM
from canonical Google Maven/Maven Central HTTPS endpoints, resolves renamed files
through hash-bound published module metadata, compares bytes, and hashes embedded
notices (including classes.jar). Detailed results stay in the private
`receipt.json`. The command prints a fixed status and exits nonzero if
bytes differ or an artifact check fails. Independent provenance, build tool
verification, a complete SBOM and legal clearance require separate evidence. See
the Track 5 local qualification handoff for current results and remaining gates.

## Qualified local trust and schema/provider upgrade continuation

Ordinary builds now use the reviewed `gradle/verification-metadata.xml` allow-list,
with binary and repository-metadata verification enabled. The policy is included
in source-input receipts. See the [trust procedure](qualification/release/trust/README.md)
and Track5 continuation evidence for canonical downloads and positive/negative
Gradle tests. Independent-host/hosted execution and publisher signatures remain
separate claims. The SDK/JDK comparison checks payloads against official archives;
one JDK bundle resource-seal defect remains recorded, without changing global tools.

Add `--provider-schema` to the development upgrade probe to include source-pinned
ledger1–5→6 and import1→2 fixtures, human-edited/deleted LOCAL events, ambiguous
insert recovery, permission loss, explicit resume, migration fault rollback and
newer-schema preservation. Only Java/assets/schema-provenance fixture inputs are
bound, so independent licence audit work does not invalidate a native build. The
fixtures are synthetic historical database shapes, not published old APKs or real
customer data. All test permissions and provider effects belong to disposable
packages on the dedicated emulator; cleanup is mandatory.

## Signing and channels

Use the owner-custodied app-signing key and verify the encrypted recovery copy can
be opened. Record the public certificate fingerprint in release metadata. Keep
private keys and passwords out of Git, command arguments, logs and issue
attachments. Build unsigned in CI and sign locally from the exact qualified APK.
Prefer a consistent signing identity across intended update routes; separately
signed channels require an explicit migration strategy rather than assumed updates.

Verify each signed candidate using the pinned tool:

```sh
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs CANDIDATE.apk
```

Compare the observed certificate against the recorded intended identity and inspect
package/version with the SDK tooling. The command checks signatures, not functional
readiness. Do not publish debug-signed output. Do not rotate keys without a tested
OS/channel compatibility plan. Android's [apksigner reference](https://developer.android.com/tools/apksigner)
describes verification and signing options.

Before choosing a channel, refresh the dated policy findings. Play permission
review, F-Droid inclusion/build review and Android developer verification are
separate gates; none is established by local installation. Do not submit forms,
register identities or upload binaries merely to test a hypothesis.

## Upgrade, failure and recovery matrix

Use dedicated synthetic calendars/data and the exact previous/candidate signed
versions. Preserve the working installation and a recovery route until acceptance.

| Scenario | Required observed result |
|---|---|
| Same identity/key, increasing version | Existing selected destination, namespace and receipts survive; no reimport/duplicate |
| Schema1 and schema2 fixture upgrade | Receipts preserved; changed/missing user events never overwritten/recreated automatically |
| Pending insert at upgrade/process death | At most one event or explicit review; durable attempt evidence survives |
| Paused/cancelled operation | Candidate does not resume it without explicit user action |
| Permission revoked / destination lost | Visible recoverable state; no fallback calendar or hidden writes |
| Wrong certificate / incompatible older schema | Controlled rejection or documented forward recovery; no data wipe |
| Uninstall / reinstall / device transfer | Document namespace/ledger loss and surviving events; no claim of safe automatic restore |

Do not recommend blind APK downgrade or uninstall/reinstall as rollback. Prefer a
forward fix retaining the ledger. Any supported rollback must prove schema and
signing compatibility on a synthetic copied fixture. Current source supports bounded
[encrypted authored-annotation backup](conductor/archive/portable_privacy_20261129/formats.md#encrypted-annotation-backup),
added after the `a2c7a8a2` signed draft. It restores selected notes, tags and outcomes
as unlinked records; it does not restore settings, callbacks, delivery receipts,
installation namespaces or calendar-write authority. Cross-device delivery identity
migration remains unimplemented. Annotation backup cannot be assumed to recover the
ledger or provide release rollback. Calendar cleanup must target known fixture
events only and preserve edits.

## Support matrix and alpha observation

The minimum and target are both API 37. Qualify that API on the dedicated emulator,
then test representative physical phones and their OEM restrictions. Record exact source,
OS/API, device category, calendar/provider category, native results, cleanup and
limits. Test LOCAL and account-backed calendars separately; verify the actual
remote account if cloud sync is claimed. Avoid publishing device serials/accounts.

After the controlled suite passes, observe seven actual days on selected authorised
real devices. This is a proposed stable-promotion gate, not time already elapsed.
Use synthetic or user-controlled calls only when authorised. Record expected/seen
call counts by direction, event count, duplicate/miss/review count, prompt/recovery
latency distribution and maximum, permissions, reboot/Doze/offline/force-stop
recovery, battery context and explicit unsampled cases. “Prompt when possible;
recover later if delayed” is the user preference, not a guaranteed deadline.

A stable label needs zero unexplained misses/duplicates, preserved edits/deletions,
verified recovery and no unresolved privacy/data-loss issue. If a failure occurs,
retain redacted evidence, fix it, rerun the affected controlled cases and start a
new observation window for the candidate. Seven days alone is not proof of quality.

## Publication handoff

Contributor instructions, issue templates, security contact, privacy policy,
supported-version/device table and changelog must accurately describe the candidate.
Configure and test a private security reporting route before inviting reports.
A maintainer must review the artifact/source/certificate and remaining limitations.
Record actual channel readback and download verification only after an authorised
publication. Keep previous artifacts/source and issued history; never replace a
published binary silently. An archived planning/research track is not release
approval or operational acceptance.

## Current source/licence candidate bundle

The original current project uses Apache-2.0 within [LICENSING.md](LICENSING.md).
The [transition review](qualification/release/apache-transition-20261129.md)
records current-source provenance; preserve third-party terms and historical
GPL evidence when preparing a new exact-source candidate.

The asset replacement/provenance is in [ASSET_PROVENANCE.md](ASSET_PROVENANCE.md).
The preferred editable vector sources and active English/German strings are tracked;
uncertain inherited launcher/store artwork and unused endpoint strings are removed.
The development label identifies the separately installable development package.

After freezing the source and completing matching unsigned builds:

```sh
.venv/bin/python scripts/prepare_release_bundle.py --fetch-sources .local/release-source-cache
CALLTRACK_RUNTIME_OUT="$PWD/.local/release-runtime.json" \
  sh gradlew --no-daemon --console=plain \
  -I qualification/release/runtime-inventory.init.gradle releaseBundleRuntimeInventory
.venv/bin/python scripts/prepare_release_bundle.py --output .local/release-evidence/UNIQUE-SOURCE-BUNDLE \
  --build-receipt .local/release-evidence/MATCHING-BUILDS/receipt.json \
  --runtime-inventory .local/release-runtime.json --source-cache .local/release-source-cache
```

Use the explicitly qualified isolated JDK path through process-local JAVA_HOME,
and the separately licensed SDK through ANDROID_HOME. No global setting changes.
The bundle rejects dirty/mismatched source, changed runtime graphs, incomplete or
modified source/POM inputs, missing APK notices and private/unsafe archive paths.
It includes the Git snapshot, exact-source revision, build/qualification scripts,
preferred vector sources, licences/notices and published source/POM material for
all selected runtime coordinates. Every payload is hashed and read back after archiving;
two independently written archive files must match. It never includes Git history,
private `.local` inputs, signing keys, SDK/JDK archives or original CallTrack APKs.

[Bundle contents and limitations](qualification/release/BUNDLE_README.txt) distinguish
app rebuilds using audited binaries from unqualified upstream dependency rebuilds.
This prepares a source-conveyance candidate. Final signed-artifact binding and
actual source delivery/download through the chosen channel remain required when
that conveyance is authorised; no publication or permanent trademark decision is
implied. Retain previous source/artifact evidence rather than relabelling it.


## Cold Linux reproduction

The manual `.github/workflows/release-reproduction.yml` workflow builds an exact
candidate using the digest-pinned Temurin 25 Linux image, new SDK downloads and a
new Gradle user home. It uses separate tooling and candidate checkouts and uploads
only the unsigned APK and evidence. No cache restore, signing credential, device,
cloud-account integration or SDK licence acceptance command is configured.
The SDK terms must already be authorised for the builder; package origins/sizes,
Google checksums and reviewed SHA256 values are in
`qualification/release/linux-sdk-inputs.json`.
The cold build reads Google's matching package descriptor for the pinned Android
37.1 archive so AGP recognises the installed minor SDK. The receipt records the
catalogue and descriptor hashes.

Use `scripts/qualify_linux_build.py --help` for a direct Linux runner. Its output
directory must not exist; a dirty/wrong candidate, reused output, wrong SDK origin,
archive traversal, changed checksum or differing APK fails closed. Retain failures
and audit newly requested dependency metadata against canonical origins; never
turn off verification or blindly generate checksums to obtain a green build.

Supply the exact release JVM test count from the two matching macOS builds for
the selected commit. Linux must run that count, with at least 119 tests and zero
failures, errors, or skips.

A Docker/Linux guest with no host mounts and fresh SDK/JDK/Gradle dependencies
provides a separate software environment, but still shares this physical computer.
It does not establish a second physical host, hosted CI or independent contributor
execution. A prepared workflow is not a hosted run: retain GitHub job/run/artifact
readback only after an authorised repository upload and workflow execution.


## First-release baseline

The [installation and supported-upgrade policy](conductor/tracks/release_20261020/first-release-baseline.md)
selects fresh installation for the first public release. Existing packages and
unpublished development builds retain their separate installation identities.
Record the exact source revision, APK hashes and certificate with each candidate.

For the exact development-payload variant of the fresh-install and same-key
upgrade probe, build with `qualify_release_build.py --development-fixture` and pass
its receipt to `qualify_release_upgrade.py --provider-schema --release-build-receipt`.
The probe checks that signing preserves every original APK entry and tests fresh
state and the actual launcher before the synthetic 10→11 upgrade. Verify the
signed distribution package's fresh installation independently.


## Physical calls and account-backed calendars

Follow the [physical and account-route procedure](conductor/tracks/release_20261020/physical-calendar-qualification.md).
Use the exact production-signed candidate on the selected Android 17 phone, with
normal user-granted permissions and controlled calls. Run destructive fixtures
only on the dedicated emulator. Qualify app→Android provider→existing
sync adapter→the exact remote account/calendar; a connector-created event or a
calendar visible only in Outlook is insufficient. Current physical/remote results
remain pending until actual participation and readback occur.


## Seven-day operational follow-through

Use the [observation protocol](conductor/tracks/release_20261020/seven-day-observation.md)
and private cohort/day journal. Start the clock with qualified physical use.
Record missing observations as unknown. Use 168 elapsed hours and the actual
candidate's outcomes for the final review. Each operational route claim needs
its own accounted window. The first-release cohort uses the selected Google Calendar.
