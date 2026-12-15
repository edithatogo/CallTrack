# Runtime third-party notices — development candidate

The original current application source uses [Apache-2.0](Apache-2.0.txt).
[NOTICE.md](NOTICE.md) records scope, upstream attribution and the retained
historical [GPL text](GPL-3.0.txt). Dependencies retain their own terms, including
[Apache-2.0](Apache-2.0.txt) and [Protobuf BSD-3-Clause](Protobuf-BSD-3-Clause.txt).

This inventory accompanies the exact-source candidate bundle; it does not
authorise publication or assert permanent trademark rights. Published source
archives, retained copyright headers and all discovered binary/source licence and
notice documents accompany the bundle. A clean app rebuild uses the pinned
prebuilt dependencies; rebuilding every dependency from its upstream repository
is a separate unqualified scope. Exact runtime binary and published source/POM
hashes are recorded in the runtime source inventory; a matching canonical
binary audit remains a separate release prerequisite. Listenablefuture 1.0
has no direct POM licence declaration; its parent POM and published source
header supply the Apache 2.0 evidence.

Build-only dependency licences are recorded separately in the Track5 tool audit;
those tools are not included as application runtime libraries. Do not bundle SDK,
JDK or Gradle distributions with an app/source release by default.

The Back and chevron drawables use Google Material Symbols Outlined under
Apache-2.0. Compose applies the theme tint to their original paths.
[Material Symbols source](https://github.com/google/material-design-icons/tree/10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7/symbols/android)

The AndroidX WorkManager 2.12.0 runtime is locally patched under Apache-2.0.
See workmanager-fork/provenance.json, source.patch and the matching workmanager-source
module. The table lists external Maven artifacts separately from this project build.
Glance and DataStore bundle relocated Protobuf under the accompanying BSD licence.

The Dagger lint bundle uses the official release commit archive for corresponding
source. The published JSR-330 source headers record the Apache-2.0 licence of
`javax.inject`.
The APK and the published source archive retain Jakarta Inject's
original `META-INF/NOTICE.md`.

Nimbus JOSE+JWT includes work by Connect2id Ltd. and contains relocated copies of
Gson (copyright Google Inc.) and JCIP annotations (copyright 2013 Stephen Connolly).
All three use [Apache-2.0](Apache-2.0.txt). The corresponding sources retain their
original copyright headers and are included in the source bundle.

| Runtime coordinate | Licence declaration |
|---|---|
| androidx.activity:activity-compose:1.13.0 | Apache-2.0 |
| androidx.activity:activity-ktx:1.13.0 | Apache-2.0 |
| androidx.activity:activity:1.13.0 | Apache-2.0 |
| androidx.annotation:annotation-experimental:1.5.1 | Apache-2.0 |
| androidx.annotation:annotation-jvm:1.10.0 | Apache-2.0 |
| androidx.arch.core:core-common:2.2.0 | Apache-2.0 |
| androidx.arch.core:core-runtime:2.2.0 | Apache-2.0 |
| androidx.autofill:autofill:1.0.0 | Apache-2.0 |
| androidx.collection:collection-jvm:1.6.0 | Apache-2.0 |
| androidx.collection:collection-ktx:1.6.0 | Apache-2.0 |
| androidx.compose.animation:animation-android:1.13.1 | Apache-2.0 |
| androidx.compose.animation:animation-core-android:1.13.1 | Apache-2.0 |
| androidx.compose.foundation:foundation-android:1.13.1 | Apache-2.0 |
| androidx.compose.foundation:foundation-layout-android:1.13.1 | Apache-2.0 |
| androidx.compose.material3.adaptive:adaptive-android:1.3.0 | Apache-2.0 |
| androidx.compose.material3.adaptive:adaptive-layout-android:1.3.0 | Apache-2.0 |
| androidx.compose.material3.adaptive:adaptive-navigation-android:1.3.0 | Apache-2.0 |
| androidx.compose.material3.adaptive:adaptive-navigation3-android:1.3.0 | Apache-2.0 |
| androidx.compose.material3:material3-android:1.5.0 | Apache-2.0 |
| androidx.compose.material3:material3-ripple-android:1.5.0 | Apache-2.0 |
| androidx.compose.material:material-ripple-android:1.13.1 | Apache-2.0 |
| androidx.compose.runtime:runtime-android:1.13.1 | Apache-2.0 |
| androidx.compose.runtime:runtime-annotation-android:1.13.1 | Apache-2.0 |
| androidx.compose.runtime:runtime-retain-android:1.13.1 | Apache-2.0 |
| androidx.compose.runtime:runtime-saveable-android:1.13.1 | Apache-2.0 |
| androidx.compose.ui:ui-android:1.13.1 | Apache-2.0 |
| androidx.compose.ui:ui-geometry-android:1.13.1 | Apache-2.0 |
| androidx.compose.ui:ui-graphics-android:1.13.1 | Apache-2.0 |
| androidx.compose.ui:ui-text-android:1.13.1 | Apache-2.0 |
| androidx.compose.ui:ui-unit-android:1.13.1 | Apache-2.0 |
| androidx.compose.ui:ui-util-android:1.13.1 | Apache-2.0 |
| androidx.concurrent:concurrent-futures-ktx:1.1.0 | Apache-2.0 |
| androidx.concurrent:concurrent-futures:1.1.0 | Apache-2.0 |
| androidx.core:core-ktx:1.19.0 | Apache-2.0 |
| androidx.core:core-remoteviews:1.1.0 | Apache-2.0 |
| androidx.core:core-viewtree:1.0.0 | Apache-2.0 |
| androidx.core:core:1.19.0 | Apache-2.0 |
| androidx.customview:customview-poolingcontainer:1.0.0 | Apache-2.0 |
| androidx.customview:customview:1.0.0 | Apache-2.0 |
| androidx.datastore:datastore-android:1.3.0 | Apache-2.0 |
| androidx.datastore:datastore-core-android:1.3.0 | Apache-2.0 |
| androidx.datastore:datastore-core-okio-jvm:1.3.0 | Apache-2.0 |
| androidx.datastore:datastore-preferences-android:1.3.0 | Apache-2.0 |
| androidx.datastore:datastore-preferences-core-android:1.3.0 | Apache-2.0 |
| androidx.datastore:datastore-preferences-external-protobuf:1.3.0 | BSD-3-Clause |
| androidx.datastore:datastore-preferences-proto:1.3.0 | Apache-2.0 |
| androidx.emoji2:emoji2:1.7.0 | Apache-2.0 |
| androidx.fragment:fragment:1.5.4 | Apache-2.0 |
| androidx.glance:glance-appwidget-external-protobuf:1.2.0 | BSD-3-Clause |
| androidx.glance:glance-appwidget-proto:1.2.0 | Apache-2.0 |
| androidx.glance:glance-appwidget:1.2.0 | Apache-2.0 |
| androidx.glance:glance:1.2.0 | Apache-2.0 |
| androidx.graphics:graphics-path:1.1.0 | Apache-2.0 |
| androidx.graphics:graphics-shapes-android:1.0.1 | Apache-2.0 |
| androidx.hilt:hilt-lifecycle-viewmodel-compose:1.4.0 | Apache-2.0 |
| androidx.hilt:hilt-lifecycle-viewmodel:1.4.0 | Apache-2.0 |
| androidx.interpolator:interpolator:1.0.0 | Apache-2.0 |
| androidx.lifecycle:lifecycle-common-java8:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-common-jvm:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-livedata-core-ktx:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-livedata-core:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-livedata:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-process:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-runtime-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-runtime-compose-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-runtime-ktx-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-service:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-viewmodel-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-viewmodel-compose-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-viewmodel-navigation3-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-viewmodel-savedstate-android:2.11.1 | Apache-2.0 |
| androidx.lifecycle:lifecycle-viewmodel:2.11.1 | Apache-2.0 |
| androidx.loader:loader:1.0.0 | Apache-2.0 |
| androidx.navigation3:navigation3-runtime-android:1.2.2 | Apache-2.0 |
| androidx.navigation3:navigation3-ui-android:1.2.2 | Apache-2.0 |
| androidx.navigationevent:navigationevent-android:1.1.1 | Apache-2.0 |
| androidx.navigationevent:navigationevent-compose-android:1.1.1 | Apache-2.0 |
| androidx.profileinstaller:profileinstaller:1.4.0 | Apache-2.0 |
| androidx.room3:room3-common-jvm:3.0.3 | Apache-2.0 |
| androidx.room3:room3-runtime-android:3.0.3 | Apache-2.0 |
| androidx.room:room-common-jvm:2.8.5 | Apache-2.0 |
| androidx.room:room-runtime-android:2.8.5 | Apache-2.0 |
| androidx.savedstate:savedstate-android:1.5.0 | Apache-2.0 |
| androidx.savedstate:savedstate-compose-android:1.5.0 | Apache-2.0 |
| androidx.savedstate:savedstate-ktx:1.5.0 | Apache-2.0 |
| androidx.sqlite:sqlite-android:2.7.1 | Apache-2.0 |
| androidx.sqlite:sqlite-async-android:2.7.1 | Apache-2.0 |
| androidx.sqlite:sqlite-framework-android:2.7.1 | Apache-2.0 |
| androidx.startup:startup-runtime:1.1.1 | Apache-2.0 |
| androidx.tracing:tracing-android:2.0.5 | Apache-2.0 |
| androidx.tracing:tracing-ktx:2.0.5 | Apache-2.0 |
| androidx.versionedparcelable:versionedparcelable:1.1.1 | Apache-2.0 |
| androidx.viewpager:viewpager:1.0.0 | Apache-2.0 |
| androidx.window:window-core-android:1.5.1 | Apache-2.0 |
| androidx.window:window:1.5.1 | Apache-2.0 |
| androidx.work:work-runtime-ktx:2.12.0 | Apache-2.0 |
| com.google.code.findbugs:jsr305:3.0.2 | Apache-2.0 |
| com.google.dagger:dagger-lint-aar:2.61 | Apache-2.0 |
| com.google.dagger:dagger:2.61 | Apache-2.0 |
| com.google.dagger:hilt-android:2.61 | Apache-2.0 |
| com.google.dagger:hilt-core:2.61 | Apache-2.0 |
| com.google.guava:listenablefuture:1.0 | Apache-2.0 (parent POM and source header) |
| com.google.protobuf:protobuf-javalite:4.37.0 | BSD-3-Clause |
| com.nimbusds:nimbus-jose-jwt:10.11.1 | Apache-2.0 |
| com.squareup.okio:okio-jvm:3.17.0 | Apache-2.0 |
| jakarta.inject:jakarta.inject-api:2.0.1 | Apache-2.0 |
| javax.inject:javax.inject:1 | Apache-2.0 |
| org.jetbrains.kotlin:kotlin-stdlib:2.5.0 | Apache-2.0 |
| org.jetbrains.kotlinx:atomicfu-jvm:0.28.0 | Apache-2.0 |
| org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0 | Apache-2.0 |
| org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.9.0 | Apache-2.0 |
| org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.7.3 | Apache-2.0 |
| org.jetbrains:annotations:23.0.0 | Apache-2.0 |
| org.jspecify:jspecify:1.0.0 | Apache-2.0 |

## Modified project and assets

The original current implementation uses Apache-2.0. The five original launcher
resources offer Apache-2.0 OR GPL-3.0-only; third-party resources keep their own
terms. Upstream attribution and historical GPL provenance remain in NOTICE.md.
See ASSET_PROVENANCE.md and MODIFICATIONS.md in the matching source archive. Retained notice entries include earlier
audited origins and the current runtime dependencies. Metadata-only source
archives correspond to runtime artifacts with zero JVM class entries.
Runtime source coordinates and hashes are in the matching source archive's
qualification/release/runtime-sources.json.

The APK carries this notice, GPL/Apache texts and retained embedded notices under
`assets/open_source/`. No original CallTrack APK material, upstream launcher bitmap,
font, screenshot or store artwork is used in the current app.
