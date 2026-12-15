// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import android.app.HandoffActivityDataRequestInfo
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class HandoffNavigationContractTest {
    @Test
    fun disabledByDefaultProducesNoHandoffPayload() {
        val app = RuntimeEnvironment.getApplication()
        val request = HandoffActivityDataRequestInfo(true)

        assertNull(JournalHandoff.activityData(app.packageName, enabled = false, request))
        assertNull(JournalHandoff.activityData("", enabled = true, request))
        assertNull(JournalHandoff.activityData(app.packageName, enabled = true, null))
        assertFalse(JournalHandoff.params().isAllowHandoffWithoutPackageInstalled)
    }

    @Test
    fun enabledHandoffEmitsOnlyFixedJournalComponentWithEmptyExtrasAndNoWebFallback() {
        val app = RuntimeEnvironment.getApplication()
        val data =
            checkNotNull(
                JournalHandoff.activityData(
                    app.packageName,
                    enabled = true,
                    requestInfo = HandoffActivityDataRequestInfo(true),
                ),
            )

        assertEquals(
            ComponentName(app.packageName, JournalShortcutActivity::class.java.name),
            data.componentName,
        )
        assertTrue(data.extras.isEmpty)
        assertNull(data.fallbackUri)
    }

    @Test
    fun incomingIntentSanitizationDiscardsInjectedExtrasAndProtectsActiveDrafts() {
        val app = RuntimeEnvironment.getApplication()
        val injected =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse("content://synthetic.invalid/call/1"), "text/plain")
                putExtra("annotationId", "synthetic-only")
                putExtra("number", "5550199")
                clipData = ClipData.newPlainText("fixture", "synthetic-only")
                selector = Intent("synthetic.selector")
                flags =
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            }

        val sanitized = JournalHandoff.sanitizeIncoming(app.packageName, injected)
        assertEquals(
            ComponentName(app.packageName, JournalShortcutActivity::class.java.name),
            sanitized.component,
        )
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            sanitized.flags,
        )
        assertNull(sanitized.action)
        assertNull(sanitized.data)
        assertNull(sanitized.type)
        assertNull(sanitized.extras)
        assertNull(sanitized.clipData)
        assertNull(sanitized.selector)

        assertTrue(JournalHandoff.shouldConsumeEntry(null, hasActiveDraftOrReview = false))
        assertFalse(JournalHandoff.shouldConsumeEntry(Bundle(), hasActiveDraftOrReview = false))
        assertFalse(JournalHandoff.shouldConsumeEntry(null, hasActiveDraftOrReview = true))
    }
}
