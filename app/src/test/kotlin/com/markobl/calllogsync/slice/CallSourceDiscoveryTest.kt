// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.CalendarContract
import android.provider.CallLog.Calls
import android.telecom.TelecomManager
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowApplicationPackageManager
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [37],
    application = Application::class,
    shadows = [CallSourceDiscoveryTest.DiscoveryPackageManager::class],
)
class CallSourceDiscoveryTest {
    private lateinit var context: Application
    private lateinit var packages: DiscoveryPackageManager
    private lateinit var provider: DiscoveryProvider
    private val installed = "com.whatsapp"
    private val configured = "org.calltrack.discovery.configured"
    private val observed = "org.calltrack.discovery.observed"

    @Before
    fun setUpSyntheticDiscovery() {
        context = RuntimeEnvironment.getApplication()
        packages = Shadow.extract(context.packageManager)
        provider =
            Robolectric.buildContentProvider(DiscoveryProvider::class.java)
                .create(Calls.CONTENT_URI.authority)
                .get()
        ShadowContentResolver.registerProviderInternal(CalendarContract.AUTHORITY, provider)
        shadowOf(context).grantPermissions(Manifest.permission.READ_CALL_LOG)
    }

    @After
    fun discoveryDoesNotWriteProvidersAndClosesReturnedCursors() {
        assertEquals(0, provider.writes)
        assertTrue(provider.cursors.all { it.isClosed })
    }

    @Test
    fun deniedHistoryPermissionRetainsCandidatesWithoutQuerying() {
        install(installed, "Installed candidate")
        shadowOf(context).denyPermissions(Manifest.permission.READ_CALL_LOG)

        val apps = AndroidCallSources.apps(context, setOf(configured, CallRecord.PHONE))

        assertEquals(
            listOf(
                AndroidCallSources.App(installed, "Installed candidate", false),
                AndroidCallSources.App(configured, configured, false, installed = false),
            ),
            apps,
        )
        assertEquals(0, provider.queries)
    }

    @Test
    fun nullHistoryResultRetainsCandidatesWithoutObservation() {
        install(installed, "Installed candidate")
        provider.result = { null }

        assertUnverifiedFallback(AndroidCallSources.apps(context, setOf(configured)))
        assertEquals(1, provider.queries)
    }

    @Test
    fun historyQueryFailureRetainsCandidatesWithoutObservation() {
        install(installed, "Installed candidate")
        provider.result = { throw SecurityException("Synthetic provider access loss") }

        assertUnverifiedFallback(AndroidCallSources.apps(context, setOf(configured)))
        assertEquals(1, provider.queries)
    }

    @Test
    fun interruptedHistoryDiscardsPartialObservationAndClosesCursor() {
        install(installed, "Installed candidate")
        provider.result = {
            object : MatrixCursor(arrayOf(Calls.PHONE_ACCOUNT_COMPONENT_NAME)) {
                    override fun getString(column: Int): String? {
                        if (position > 0) error("Synthetic interrupted history")
                        return super.getString(column)
                    }
                }
                .apply {
                    addRow(arrayOf("$observed/.Calls"))
                    addRow(arrayOf("$configured/.Calls"))
                }
        }

        assertUnverifiedFallback(AndroidCallSources.apps(context, setOf(configured)))
        assertEquals(1, provider.queries)
    }

    @Test
    fun uninstalledSourcesKeepExactIdentityOnlyWhenConfiguredOrObserved() {
        packages.advertised = listOf("org.calltrack.discovery.unavailable")
        provider.result = { rows(observed, observed) }

        assertEquals(
            listOf(
                AndroidCallSources.App(configured, configured, false, installed = false),
                AndroidCallSources.App(observed, observed, true, installed = false),
            ),
            AndroidCallSources.apps(context, setOf(configured, CallRecord.PHONE)),
        )
        assertEquals(1, provider.queries)
    }

    @Test
    fun malformedHistoryComponentsDoNotBecomeObservedApps() {
        provider.result = { rows("phone", "org..calls", observed) }

        assertEquals(
            listOf(AndroidCallSources.App(observed, observed, true, installed = false)),
            AndroidCallSources.apps(context),
        )
        assertEquals(1, provider.queries)
    }

    @Test
    fun equalLabelsAndDuplicateCandidatesRetainDistinctPackageIdentities() {
        install(configured, "Same label")
        install(observed, "Same label")
        packages.advertised = listOf(observed, configured, observed)
        provider.result = { rows(observed, observed) }

        assertEquals(
            listOf(
                AndroidCallSources.App(configured, "Same label", false),
                AndroidCallSources.App(observed, "Same label", true),
            ),
            AndroidCallSources.apps(context),
        )
    }

    @Test
    fun callbackCatalogFailurePreservesIndependentSources() {
        install(installed, "Installed candidate")
        packages.failCallbackQuery = true
        provider.result = { rows(observed) }

        assertEquals(
            listOf(
                AndroidCallSources.App(installed, "Installed candidate", false),
                AndroidCallSources.App(configured, configured, false, installed = false),
                AndroidCallSources.App(observed, observed, true, installed = false),
            ),
            AndroidCallSources.apps(context, setOf(configured)),
        )
        assertEquals(1, provider.queries)
    }

    @Test
    fun packageMetadataFailurePreservesKnownSourcesAndContinuesDiscovery() {
        install(installed, "Installed candidate")
        packages.unavailableMetadata = setOf(configured, observed, "com.microsoft.teams")
        provider.result = { rows(observed) }

        assertEquals(
            listOf(
                AndroidCallSources.App(installed, "Installed candidate", false),
                AndroidCallSources.App(configured, configured, false, installed = false),
                AndroidCallSources.App(observed, observed, true, installed = false),
            ),
            AndroidCallSources.apps(context, setOf(configured)),
        )
        assertEquals(1, provider.queries)
    }

    @Test
    fun historyFailureAndRecoveryRecheckObservationWithoutCachingIt() {
        provider.result = { rows(observed) }
        assertTrue(AndroidCallSources.apps(context, setOf(observed)).single().observed)

        provider.result = { null }
        assertEquals(
            listOf(AndroidCallSources.App(observed, observed, false, installed = false)),
            AndroidCallSources.apps(context, setOf(observed)),
        )

        provider.result = { rows(observed) }
        assertTrue(AndroidCallSources.apps(context, setOf(observed)).single().observed)
        assertEquals(3, provider.queries)
    }

    private fun assertUnverifiedFallback(apps: List<AndroidCallSources.App>) {
        assertEquals(
            listOf(
                AndroidCallSources.App(installed, "Installed candidate", false),
                AndroidCallSources.App(configured, configured, false, installed = false),
            ),
            apps,
        )
        assertFalse(apps.any { it.observed })
    }

    private fun install(id: String, label: String) {
        packages.installPackage(
            PackageInfo().apply {
                packageName = id
                applicationInfo =
                    ApplicationInfo().apply {
                        packageName = id
                        nonLocalizedLabel = label
                    }
            },
        )
    }

    private fun rows(vararg ids: String): MatrixCursor =
        MatrixCursor(arrayOf(Calls.PHONE_ACCOUNT_COMPONENT_NAME)).apply {
            ids.forEach { addRow(arrayOf("$it/.Calls")) }
        }

    @Implements(className = "android.app.ApplicationPackageManager")
    class DiscoveryPackageManager : ShadowApplicationPackageManager() {
        var advertised = emptyList<String>()
        var failCallbackQuery = false
        var unavailableMetadata = emptySet<String>()

        @Implementation(minSdk = 33)
        fun queryIntentActivities(
            intent: Intent,
            flags: PackageManager.ResolveInfoFlags,
        ): List<ResolveInfo> {
            assertEquals(TelecomManager.ACTION_CALL_BACK, intent.action)
            assertEquals(0L, flags.value)
            if (failCallbackQuery) error("Synthetic callback catalog failure")
            return advertised.map { id ->
                ResolveInfo().apply {
                    activityInfo =
                        ActivityInfo().apply {
                            packageName = id
                            name = "$id.Callback"
                        }
                }
            }
        }

        @Implementation(minSdk = 33)
        fun getApplicationInfo(
            id: String,
            flags: PackageManager.ApplicationInfoFlags,
        ): ApplicationInfo {
            if (id in unavailableMetadata) error("Synthetic package metadata failure")
            return super.getApplicationInfo(id, flags.value.toInt())
        }
    }

    class DiscoveryProvider : ContentProvider() {
        var queries = 0
        var writes = 0
        val cursors = mutableListOf<Cursor>()
        var result: () -> Cursor? = { MatrixCursor(arrayOf(Calls.PHONE_ACCOUNT_COMPONENT_NAME)) }

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            queryArgs: Bundle?,
            cancellationSignal: CancellationSignal?,
        ): Cursor? {
            queries++
            assertEquals(
                Calls.CONTENT_URI_WITH_VOIP_CALLS.buildUpon()
                    .appendQueryParameter(
                        Calls.LIMIT_PARAM_KEY,
                        PagedCalls.MAX_PAGE_SIZE.toString(),
                    )
                    .build(),
                uri,
            )
            assertArrayEquals(arrayOf(Calls.PHONE_ACCOUNT_COMPONENT_NAME), projection)
            assertEquals(
                "${Calls.UUID} IS NOT NULL",
                queryArgs?.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
            )
            assertEquals(
                PagedCalls.MAX_PAGE_SIZE,
                queryArgs?.getInt(ContentResolver.QUERY_ARG_LIMIT),
            )
            return result()?.also(cursors::add)
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = throw AssertionError("Discovery must use the bounded structured query")

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = unexpectedWrite()

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = unexpectedWrite()

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = unexpectedWrite()

        private fun unexpectedWrite(): Nothing {
            writes++
            throw AssertionError("Source discovery must not write provider rows")
        }
    }
}
