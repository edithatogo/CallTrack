// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class GenericEntryAppFunctionTest {
    @Test
    fun disabledByDefaultAndUnavailableHostFailClosed() {
        val app = RuntimeEnvironment.getApplication()
        val request = GenericEntryRequest(GenericEntryDestination.JOURNAL, app.packageName)

        val unavailable =
            GenericEntryAppFunctions(app, hostAvailable = { false }, enabled = { true })
        assertEquals(GenericEntryOutcome.Unavailable, unavailable.resolveEntry(request))

        val disabled = GenericEntryAppFunctions(app, hostAvailable = { true })
        assertEquals(GenericEntryOutcome.Disabled, disabled.resolveEntry(request))
    }

    @Test
    fun unauthorizedCallerAndNonEmptyArgumentsAreRejected() {
        val app = RuntimeEnvironment.getApplication()
        val functions = GenericEntryAppFunctions(app, hostAvailable = { true }, enabled = { true })

        assertEquals(
            GenericEntryOutcome.Unauthorized,
            functions.resolveEntry(
                GenericEntryRequest(GenericEntryDestination.JOURNAL, "org.untrusted.caller"),
            ),
        )
        assertEquals(
            GenericEntryOutcome.Unauthorized,
            functions.resolveEntry(GenericEntryRequest(GenericEntryDestination.JOURNAL, null)),
        )
        assertEquals(
            GenericEntryOutcome.InvalidRequest,
            functions.resolveEntry(
                GenericEntryRequest(
                    GenericEntryDestination.JOURNAL,
                    app.packageName,
                    extraKeys = setOf("query"),
                ),
            ),
        )
    }

    @Test
    fun authorizedSamePackageRequestReturnsFixedImmutableJournalPendingIntent() {
        val app = RuntimeEnvironment.getApplication()
        val functions = GenericEntryAppFunctions(app, hostAvailable = { true }, enabled = { true })
        val request = GenericEntryRequest(GenericEntryDestination.JOURNAL, app.packageName)

        val first = functions.resolveEntry(request) as GenericEntryOutcome.Ready
        val second = functions.resolveEntry(request) as GenericEntryOutcome.Ready

        val shadow = shadowOf(first.pendingIntent)
        assertTrue(first.pendingIntent.isImmutable)
        assertEquals(0, shadow.flags and PendingIntent.FLAG_MUTABLE)
        assertEquals(GenericEntryAppFunctions.JOURNAL_ENTRY_REQUEST_CODE, shadow.requestCode)
        assertEquals(first.pendingIntent, second.pendingIntent)

        val intent = shadow.savedIntent
        assertEquals(
            ComponentName(app.packageName, JournalShortcutActivity::class.java.name),
            intent.component,
        )
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            intent.flags,
        )
        assertNull(intent.action)
        assertNull(intent.data)
        assertNull(intent.type)
        assertNull(intent.extras)
        assertNull(intent.clipData)
        assertNull(intent.selector)
        assertNull(intent.categories)
        assertFalse(request.toString().contains(app.packageName))
    }
}
