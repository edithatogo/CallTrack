<!-- SPDX-License-Identifier: Apache-2.0 -->

# Apache 2.0 licensing scope

## Current project licence

The original CallTrack implementation, tests, scripts, documentation and
project-authored resources in this revision are available under the
[Apache License, Version 2.0](LICENSE), unless a file or the exceptions below
state otherwise. The repository owner authorised this transition on
29 November 2026. It applies to original project work, including previously
unmarked original files; it does not grant rights over another author's work.

The [transition review](qualification/release/apache-transition-20261129.md)
records the source comparison, original-code evidence and notice reconciliation
supporting this change. [NOTICE.md](NOTICE.md) retains the project's origin.
The complete Apache text is also in [LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt)
and the [packaged notices](app/src/main/assets/open_source/Apache-2.0.txt).

## Scope and exceptions

| Material | Terms and disposition |
|---|---|
| Current original application, tests, build/qualification scripts and documentation | Apache-2.0 under the owner's instruction. Existing Apache SPDX headers remain; unmarked original project files use the root licence. The transition review distinguishes current independent implementation from the project's earlier GPL fork. |
| Five original launcher/adaptive XML resources listed below | Apache-2.0 OR GPL-3.0-only. The additional Apache option preserves their explicit earlier GPL grant. Their functional XML is unchanged. |
| Google Material Symbols vectors, Gradle wrapper and runtime/build dependencies | Their original licences, copyright and notice requirements remain. They are not project-authored assets. See [third-party notices](THIRD_PARTY_NOTICES.md). |
| Historical upstream source, earlier Git snapshots, imported reference material and third-party excerpts | Retain their original terms. This revision does not relicense Git history or third-party works. The retained [GPLv3 text](LICENSES/GPL-3.0.txt) and [modification record](MODIFICATIONS.md) document that history. |
| Dated qualification records, inventories and signed candidates | Continue to describe their recorded source revisions. A new licence decision does not revise an earlier receipt, qualify a new binary or change a published candidate's provenance. |

The additional launcher-resource grant applies to:

- [ic_launcher_background.xml](app/src/main/res/drawable/ic_launcher_background.xml)
- [ic_launcher_foreground.xml](app/src/main/res/drawable/ic_launcher_foreground.xml)
- [ic_launcher_monochrome.xml](app/src/main/res/drawable/ic_launcher_monochrome.xml)
- [ic_launcher.xml](app/src/main/res/mipmap-anydpi/ic_launcher.xml)
- [ic_launcher_round.xml](app/src/main/res/mipmap-anydpi/ic_launcher_round.xml)

Earlier GPL grants remain available for versions or material already supplied
under those terms. The Apache option does not withdraw those grants.
An unchanged historical licence description is not a declaration that the
current independent application remains GPL-only.

## Provenance and future changes

CallTrack began with
[AndroidCallLogSync at aaa56443a294aa61bad48b620427e53f9521c5fe](https://github.com/MarkoBL/AndroidCallLogSync/tree/aaa56443a294aa61bad48b620427e53f9521c5fe).
The reviewed current application uses independently authored calendar, journal,
identity, receipt and recovery implementations. The bounded review found no
retained or adapted expressive upstream runtime implementation in that current
source. Inherited unused template comments were removed without changing build
settings. The [review](qualification/release/apache-transition-20261129.md)
states the method, exact baseline and limits; it does not rely on a changed-line
percentage, a package rename or a Kotlin translation as proof of ownership.

Preserve the attribution and terms of any future third-party contribution.
Do not copy GPL-only comparator implementation into an Apache-distributed
application without a compatible grant or a different distribution decision.
Using separately installed calendar or backup applications does not import
their source into CallTrack.

## Distribution

Root and APK notices describe the same current project licence. The release
bundle retains Apache, historical GPL, dependency licences and required notices;
including the historical GPL text does not put the independent current application
under GPL-only terms. A new APK/source pair must be built and checked from this
revision before distribution. Existing [release gates](RELEASING.md), source
correspondence and dependency audit requirements still apply.

The [Apache licence](https://www.apache.org/licenses/LICENSE-2.0),
[Apache Software Foundation compatibility guidance](https://www.apache.org/licenses/GPL-compatibility)
and [GNU licensing FAQ](https://www.gnu.org/licenses/gpl-faq.html)
explain the respective grants and compatibility. This guide adds no restrictions
to those licences and supplies no missing third-party permission.
