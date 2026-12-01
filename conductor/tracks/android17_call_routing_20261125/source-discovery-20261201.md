# Track 23 — source-discovery failure handling

## Receiving source and ownership

Rechecked on 1 December 2026. Main is
`4d964fe16eb4fd29a174169e27fb08bff374ae8f`. This independent branch starts at that
commit; it does not stack or copy the source-attribution change in
[PR #183](https://github.com/edithatogo/CallTrack/pull/183).

PR #183 remains open, draft and unmerged at
`ac0cd4f6acc433afb48b30c70379e0271767379b`. Its current-head Strict Compose,
hosted Android UI acceptance, build qualification, privacy, fuzzing, security
and Scorecard workflows completed successfully. Offline AI security was still
queued at readback. Those results belong to that source, not this increment.

Open-PR file inventories were checked before implementation. Track 31's
PR #184 owns policy qualification, and Track 32's PR #186 owns its launcher and
frontier work. Neither changes `AndroidCallSources.kt`. The home, journal,
analytics, callback, Kotlin, release and security PRs are also disjoint from this
increment's adapter and test. PR #183 changes `AndroidCallLogSource.kt`, its own
test and Track 23's plan; this branch leaves those files untouched.

The diff is limited to `AndroidCallSources.kt`, the new
`CallSourceDiscoveryTest.kt` and this handoff. No shared registry/index, policy,
trigger, UI, dependency, CI, database schema, release or signing changes are
part of this increment. The single integrator owns receiving and merging.

## Failure contract and decision

Discovery combines four independent signals: installed common candidates,
callback-advertising candidates, successfully read attributed shared history,
and saved configured package identities. Only a completed successful discovery
query of attributed history can set `observed=true`. That bounded query does not
establish complete historical coverage. Installation, callback advertising,
labels and saved configuration do not prove shared history or automatic delivery.

The existing history-read boundary already converts runtime failures into an
empty observed set. Denied permission must stop before the query. A null
cursor, query exception or interrupted cursor must not publish partial
observations; returned cursors must close. Each refresh must recompute observed
status, including after failure and recovery.

An optional callback-catalog failure must not prevent independent sources from
being discovered. Unavailable package metadata must not abort unrelated
packages: retain the exact package-name label only for a configured or observed
source; omit an unresolved common/callback-only candidate. Preserve distinct
package identities even when labels match, and deduplicate repeated instances
of the same package. The carrier sentinel remains outside the app list.

Focused synthetic tests exercise these boundaries through the actual source
adapter, a Robolectric package-manager shadow and a fake CallLog provider. The
provider accepts only the unified attributed-history URI, component-only
projection and existing requested query bound. Writes to either the synthetic
call or calendar provider fail the test. These fixtures contain no user data.

The unchanged production source passed seven of the nine focused tests. The two
remaining cases failed because the injected callback-catalog and package-metadata
`IllegalStateException`s escaped `AndroidCallSources.apps`. Both existing callers
then take their screen-load failure paths instead of receiving the independently
available sources.

The fix adds a local runtime-exception boundary around callback discovery and
treats unavailable package metadata like the existing missing-package case.
The original history boundary remains unchanged. Metadata failure returns a
package-name label only for configured or observed sources; an unresolved
common/callback-only candidate is still omitted. No new discovery abstraction,
dependency, observation inference or routing authority is introduced.

## Validation record

| Check actually executed | Result |
| --- | --- |
| Focused suite against unchanged main adapter | 9 executed: 7 passed, 2 expected failures at the two optional package-manager boundaries; zero skipped. |
| Same unchanged focused test against the fix | 9 passed, zero failures/errors/skips. |
| Existing preservation contracts in the same Gradle invocation | 60 passed: `SliceTest` 17, `DurableDeliveryTest` 19, `PagedCallsTest` 8, `ScanDeliveryTest` 6, `ActivationControlTest` 4 and `AutomaticDeliveryTest` 6. |
| Normal repository static gates | `detekt` (including `detektCore`, `ktfmtCheck` and `ktlintCheck`) and `:app:lintDebug` passed with unchanged rules and verification settings. |
| Source binding | All 314 source/build inputs matched each run's isolated copy and remained unchanged during execution. The only input difference between the valid red and green runs was `AndroidCallSources.kt`; the test bytes were identical. |
| Python runtime guard | Repository-local CPython 3.15.2 passed. |
| Declared pre-push gates | 275 host regressions, Conductor integrity and all applicable hooks passed. Conductor reported 303 documents, 32 tracks and 25 synthetic scenarios. Device-looking host-test output comes from mocked command fixtures, not device execution. |
| Independent source/test review | No material issue found in the final diff; review was read-only and is not hosted approval. |

These are actual `:app:testDebugUnitTest` results using the repository's normal
Gradle pipeline: Gradle 9.9.3, Temurin 25.0.5.1+2, Kotlin 2.4.21, Android SDK
37.1 for compilation and Robolectric 4.18.1/API 37 for simulation. The build
generated real resources, R, protobuf and dependency-injection classes and
compiled the real app and tests. No application/framework replacement stubs or
pre-existing app classes were supplied. Gradle reused its own source-matched
outputs between invocations. Dependency verification and normal Conscrypt
configuration remained enabled.

The workspace's small disk required an owned build copy and separate writable
Gradle home outside the checkout. Other lanes' SDK/dependency artifacts were
copied read-only. A single worker, a 1 GiB task-local Gradle heap and in-process
Kotlin compilation allowed the build to complete without repository changes.
The existing missing-platform-tools warning was left visible; no device tool,
emulator or signed artifact was used.

Two preliminary attempts are retained separately. The first daemon stopped
before assertions, so it established no test result. The next attempt exposed
a fixture URI assertion that removed `include_voip_calls` from only the actual
side of its comparison. That assertion was corrected before the valid paired
runs above. Neither preliminary failure is counted as a product defect.

### Exact source and evidence identities

| Item | SHA-256 |
| --- | --- |
| Original `AndroidCallSources.kt` | `518e319f330e79bd29e7c66c84814d58b7f399fdb71d85b34c63ad30ffdc45a0` |
| Fixed `AndroidCallSources.kt` | `8972ef8dae79c88ca68f73240d5e78a5f37b748b166d45a7bc432ca286bcdb5c` |
| Unchanged red/green `CallSourceDiscoveryTest.kt` | `8d87c8540cf546d7d6a5d2118498bff84ca265460aa29e6d118d71e9cb13d72b` |
| Valid red Gradle log | `0ec74d24c106e3f2b994c37cc9297565ba235d541935dd75ab52b72a12da97f8` |
| Valid red discovery JUnit XML | `5305a4c436f60f44e051809bb4df405427fd0711820dd8450159c60f19c84cf2` |
| Green Gradle log, all seven selectors | `7739724ee7e3a91b7ddcbbe84bd1404e54fec1d3d892065f7c4b84f325ff4469` |
| Green discovery JUnit XML | `b932ed7cd0b6bee8c8ba11a1dceb6f1003e35264f914b863cf67fc86a0a36544` |
| Red source/tool/command receipt | `5202fd2b2ca1d092a18170f25f86e57f051dba8c2250c3bf9e38b074590e04bf` |
| Green source/tool/command receipt | `5a7230ca5f9d22774a55a7b5faf143b3ce543c38607bea87fc6de08b502e3a4a` |
| Static-gate Gradle log | `c70fb1bfd9c4afc25efc38154892a9fbd6d0ba3e3fc44ca692c6f069fc53a349` |
| Static-gate source/tool/command receipt | `bf85c871f84742422296b90ac2f9fcc12d65aa95c02cf86e3832f03e0fc56682` |

The original command receipts, logs and per-class XML are retained under the
task's `tooling23/discovery-gradle` evidence directory. The checked-in tests and
normal selectors below reproduce the contract without that scratch runner.

## Receiving checks and qualification boundaries

On the repository-qualified Android toolchain, reproduce the focused check:

```sh
./gradlew --no-daemon --console=plain :app:testDebugUnitTest \
  --tests com.markobl.calllogsync.slice.CallSourceDiscoveryTest

./gradlew --no-daemon --console=plain detekt :app:lintDebug
```

The green run also selected these existing classes in the same invocation:

```sh
./gradlew --no-daemon --console=plain --max-workers=1 \
  '-Dorg.gradle.jvmargs=-Xmx1024m -Dfile.encoding=UTF-8' \
  -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest \
  --tests com.markobl.calllogsync.slice.CallSourceDiscoveryTest \
  --tests com.markobl.calllogsync.slice.SliceTest \
  --tests com.markobl.calllogsync.slice.DurableDeliveryTest \
  --tests com.markobl.calllogsync.slice.PagedCallsTest \
  --tests com.markobl.calllogsync.slice.ScanDeliveryTest \
  --tests com.markobl.calllogsync.slice.ActivationControlTest \
  --tests com.markobl.calllogsync.slice.AutomaticDeliveryTest
```

When receiving this increment together with PR #183, run both
`CallSourceDiscoveryTest` and `CallSourceAttributionTest` on the combined tree.
Keep the ordinary static, privacy/security, build, accessibility, per-calendar
identity, duplicate protection, edited-event and recovery checks. No result
here waives native accessibility, preserving migration or process-recovery
acceptance.

| Evidence layer | Scope of this increment | Still required separately |
| --- | --- | --- |
| Simulated | Synthetic package metadata and shared-history cursors exercise discovery and its failure boundaries. | Exact published-head repository checks and receiving-tree integration. |
| Local provider | No new Android device or Calendar Provider execution. Existing source-bound fixtures retain their original scope. | Source-matched native provider and UI acceptance on an owned, empty qualification emulator. |
| Named physical provider | No real app call, phone, signed-in emulator, private history or account was accessed. | The deferred physical-provider retest and named-app automatic-delivery qualification. |
| Remote cloud | No account, sync setting or cloud event was accessed or changed. | Independent Outlook cloud readback for each explicitly authorized destination. |

Outlook cloud and physical-provider qualification remain independently open.
Source discovery cannot establish either outcome. No real calls, calendar
events, messages, sync changes or merge are authorized by this handoff.
