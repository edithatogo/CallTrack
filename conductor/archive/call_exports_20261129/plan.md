# Plan: Explicit CSV, JSON and ICS exports

Development increment natively qualified and merged in [PR #155](https://github.com/edithatogo/CallTrack/pull/155). Public release and affected physical/account acceptance remain separate.

- [x] Specify the selection, field/privacy policy and independent format contracts before wiring exports; see [formats](formats.md).
- [x] Implement deterministic CSV/JSON/ICS encoders with no new dependency; source-bound qualification passes at the shared checkpoint.
- [x] Add golden/adversarial format tests, including formula prefixes, control characters, Unicode, quoting and duration/time boundaries. All eleven encoder contracts passed in the source-bound hosted run recorded at the shared checkpoint.
- [x] Wire preview and explicit document creation to the reviewed journal selection; preserve cancel/error behavior. Native byte-readback and system-picker cancellation tests pass in the settings harness.
- [x] Qualify native save/readback, permissions and cleanup with synthetic files only.
- [x] Record accepted source/tests and leave portability/restore to Track 29.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
