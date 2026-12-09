# Disposable Android 17 hybrid-signing qualification

This is an isolated experiment, not release signing or approval. The
[source-bound receipt](hybrid-signing-emulator-receipt.json) identifies the
committed qualification script, tool hashes, synthetic APK and public signer
fingerprints. It contains no private keys. The test used the dedicated
`calltrack-android17-local` emulator with API 37, Android Build Tools 37.0.0,
JDK 25.0.5.1 and a permission-free synthetic package.

The [qualification script](../../../scripts/qualify_frontier_hybrid_signing.py)
requires the exact emulator, a clean committed script and an absent fixture. It
generates disposable classical and ML-DSA-65 keys in a private temporary
directory. It verifies the hybrid and classical signature blocks with the
official `apksigner`, installs the classical baseline, updates it to hybrid,
rejects an unrelated signer and an old-signer install even with the downgrade
flag, then restores encrypted
copies of the disposable keystores and installs a further update. The unsigned
fixture reproduced byte-for-byte from the same input. Cleanup removed the test
package and temporary keys. This local copy-and-restore check does not qualify
recovery of the release key.

An earlier exploratory `adb install` attempted incremental installation first;
that attempt rejected the v4 signature block before adb fell back to a successful
streamed install. The source-bound run explicitly used streamed installs, so it
does not claim incremental-install support. The verifier reported the hybrid
range as API 36 development release and above even with an explicit minimum of
37; installation was observed only on API 37. The old-signer install was rejected for its signer mismatch; this does not
test version-only downgrade policy or Android managed rollback. The
emulator's `cmd rollback` exposed no shell command implementation. Android CTS,
managed rollback, incremental installation, a second device and any production
lineage remain unqualified. No release candidate or real signing material was
used.

The official [APK Signature Scheme v3.2 specification](https://source.android.com/docs/security/features/apksigning/v3-2)
describes the hybrid signer ancestry, fallback and CTS requirements. Freshly
generated test keys naturally produce different signed bytes; the reproduced
unsigned fixture is not a claim of reproducible production signatures.

## Repeating the fixture

The probe is qualified for macOS ARM64. Provision the publisher-pinned Temurin
archive and JDK alias described by `scripts/audit_release_toolchain.py` under
`.local/toolchain`. Under `.local/frontier-signing-sdk`, provide the qualified
Build Tools 37.0.0, Android 37.1 platform and platform-tools aliases. The probe
checks the pinned Android tool hashes and the full JDK bundle before executing
them. With the dedicated emulator running, invoke:

```sh
.venv/bin/python scripts/qualify_frontier_hybrid_signing.py --emulator-port 5564
```

The result is written to a new random directory under
`.local/frontier-signing-evidence`. Ports 5554 and 5564 are permitted and must
identify the exact dedicated AVD; an existing fixture is never replaced.

## Follow-up qualification (PR #203 / issue #206)

The follow-up harness adds a same-hybrid-signer downgrade test from installed
version 3 to version 2, without the downgrade permission flag. It requires
`INSTALL_FAILED_VERSION_DOWNGRADE` and confirms the installed version remains 3.
This is distinct from the previous old-signer rejection and from managed rollback.
An optional, deliberately fail-closed incremental experiment additionally
requires an explicit v4 signature, nonempty adjacent sidecar, the official
verifier's affirmative v4 result, unchanged v3/v3.2 hybrid signer fingerprints,
and `adb install --incremental --wait -r` of version 4 with installed-version
readback. It records APK and sidecar digests and never retries in streaming mode.

Run on the already qualified dedicated macOS ARM64 emulator and toolchain:

```sh
.venv/bin/python scripts/qualify_frontier_hybrid_signing.py --emulator-port 5564 --probe-incremental
```

The existing tracked receipt above describes the earlier #203 experiment only.
Unit tests exercise refusal and readback, not actual Android signature enforcement. A failed
optional incremental probe leaves the overall receipt failed, preserves partial
step results, and removes the fixture. Managed rollback and CTS still require
independent qualification and are not implied by either downgrade or v4 results.
No production APK, signing material, or physical device is involved.

### Dedicated emulator result — 8 December 2026

On source `24eba39501d38fea4336a338ed22955f4e3f01ad`, the default probe
passed on the dedicated Android 17 emulator, including rejection of the
same-signer downgrade and preservation of installed version 3. Its private
receipt SHA-256 is `fa7bbdd7a5feae41ef4a4dda13f79baa323be947de8e1c3a7369bd289d3c27e9`.
A separate no-fallback incremental attempt failed during installation; its
receipt SHA-256 is `f4c6f34f9f63628b17f79d2637a8b59a6e665078ccc6faae8c1c2c6b9a297db8`.
Both receipts report fixture cleanup. The latter records
`incremental_qualified: false`, and [Google's documentation](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)
states that quantum-ready hybrid signing is incompatible with APK v4 signing.
Retain the fail-closed optional probe; do not treat this negative result as an
incremental-install pass. Managed rollback, CTS and release signing remain open.

The default probe was repeated on source `a488d8db3bd23d6f63daf7af729917e625a7cf0d`
and again passed the same-signer downgrade check with cleanup. The private
receipt SHA-256 is `bf1b5800ada77a5a510c4619eb728087c6dc2cc6fb3f64bb8f38db41e19bf887`;
the probe script SHA-256 is `36c495463444a7f5562bfa1060333fb1106860a4be7ed605405920dc91339521`.
This repeat did not request or qualify incremental installation.

## Hosted application qualification checkpoint

The first [hosted Android job](https://github.com/edithatogo/CallTrack/actions/runs/47645682558/job/146069950734)
on `422cb202` failed during download of the pinned Robolectric SDK jar
with HTTP 429, before native acceptance. A single targeted
[retry](https://github.com/edithatogo/CallTrack/actions/runs/47645682558/job/146071126376)
passed. All 13 protected contexts passed on that head, including CodeQL
and the full application UI/benchmark suite. This is not execution of
the disposable hybrid-signing fixture: it does not establish same-signer
downgrade or v4 incremental qualification.

The earlier receiving checkpoint `cd500eb9e2d768039d48bd218f68d9c026f17737`
did not have a dedicated device available. The later dedicated-emulator
results are recorded above; current receiving-head hosted checks and the
remaining separate qualification gates are still required.
