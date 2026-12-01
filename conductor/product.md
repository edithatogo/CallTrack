# Product definition

Build a community-maintainable FOSS Android 17 application for dependable call-to-calendar logging and deliberate review of call history. Preserve user edits and history, support calendars independently of provider branding, and make source coverage and delivery state understandable. The current app uses the qualified native Kotlin/Compose, Room, DataStore and Android provider stack.

On 29 November 2026 the owner approved the [Android product sequence](product-roadmap-android17.md): journal/search, analytical summaries and explicit exports, followed by notes/tags/outcomes, portability/privacy, callbacks and reviewed routing rules. The first increment reads history without creating calendar entries or another call database. User-authored content and restore need their own preserving data contracts. Existing dependencies and platform facilities are preferred before adding libraries.

The [release checkpoint](tracks/release_20261020/verification.md) records signed candidates and bounded device/cloud results. Physical acceptance for the chosen candidate, controlled observation and publication remain separate. A new implementation does not inherit a prior candidate's qualification. [Active scope](active-scope.json) and the [track registry](tracks.md) own the current work. Other operating systems, direct cloud APIs, SMS, audio recording and transcription are outside this approved sequence.

The owner also approved the [FOSS comparison and focused refinements](product-review-20261129.md)
on 29 November: call context and follow-up, portable authored-data recovery,
small journal conveniences, readable delivery state and a qualified FOSS calendar
route. Existing tracks own these increments; current PRs retain their qualification
and merge dependencies.

The 30 November [Android 17 opportunities](tracks/android17_frontier_20261130/index.md)
add planned reliability, privacy and adaptive work alongside experiments with
on-device AI, AppFunctions, handoff and hybrid signing.

## Historical product decisions and checkpoints

The following records retain their October scope. Read current implementation and release status through the links above; dated proposals and partial outcomes do not replace it.

The user authorised Conductor incorporation and track creation on 2026-10-20. This authorises the planning structure, not every proposed future feature or dependency. The initial research is input to later discovery, not a final specification. Each track owns mapping, research, requirement refinement and implementation decisions when activated.

Success: call events persist accurately without duplicates, recover from interruptions, and remain understandable and controllable by the user. Community build and contribution instructions are reproducible. Local tests, device persistence, provider synchronisation and operational acceptance are separate evidence.

See [requirements](requirements.md), [roadmap](roadmap.md) and [tracks](tracks.md). Audio recording, surveillance and universal third-party VoIP capture are outside initial scope. Local build and bounded zero-row qualification were initial stages. Current emulator acceptance is recorded below; physical-call, remote calendar and public distribution acceptance remain unqualified.

The [completed manual slice](archive/calendar_slice_20261020/index.md) now provides a development app with explicit calendar choice and a latest-call action. Its native acceptance used a synthetic source, actual LOCAL calendar storage and durable SQLite receipts. This is a foundation for parity, not an automatic logging or public release claim.

The [parity implementation](archive/parity_20261020/index.md) now passes the selected
API36 emulator requirements P01–P10, including automatic enable/pause/filtering,
durable recovery, historical import and explicit recovery/retention UI. Its
[handoff](archive/parity_20261020/handoff.md) preserves physical/cloud/release and
wider-platform gates; this is development acceptance, not production availability.

On2026-10-21 the user approved implementation of the sequenced future architecture,
with iOS last. The [approved sequence](future-architecture.md) creates successor
implementation tracks rather than overwriting archived research. Implementation
authority remains subject to the explicit native/signing/cloud/operational gates.
