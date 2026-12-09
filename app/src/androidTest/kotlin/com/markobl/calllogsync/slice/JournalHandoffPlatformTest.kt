// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.HandoffActivityData
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class JournalHandoffPlatformTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun platformPayloadIsGenericAndHandoffRemainsDisabled() {
        check(Build.HARDWARE == "ranchu") { "Handoff experiment requires an emulator" }
        val activity = compose.activity
        assertFalse(activity.isHandoffEnabled)
        val target = ComponentName(activity, JournalShortcutActivity::class.java)
        val payload = HandoffActivityData.Builder(target).build()
        assertEquals(target, payload.componentName)
        assertTrue(payload.extras.isEmpty)
        assertNull(payload.fallbackUri)
        val component =
            activity.packageManager.getActivityInfo(target, PackageManager.ComponentInfoFlags.of(0))
        assertFalse(
            "The current internal shortcut is not an external receiving contract",
            component.exported,
        )
        assertFalse(activity.isHandoffEnabled)
    }
}
