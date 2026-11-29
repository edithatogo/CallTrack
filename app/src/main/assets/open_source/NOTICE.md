# Source and qualification provenance

## Current project

The current project-authored CallTrack implementation is available under the
[Apache License, Version 2.0](Apache-2.0.txt). The owner authorised this transition
on 29 November 2026. The source archive's LICENSING.md defines the scope and
exceptions, and qualification/release/apache-transition-20261129.md records the
review. Third-party material retains its own terms. Earlier GPL grants and
historical versions are preserved.

The five original launcher/adaptive XML resources additionally retain their
GPL-3.0-only option; they are Apache-2.0 OR GPL-3.0-only.
The Google Material Symbols vectors remain third-party Apache-2.0 resources.
See the source archive's ASSET_PROVENANCE.md.

## Historical origin

This repository began as a GPLv3 development fork of
[MarkoBL/AndroidCallLogSync](https://github.com/MarkoBL/AndroidCallLogSync), audited at
`aaa56443a294aa61bad48b620427e53f9521c5fe`. Attribution to that upstream remains.
The retained [GPL text](GPL-3.0.txt) applies to historical upstream source and
earlier grants; it does not make the independent current implementation GPL-only.

Track 3 introduced independently authored local-provider source, mapping, calendar
and receipt/ledger adapters. Track 6 migrated owned code to Kotlin and removed
unreachable inherited HTTP/UI implementation. Later native screens and project
resources replaced the earlier endpoint interface and assets. The source
archive's MODIFICATIONS.md records these changes.

Existing historical CallTrack APKs and extracted implementation remain private
evidence. No implementation or artwork from those separate original APKs is
incorporated here.

## Dependencies and distribution

[Third-party notices](THIRD_PARTY_NOTICES.md), dependency licence texts and
retained copyright notices accompany this application.
The Gradle wrapper and build tools retain their own terms; they are not APK
runtime libraries.

Source archives identify their exact revision in SOURCE_REVISION.txt.
Existing signed or qualified candidates retain their recorded source/licence
evidence. This licence transition does not publish, sign or qualify a new binary,
or establish trademark rights. Consult the matching source archive's RELEASING.md
and qualification/release/BUNDLE_README.txt for the distribution record.
