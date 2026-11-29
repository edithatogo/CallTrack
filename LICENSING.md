<!-- SPDX-License-Identifier: Apache-2.0 -->

# Licensing scope and the Apache 2.0 transition

## Current distribution basis

CallTrack originated as a development fork of
[AndroidCallLogSync at aaa56443a294aa61bad48b620427e53f9521c5fe](https://github.com/MarkoBL/AndroidCallLogSync/tree/aaa56443a294aa61bad48b620427e53f9521c5fe).
The combined application currently retains the GPLv3 distribution basis recorded
in [LICENSE](LICENSE), [NOTICE.md](NOTICE.md) and [MODIFICATIONS.md](MODIFICATIONS.md).
This revision does not represent the complete application as Apache-only.

On 29 November 2026 the owner requested Apache License 2.0. The changes below
apply that instruction to specifically identified original material and provide
the [complete Apache-2.0 text](LICENSES/Apache-2.0.txt). They do not grant rights
over another copyright holder's material. Earlier GPL grants and dated source
evidence are preserved.

## Material with an explicit Apache option

| Material | Current scope and evidence |
|---|---|
| This licensing guide and [the new product review](conductor/product-review-20261129.md) | New independently authored documents, explicitly marked Apache-2.0. Existing documents that link them retain their existing terms. |
| Five original launcher resources listed below | The owner's instruction grants Apache-2.0 as an additional option, expressed as Apache-2.0 OR GPL-3.0-only. Original-work provenance is recorded in [ASSET_PROVENANCE.md](ASSET_PROVENANCE.md) and source comments. This change alters licence comments only. |
| Files already carrying an Apache-2.0 SPDX declaration | Retain their declared per-file terms. Examples include [CallJournal.kt](app/src/main/kotlin/com/markobl/calllogsync/slice/CallJournal.kt), [CallJournalExport.kt](app/src/main/kotlin/com/markobl/calllogsync/slice/CallJournalExport.kt), [CallTrackRoute.kt](app/src/main/kotlin/com/markobl/calllogsync/slice/CallTrackRoute.kt) and [the settings proto](app/src/main/proto/calltrack_settings.proto). A declaration is not an independent provenance certificate. |
| Third-party Material vector resources, Gradle wrapper and dependencies | Keep their own licence and attribution. They are not project-owned material; see [third-party notices](THIRD_PARTY_NOTICES.md). |

The additional launcher-resource grant applies exactly to:

- [ic_launcher_background.xml](app/src/main/res/drawable/ic_launcher_background.xml)
- [ic_launcher_foreground.xml](app/src/main/res/drawable/ic_launcher_foreground.xml)
- [ic_launcher_monochrome.xml](app/src/main/res/drawable/ic_launcher_monochrome.xml)
- [ic_launcher.xml](app/src/main/res/mipmap-anydpi/ic_launcher.xml)
- [ic_launcher_round.xml](app/src/main/res/mipmap-anydpi/ic_launcher_round.xml)

No grant is inferred for an unmarked file merely because it is in this repository,
has the same package name, was translated to Kotlin, or differs from the upstream
blob. Conversely, a historical GPL notice is not proof that a current file still
contains protected upstream expression.

## Remaining whole-application conversion

Owner: [Track 5 release and source licensing](conductor/tracks/release_20261020/index.md),
with [Track 6 source migration](conductor/tracks/kotlin_20261020/index.md). This is
a bounded prerequisite to an Apache-only application release, not a new product
track or a request to repeat the owner's already-given instruction.

Baseline reviewed: [092b6f105662eb15199d50dba75212aa640204b9](https://github.com/edithatogo/CallTrack/commit/092b6f105662eb15199d50dba75212aa640204b9).

| Source category | Required disposition before the complete switch |
|---|---|
| Earlier unmarked slice code and build scripts | Trace introduction/adaptation against the pinned upstream; identify original project work, standard templates and any retained protected expression. Record the basis per file/category, not just a changed-line percentage. |
| Newer explicitly Apache-marked code | Confirm provenance and retain existing notices. Do not treat the header alone as clearance of dependencies or copied content. |
| Retained upstream configuration/template material | Resolve the origin and actual relevance. Remove unused material or replace independently where justified; do not treat all boilerplate as a proven substantial GPL component. |
| Third-party assets, wrapper and runtime libraries | Account for each licence/notice and keep its terms; the project licence does not replace them. |
| Historical GPL snapshots and research evidence | Preserve original licences and dates. Identify what is excluded from the new releasable snapshot without rewriting history or mislabelling archived source. |
| Final application and source archive | Independently review the exact resulting tree; reconcile root and packaged notices, source archive contents and release identity. Only then replace the combined-app licence and qualify the new candidate. |

Where protected GPL-derived expression remains, the receiving record must include
permission from the relevant rights holders or an independently authored
replacement. No upstream permission grant was found in the notices, contributor
guide and licence-related records reviewed for this change. That observation is
limited to the inspected evidence; it does not assert that no separate agreement
exists.

The dated October asset inventory is historical. Current native themes and source
have changed since then; do not use that inventory alone to claim current inherited
runtime content. The review found no unchanged substantial upstream Java
implementation in the active tree, but absence of identical blobs does not establish
absence of derivation.

## Primary licensing references

The [Apache Software Foundation's compatibility explanation](https://www.apache.org/licenses/GPL-compatibility)
permits Apache-licensed material in a compatible GPLv3 combination; it does not
supply permission to remove another author's GPL conditions.
[GPLv3 section 5](https://www.gnu.org/licenses/gpl-3.0.en.html#section5)
and [the GNU licensing FAQ](https://www.gnu.org/licenses/gpl-faq.html#GPLIncompatibleLibs)
describe the relevant combination and copyright-holder authority.
[Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) defines its grants and
notice obligations.

This scope record neither adds restrictions to those licences nor substitutes
for a missing rights grant. The archived GPL versions remain available on their
original terms.
