# Source and qualification provenance

## Current project

The current project-authored CallTrack implementation is available under the Apache License,
Version 2.0 in [LICENSE](LICENSE). The owner authorised this transition on
29 November 2026. [LICENSING.md](LICENSING.md) defines the scope and exceptions;
[the source review](qualification/release/apache-transition-20261129.md) records
the evidence. Third-party material retains its own terms. Earlier GPL grants
and historical versions are preserved.

The five original launcher/adaptive XML resources additionally retain their
GPL-3.0-only option; they are now Apache-2.0 OR GPL-3.0-only.
The Google Material Symbols vectors remain third-party Apache-2.0 resources.
See [asset provenance](ASSET_PROVENANCE.md).

## Historical origin

This repository began as a GPLv3 development fork of
[MarkoBL/AndroidCallLogSync](https://github.com/MarkoBL/AndroidCallLogSync), audited at
`aaa56443a294aa61bad48b620427e53f9521c5fe`. Attribution to that upstream remains.
The retained [GPL text](LICENSES/GPL-3.0.txt) applies to the historical upstream
source and earlier grants; the new root licence does not relicense that history.

Track 3 introduced independently authored local-provider source, mapping, calendar
and receipt/ledger adapters. Track 6 migrated owned code to Kotlin and removed
unreachable inherited HTTP/UI implementation. Later native screens and project
resources replaced the earlier endpoint interface and assets.
[MODIFICATIONS.md](MODIFICATIONS.md) records these changes.

Existing historical CallTrack APKs and extracted implementation remain private
evidence. A source licence for that separate original application has not been
established; no implementation or artwork from those APKs is incorporated here.

## Dependencies and distribution

Runtime dependency declarations, licence texts and retained attribution are
listed in [third-party notices](THIRD_PARTY_NOTICES.md). Build-only tool evidence
is separate. Preserve those licences and notices when distributing the project.

The checked-in Gradle wrapper is a build tool under Apache-2.0; its JAR contains
its licence. The distribution and checksum are pinned in
`gradle/wrapper/gradle-wrapper.properties`. Earlier Gradle 9.7.0 and 7.0.2
licence/notice copies remain as dated qualification evidence. The wrapper is not
an APK runtime library.

The [bundle procedure](qualification/release/BUNDLE_README.txt) binds source and
packaged notices to a new candidate. Existing signed or qualified candidates
retain their recorded source/licence evidence. This transition does not publish,
sign or qualify a new binary, or establish trademark rights.
See [RELEASING.md](RELEASING.md) for the selected identity and acceptance gates.
