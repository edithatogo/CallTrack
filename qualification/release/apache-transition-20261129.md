<!-- SPDX-License-Identifier: Apache-2.0 -->

# Current-source Apache transition — 29 November 2026

## Decision and scope

The repository owner instructed that CallTrack use Apache License 2.0.
This change applies that grant to current original project work and replaces
the root LICENSE with the complete Apache text. [LICENSING.md](../../LICENSING.md)
defines the scope and exceptions. Earlier GPL grants, historical source and
third-party terms remain available and are not relabelled.

The source review supports proceeding with the current independent implementation.
It found no concrete retained or adapted expressive upstream runtime code.
That conclusion combines manual source comparison, original introduction commits
and the repository's owned-code record; absence of identical blobs alone would
not establish it.

## Exact reviewed inputs

| Input | Revision and scope |
|---|---|
| CallTrack baseline | [092b6f105662eb15199d50dba75212aa640204b9](https://github.com/edithatogo/CallTrack/commit/092b6f105662eb15199d50dba75212aa640204b9), tree 2bc4d9ec17694f57182b91a19b3cabbf12e01705. All 74 tracked Java/Kotlin/protobuf files under app/src/main/java, app/src/main/kotlin and app/src/main/proto: one Java bridge, 72 Kotlin files and one proto. |
| Original upstream | [MarkoBL/AndroidCallLogSync at aaa56443a294aa61bad48b620427e53f9521c5fe](https://github.com/MarkoBL/AndroidCallLogSync/tree/aaa56443a294aa61bad48b620427e53f9521c5fe). All 14 Java classes, app/build configuration and English/German strings were inspected. |
| First independent slice | [e61e7eb00ed774ac6c64295fd1a2e2edcf4c79ad](https://github.com/edithatogo/CallTrack/commit/e61e7eb00ed774ac6c64295fd1a2e2edcf4c79ad): original AndroidCallLogSource, SliceEngine, CallEvent and SqliteLedger implementations. |
| Automatic delivery | [4ca32eeaeca8d42789e2fe929d2f007b37200f49](https://github.com/edithatogo/CallTrack/commit/4ca32eeaeca8d42789e2fe929d2f007b37200f49): original AutomaticDelivery implementation. |
| Ownership and migration record | [Track 6 decisions at the reviewed baseline](https://github.com/edithatogo/CallTrack/blob/092b6f105662eb15199d50dba75212aa640204b9/conductor/tracks/kotlin_20261020/decisions.md) identify existing mapping/identity and adapter code as project-owned. Git authorship agrees with the original introduction record; authorship alone is not treated as rights clearance. |
| Current resources and history | All 18 active XML files under app/src/main and app/src/community were read: 16 main resources, the main manifest and the community label. Current English/German core strings were compared with upstream; only the ordinary Settings/Einstellungen labels matched. [Asset provenance](../../ASSET_PROVENANCE.md), current editable XML and [modification notices](../../MODIFICATIONS.md). The October inventory remains dated evidence; it is not a current-file inventory. |
| Dependencies | [Runtime source inventory](runtime-sources.json), [root third-party notices](../../THIRD_PARTY_NOTICES.md) and [packaged notices](../../app/src/main/assets/open_source/THIRD_PARTY_NOTICES.md). Their licence terms and retained attribution are unchanged. |

This review does not grant rights over uninspected future contributions or
the original private CallTrack APK. The latter remains excluded from source
and archive inputs.

## Manual implementation comparison

All 14 upstream Java classes and the five original slice implementations below
were reviewed manually. All 74 active Java/Kotlin/proto files were loaded for the
supplemental lexical comparison described after the table.

The upstream implementation posts JSON call records to a configured HTTP endpoint.
It uses device/token/number settings, Gson-backed status history, preference
fragments and network-constrained workers. Those responsibilities and expression
differ from the current project's provider/calendar/receipt model.

| Reviewed original | Material differences from upstream |
|---|---|
| AndroidCallLogSource | Explicit projection and permission checks, ordered single-row selection, stable installation namespace and presentation-aware identity; not the upstream raw JSON and phone-normalisation loop. |
| SliceEngine | Calendar sink and durable per-source/per-destination receipts, fingerprints and reconciliation. Upstream has no corresponding calendar/receipt implementation. |
| CallEvent | Calendar-field mapping, time arithmetic, withheld-number handling, source markers and fingerprints; no corresponding upstream implementation. |
| SqliteLedger | Transactional source/calendar receipts, rather than upstream Gson/preferences status messages. |
| AutomaticDelivery | Generation-bound activation, bounded recovery batches and durable checkpoint/delivery handling; not a translation of upstream SyncWorker. |

A supplemental normalised text comparison of the 74 active files against the
14 upstream classes found no shared contiguous 16-token code spans after removal
of package/import declarations and comments. The only shared string literal with
at least ten content characters was the standard MIME type application/json.
This is a supporting textual check, not a substitute for the manual comparison
or an automated proof of copyright independence.

A common package namespace, Android APIs, ordinary platform idioms and Kotlin
translation do not themselves establish copied implementation. Conversely,
rewriting a header or changing syntax would not clear a derived implementation.

## Resource and configuration disposition

The five original launcher/adaptive resources receive an additional Apache option
and retain their earlier GPL option. Their explicit declarations now read
Apache-2.0 OR GPL-3.0-only. Google Material Symbols Back/chevron vectors remain
third-party Apache-2.0 material with their existing notices.

The current native themes replaced the earlier inherited theme configuration;
the historical October description is retained with a dated current-source
correction. Active project-authored strings, IDs and backup/extraction resources
fall within the owner's original-work grant.

The concrete residual inherited text identified in the active build configuration
was unused Android/Gradle template commentary. The change:

- Replaces the comments-only app/proguard-rules.pro with an original explanation;
  no active shrinking rule is added or removed.
- Removes inherited gradle.properties explanatory comments and the disabled
  example setting, preserving every active property.
- Replaces the generic build.gradle template comments, preserving executable
  declarations and task configuration.

Standard plugin/repository/module declarations remain ordinary build configuration.
No application behaviour, namespace, dependency version, permission, database
schema or provider contract changes in this transition.

## Notice and archive correspondence

Root LICENSE, LICENSES/Apache-2.0.txt and the already-packaged Apache text use the
same complete licence text, including its appendix. The previous root GPL text
is preserved verbatim as LICENSES/GPL-3.0.txt and remains in the APK notice assets.

README, CONTRIBUTING, root/packaged NOTICE, root/packaged THIRD_PARTY_NOTICES,
MODIFICATIONS, asset provenance and the bundle instructions describe the same
current licence scope. Existing dependency tables, copyright notices,
retained-index hashes, runtime-source records and dated qualification inventories
are not rewritten.

The existing source-bundle tool requires both GPL-3.0.txt and Apache-2.0.txt,
and checks packaged notice bytes against committed source. Keeping those files
preserves that contract and the historical record. Including a GPL text for
historical/optional grants does not apply GPL-only terms to unrelated current
original code.

The old signed candidate and earlier source/archive receipts belong to their
recorded revisions. This change does not qualify or relicense those artifacts
in place. A distributable new candidate requires a matching source archive,
APK notice check and the existing [release gates](../../RELEASING.md).

## Validation status and limits

The provenance comparison was a read-only source review. Structural review checks
the licence text, relative links, text integrity, unchanged XML after comment
removal and unchanged active build configuration. The PR records the reviewed
commit, independent findings and subsequent CI state.

After the execution environment recovered, repository-local Python 3.15.2 and
its runtime guard passed. All 272 host tests passed. Conductor validated 296
documents, 31 tracks and 25 synthetic scenarios. Pinned pre-commit hooks passed
for the changed files, and git diff whitespace validation passed.

An additional whole-repository hook run found pre-existing formatting issues
in unrelated dated records and retained third-party licence files. Its edits
were restored verbatim, preserving the recorded dependency hashes. The hook
configuration and CI gates were not changed.

The initial incorporation source
[6b569a1b7aa15056cd46e4cae80cab4d7021d8b9](https://github.com/edithatogo/CallTrack/commit/6b569a1b7aa15056cd46e4cae80cab4d7021d8b9)
subsequently passed all 13 required contexts, including
[build qualification](https://github.com/edithatogo/CallTrack/actions/runs/46269944064),
[strict Compose](https://github.com/edithatogo/CallTrack/actions/runs/46269943987)
and [hosted Android UI](https://github.com/edithatogo/CallTrack/actions/runs/46269943887).
The Python host suite remains synthetic/mocked harness evidence and does not
substitute for those native checks. No release binary was signed or published.

## Receiving-main reconciliation — 30 November 2026

The licence lane now integrates accepted main
[460c7304e5ca2144d63991f882736b48bdc90c30](https://github.com/edithatogo/CallTrack/commit/460c7304e5ca2144d63991f882736b48bdc90c30),
including the later notes, annotation portability, callback and routing work.
The [product checkpoint](../../conductor/product-roadmap-android17.md#implementation-checkpoint)
retains their own source-specific acceptance. The earlier 74-file comparison
above remains bound to its stated baseline; it is not relabelled as an audit
of all files added later.

The 35 new Kotlin files in those increments declare Apache-2.0; their eight new
English/German string resources are project-authored controls. This integration
preserves those implementations and the owner's current-original-work grant.
Third-party terms, retained legal bytes and provenance inventories remain intact.
The licence lane adds no runtime feature or dependency to that receiving source.

The refreshed combined tree requires its own normal protected checks and review.
Earlier successful feature or licence runs do not qualify it automatically.
