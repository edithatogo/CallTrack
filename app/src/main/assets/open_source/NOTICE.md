# Source and qualification provenance

This repository's development direction is a GPL-3.0 fork of
[MarkoBL/AndroidCallLogSync](https://github.com/MarkoBL/AndroidCallLogSync), audited at
`aaa56443a294aa61bad48b620427e53f9521c5fe`.

The upstream source is preserved in an excluded reference checkout and adopted into
the root app workspace for Track 3. The new manual slice replaces the launcher,
disables legacy boot entry, removes network permission and adds local-provider
source/mapping/calendar/ledger adapters and tests. Preparation scripts
apply documented build-only changes to a separate copy and add our qualification
tests. Track6 translates active code to Kotlin, retains a Java bridge for nullable
calendar-label interoperability and removes unreachable inherited HTTP/UI code.
The upstream provenance remains here and in the retained reference; current asset replacement and source/notices packaging are recorded in
[ASSET_PROVENANCE.md](https://github.com/edithatogo/CallTrack/blob/main/ASSET_PROVENANCE.md) and
[the bundle procedure](https://github.com/edithatogo/CallTrack/blob/main/qualification/release/BUNDLE_README.txt). LICENSE contains
the GPL version 3 text. No original CallTrack APK implementation is incorporated.

Existing CallTrack APKs and extracted implementation remain private evidence. A
source licence for that original application has not been established.

Development APKs use a disposable qualification identity and local debug signing.
They are not public releases or replacements for the original developer's app.

Runtime dependency declarations and retained licence text are inventoried in
[third-party notices](THIRD_PARTY_NOTICES.md); build-only tool evidence remains
separate. The inherited launcher/store artwork and unused endpoint translations have been
removed. Replacement development artwork is original geometric vector source
under GPLv3. This does not select a permanent production trademark or release name.
Publication, signing and channel acceptance remain pending.

The checked-in Gradle wrapper bootstrap is a build tool under Apache-2.0; its
JAR matches the published Gradle 9.7.0 wrapper checksum and contains its licence.
Conservative 9.7.0 distribution licence and notice copies are retained in
`qualification/release/licences/Gradle-9.7.0-LICENSE.txt` and
`qualification/release/licences/Gradle-9.7.0-NOTICE.txt`. The older
`Gradle-wrapper-*` files remain as Gradle 7.0.2 reference evidence. The wrapper
is not an APK runtime library.

## Scoped Apache 2.0 option — 29 November 2026

The owner has additionally licensed the five original launcher/adaptive XML
resources identified in the source's LICENSING.md under Apache-2.0, retaining
GPL-3.0-only as an alternative. Source SPDX comments and ASSET_PROVENANCE.md record
the exact scope; the Apache text is included in the source LICENSES directory and
in the application's existing open_source/Apache-2.0.txt asset. Existing third-party
terms remain applicable. The complete application retains its current GPLv3
distribution basis while the whole-application provenance conversion is resolved.
