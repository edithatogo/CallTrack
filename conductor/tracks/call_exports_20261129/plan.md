# Plan: Explicit CSV, JSON and ICS exports

Implementation in progress; acceptance remains pending until recorded.

- [x] Specify the selection, field/privacy policy and independent format contracts before wiring exports; see [formats](formats.md).
- [~] Implement deterministic CSV/JSON/ICS encoders with no new dependency; code is present and qualification is pending.
- [x] Add golden/adversarial format tests, including formula prefixes, control characters, Unicode, quoting and duration/time boundaries. Ten encoder contracts passed in the source-bound hosted run recorded at the shared checkpoint; subsequent changes still require qualification.
- [~] Wire preview and explicit document creation to the reviewed journal selection; preserve cancel/error behavior. Native byte-readback and system-picker cancellation tests are wired into the settings harness.
- [ ] Qualify native save/readback, permissions and cleanup with synthetic files only.
- [ ] Record accepted source/tests and leave portability/restore to Track 29.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
