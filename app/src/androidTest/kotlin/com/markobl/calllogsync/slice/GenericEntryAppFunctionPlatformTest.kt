// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Native Android 17 verification of the disabled-by-default generic entry AppFunctions harness. */
class GenericEntryAppFunctionPlatformTest {
    @Test
    fun failClosedGuardsAndImmutablePendingIntentPerformZeroWritesWithoutPermissions() {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37) {
            "AppFunctions qualification requires the dedicated Android 17 emulator"
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR),
        )
        val request = GenericEntryRequest(GenericEntryDestination.JOURNAL, context.packageName)

        val disabled = GenericEntryAppFunctions(context, hostAvailable = { true })
        assertEquals(GenericEntryOutcome.Disabled, disabled.resolveEntry(request))

        val unavailable =
            GenericEntryAppFunctions(context, hostAvailable = { false }, enabled = { true })
        assertEquals(GenericEntryOutcome.Unavailable, unavailable.resolveEntry(request))

        val enabled =
            GenericEntryAppFunctions(context, hostAvailable = { true }, enabled = { true })
        assertEquals(
            GenericEntryOutcome.Unauthorized,
            enabled.resolveEntry(
                GenericEntryRequest(GenericEntryDestination.JOURNAL, "org.untrusted.caller"),
            ),
        )
        assertEquals(
            GenericEntryOutcome.InvalidRequest,
            enabled.resolveEntry(
                GenericEntryRequest(
                    GenericEntryDestination.JOURNAL,
                    context.packageName,
                    extraKeys = setOf("callId"),
                ),
            ),
        )

        val first = enabled.resolveEntry(request) as GenericEntryOutcome.Ready
        val second = enabled.resolveEntry(request) as GenericEntryOutcome.Ready
        assertTrue(first.pendingIntent.isImmutable)
        assertEquals(context.packageName, first.pendingIntent.creatorPackage)
        assertEquals(first.pendingIntent, second.pendingIntent)

        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        assertTrue(
            WorkManager.getInstance(context)
                .getWorkInfosByTag(AutomaticScheduling.TAG)
                .get(10, TimeUnit.SECONDS)
                .isEmpty(),
        )
    }
}
