# Encrypted authored recovery: candidate design and qualification gates

Status: proposed, not implemented or qualified. Preserve the accepted plaintext
annotation format and Track 29 scope. No dependency, production authority, release
or credential handling is introduced by this planning increment.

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
