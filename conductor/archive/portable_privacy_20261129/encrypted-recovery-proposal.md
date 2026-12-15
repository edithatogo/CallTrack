# Encrypted authored recovery: candidate design and qualification gates

The Android implementation adopts this design for authored annotations. See the
[current format](formats.md#encrypted-annotation-backup) and [qualification plan](plan.md#encrypted-recovery).
Physical-device performance and signed-candidate acceptance follow the existing release gates.

## Increment and boundaries

First qualify password-protected transport of the exact existing annotation
bundle. Reuse its strict parser, record/byte bounds, selected preview,
keep-existing atomic restore and permission-independent document lifecycle.
Do not serialize a call log, caller identity, source link, calendar account,
receipt, worker token or activation setting. Supported settings and callback
transport remain separate subsequent increments, not implicitly included.
A backup must restore on another installation using the passphrase; a device-only
Keystore key cannot be the sole recovery key. Keystore remains an option for
local protection, not a substitute for portable recovery.

## Candidate envelope

Evaluate interoperable compact JWE ([RFC 7516](https://www.rfc-editor.org/rfc/rfc7516),
[RFC 7518](https://www.rfc-editor.org/rfc/rfc7518), including section 4.8).
The candidate is a protected header with a CallTrack envelope version/content
type, PBES2-HS512+A256KW key management and A256GCM authenticated content
encryption. Use an established maintained JOSE implementation rather than
hand-writing cryptographic primitives or inventing a new wire format.
Benchmark the password KDF on supported devices; explicitly select a minimum,
default and maximum iteration count and salt/length limits before adoption.
Require a fresh random salt, CEK and nonce per export. An unauthenticated header
may only be parsed for bounded validation; enforce an exact header allowlist,
algorithm and version, field lengths, iteration cap, five compact segments and
canonical encoding before invoking expensive KDF/decryption. Reject compression,
remote key references, unprotected metadata and algorithm downgrade.
Bound encoded input separately from the current 5 MiB plaintext maximum;
reject oversize before allocation/decoding. Authenticate before the annotation
parser receives plaintext. A failed authentication, malformed file or unknown
version must never cause an automatic plaintext fallback.

Choose the implementation after a recorded comparison of Android support,
maintenance, upstream licensing, dependency closure and verified checksums.
No library version is preapproved. Specify password encoding/Unicode behavior
and minimum strength guidance; do not store or log passphrases or decrypted
payloads, persist keys in saved-instance state, expose secrets to screenshots,
or write plaintext temporary documents. Clear short-lived buffers where possible
without promising forensic memory erasure. Encryption does not prevent loss,
offline guessing, deletion or disclosure after the recipient decrypts.

## Explicit user flow

Review selected authored records; choose encrypted export, enter and confirm
a passphrase, encrypt the frozen payload, then select a document destination.
Show an accurate warning about forgotten passphrases, provider copies, file size
and incomplete writes. Do not silently export readable JSON if encryption fails.
On encrypted import, choose one document, request the passphrase, authenticate
and validate, then show existing bounded conflict preview with no records selected.
Only an explicit confirm of selected new records permits the existing transaction.
Cancel, process recreation, stale picker result, permission change, wrong password
and interrupted I/O must not schedule work or persist partial records. Plaintext
import/export remains explicitly labelled and separately selected.

## Acceptance before merging runtime code

- Verify dependency origin and version, transitive integrity metadata and notices.
- Cross-check independently generated interoperability fixtures in both directions,
  including non-ASCII passphrases and empty and maximum permitted payloads.
- Test fresh random values, wrong password, single-bit tampering in every segment,
  truncated and oversized inputs, duplicate fields, unsupported algorithms,
  oversized KDF counts, malformed base64url, and authentication-before-parse.
- Exercise actual document resolver save/readback, cancellation, partial writes,
  fresh-install restore, repeated import, late conflict and rollback using synthetic
  records on Android 17. Verify zero external writes, no auto-enable and no restored
  provider identity or authority. Inspect lifecycle and sensitive UI/log behavior.
- Record source-bound JVM and native evidence, independent review and all protected
  checks; keep physical/OEM/cloud and signed release gates separate.

Do not mark Track 29 complete on a codec-only prototype or a design document.

## Library comparison and initial reference evidence — 30 November 2026

Prefer Nimbus JOSE+JWT for the bounded evaluation, with jose4j as an independent
JOSE interoperability comparator. These are evaluation choices, not production
dependency selections.

- [Nimbus Maven Central metadata](https://central.sonatype.com/artifact/com.nimbusds/nimbus-jose-jwt)
  declares Apache-2.0 and optional Tink/Bouncy Castle integrations. The
  [version inventory](https://central.sonatype.com/artifact/com.nimbusds/nimbus-jose-jwt/versions)
  lists 10.10 (17 September 2026) and newly surfaced 10.11 (metadata age about
  twelve hours at inspection). Use 10.10 as the initial maturity-screened
  candidate; reassess 10.11 after the existing three-day dependency age policy
  and review. The exact 10.10 artifact/POM and API documentation could not be
  independently retrieved here. Do not infer a verified dependency closure
  from the 10.11 POM.
- Version-pinned 10.9.1
  [encryption API](https://www.javadoc.io/static/com.nimbusds/nimbus-jose-jwt/10.9.1/com/nimbusds/jose/crypto/PasswordBasedEncrypter.html)
  and [decryption API](https://javadoc.io/static/com.nimbusds/nimbus-jose-jwt/10.9.1/com/nimbusds/jose/crypto/PasswordBasedDecrypter.html)
  document the required PBES2/A256GCM combination; the latter documents a
  one-million iteration cap. Confirm the same API and cap on the actual
  evaluated version. Never rely on a library default or its cap alone.
- [jose4j Maven metadata](https://central.sonatype.com/artifact/org.bitbucket.b_c/jose4j)
  lists 0.9.7, Apache-2.0, JCA-based implementation and SLF4J API dependency.
  Qualify it separately as a test comparator, not a second production crypto
  stack. Neither dependency is added to the app or Gradle verification metadata.
- Do not use device-bound Keystore-only recovery or build a bespoke wire format.
  Optional algorithm providers and their resolved graph require explicit
  licence/security/provenance assessment; test native Android JCA first.

For the trial, set the protected type to calltrack-annotations-v1+jwe, content
type application/json, exact PBES2-HS512+A256KW and A256GCM, 16-byte random
salt, 32-byte random content key, 12-byte random GCM IV and 16-byte tag.
The proposed iteration interval is 220,000–1,000,000, with a 300,000 default
for the reference trial. The floor is informed by the
[OWASP password storage work-factor guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)
for HMAC-SHA512; this is not a JWE standard requirement or evidence of
sufficient security for weak passphrases. Benchmark supported physical devices
before choosing a production value. Set exact bounds before parsing/decryption;
reject noncanonical segments, unknown fields, excessive input and unsupported
parameters before invoking the KDF. No compression. Passphrase UTF-8 semantics
must be explicit and verified across implementations.

### Synthetic known-answer vector

[synthetic-jwe-v1.json](../../../app/src/test/resources/synthetic-jwe-v1.json) is a public, non-secret, empty
annotation bundle fixture, with a Unicode test passphrase. Git blob
aa0c363bfd8b4d34f3fcc79285c8492c11c05d39; SHA-256
1e431a42d140fec3828cee8e687776d3f248b381d4336d47934ef2d584eab5c5.
It was generated with Python 3.13.5 cryptography 46.0.4 primitives and read
back with the same primitives, then independently verified with OpenJDK
21.0.12.1 JCA. The JCA check recovered the exact UTF-8 JSON and rejected
a modified authentication tag. For reproducibility only, fixture salt bytes
are 0..15, content key bytes 32..63, and nonce bytes 64..75; use the published
compact protected segment as AAD, RFC 7518 algorithm-name + NUL + salt for
PBKDF2-HMAC-SHA512, AES key wrap and AES-GCM. Fixed values are prohibited
for real export. No custom primitive implementation is adopted.

This is a primitive-level reference vector, not Nimbus/jose4j compatibility,
Android interoperability, passphrase performance, or actual backup recovery
qualification. The environment could not resolve the artifact repository or
run the pinned Android build. The next executable gate is a checksum-verified
isolated Nimbus candidate with bidirectional independent JOSE fixtures,
native JCA provider verification, strict header/size/KDF caps and the existing
preview/restore safety tests. Do not integrate runtime crypto until that gate
passes.

### Host interoperability follow-up — 30 November 2026

[Nimbus 10.10](https://repo.maven.apache.org/maven2/com/nimbusds/nimbus-jose-jwt/10.10/)
and [jose4j 0.9.7](https://repo.maven.apache.org/maven2/org/bitbucket/b_c/jose4j/0.9.7/)
were retrieved with their POMs from Maven Central and checked against the
catalogue checksums. The respective JAR SHA-256 values were
`0edd2fbaab79e13f87d145d021f85a5c59956b2b6b5e761c0d664c87f94cda15`
and `f2da13ca454cb04af926b9d830fd429169e0198adbbbd0bd64f6ae94f7b3d3fb`.
jose4j ran with its declared SLF4J API 2.0.17.

On Temurin 25, both libraries recovered identical plaintext bytes from the
Unicode-passphrase fixture. Each also decrypted the other's new library-generated
envelope at 300,000 iterations. Both rejected a wrong passphrase and one-bit changes
to the wrapped key, IV, ciphertext and authentication tag.
The bounded parser, Android 17 provider and actual document restore still need
qualification before runtime adoption.

### Android runtime decision — 30 November 2026

Adopt [Nimbus JOSE+JWT 10.11](https://repo.maven.apache.org/maven2/com/nimbusds/nimbus-jose-jwt/10.11/).
10.10 served as the initial reference. Strict freshness lint required 10.11 for
this manually qualified addition. Renovate retains its three-day age rule.
Gradle resolves one new runtime binary with the recorded canonical JAR and POM
hashes. The binary includes relocated Gson 2.14.0 and JCIP annotations 1.0-1.
Their Apache-2.0 notices and exact source publications accompany the candidate
source inventory. The exact-version OSV queries returned no advisories for
these three coordinates at qualification time.
[Canonical audit](../../tracks/release_20261020/nimbus-runtime-audit-20261130.json) ·
[Source inventory](../../../qualification/release/runtime-sources.json)

GitHub's generated CodeQL build received HTTP 429 from Maven Central fetching
Nimbus. Gradle resolves that module from the
[Google-hosted Maven Central mirror](https://docs.cloud.google.com/docs/buildpacks/java#google-cloud-hosted-maven-central-mirror).
The mirror's 10.11 JAR and POM match Maven Central byte for byte and use the
same strict Gradle verification hashes.

On Android 17.2, the 10.11 probe recovered the Unicode known-answer file in
Nimbus and jose4j, passed both interchange directions and rejected ten
wrong-password or tampering cases. A 5 MiB payload round-tripped at 300,000
iterations using Android's AESWrap and AES-GCM providers. One local emulator
sample took 618 ms to encrypt and 542 ms to parse and decrypt. jose4j was
used only in the independent probe. The app uses one JOSE implementation
on top of Android's existing crypto providers.
