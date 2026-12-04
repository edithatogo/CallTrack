// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWidgetTest {
    @Test
    fun journalWidgetIsDiscoverableAndHasNoPeriodicRefresh() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val component = ComponentName(context, CallTrackJournalWidgetReceiver::class.java)
        val manager = AppWidgetManager.getInstance(context)
        val provider =
            manager
                .getInstalledProvidersForPackage(context.packageName, Process.myUserHandle())
                .single { it.provider == component }
        assertEquals(0, provider.updatePeriodMillis)
        assertTrue(provider.minHeight > 0)
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
    }
}
