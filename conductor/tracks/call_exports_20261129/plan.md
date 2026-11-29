# Plan: Explicit CSV, JSON and ICS exports

Implementation in progress; acceptance remains pending until recorded.

- [x] Specify the selection, field/privacy policy and independent format contracts before wiring exports; see [formats](formats.md).
- [~] Implement deterministic CSV/JSON/ICS encoders with no new dependency; code is present and qualification is pending.
- [~] Add golden/adversarial format tests, including formula prefixes, control characters, Unicode, quoting and duration/time boundaries; tests are authored but native/JVM execution remains pending.
- [~] Wire preview and explicit document creation to the reviewed journal selection; preserve cancel/error behavior. Native byte-readback and system-picker cancellation tests are wired into the settings harness.
- [ ] Qualify native save/readback, permissions and cleanup with synthetic files only.
- [ ] Record accepted source/tests and leave portability/restore to Track 29.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
