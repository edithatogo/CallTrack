# Modification notices

This project began as a modified GPLv3 fork of MarkoBL/AndroidCallLogSync at
`aaa56443a294aa61bad48b620427e53f9521c5fe`. It is not the upstream application or
an official version of the historical CallTrack app. Upstream attribution is
preserved in [NOTICE.md](NOTICE.md); the historical licence text is retained in
[LICENSES/GPL-3.0.txt](LICENSES/GPL-3.0.txt). The current original implementation
uses [Apache-2.0](LICENSE), within the scope of [LICENSING.md](LICENSING.md).

Project modifications on2026-10-20 through2026-10-22 include the modern build,
local calendar adapters, manual/automatic/import/recovery controls, durable ledgers,
privacy exclusions, tests and Kotlin migration. Inherited endpoint/HTTP/UI code
has been removed. Source history and the Conductor evidence retain change details.

On2026-10-22 the uncertain inherited launcher/store artwork was removed, original
vector artwork substituted, unused inherited endpoint strings removed and the
development launcher label made explicit. Project-authored German translations
remain. Licence/notices assets and a source-bundle preparation/verification script
were added. Application ID, version, schemas, identities, receipt semantics and
provider/scheduling behaviour were not changed by this asset replacement.

These notices document modifications; they do not assert authorship of upstream
code or permission to use third-party trademarks. The exact candidate source
revision is recorded in the generated bundle's SOURCE_REVISION.txt.

## Apache transition — 29 November 2026

The owner authorised Apache 2.0 for current original project work. The
[source review](qualification/release/apache-transition-20261129.md) compared
the active application and original slice implementations with the pinned
upstream; it found no retained or adapted expressive upstream runtime code.
Unused inherited template comments were removed without changing build settings.
Root and packaged notices now describe the Apache grant, preserve third-party
attribution and keep historical GPL material on its existing terms.
Five original launcher/adaptive resources also preserve their GPL option.

This change does not rewrite earlier Git snapshots, alter runtime behaviour,
qualify an APK or modify the evidence attached to an earlier signed candidate.
