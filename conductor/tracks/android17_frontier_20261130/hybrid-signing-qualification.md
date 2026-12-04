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
